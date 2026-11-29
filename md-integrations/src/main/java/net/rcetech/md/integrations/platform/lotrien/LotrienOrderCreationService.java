package net.rcetech.md.integrations.platform.lotrien;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.client.RestClient;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.platform.PlatformCurrencies;
import net.rcetech.md.integrations.properties.LotrienProperties;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
public class LotrienOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private final ProviderAccount merchant;

    private final LotrienProperties lotrienProperties;

    public LotrienOrderCreationService(ProviderAccount merchant, RestClient restClient, LotrienProperties lotrienProperties) {
        super(restClient, Response.class, Callback.class);
        this.merchant = merchant;
        this.lotrienProperties = lotrienProperties;
    }

    @Override
    public ProviderAccount getMerchant() {
        return merchant;
    }

    @Override
    public Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        return uriBuilder -> uriBuilder.path("/order/payin").build();
    }

    @Override
    public Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        return this::addHeaders;
    }

    private void addHeaders(HttpHeaders headers) {
        headers.add("Content-Type", "application/json");
        headers.add("X-API-Key", lotrienProperties.key());
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        Request request = new Request();
        request.setFiatCurrencyCode(PlatformCurrencies.code(getMerchant()));
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        request.setPaymentMethod(method);
        request.setFiatSum(String.format(Locale.US, "%.2f", detailsRequest.getAmount().doubleValue()));
        return request;
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        DetailsResponse detailsResponse = new DetailsResponse();
        detailsResponse.setMerchantOrderId(response.getId());
        detailsResponse.setMerchantOrderStatus(response.getStatus().name());
        detailsResponse.setMerchant(getMerchant());
        detailsResponse.setAmount(new BigDecimal(response.getAmount()).intValue());
        Response.Requisites requisites = response.getRequisites();
        detailsResponse.setBank(requisites.getBank());
        if (List.of(Method.PDF_BANK_CARD, Method.BANK_CARD).contains(response.getPaymentMethod())) {
            detailsResponse.setDetails(requisites.getCardNumber());
        } else {
            detailsResponse.setDetails(requisites.getPhoneNumber());
        }

        return Optional.of(detailsResponse);
    }

}
