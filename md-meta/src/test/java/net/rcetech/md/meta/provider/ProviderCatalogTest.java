package net.rcetech.md.meta.provider;

import net.rcetech.md.meta.enums.FiatCurrency;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tgb.cryptoexchange.commons.enums.Provider;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Инварианты 3-уровневой иерархии Platform -> Provider -> ProviderAccount:
 * у каждой платформы есть провайдеры, у каждого провайдера задана платформа и свойства,
 * объединение всех веток без потерь покрывает все Provider и ProviderAccount.
 */
class ProviderCatalogTest {

    @ParameterizedTest
    @EnumSource(Platform.class)
    void everyPlatformHasCurrencyPolicyAndProviders(Platform platform) {
        assertNotNull(platform.currencyPolicy());
        assertNotNull(platform.explicitCategoryMethods());
        assertFalse(ProviderCatalog.providersOf(platform).isEmpty(),
                "У платформы " + platform + " должен быть хотя бы один провайдер");
    }

    @Test
    void platformToProviderToAccountTreeCoversEverythingWithoutGaps() {
        EnumSet<Provider> seenProviders = EnumSet.noneOf(Provider.class);
        EnumSet<ProviderAccount> seenAccounts = EnumSet.noneOf(ProviderAccount.class);

        for (Platform platform : Platform.values()) {
            for (Provider provider : ProviderCatalog.providersOf(platform)) {
                assertTrue(seenProviders.add(provider), "Провайдер " + provider + " встретился в двух платформах");
                assertEquals(platform, ProviderCatalog.of(provider).platform());
                for (ProviderAccount account : provider.getAccounts()) {
                    assertTrue(seenAccounts.add(account), "Кабинет " + account + " встретился в двух провайдерах");
                    ProviderAccountSpec spec = ProviderAccountCatalog.of(account);
                    assertEquals(provider, spec.provider());
                    assertEquals(platform, spec.platform());
                }
            }
        }

        assertEquals(EnumSet.allOf(Provider.class), seenProviders);
        assertEquals(EnumSet.allOf(ProviderAccount.class), seenAccounts);
    }

    @Test
    void familyPropertiesShouldApplyToAllAccountsOfProvider() {
        for (ProviderAccount account : Provider.MERIDIAN_PAY.getAccounts()) {
            assertTrue(ProviderAccountCatalog.of(account).amountMinorUnits(),
                    "Кабинет " + account + " семейства MERIDIAN_PAY должен наследовать amountMinorUnits=true");
        }
        for (ProviderAccount account : Provider.PLATA.getAccounts()) {
            assertFalse(ProviderAccountCatalog.of(account).amountMinorUnits());
        }
    }

    @Test
    void currencyPoliciesShouldRejectUnsupportedCurrencies() {
        CurrencyPolicy code = CurrencyPolicy.upperRub();
        CurrencyPolicy numeric = new CurrencyPolicy.NumericId(java.util.Map.of(FiatCurrency.RUB, 1));
        CurrencyPolicy implicit = CurrencyPolicy.implicitRub();

        assertTrue(code.supports(FiatCurrency.RUB));
        assertFalse(code.supports(FiatCurrency.KZT));
        assertTrue(numeric.supports(FiatCurrency.RUB));
        assertFalse(numeric.supports(FiatCurrency.KZT));
        assertTrue(implicit.supports(FiatCurrency.RUB));
        assertFalse(implicit.supports(FiatCurrency.KZT));
        assertEquals(Set.of(FiatCurrency.RUB), ((CurrencyPolicy.Implicit) implicit).supported());
    }
}
