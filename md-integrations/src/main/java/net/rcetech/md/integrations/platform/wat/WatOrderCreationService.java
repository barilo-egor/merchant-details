package net.rcetech.md.integrations.platform.wat;

import lombok.extern.slf4j.Slf4j;
import net.rcetech.md.integrations.config.CallbackConfig;
import net.rcetech.md.integrations.platform.CancelOrderRequest;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderOrderCreationService;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.properties.WatProperties;
import net.rcetech.md.integrations.service.ReceiptService;
import net.rcetech.md.meta.exception.BodyMappingException;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import tools.jackson.core.JacksonException;

import java.net.URI;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
public class WatOrderCreationService extends ProviderOrderCreationService<Response, Callback> {

    private final ProviderAccount merchant;

    protected final WatProperties watProperties;

    protected final CallbackConfig callbackConfig;

    private final ReceiptService receiptService;

    public WatOrderCreationService(ProviderAccount merchant, RestClient restClient,
                                   WatProperties watProperties, CallbackConfig callbackConfig,
                                   ReceiptService receiptService) {
        super(restClient, Response.class, Callback.class);
        this.merchant = merchant;
        this.watProperties = watProperties;
        this.callbackConfig = callbackConfig;
        this.receiptService = receiptService;
    }

    @Override
    public ProviderAccount getMerchant() {
        return merchant;
    }

    @Override
    protected Function<UriBuilder, URI> uriBuilder(OrderCreationRequest detailsRequest) {
        return uriBuilder -> uriBuilder.path("/orders").build();
    }

    @Override
    public Consumer<HttpHeaders> headers(OrderCreationRequest detailsRequest, String body) {
        return this::addHeaders;
    }

    private void addHeaders(HttpHeaders headers) {
        headers.add("Content-Type", "application/json");
        headers.add("Authorization", "Bearer " + watProperties.token());
    }

    @Override
    protected Request body(OrderCreationRequest detailsRequest) {
        Request request = new Request();
        request.setOrderId(UUID.randomUUID().toString());
        request.setAmount(detailsRequest.getAmount());
        Method method = parseMethod(detailsRequest.getMethod(), Method.class);
        request.setMethod(method);
        return request;
    }

    @Override
    protected Optional<DetailsResponse> buildResponse(Response response) {
        DetailsResponse detailsResponse = new DetailsResponse();
        Response.Data responseData = response.getData();
        detailsResponse.setBank(responseData.getBank().getName());
        detailsResponse.setDetails(responseData.getRequisite());
        detailsResponse.setMerchantOrderId(responseData.getId());
        detailsResponse.setMerchantOrderStatus(responseData.getStatus().name());
        detailsResponse.setMerchant(getMerchant());
        return Optional.of(detailsResponse);
    }

    @Override
    protected void makeCancelRequest(CancelOrderRequest cancelOrderRequest) {
        requestService.request(restClient, HttpMethod.POST,
                uriBuilder -> uriBuilder.path("/orders/" + cancelOrderRequest.getOrderId() + "/cancel").build(),
                this::addHeaders, null);
    }

    @Override
    public void sendReceipt(String orderId, byte[] fileContent, String fileName) {
        String linkToReceipt = receiptService.saveReceipt(fileContent, fileName, StringUtils.lowerCase(getMerchant().name()));
        String body;
        try {
            Map<String, String> bodyMap = Map.of("receipt_url", linkToReceipt);
            body = objectMapper.writeValueAsString(bodyMap);
        } catch (JacksonException e) {
            throw new BodyMappingException("Ошибка сериализации JSON", e);
        }

        requestService.request(
                restClient,
                HttpMethod.PATCH,
                uriBuilder -> uriBuilder.path("/orders/" + orderId).build(),
                this::addHeaders,
                body
        );
    }

    /**
     * Чек сохраняется в папку варианта, через который создан ордер, а callback приходит от одного мерчанта
     * семейства, поэтому чек ищется во всех папках вариантов семейства.
     */
    @Override
    public void deleteReceipt(String orderId, String orderStatus) {
        if (!Arrays.asList(Status.FINISHED.name(), Status.CANCELED.name()).contains(orderStatus)) {
            return;
        }
        Set<String> folderNames = ProviderAccountCatalog.of(getMerchant()).provider().getAccounts().stream()
                .map(merchant -> StringUtils.lowerCase(merchant.name()))
                .collect(Collectors.toSet());
        receiptService.deleteReceipt(orderId, folderNames);
    }


}
