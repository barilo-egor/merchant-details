package net.rcetech.md.integrations.platform.cube;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.client.RestClient;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.config.CallbackConfig;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.platform.PlatformCurrencies;
import net.rcetech.md.meta.exception.ServiceUnavailableException;
import net.rcetech.md.integrations.properties.CubeProperties;
import tools.jackson.core.JacksonException;

import java.net.URI;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
public class CubeOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private final ProviderAccount merchant;

    protected final CubeProperties cubeProperties;

    protected final CallbackConfig callbackConfig;

    public CubeOrderCreationService(ProviderAccount merchant, RestClient restClient, CubeProperties cubeProperties,
                                    CallbackConfig callbackConfig) {
        super(restClient, Response.class, Callback.class);
        this.merchant = merchant;
        this.cubeProperties = cubeProperties;
        this.callbackConfig = callbackConfig;
    }

    @Override
    public ProviderAccount getMerchant() {
        return merchant;
    }

    @Override
    protected Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        return uriBuilder -> uriBuilder.path("/transactions/payin").build();
    }

    @Override
    protected Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        return this::addHeaders;
    }

    private void addHeaders(HttpHeaders headers) {
        headers.add("Content-Type", "application/json");
        headers.add("Apipublic", cubeProperties.key());
        headers.add("Apiprivate", cubeProperties.privateKey());
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        PlatformCurrencies.requireSupported(getMerchant());
        Request request = new Request();
        request.setAmount(detailsRequest.getAmount().toString());
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        request.setMethod(method);
        request.setExternalId(detailsRequest.getId().toString());
        setCallback(request);
        return request;
    }

    protected void setCallback(Request request) {
        request.setCallbackUrl(callbackConfig.getGatewayUrl() + "/merchant-details/callback/" + getMerchant() + "/fetch-status?transactionId="
                + request.getExternalId() + "&secret=" + callbackConfig.getCallbackSecret());
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        DetailsResponse detailsResponse = new DetailsResponse();
        detailsResponse.setMerchant(getMerchant());
        detailsResponse.setMerchantOrderId(response.getData().getInternalId());
        detailsResponse.setMerchantOrderStatus(response.getData().getStatus().name());
        detailsResponse.setBank(response.getData().getBankName());
        detailsResponse.setDetails(response.getData().getReceiver());
        detailsResponse.setAmount(response.getData().getAmount().intValue());

        return Optional.of(detailsResponse);
    }

    @Override
    protected Optional<String> makeFetchCallbackData(String transactionId) {
        String response = requestService.request(restClient, HttpMethod.GET,
                builder -> uriBuilder(null).apply(builder.queryParam("external_id", transactionId)),
                headers(null, null),
                null
        );
        try {
            Response.Data data = objectMapper.readValue(response, Response.Data.class);

            Callback callback = new Callback();
            callback.setId(data.getInternalId());
            callback.setStatus(data.getStatus());
            String callbackData = objectMapper.writeValueAsString(callback);
            return Optional.of(callbackData);
        } catch (JacksonException e) {
            long currentTime = System.currentTimeMillis();
            log.debug("{} Ошибки преобразования ответа информации о транзакции мерчанта {}, body: {}", currentTime,
                    getMerchant().name(), response);
            throw new ServiceUnavailableException("Error occurred while mapping get callback data response: " + currentTime);
        }
    }

}

