package net.rcetech.md.integrations.platform.lotrien;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import net.rcetech.md.integrations.util.MultipartFormBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.properties.LotrienPropertiesImpl;

@Service
@Slf4j
public class LotrienPDFOrderCreationService extends LotrienOrderCreationService {

    private final LotrienPropertiesImpl lotrienProperties;

    protected LotrienPDFOrderCreationService(@Qualifier("lotrienRestClient") RestClient restClient,
                                             LotrienPropertiesImpl lotrienProperties) {
        super(ProviderAccount.LOTRIEN_PDF, restClient, lotrienProperties);
        this.lotrienProperties = lotrienProperties;
    }


    @Override
    public void sendReceipt(String orderId, byte[] fileContent, String fileName) {
        MultipartFormBuilder builder = new MultipartFormBuilder();
        builder.part("orderId", orderId);
        builder.part("files", new ByteArrayResource(fileContent))
                .filename(fileName)
                .contentType(MediaType.APPLICATION_PDF);

        requestService.requestAsync(
                restClient,
                HttpMethod.POST,
                uriBuilder -> uriBuilder.pathSegment("order", "payin", "confirm").build(),
                headers -> headers.add("X-API-Key", lotrienProperties.key()),
                builder.build(),
                t -> log.error("Ошибка отправки чека мерчанту {} по ордеру {}: {}", getMerchant(), orderId, t.getMessage(), t)
        );
    }

    @Override
    public ProviderAccount getMerchant() {
        return ProviderAccount.LOTRIEN_PDF;
    }

}
