package net.rcetech.md.integrations.platform.lotrien;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.client.RestClient;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.integrations.properties.LotrienProperties;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * Тест аккаунта lotrien без собственного класса. Сервис создаётся так же, как это
 * делает ProviderServiceFactory: мерчант в конструкторе, свойства — по префиксу справочника.
 * LOTRIEN_PDF живёт собственным классом (override sendReceipt()).
 */
@ExtendWith(MockitoExtension.class)
class LotrienAccountServiceTest {

    @Mock
    private LotrienProperties lotrienProperties;

    @Mock
    private RestClient restClient;

    private LotrienOrderCreationService service;

    @BeforeEach
    void setUp() {
        service = new LotrienOrderCreationService(ProviderAccount.LOTRIEN, restClient, lotrienProperties);
    }

    @Test
    void getMerchantShouldReturnLotrien() {
        assertEquals(ProviderAccount.LOTRIEN, service.getMerchant());
    }

    @Test
    void uriBuilderShouldAddPath() {
        UriBuilder uriBuilder = UriComponentsBuilder.newInstance();
        assertEquals("/order/payin",
                service.uriBuilder(null).apply(uriBuilder).getPath());
    }

    @ValueSource(strings = {
            "JQX1BI3Vs36UnMBC", "y701U9erXYfOAdXC", "k531JZgj6dsh7uTV"
    })
    @ParameterizedTest
    void headersShouldAddRequiredHeaders(String key) {
        when(lotrienProperties.key()).thenReturn(key);
        HttpHeaders headers = new HttpHeaders();
        service.headers(null, null).accept(headers);
        assertAll(
                () -> assertEquals(key, Objects.requireNonNull(headers.get("X-API-Key")).getFirst()),
                () -> assertEquals("application/json", Objects.requireNonNull(headers.get("Content-Type")).getFirst()));
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            5000, BANK_CARD
            10500, SBP
            """)
    void body(String amount, Method method) {
        OrderCreationRequest detailsRequest = new OrderCreationRequest();
        detailsRequest.setAmount(Integer.valueOf(amount));
        detailsRequest.setMethod(method.name());
        Request actual = service.body(detailsRequest);
        assertAll(
                () -> assertEquals(Integer.valueOf(amount), new BigDecimal(actual.getFiatSum()).intValue()),
                () -> assertEquals(method, actual.getPaymentMethod())
        );
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            1000, ID-444, PENDING, Сбербанк, 2200111122223333
            500, ID-555, SUCCESS, Альфа-Банк, 4444555566667777
            """)
    void buildResponseShouldBuildIfCardResponseObject(String amount, String id, Status status,
                                                      String bankName, String cardValue) {
        Response response = new Response();
        response.setPaymentMethod(Method.BANK_CARD);
        response.setId(id);
        response.setStatus(status);
        response.setAmount(amount);

        Response.Requisites requisite = new Response.Requisites();
        requisite.setBank(bankName);
        requisite.setCardNumber(cardValue);
        response.setRequisites(requisite);

        Optional<DetailsResponse> maybeResponse = service.buildResponse(response);

        DetailsResponse actual = maybeResponse.get();

        assertAll(
                () -> assertEquals(Integer.valueOf(amount), actual.getAmount()),
                () -> assertEquals(id, actual.getMerchantOrderId()),
                () -> assertEquals(status.name(), actual.getMerchantOrderStatus()),
                () -> assertEquals(cardValue, actual.getDetails()),
                () -> assertEquals(bankName, actual.getBank()),
                () -> assertEquals(service.getMerchant(), actual.getMerchant())
        );
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            1000, ID-444, CREATED, Сбербанк, 88005553535
            500, ID-555, UNISSUED, Альфа-Банк, 88005553535
            """)
    void buildResponseShouldBuildIfPhoneResponseObject(String amount, String id, Status status,
                                                       String bankName, String phoneValue) {
        Response response = new Response();
        response.setPaymentMethod(Method.SBP);
        response.setId(id);
        response.setStatus(status);
        response.setAmount(amount);

        Response.Requisites requisite = new Response.Requisites();
        requisite.setBank(bankName);
        requisite.setPhoneNumber(phoneValue);
        response.setRequisites(requisite);

        Optional<DetailsResponse> maybeResponse = service.buildResponse(response);

        DetailsResponse actual = maybeResponse.get();

        assertAll(
                () -> assertEquals(Integer.valueOf(amount), actual.getAmount()),
                () -> assertEquals(id, actual.getMerchantOrderId()),
                () -> assertEquals(status.name(), actual.getMerchantOrderStatus()),
                () -> assertEquals(phoneValue, actual.getDetails()),
                () -> assertEquals(bankName, actual.getBank()),
                () -> assertEquals(service.getMerchant(), actual.getMerchant())
        );
    }
}
