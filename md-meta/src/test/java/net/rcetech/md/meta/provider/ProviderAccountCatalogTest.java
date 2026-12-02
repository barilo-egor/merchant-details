package net.rcetech.md.meta.provider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tgb.cryptoexchange.commons.enums.Provider;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Инвариант справочника кабинетов: у каждого {@link ProviderAccount} из commons есть спека
 * с заполненными провайдером (через него выводится платформа), валютой и префиксом конфига.
 * Полнота покрытия 1:1 гарантируется компилятором — исчерпывающий switch в
 * {@link ProviderAccountCatalog}; здесь проверяем содержимое спек и умолчания record'а.
 */
class ProviderAccountCatalogTest {

    @ParameterizedTest
    @EnumSource(ProviderAccount.class)
    void everyAccountHasSpec(ProviderAccount account) {
        ProviderAccountSpec spec = ProviderAccountCatalog.of(account);
        assertNotNull(spec.provider());
        assertNotNull(spec.platform());
        assertNotNull(spec.currency());
        assertFalse(spec.configPrefix().isBlank());
    }

    @Test
    void methodsShouldDefaultToAllPlatformMethods() {
        assertEquals(List.of(), ProviderAccountCatalog.of(ProviderAccount.CANPAY).methodNames());
        assertFalse(ProviderAccountCatalog.of(ProviderAccount.CANPAY).amountMinorUnits());
    }

    @Test
    void explicitMethodsShouldComeFromAccountSpec() {
        assertEquals(List.of("SBP", "TO_CARD"), ProviderAccountCatalog.of(ProviderAccount.EXTASY_PAY).methodNames());
    }

    @Test
    void amountMinorUnitsShouldComeFromProviderCatalog() {
        assertTrue(ProviderCatalog.of(Provider.MERIDIAN_PAY).amountMinorUnits());
        assertTrue(ProviderAccountCatalog.of(ProviderAccount.MERIDIAN_PAY).amountMinorUnits());
    }
}
