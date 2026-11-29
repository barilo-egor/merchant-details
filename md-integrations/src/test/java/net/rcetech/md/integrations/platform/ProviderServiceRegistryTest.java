package net.rcetech.md.integrations.platform;

import org.junit.jupiter.api.Test;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProviderServiceRegistryTest {

    private static ProviderService service(ProviderAccount merchant) {
        ProviderService service = mock(ProviderService.class);
        when(service.getMerchant()).thenReturn(merchant);
        return service;
    }

    @SuppressWarnings("unchecked")
    private static ProviderOrderCreationService<?, ?> orderCreationService() {
        return mock(ProviderOrderCreationService.class);
    }

    @Test
    void ownServiceBeanShouldTakePrecedenceOverFactory() {
        ProviderService own = service(ProviderAccount.SMACK_PAY);
        ProviderServiceFactory factory = mock(ProviderServiceFactory.class);

        ProviderServiceRegistry registry = new ProviderServiceRegistry(List.of(own), factory);

        assertEquals(Optional.of(own), registry.getService(ProviderAccount.SMACK_PAY));
        verify(factory, never()).create(ProviderAccount.SMACK_PAY);
    }

    @Test
    void factoryShouldCreateServiceForMerchantWithoutOwnBean() {
        ProviderServiceFactory factory = mock(ProviderServiceFactory.class);
        ProviderOrderCreationService<?, ?> fromFactory = orderCreationService();
        doReturn(Optional.of(fromFactory)).when(factory).create(ProviderAccount.CANPAY);

        ProviderServiceRegistry registry = new ProviderServiceRegistry(List.of(), factory);

        assertEquals(Optional.of(fromFactory), registry.getService(ProviderAccount.CANPAY));
    }

    @Test
    void unconfiguredMerchantShouldNotFailStartup() {
        ProviderServiceFactory factory = mock(ProviderServiceFactory.class);
        doThrow(new IllegalStateException("В конфиге нет группы 'alfa-team-white-triangle'"))
                .when(factory).create(any(ProviderAccount.class));

        ProviderServiceRegistry registry = assertDoesNotThrow(
                () -> new ProviderServiceRegistry(List.of(), factory));

        assertEquals(Optional.empty(), registry.getService(ProviderAccount.ALFA_TEAM_WT));
    }

    @Test
    void otherMerchantsShouldBeCreatedDespiteOneUnconfigured() {
        ProviderServiceFactory factory = mock(ProviderServiceFactory.class);
        ProviderOrderCreationService<?, ?> configured = orderCreationService();
        doThrow(new IllegalStateException("В конфиге нет группы 'alfa-team-white-triangle'"))
                .when(factory).create(ProviderAccount.ALFA_TEAM_WT);
        doReturn(Optional.of(configured)).when(factory).create(ProviderAccount.CANPAY);

        ProviderServiceRegistry registry = new ProviderServiceRegistry(List.of(), factory);

        assertEquals(Optional.empty(), registry.getService(ProviderAccount.ALFA_TEAM_WT));
        assertEquals(Optional.of(configured), registry.getService(ProviderAccount.CANPAY));
    }
}
