package net.rcetech.md.integrations.platform.baypay;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.client.RestClient;
import net.rcetech.md.integrations.config.CallbackConfig;
import net.rcetech.md.integrations.platform.CancelOrderRequest;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.properties.BayPayProperties;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
public class BayPayOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private final ProviderAccount merchant;

    private final BayPayProperties bayPayProperties;

    private final CallbackConfig callbackConfig;

    public BayPayOrderCreationService(ProviderAccount merchant, RestClient restClient, BayPayProperties bayPayProperties,
                                      CallbackConfig callbackConfig) {
        super(restClient, Response.class, Callback.class);
        this.merchant = merchant;
        this.bayPayProperties = bayPayProperties;
        this.callbackConfig = callbackConfig;
    }

    @Override
    public ProviderAccount getMerchant() {
        return merchant;
    }

    @Override
    protected Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        return uriBuilder -> uriBuilder.path("/s2s/invoices/create/").build();
    }

    @Override
    protected Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        return httpHeaders -> {
            httpHeaders.add("Content-Type", "application/json");
            httpHeaders.add("Authorization", "Bearer " + bayPayProperties.apiKey());
        };
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        Request request = new Request();
        request.setAmount(detailsRequest.getAmount());
        request.setMethod(parseMethod(detailsRequest.getMethod(), Method.class));
        request.setOrderId(UUID.randomUUID().toString());
        request.setCallbackUrl(callbackConfig.getGatewayUrl() + "/merchant-details/callback?merchant="
                + getMerchant().name() + "&secret=" + callbackConfig.getCallbackSecret());
        return request;
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        Response.Data data = response.getData();
        Response.Data.PaymentDetail paymentDetail = data.getPaymentDetail();
        DetailsResponse requisiteVO = new DetailsResponse();
        requisiteVO.setMerchant(getMerchant());
        requisiteVO.setMerchantOrderStatus(data.getStatus().name());
        requisiteVO.setMerchantOrderId(data.getId());
        requisiteVO.setAmount(new BigDecimal(data.getAmount()).intValue());

        requisiteVO.setBank(paymentDetail.getBank());
        requisiteVO.setDetails(paymentDetail.getDetail());
        return Optional.of(requisiteVO);
    }

    @Override
    public void makeCancelRequest(CancelOrderRequest cancelOrderRequest) {
        String cancelUrl = "/s2s/invoice/" + cancelOrderRequest.getOrderId() + "/cancel/";
        requestService.request(
                restClient,
                HttpMethod.POST,
                uriBuilder -> uriBuilder.path(cancelUrl).build(),
                headers(null, null),
                null
        );
    }

}
