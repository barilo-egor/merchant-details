package net.rcetech.md.integrations.platform.honeymoney;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.HttpClientErrorException;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.config.CallbackConfig;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.platform.PlatformCurrencies;
import net.rcetech.md.integrations.properties.HoneyMoneyProperties;
import net.rcetech.md.integrations.service.SignatureService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

@Service
@Slf4j
public class HoneyMoneyOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private final HoneyMoneyProperties honeyMoneyProperties;

    private final SignatureService signatureService;

    private final CallbackConfig callbackConfig;

    protected HoneyMoneyOrderCreationService(@Qualifier("honeyMoneyRestClient") RestClient restClient,
                                             HoneyMoneyProperties honeyMoneyProperties,
                                             SignatureService signatureService, CallbackConfig callbackConfig) {
        super(restClient, Response.class, Callback.class);
        this.honeyMoneyProperties = honeyMoneyProperties;
        this.signatureService = signatureService;
        this.callbackConfig = callbackConfig;
    }

    @Override
    public ProviderAccount getMerchant() {
        return ProviderAccount.HONEY_MONEY;
    }

    @Override
    protected Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        return uriBuilder -> uriBuilder.path(method.getUri()).build();
    }

    @Override
    protected Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        return httpHeaders -> {
            httpHeaders.add("Authorization", "Bearer " + honeyMoneyProperties.authToken());
            httpHeaders.add("Content-Type", "application/json");
            Method method = parseMethod(detailsRequest.getMethod(), Method.class);
            httpHeaders.add("X-Signature", signatureService.hmacSHA256(body, URI.create(honeyMoneyProperties.url() + method.getUri()), honeyMoneyProperties.signToken()));
        };
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        Request request = new Request();
        request.setCurrency(PlatformCurrencies.code(getMerchant()));
        request.setAmount(detailsRequest.getAmount());
        request.setExtId(UUID.randomUUID().toString());
        request.setBank(parseMethod(detailsRequest.getMethod(), Method.class).getBank());
        request.setCallbackUrl(callbackConfig.getGatewayUrl() + "/merchant-details/callback?merchant=" + getMerchant().name()
                + "&secret=" + callbackConfig.getCallbackSecret());
        return request;
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        DetailsResponse detailsResponse = new DetailsResponse();
        String requisite = Objects.nonNull(response.getPhoneNumber()) ? response.getPhoneNumber() : response.getCardNumber();
        detailsResponse.setBank(response.getBankName());
        detailsResponse.setDetails(requisite);
        detailsResponse.setMerchant(getMerchant());
        detailsResponse.setMerchantOrderId(response.getId().toString());
        detailsResponse.setMerchantOrderStatus(Status.PENDING.name());
        return Optional.of(detailsResponse);
    }

    @Override
    protected Predicate<Exception> isNoDetailsExceptionPredicate() {
        return e -> {
            if (e instanceof HttpClientErrorException.BadRequest ex) {
                try {
                    JsonNode response = objectMapper.readTree(ex.getResponseBodyAsString());
                    return isNoDetails(response) || isAmountError(response);
                } catch (JacksonException jsonProcessingException) {
                    return false;
                }
            }
            return false;
        };
    }

    private boolean isAmountError(JsonNode response) {
        if (response.has("errors")) {
            JsonNode errors = response.get("errors");
            if (errors.has("Amount")) {
                JsonNode amount = errors.get("Amount");
                if (amount.isArray() && amount.size() == 1) {
                    return amount.get(0).asString().startsWith("Amount must be");
                }
            }
        }
        return false;
    }

    private boolean isNoDetails(JsonNode response) {
        return response.has("detail")
                && response.get("detail").asString().equals("No requisites available for the moment. Please try again later.");
    }
}
