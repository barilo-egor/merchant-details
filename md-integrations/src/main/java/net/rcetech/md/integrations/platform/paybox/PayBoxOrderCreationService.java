package net.rcetech.md.integrations.platform.paybox;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.platform.CancelOrderRequest;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.platform.PlatformCurrencies;
import net.rcetech.md.integrations.properties.PayBoxProperties;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

@Slf4j
public class PayBoxOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private static final String MESSAGE_FIELD = "message";

    private final ProviderAccount merchant;

    protected final PayBoxProperties payBoxProperties;

    public PayBoxOrderCreationService(ProviderAccount merchant, RestClient restClient, PayBoxProperties payBoxProperties) {
        super(restClient, Response.class, Callback.class);
        this.merchant = merchant;
        this.payBoxProperties = payBoxProperties;
    }

    @Override
    public ProviderAccount getMerchant() {
        return merchant;
    }

    @Override
    protected Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        return uriBuilder -> uriBuilder.path("/api/v1/transactions" + method.getUri()).build();
    }

    @Override
    protected Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        return headers -> addHeaders(headers, method);
    }

    protected void addHeaders(HttpHeaders httpHeaders, Method method) {
        httpHeaders.add("Content-Type", "application/json");
        httpHeaders.add("Authorization", "Bearer " + payBoxProperties.token());
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        Request request = new Request();
        request.setCurrency(PlatformCurrencies.code(getMerchant()));
        request.setAmount(detailsRequest.getAmount());
        request.setMerchantTransactionId(UUID.randomUUID().toString());

        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        if (Method.ACCOUNT_PSB.equals(method)) {
            request.setPayerBankName(method.getBankName());
        }
        return request;
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        DetailsResponse detailsResponse = new DetailsResponse();
        detailsResponse.setMerchant(getMerchant());
        detailsResponse.setMerchantOrderId(response.getId().toString());
        if (Objects.nonNull(response.getPaymentUrl())) {
            detailsResponse.setQr(response.getPaymentUrl());
        } else {
            detailsResponse.setBank(response.getBankName());
            if (Objects.nonNull(response.getPhoneNumber())) {
                detailsResponse.setDetails(response.getPhoneNumber());
            } else {
                detailsResponse.setDetails(response.getCardNumber());
            }
        }
        detailsResponse.setMerchantOrderStatus(Status.PROCESS.name());
        return Optional.of(detailsResponse);
    }

    @Override
    protected Predicate<Exception> isNoDetailsExceptionPredicate() {
        return e -> {
            try {
                if (e instanceof HttpServerErrorException.InternalServerError ex) {
                    JsonNode response = objectMapper.readTree(ex.getResponseBodyAsString());
                    return isUnableToGetRequisites(response) || isInternalServerError(response);
                } else if (e instanceof HttpClientErrorException.UnprocessableEntity ex) {
                    JsonNode response = objectMapper.readTree(ex.getResponseBodyAsString());
                    if (response.has("code") && response.get("code").asString().equals("422")
                            && response.has("errors")) {
                        JsonNode errors = response.get("errors");
                        if (errors.has("amount")) {
                            JsonNode amount = errors.get("amount");
                            return amount.isArray() && amount.size() == 1
                                    && amount.get(0).asString().startsWith("Amount should be");
                        }
                    }
                    return false;
                }
            } catch (JacksonException jsonProcessingException) {
                return false;
            }
            return false;
        };
    }

    private boolean isInternalServerError(JsonNode response) {
        return response.has(MESSAGE_FIELD) && response.get(MESSAGE_FIELD).asString().equals("Internal Server Error");
    }

    private boolean isUnableToGetRequisites(JsonNode response) {
        return response.has("code")
                && response.get("code").asInt() == 1
                && response.has(MESSAGE_FIELD)
                && response.get(MESSAGE_FIELD).asString().equals("Unable to get requisites.");
    }

    @Override
    protected void makeCancelRequest(CancelOrderRequest cancelOrderRequest) {
        Method method = parseMethod(cancelOrderRequest.getMethod(), Method.class);
        requestService.request(restClient, HttpMethod.POST,
                uriBuilder -> uriBuilder.path("/api/v1/transactions/" + cancelOrderRequest.getOrderId() + "/cancel").build(),
                headers -> addHeaders(headers, method), null
        );
    }

}
