package net.rcetech.md.searchlegacy.service;

import net.rcetech.md.domain.service.ProviderAccountConfigService;
import net.rcetech.md.domain.service.VariableService;
import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.RestClientResponseException;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.meta.constants.Metrics;
import net.rcetech.md.meta.constants.VariableType;
import net.rcetech.md.meta.enums.FiatCurrency;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.searchlegacy.details.*;
import net.rcetech.md.integrations.platform.*;
import net.rcetech.md.domain.entity.ProviderAccountConfig;
import net.rcetech.md.meta.enums.ConfigType;
import net.rcetech.md.meta.enums.RequiredReceipt;
import net.rcetech.md.meta.exception.ProviderMethodNotFoundException;
import net.rcetech.md.searchlegacy.kafka.ProviderDetailsReceiveEventProducer;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ProviderDetailsService {

    private final ProviderServiceRegistry merchantServiceRegistry;

    private final ProviderAccountConfigService merchantConfigService;

    private final VariableService variableService;

    private final SleepService sleepService;

    private final ProviderDetailsReceiveEventProducer merchantDetailsReceiveEventProducer;

    private final MeterRegistry meterRegistry;

    public ProviderDetailsService(ProviderServiceRegistry merchantServiceRegistry,
                                  @Autowired(required = false) ProviderDetailsReceiveEventProducer merchantDetailsReceiveEventProducer,
                                  ProviderAccountConfigService merchantConfigService, VariableService variableService,
                                  SleepService sleepService, MeterRegistry meterRegistry) {
        this.merchantServiceRegistry = merchantServiceRegistry;
        this.merchantDetailsReceiveEventProducer = merchantDetailsReceiveEventProducer;
        this.merchantConfigService = merchantConfigService;
        this.variableService = variableService;
        this.sleepService = sleepService;
        this.meterRegistry = meterRegistry;
    }

    public Optional<DetailsResponse> getDetails(ProviderAccount merchant, RequiredReceipt requiredReceipt, BotDetailsRequest request) {
        var maybeCreationService = merchantServiceRegistry.getService(merchant);
        if (maybeCreationService.isEmpty()) {
            log.warn("Запрос получения реквизитов мерчанта {}, у которого отсутствует реализация: {}", merchant.name(), request.toString());
            return Optional.empty();
        }
        List<String> merchantMethods = request.getMerchantMethod(merchant);
        if (CollectionUtils.isEmpty(merchantMethods)) {
            throw new ProviderMethodNotFoundException("Methods for merchant " + merchant.name() + " not found.");
        }

        for (String merchantMethod : merchantMethods) {
            OrderCreationRequest orderRequest = OrderCreationRequest.builder()
                    .requestId(request.getRequestId())
                    .id(request.getId())
                    .amount(request.getAmount())
                    .userId(request.getUserId())
                    .method(merchantMethod)
                    .redirectUrl(request.getRedirectUrl())
                    .phone(request.getPhone())
                    .requiredReceipt(requiredReceipt)
                    .build();
            Optional<DetailsResponse> maybeDetailsResponse = maybeCreationService.get().createOrder(orderRequest);
            if (maybeDetailsResponse.isPresent()) {
                if (Objects.nonNull(merchantDetailsReceiveEventProducer)) {
                    merchantDetailsReceiveEventProducer.put(merchant, merchantMethod, request, maybeDetailsResponse.get());
                }
                if (StringUtils.isBlank(maybeDetailsResponse.get().getPaymentMethod())) {
                    maybeDetailsResponse.get().setPaymentMethod(merchantMethod);
                }
                return maybeDetailsResponse;
            }
        }
        return Optional.empty();
    }

    @Timed(value = Metrics.GET_DETAILS, description = "Метрики запросов на получение реквизитов.")
    public Optional<DetailsResponse> getDetails(BotDetailsRequest request) {
        log.debug("Получение реквизитов: {}", request.toString());
        Optional<DetailsResponse> maybeDetailsResponse = Optional.empty();
        List<ProviderAccountConfig> merchantConfigList = merchantConfigService.findAllByMerchantsAndAmount(
                request.getMethods().stream().map(BotDetailsRequest.ProviderMethod::getMerchant).toList(), request.getAmount());
        merchantConfigList = filterByCurrency(merchantConfigList, request);
        log.debug("Найденные мерчанты для запроса по сделке {}: {}", request.getId(),
                merchantConfigList.stream()
                        .map(merchantConfig -> merchantConfig.getMerchant().name())
                        .collect(Collectors.joining(","))
        );
        int attemptsCount = variableService.findByTypeAndConfigType(VariableType.ATTEMPTS_COUNT, ConfigType.BOT).getInt();
        for (int attemptNumber = 1; attemptNumber <= attemptsCount && !merchantConfigList.isEmpty(); attemptNumber++) {
            if (Thread.currentThread().isInterrupted()) {
                log.debug("Поиск реквизитов для сделки {} был прерван.", request.getId());
                return Optional.empty();
            }
            long t1 = System.currentTimeMillis();
            maybeDetailsResponse = tryGetDetails(merchantConfigList, request, attemptNumber);
            long t2 = System.currentTimeMillis();
            if (attemptNumber < attemptsCount && maybeDetailsResponse.isEmpty()) {
                long leftTime = (variableService.findByTypeAndConfigType(VariableType.MIN_ATTEMPT_TIME, ConfigType.BOT).getInt() * 1000) - (t2 - t1);
                if (leftTime > 0) {
                    sleepService.sleep(leftTime);
                }
            }
            if (maybeDetailsResponse.isPresent()) break;
        }
        boolean hasDetails = maybeDetailsResponse.isPresent();
        String today = LocalDate.now().toString();
        if (!hasDetails) {
            meterRegistry.counter(
                    Metrics.GET_DETAILS_RESULT,
                    Metrics.TAG_STATUS, "empty",
                    "initiatorApp", request.getInitiatorApp(),
                    "date", today
            ).increment();
            log.debug("Реквизиты для сделки {} у мерчантов получены не были.", request.getId());
        } else {
            meterRegistry.counter(Metrics.GET_DETAILS_RESULT, Metrics.TAG_STATUS, "success",
                    "initiatorApp", request.getInitiatorApp(),
                    "date", today).increment();
        }
        return maybeDetailsResponse;
    }

    /**
     * Мерчанты с валютой, отличной от валюты сделки, отфильтровываются: отдать реквизиты
     * такого мерчанта — значит отдать сумму в чужой валюте. Валюта не передана — RUB.
     */
    private List<ProviderAccountConfig> filterByCurrency(List<ProviderAccountConfig> merchantConfigList, BotDetailsRequest request) {
        FiatCurrency fiatCurrency = parseFiatCurrency(request);
        if (fiatCurrency == null) {
            // Валюты нет в справочнике md (например BYN/UAH) — мерчантов под неё нет.
            return List.of();
        }
        List<ProviderAccountConfig> filtered = merchantConfigList.stream()
                .filter(config -> ProviderAccountCatalog.of(config.getMerchant()).currency() == fiatCurrency)
                .toList();
        int filteredOut = merchantConfigList.size() - filtered.size();
        if (filteredOut > 0) {
            log.info("Отфильтровано {} мерчантов по валюте {} для сделки {}: {}",
                    filteredOut, fiatCurrency, request.getId(),
                    merchantConfigList.stream()
                            .filter(config -> ProviderAccountCatalog.of(config.getMerchant()).currency() != fiatCurrency)
                            .map(config -> config.getMerchant().name())
                            .collect(Collectors.joining(",")));
            meterRegistry.counter(Metrics.GET_DETAILS_RESULT,
                    Metrics.TAG_STATUS, "currency-filtered",
                    "initiatorApp", request.getInitiatorApp(),
                    "date", LocalDate.now().toString()).increment(filteredOut);
        }
        return filtered;
    }

    private FiatCurrency parseFiatCurrency(BotDetailsRequest request) {
        if (StringUtils.isBlank(request.getFiatCurrency())) {
            return FiatCurrency.RUB;
        }
        try {
            return FiatCurrency.valueOf(request.getFiatCurrency().trim());
        } catch (IllegalArgumentException e) {
            log.warn("Неизвестная валюта сделки '{}' для сделки {}: реквизиты не ищутся",
                    request.getFiatCurrency(), request.getId());
            return null;
        }
    }

    private Optional<DetailsResponse> tryGetDetails(List<ProviderAccountConfig> merchantConfigList, BotDetailsRequest request,
                                                    int attemptNumber) {
        Optional<DetailsResponse> maybeDetailsResponse = Optional.empty();
        int index = 0;
        while (maybeDetailsResponse.isEmpty() && index < merchantConfigList.size()) {
            ProviderAccountConfig merchantConfig = merchantConfigList.get(index);
            ProviderAccount merchant = merchantConfig.getMerchant();
            Timer.Sample sample = Timer.start(meterRegistry);
            try {
                log.trace("Попытка №{} мерчанта {} для сделки {}.", attemptNumber, merchant.name(), request.getId());
                maybeDetailsResponse = getDetails(merchant, merchantConfig.getRequiredReceipt(), request);
                sample.stop(meterRegistry.timer(Metrics.MERCHANT_GET_DETAILS, Metrics.TAG_MERCHANT, merchant.name()));
                if (maybeDetailsResponse.isPresent()) {
                    meterRegistry.counter(Metrics.MERCHANT_RESULT, Metrics.TAG_MERCHANT, merchant.name(), Metrics.TAG_STATUS, "success").increment();
                } else {
                    meterRegistry.counter(Metrics.MERCHANT_RESULT, Metrics.TAG_MERCHANT, merchant.name(), Metrics.TAG_STATUS, "empty").increment();
                }
            } catch (Exception e) {
                log.debug("Ошибка получения реквизитов мерчанта {} для сделки №{} на попытке №{}: {}",
                        merchant.name(), request.getId(), attemptNumber, e.getMessage());
                meterRegistry.counter(Metrics.MERCHANT_RESULT, Metrics.TAG_MERCHANT, merchant.name(), Metrics.TAG_STATUS, "error").increment();
                if (e instanceof RestClientResponseException responseException) {
                    log.debug("Тело ответа ошибки для сделки №{}: {}", request.getId(), responseException.getResponseBodyAsString());
                }
            }
            index++;
        }
        maybeDetailsResponse.ifPresent(detailsResponse ->
                log.debug("Реквизиты для пользователя {} получены. Мерчант={}, реквизиты={}.",
                        request.getUserId(), detailsResponse.getMerchant().name(), detailsResponse)
        );
        return maybeDetailsResponse;
    }
}
