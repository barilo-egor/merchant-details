package net.rcetech.md.meta.merchant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tgb.cryptoexchange.commons.enums.Merchant;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Инвариант справочника: у каждого Merchant из commons есть спека с заполненными
 * площадкой, валютой и префиксом конфига. Полнота покрытия 1:1 гарантируется
 * компилятором — исчерпывающий switch в MerchantCatalog; здесь проверяем
 * содержимое спек и умолчания record'а.
 */
class MerchantCatalogTest {

    @ParameterizedTest
    @EnumSource(Merchant.class)
    void everyMerchantHasSpec(Merchant merchant) {
        MerchantSpec spec = MerchantCatalog.of(merchant);
        assertNotNull(spec.platform());
        assertNotNull(spec.currency());
        assertFalse(spec.configPrefix().isBlank());
    }

    @Test
    void methodsShouldDefaultToAllPlatformMethods() {
        assertEquals(List.of(), MerchantCatalog.of(Merchant.CANPAY).methodNames());
        assertFalse(MerchantCatalog.of(Merchant.CANPAY).amountMinorUnits());
    }

    @Test
    void explicitMethodsAndMinorUnitsShouldComeFromSpec() {
        assertEquals(List.of("SBP", "TO_CARD"), MerchantCatalog.of(Merchant.EXTASY_PAY).methodNames());
        assertTrue(MerchantCatalog.of(Merchant.MERIDIAN_PAY).amountMinorUnits());
    }
}
