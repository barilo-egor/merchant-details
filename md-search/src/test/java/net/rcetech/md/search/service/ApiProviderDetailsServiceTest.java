package net.rcetech.md.search.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.platform.DetailsResponse;
import net.rcetech.md.integrations.platform.ProviderService;
import net.rcetech.md.integrations.platform.ProviderServiceRegistry;
import net.rcetech.md.integrations.platform.OrderCreationRequest;
import net.rcetech.md.search.dto.ApiDetailsRequest;
import net.rcetech.md.meta.detailsapi.dto.ApiDetailsResponse;
import net.rcetech.md.meta.detailsapi.enums.RequestMethod;
import net.rcetech.md.domain.entity.ApiProviderAccountConfig;
import net.rcetech.md.meta.enums.RequiredReceipt;
import net.rcetech.md.domain.service.ApiProviderAccountConfigService;
import net.rcetech.md.integrations.service.RequestMethodService;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Проверяет, что мд отдаёт processing реквизиты мерчанта в ожидаемом формате.
 */
@ExtendWith(MockitoExtension.class)
class ApiProviderDetailsServiceTest {

    private static final UUID OWNER_ID = UUID.fromString("13afb6d4-6e61-4555-a0ae-072c6407ddb5");

    @Mock
    private ApiProviderAccountConfigService merchantConfigService;

    @Mock
    private ProviderServiceRegistry merchantServiceRegistry;

    @Mock
    private RequestMethodService requestMethodService;

    @Mock
    private ProviderService onlyPays;

    @Mock
    private ProviderService evoPay;

    private ApiProviderDetailsService service;

    @BeforeEach
    void setUp() {
        service = new ApiProviderDetailsService(new SimpleMeterRegistry(), merchantConfigService,
                merchantServiceRegistry, requestMethodService);
    }

    private ApiDetailsRequest request(String userId, RequestMethod... methods) {
        ApiDetailsRequest request = new ApiDetailsRequest();
        request.setInternalId("6f1c2b9e-3d4a-4b8e-9a2f-1e7d5c3b2a10");
        request.setAmount(2000);
        request.setUserId(userId);
        request.setWaitTimeout(1);
        request.setRequestMethods(List.of(methods));
        request.setOwnerId(OWNER_ID);
        return request;
    }

    private DetailsResponse merchantResponse(ProviderAccount merchant, String bank, Integer amount) {
        DetailsResponse response = new DetailsResponse();
        response.setMerchant(merchant);
        response.setMerchantOrderId("m-order-1");
        response.setMerchantOrderStatus("PENDING");
        response.setDetails("2200 0000 0000 0000");
        response.setBank(bank);
        response.setAmount(amount);
        return response;
    }

    private void givenMerchant(ProviderService merchantService, ProviderAccount merchant, String merchantMethod) {
        when(merchantServiceRegistry.getService(merchant)).thenReturn(Optional.of(merchantService));
        when(requestMethodService.getMerchantMethods(eq(merchant), anyList())).thenReturn(List.of(merchantMethod));
    }

    private void givenTurnedOn(ProviderAccount... merchants) {
        when(requestMethodService.getMerchants(anyList())).thenReturn(Set.of(merchants));
        when(merchantConfigService.findAllTurnedByMerchantsAndOwnerId(any(), eq(OWNER_ID))).thenReturn(
                Arrays.stream(merchants)
                        .map(merchant -> ApiProviderAccountConfig.builder().merchant(merchant).isOn(true).build())
                        .toList());
    }

    private void assertProcessingContract(ApiDetailsResponse response, ApiDetailsRequest request) {
        assertAll(
                () -> assertDoesNotThrow(() -> ProviderAccount.valueOf(response.getMerchant())),
                () -> assertFalse(response.getOrderId() == null || response.getOrderId().isBlank()),
                () -> assertNotNull(response.getDetails()),
                () -> assertTrue(request.getRequestMethods().contains(response.getDetails().getRequestMethod())),
                () -> assertFalse(response.getDetails().getDetails() == null
                        || response.getDetails().getDetails().isBlank()),
                () -> assertFalse(response.getDetails().getBank() == null
                        || response.getDetails().getBank().isBlank()),
                () -> assertTrue(response.getAmount() == null || response.getAmount() > 0)
        );
    }

    @Test
    void getDetailsShouldReturnDetailsMatchingProcessingContract() {
        givenMerchant(onlyPays, ProviderAccount.ONLY_PAYS, "SBP_ONLY_PAYS");
        when(onlyPays.createOrder(any())).thenReturn(Optional.of(merchantResponse(ProviderAccount.ONLY_PAYS, "Сбербанк", 2003)));
        ApiDetailsRequest request = request("demo-user-1", RequestMethod.SBP);

        ApiDetailsResponse actual = service.getDetails(ProviderAccount.ONLY_PAYS, request).orElseThrow();

        assertProcessingContract(actual, request);
        assertAll(
                () -> assertEquals("ONLY_PAYS", actual.getMerchant()),
                () -> assertEquals("m-order-1", actual.getOrderId()),
                () -> assertEquals("PENDING", actual.getOrderStatus()),
                () -> assertEquals(RequestMethod.SBP, actual.getDetails().getRequestMethod()),
                () -> assertEquals("Сбербанк", actual.getDetails().getBank()),
                () -> assertEquals(2003, actual.getAmount())
        );
        verify(onlyPays, never()).cancelOrder(any());
    }

    @Test
    void getDetailsShouldNotRequireReceipt() {
        givenMerchant(onlyPays, ProviderAccount.ONLY_PAYS, "SBP_ONLY_PAYS");
        when(onlyPays.createOrder(any())).thenReturn(Optional.empty());

        service.getDetails(ProviderAccount.ONLY_PAYS, request(null, RequestMethod.SBP));

        ArgumentCaptor<OrderCreationRequest> captor = ArgumentCaptor.forClass(OrderCreationRequest.class);
        verify(onlyPays).createOrder(captor.capture());
        assertEquals(RequiredReceipt.NOT_REQUIRED, captor.getValue().getRequiredReceipt());
    }

    @Test
    void getDetailsShouldKeepAmountNullIfMerchantDidNotChangeIt() {
        givenMerchant(onlyPays, ProviderAccount.ONLY_PAYS, "CARD_ONLY_PAYS");
        when(onlyPays.createOrder(any())).thenReturn(Optional.of(merchantResponse(ProviderAccount.ONLY_PAYS, "Т-Банк", null)));

        ApiDetailsResponse actual = service.getDetails(ProviderAccount.ONLY_PAYS, request(null, RequestMethod.CARD)).orElseThrow();

        assertNull(actual.getAmount());
    }

    @Test
    void getDetailsShouldPassNullUserIdToMerchant() {
        givenMerchant(onlyPays, ProviderAccount.ONLY_PAYS, "CARD_ONLY_PAYS");
        when(onlyPays.createOrder(any())).thenReturn(Optional.of(merchantResponse(ProviderAccount.ONLY_PAYS, "Т-Банк", null)));

        service.getDetails(ProviderAccount.ONLY_PAYS, request(null, RequestMethod.CARD));

        ArgumentCaptor<OrderCreationRequest> captor = ArgumentCaptor.forClass(OrderCreationRequest.class);
        verify(onlyPays).createOrder(captor.capture());
        assertAll(
                () -> assertNull(captor.getValue().getUserId()),
                () -> assertEquals("CARD_ONLY_PAYS", captor.getValue().getMethod()),
                () -> assertEquals(2000, captor.getValue().getAmount())
        );
    }

    @Test
    void getDetailsShouldPassDetailsWithoutBankToProcessing() {
        givenMerchant(onlyPays, ProviderAccount.ONLY_PAYS, "SBP_ONLY_PAYS");
        when(onlyPays.createOrder(any())).thenReturn(Optional.of(merchantResponse(ProviderAccount.ONLY_PAYS, null, null)));

        ApiDetailsResponse actual = service.getDetails(ProviderAccount.ONLY_PAYS, request(null, RequestMethod.SBP)).orElseThrow();

        assertNull(actual.getDetails().getBank());
        verify(onlyPays, never()).cancelOrder(any());
    }

    @Test
    void getDetailsShouldTryNextMethodIfMerchantReturnedNothing() {
        when(merchantServiceRegistry.getService(ProviderAccount.ONLY_PAYS)).thenReturn(Optional.of(onlyPays));
        when(requestMethodService.getMerchantMethods(ProviderAccount.ONLY_PAYS, List.of(RequestMethod.CARD)))
                .thenReturn(List.of("CARD_ONLY_PAYS"));
        when(requestMethodService.getMerchantMethods(ProviderAccount.ONLY_PAYS, List.of(RequestMethod.SBP)))
                .thenReturn(List.of("SBP_ONLY_PAYS"));
        when(onlyPays.createOrder(any()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(merchantResponse(ProviderAccount.ONLY_PAYS, "Сбербанк", null)));
        ApiDetailsRequest request = request(null, RequestMethod.CARD, RequestMethod.SBP);

        ApiDetailsResponse actual = service.getDetails(ProviderAccount.ONLY_PAYS, request).orElseThrow();

        assertProcessingContract(actual, request);
        assertEquals(RequestMethod.SBP, actual.getDetails().getRequestMethod());
    }

    @Test
    void getDetailsShouldTryNextMerchantIfMerchantReturnedNothing() {
        givenTurnedOn(ProviderAccount.EVO_PAY, ProviderAccount.ONLY_PAYS);
        givenMerchant(evoPay, ProviderAccount.EVO_PAY, "CARD_EVO_PAY");
        givenMerchant(onlyPays, ProviderAccount.ONLY_PAYS, "CARD_ONLY_PAYS");
        when(evoPay.createOrder(any())).thenReturn(Optional.empty());
        when(onlyPays.createOrder(any())).thenReturn(Optional.of(merchantResponse(ProviderAccount.ONLY_PAYS, "Т-Банк", null)));
        ApiDetailsRequest request = request(null, RequestMethod.CARD);

        ApiDetailsResponse actual = service.getDetails(request).orElseThrow();

        assertProcessingContract(actual, request);
        assertEquals("ONLY_PAYS", actual.getMerchant());
    }

    @Test
    void getDetailsShouldReturnEmptyIfNoMerchantIsTurnedOn() {
        when(requestMethodService.getMerchants(anyList())).thenReturn(Set.of(ProviderAccount.ONLY_PAYS));
        when(merchantConfigService.findAllTurnedByMerchantsAndOwnerId(any(), eq(OWNER_ID))).thenReturn(List.of());

        assertTrue(service.getDetails(request(null, RequestMethod.CARD)).isEmpty());
        verifyNoInteractions(merchantServiceRegistry);
    }
}
