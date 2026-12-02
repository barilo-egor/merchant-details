package net.rcetech.md.integrations.platform.goatx;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.client.RestClient;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.meta.exception.SignatureCreationException;
import net.rcetech.md.integrations.properties.GoatxProperties;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
public class GoatxOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private final ProviderAccount merchant;

    private final GoatxProperties goatxProperties;

    public GoatxOrderCreationService(ProviderAccount merchant, RestClient restClient,
                                             GoatxProperties goatxProperties) {
        super(restClient, Response.class, Callback.class);
        this.merchant = merchant;
        this.goatxProperties = goatxProperties;
    }

    @Override
    public ProviderAccount getMerchant() {
        return merchant;
    }

    @Override
    protected Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        return uriBuilder -> uriBuilder.path("/api/order/").build();
    }

    @Override
    protected Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        return httpHeaders -> httpHeaders.add("Content-Type", "application/json");
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        Request request = new Request();
        request.setSum(detailsRequest.getAmount().toString());
        request.setContract(goatxProperties.merchantContractId());
        request.setWay(parseMethod(detailsRequest.getMethod(), Method.class));
        request.setInvid(UUID.randomUUID().toString());
        request.setSignature(generateSignature(goatxProperties.login(), request.getSum(), request.getInvid(), goatxProperties.apiKey()));
        return request;
    }

    private String generateSignature(String login, String sum, String invid, String apiKey) {
        try {
            String input = String.format("%s:%s:%s:%s", login, sum, invid, apiKey);
            log.debug("input goatx string: {}", input);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            log.debug("hex string: {}", hexString);
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new SignatureCreationException("Ошибка алгоритма хеширования", e);
        }
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        DetailsResponse detailsResponse = new DetailsResponse();
        detailsResponse.setMerchant(getMerchant());
        detailsResponse.setMerchantOrderId(response.getId());
        detailsResponse.setBank(response.getRequisite().getBank().getName());
        if (Method.CARD.equals(response.getWay())) {
            detailsResponse.setDetails(response.getRequisite().getCardNumber());
        } else {
            detailsResponse.setDetails(response.getRequisite().getPhoneNumber());
        }
        detailsResponse.setMerchantOrderStatus(response.getStatus().name());
        return Optional.of(detailsResponse);
    }
}
