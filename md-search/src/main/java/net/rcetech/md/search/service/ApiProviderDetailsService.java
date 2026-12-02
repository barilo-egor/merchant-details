package net.rcetech.md.search.service;

import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.RestClientResponseException;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.meta.constants.Metrics;
import net.rcetech.md.meta.enums.FiatCurrency;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderServiceRegistry;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.search.dto.ApiDetailsRequest;
import net.rcetech.md.meta.detailsapi.dto.ApiDetailsResponse;
import net.rcetech.md.meta.detailsapi.dto.Details;
import net.rcetech.md.meta.detailsapi.enums.RequestMethod;
import net.rcetech.md.domain.entity.ApiProviderAccountConfig;
import net.rcetech.md.meta.enums.ConfigType;
import net.rcetech.md.meta.enums.RequiredReceipt;
import net.rcetech.md.meta.exception.ProviderMethodNotFoundException;
import net.rcetech.md.domain.service.ApiProviderAccountConfigService;
import net.rcetech.md.integrations.service.RequestMethodService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ApiProviderDetailsService {

    private final MeterRegistry meterRegistry;

    private final ApiProviderAccountConfigService merchantConfigService;

    private final ProviderServiceRegistry merchantServiceRegistry;

    private final RequestMethodService requestMethodService;

    public ApiProviderDetailsService(MeterRegistry meterRegistry, ApiProviderAccountConfigService merchantConfigService,
                                     ProviderServiceRegistry merchantServiceRegistry, RequestMethodService requestMethodService) {
        this.meterRegistry = meterRegistry;
        this.merchantConfigService = merchantConfigService;
        this.merchantServiceRegistry = merchantServiceRegistry;
        this.requestMethodService = requestMethodService;
    }

    @Timed(value = Metrics.GET_DETAILS_API, description = "Метрики api запросов на получение реквизитов.")
    public Optional<ApiDetailsResponse> getDetails(ApiDetailsRequest request) {
        log.debug("Получение реквизитов: {}", request.toString());
        Optional<ApiDetailsResponse> maybeDetailsResponse;
        List<ApiProviderAccountConfig> merchantConfigList = merchantConfigService.findAllTurnedByMerchantsAndOwnerId(
                requestMethodService.getMerchants(request.getRequestMethods()), request.getOwnerId());
        merchantConfigList = filterByCurrency(merchantConfigList, request);
        log.debug("Найденные мерчанты для api-запроса {}: {}", request.getInternalId(),
                merchantConfigList.stream()
                        .map(merchantConfig -> merchantConfig.getMerchant().name())
                        .collect(Collectors.joining(","))
        );

        maybeDetailsResponse = tryGetDetails(merchantConfigList, request);

        boolean hasDetails = maybeDetailsResponse.isPresent();
        String today = LocalDate.now().toString();
        if (!hasDetails) {
            meterRegistry.counter(
                    Metrics.GET_DETAILS_RESULT_API,
                    Metrics.TAG_STATUS, "empty",
                    "date", today,
                    "configType", ConfigType.API.name()
            ).increment();
            log.debug("Реквизиты для api-сделки {} у мерчантов получены не были.", request.getInternalId());
        } else {
            meterRegistry.counter(Metrics.GET_DETAILS_RESULT_API, Metrics.TAG_STATUS, "success",
                    "date", today,
                    "configType", ConfigType.API.name()).increment();
        }
        return maybeDetailsResponse;
    }

    /**
     * Мерчанты с валютой, отличной от валюты сделки, отфильтровываются: отдать реквизиты
     * такого мерчанта — значит отдать сумму в чужой валюте. Валюта не передана — RUB.
     */
    private List<ApiProviderAccountConfig> filterByCurrency(List<ApiProviderAccountConfig> merchantConfigList,
                                                     ApiDetailsRequest request) {
        FiatCurrency fiatCurrency = request.getFiatCurrency() != null ? request.getFiatCurrency() : FiatCurrency.RUB;
        List<ApiProviderAccountConfig> filtered = merchantConfigList.stream()
                .filter(config -> ProviderAccountCatalog.of(config.getMerchant()).currency() == fiatCurrency)
                .toList();
        int filteredOut = merchantConfigList.size() - filtered.size();
        if (filteredOut > 0) {
            log.info("Отфильтровано {} мерчантов по валюте {} для api-сделки {}: {}",
                    filteredOut, fiatCurrency, request.getInternalId(),
                    merchantConfigList.stream()
                            .filter(config -> ProviderAccountCatalog.of(config.getMerchant()).currency() != fiatCurrency)
                            .map(config -> config.getMerchant().name())
                            .collect(Collectors.joining(",")));
            meterRegistry.counter(Metrics.GET_DETAILS_RESULT_API,
                    Metrics.TAG_STATUS, "currency-filtered",
                    "date", LocalDate.now().toString(),
                    "configType", ConfigType.API.name()).increment(filteredOut);
        }
        return filtered;
    }

    private Optional<ApiDetailsResponse> tryGetDetails(List<ApiProviderAccountConfig> merchantConfigList, ApiDetailsRequest request) {
        if (CollectionUtils.isEmpty(merchantConfigList)) {
            return Optional.empty();
        }
        Optional<ApiDetailsResponse> maybeDetailsResponse = Optional.empty();
        int index = 0;

        final Instant deadline = Instant.now().plusSeconds(Math.min(request.getWaitTimeout(), 300));
        while (maybeDetailsResponse.isEmpty() && Instant.now().isBefore(deadline)) {
            ProviderAccount merchant = merchantConfigList.get(index).getMerchant();
            Timer.Sample sample = Timer.start(meterRegistry);
            try {
                log.debug("Попытка мерчанта {} для api-сделки {}.", merchant.name(), request.getInternalId());
                maybeDetailsResponse = getDetails(merchant, request);
                sample.stop(meterRegistry.timer(Metrics.MERCHANT_GET_DETAILS_API, Metrics.TAG_MERCHANT, merchant.name()));
                if (maybeDetailsResponse.isPresent()) {
                    meterRegistry.counter(Metrics.MERCHANT_RESULT_API, Metrics.TAG_MERCHANT, merchant.name(), Metrics.TAG_STATUS, "success").increment();
                } else {
                    meterRegistry.counter(Metrics.MERCHANT_RESULT_API, Metrics.TAG_MERCHANT, merchant.name(), Metrics.TAG_STATUS, "empty").increment();
                }
            } catch (Exception e) {
                log.debug("Ошибка получения реквизитов мерчанта {} для api-сделки №{}: {}",
                        merchant.name(), request.getInternalId(), e.getMessage(), e);
                meterRegistry.counter(Metrics.MERCHANT_RESULT_API, Metrics.TAG_MERCHANT, merchant.name(), Metrics.TAG_STATUS, "error").increment();
                if (e instanceof RestClientResponseException responseException) {
                    log.debug("Тело ответа ошибки для api-сделки №{}: {}", request.getInternalId(), responseException.getResponseBodyAsString());
                }
            }

            // Переход к следующему элементу с зацикливанием в начало списка
            index = (index + 1) % merchantConfigList.size();
        }

        maybeDetailsResponse.ifPresent(detailsResponse ->
                log.debug("Реквизиты для пользователя {} получены. Реквизиты={}.", request.getUserId(), detailsResponse)
        );
        return maybeDetailsResponse;
    }

    public Optional<ApiDetailsResponse> getDetails(ProviderAccount merchant, ApiDetailsRequest request) {
        var maybeCreationService = merchantServiceRegistry.getService(merchant);
        if (maybeCreationService.isEmpty()) {
            log.warn("Запрос получения реквизитов мерчанта {}, у которого отсутствует реализация: {}", merchant.name(), request.toString());
            return Optional.empty();
        }

        for (RequestMethod requestMethod : request.getRequestMethods()) {
            List<String> merchantMethods = requestMethodService.getMerchantMethods(merchant, List.of(requestMethod));
            if (CollectionUtils.isEmpty(merchantMethods)) {
                throw new ProviderMethodNotFoundException("Methods for merchant " + merchant.name() + " not found.");
            }

            for (String merchantMethod : merchantMethods) {
                OrderCreationRequest orderRequest = OrderCreationRequest.builder()
                        .requestId(request.getInternalId())
                        .id(request.getInternalId())
                        .amount(request.getAmount())
                        .userId(request.getUserId())
                        .method(merchantMethod)
                        .requiredReceipt(RequiredReceipt.NOT_REQUIRED)
                        .build();
                Optional<DetailsResponse> maybeDetailsResponse = maybeCreationService.get().createOrder(orderRequest);
                if (maybeDetailsResponse.isPresent()) {
                    DetailsResponse orderResponse = maybeDetailsResponse.get();
                    ApiDetailsResponse apiDetailsResponse = new ApiDetailsResponse();
                    apiDetailsResponse.setOrderId(orderResponse.getMerchantOrderId());
                    apiDetailsResponse.setOrderStatus(orderResponse.getMerchantOrderStatus());
                    apiDetailsResponse.setMerchant(orderResponse.getMerchant().name());
                    Details details = Details.builder()
                            .requestMethod(requestMethod)
                            .details(orderResponse.getDetails())
                            .bank(orderResponse.getBank())
                            .build();
                    apiDetailsResponse.setDetails(details);
                    apiDetailsResponse.setAmount(orderResponse.getAmount());
                    return Optional.of(apiDetailsResponse);
                }
            }
        }

        return Optional.empty();
    }

}
