package net.rcetech.md.integrations.service;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.platform.PlatformRegistry;
import net.rcetech.md.integrations.platform.bridgepay.Method;
import net.rcetech.md.meta.detailsapi.enums.RequestMethod;
import net.rcetech.md.meta.exception.ProviderMethodNotFoundException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RequestMethodServiceTest {

    private static final PlatformRegistry platformRegistry = new PlatformRegistry();

    private static final RequestMethodService methodService = new RequestMethodService(platformRegistry);

    @BeforeAll
    static void setUp() {
        methodService.init();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ALFA_TEAM", "EVO_PAY"
    })
    void getMerchantMethods_shouldReturnEmptyListIfPassedEmptyRequestMethods(ProviderAccount merchant) {
        assertEquals(0, methodService.getMerchantMethods(merchant, new ArrayList<>()).size());
    }

    @Test
    void getMerchantMethods_shouldReturnAlfaCardMethod() {
        List<String> merchantMethods = methodService.getMerchantMethods(ProviderAccount.ALFA_TEAM, List.of(RequestMethod.CARD));

        assertEquals(1, merchantMethods.size());
        assertEquals(Method.TO_CARD.name(), merchantMethods.getFirst());
    }

    @Test
    void getMerchantMethods_shouldReturnAlfaCardAndSbpMethods() {
        List<String> merchantMethods = methodService.getMerchantMethods(
                ProviderAccount.ALFA_TEAM,
                List.of(RequestMethod.CARD, RequestMethod.SBP)
        );

        assertEquals(2, merchantMethods.size());
        assertAll(
                () -> assertTrue(merchantMethods.contains(Method.TO_CARD.name())),
                () -> assertTrue(merchantMethods.contains(Method.SBP.name()))
        );
    }

    @Test
    void getMerchantMethod_shouldReturnMethodNameIfExists() {
        String method = methodService.getMerchantMethod(ProviderAccount.ALFA_TEAM, RequestMethod.CARD);

        assertEquals(Method.TO_CARD.name(), method);
    }

    @Test
    void getMerchantMethod_shouldThrowExceptionIfNotExists() {
        assertThrows(ProviderMethodNotFoundException.class, () ->
                methodService.getMerchantMethod(null, RequestMethod.CARD));
    }

    @Test
    void getMerchantMethod_shouldReturnExplicitPayboxReceiptMethod() {
        // paybox: категории CARD/SBP соответствуют версии с чеками — задано явно,
        // не «последним методом в enum».
        assertEquals("CARD_RECEIPT", methodService.getMerchantMethod(ProviderAccount.PW_PAY, RequestMethod.CARD));
        assertEquals("SBP_RECEIPT", methodService.getMerchantMethod(ProviderAccount.PW_PAY, RequestMethod.SBP));
    }

    @Test
    void getMerchantMethods_shouldThrowNotFoundIfMerchantHasNoMethodForCategory() {
        // Мерчант без метода категории CARD: исключение вместо NPE.
        ProviderAccount withoutCard = java.util.Arrays.stream(ProviderAccount.values())
                .filter(m -> platformRegistry.methods(m).stream()
                        .noneMatch(m2 -> m2.getRequestMethod().isPresent()
                                && m2.getRequestMethod().get() == RequestMethod.CARD))
                .findFirst().orElseThrow();
        assertThrows(ProviderMethodNotFoundException.class,
                () -> methodService.getMerchantMethods(withoutCard, List.of(RequestMethod.CARD)));
    }

    @ParameterizedTest
    @EnumSource(RequestMethod.class)
    void getMerchants_shouldReturnMerchantsWithRequestedMethod(RequestMethod requestMethod) {
        Set<ProviderAccount> merchants = methodService.getMerchants(List.of(requestMethod));
        for (ProviderAccount merchant : merchants) {
            assertTrue(platformRegistry.methods(merchant).stream()
                    .anyMatch(method -> method.getRequestMethod().isPresent()
                            && method.getRequestMethod().get().equals(requestMethod)));
        }
    }

}