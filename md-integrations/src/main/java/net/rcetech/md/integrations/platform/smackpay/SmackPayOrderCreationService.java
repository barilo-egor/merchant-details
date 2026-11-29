package net.rcetech.md.integrations.platform.smackpay;

import lombok.extern.slf4j.Slf4j;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.platform.PlatformCurrencies;
import net.rcetech.md.integrations.properties.SmackPayProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
@Service
public class SmackPayOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private final SmackPayProperties smackPayProperties;
    private final SmackPayClientIds clientIds;

    protected SmackPayOrderCreationService(@Qualifier("smackPayRestClient") RestClient restClient,
                                           SmackPayProperties smackPayProperties,
                                           SmackPayClientIds clientIds) {
        super(restClient, Response.class, Callback.class);
        this.smackPayProperties = smackPayProperties;
        this.clientIds = clientIds;
    }

    @Override
    protected Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        return uriBuilder -> uriBuilder
                .path("/payments")
                .path(method.getUrl())
                .build();
    }

    @Override
    protected Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        return httpHeaders -> {
            httpHeaders.add("Authorization", "Bearer " + smackPayProperties.apiKey());
            httpHeaders.add("Idempotency-Key", UUID.randomUUID().toString());
            httpHeaders.add("Content-Type", "application/json");
        };
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        Request request = new Request();
        request.setCurrency(PlatformCurrencies.code(getMerchant()));
        request.setAmount(detailsRequest.getAmount());
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        if (Method.NSPK_QR.equals(method)) {
            request.setPhone(detailsRequest.getPhone());
            if (detailsRequest.getUserId() != null) {
                clientIds.findOrAssignClientId(detailsRequest.getUserId())
                        .ifPresent(request::setClientId);
            }
        }

        Request.Metadata metadata = new Request.Metadata();
        metadata.setOrderId(UUID.randomUUID().toString());
        request.setMetadata(metadata);

        request.setReturnUrl(detailsRequest.getRedirectUrl());
        return request;
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        DetailsResponse detailsResponse = new DetailsResponse();
        detailsResponse.setMerchant(getMerchant());
        detailsResponse.setMerchantOrderId(response.getId());
        detailsResponse.setMerchantOrderStatus(response.getStatus().name());

        detailsResponse.setDetails(response.getPaymentUrl());

        detailsResponse.setAmount(response.getAmount());
        return Optional.of(detailsResponse);
    }

    @Override
    public ProviderAccount getMerchant() {
        return ProviderAccount.SMACK_PAY;
    }

}
