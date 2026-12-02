package net.rcetech.md.integrations.platform.viatrum;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.client.RestClient;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.config.CallbackConfig;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.platform.PlatformCurrencies;
import net.rcetech.md.meta.exception.BodyMappingException;
import net.rcetech.md.meta.exception.SignatureCreationException;
import net.rcetech.md.integrations.properties.ViatrumProperties;
import net.rcetech.md.integrations.service.SignatureService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;

@Service
@Slf4j
public class ViatrumOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private static final String CREATE_ORDER_URI = "/api/v1/pay-in";

    private final ViatrumProperties viatrumProperties;

    private final SignatureService signatureService;

    private final CallbackConfig callbackConfig;

    private final AtomicLong lastNonce = new AtomicLong(0);

    protected ViatrumOrderCreationService(@Qualifier("viatrumRestClient") RestClient restClient,
                                          ViatrumProperties viatrumProperties, ObjectMapper objectMapper,
                                          SignatureService signatureService, CallbackConfig callbackConfig) {
        super(restClient, Response.class, Callback.class);
        this.viatrumProperties = viatrumProperties;
        this.objectMapper = objectMapper;
        this.signatureService = signatureService;
        this.callbackConfig = callbackConfig;
    }

    @Override
    public ProviderAccount getMerchant() {
        return ProviderAccount.VIATRUM;
    }

    @Override
    protected Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        return uriBuilder -> uriBuilder.path(CREATE_ORDER_URI).build();
    }

    @Override
    protected Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        return httpHeaders -> {
            String nonce;
            try {
                nonce = objectMapper.readValue(body, Request.class).getExternalID();
            } catch (JacksonException e) {
                log.error("Ошибка парсинга тела запроса мерчанта {} : {}", getMerchant().name(), body);
                throw new BodyMappingException("Ошибка парсинга тела запроса.");
            }
            httpHeaders.add("nonce", nonce);
            httpHeaders.add("Content-Type", "application/json");
            httpHeaders.add("Public-Key", viatrumProperties.pub());
            httpHeaders.add("X-Environment", viatrumProperties.environment());
            try {
                httpHeaders.add("Signature", signatureService.generateHmacSha512Signature(
                        buildCanonicalString(body, nonce), viatrumProperties.secret()
                ));
            } catch (NoSuchAlgorithmException | InvalidKeyException e) {
                log.error("Ошибка формирования подписи для method={}, body={}", method().name(), body);
                throw new SignatureCreationException("Ошибка формирования подписи.", e);
            }
        };
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        Request request = new Request();
        request.setAmount(detailsRequest.getAmount().toString());
        request.setBankId(method.getId());
        request.setCallbackUrl(callbackConfig.getGatewayUrl() + "/merchant-details/callback?merchant=" + getMerchant().name()
                + "&secret=" + callbackConfig.getCallbackSecret());
        request.setMethod(method);
        request.setCurrencyId(PlatformCurrencies.numericId(getMerchant()));
        request.setExternalID(String.valueOf(nextNonce()));
        return request;
    }

    String buildCanonicalString(String body, String nonce) {
        String bodyHash = DigestUtils.sha256Hex(body != null ? body : "");
        return String.join("\n", method().name(), CREATE_ORDER_URI, "", bodyHash, nonce);
    }

    long nextNonce() {
        long base = System.currentTimeMillis() + 180_000L;
        return lastNonce.updateAndGet(prev -> Math.max(base, prev + 1));
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        DetailsResponse detailsResponse = new DetailsResponse();
        detailsResponse.setMerchant(getMerchant());
        detailsResponse.setMerchantOrderId(response.getData().getId());
        detailsResponse.setMerchantOrderStatus(response.getData().getStatus().name());
        if (response.getData().getReceiver().startsWith("https")) {
            detailsResponse.setQr(response.getData().getReceiver());
        } else {
            detailsResponse.setBank(response.getData().getBank());
            detailsResponse.setDetails(response.getData().getReceiver());
        }
        return Optional.of(detailsResponse);
    }
}
