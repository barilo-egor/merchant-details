package net.rcetech.md.integrations.platform;

import net.rcetech.md.meta.provider.CurrencyPolicy;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.meta.provider.ProviderAccountSpec;
import org.junit.jupiter.api.Test;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Страж против «тихих» валют: у каждого кабинета его валюта должна быть явно поддержана
 * {@link CurrencyPolicy} его платформы ({@code Code} -> {@code code()}, {@code NumericId} -> {@code numericId()},
 * {@code Implicit} -> {@code requireSupported()}).
 *
 * При добавлении кабинета с новой валютой (например KZT) тест падает, пока на нужной {@code Platform}
 * не внесено проводное значение или не расширен список поддержанных валют.
 */
class PlatformCurrenciesTest {

    @Test
    void everyCatalogAccountCurrencyShouldBeExplicitlySupportedByItsPlatformPolicy() {
        List<String> unsupported = new ArrayList<>();
        for (ProviderAccount account : ProviderAccount.values()) {
            ProviderAccountSpec spec = ProviderAccountCatalog.of(account);
            Optional<String> failure = switch (spec.platform().currencyPolicy()) {
                case CurrencyPolicy.Code ignored -> runCatching(() -> PlatformCurrencies.code(account));
                case CurrencyPolicy.NumericId ignored -> runCatching(() -> PlatformCurrencies.numericId(account));
                case CurrencyPolicy.Implicit ignored -> runCatching(() -> PlatformCurrencies.requireSupported(account));
            };
            failure.ifPresent(reason -> unsupported.add(
                    "%s (%s, %s): %s".formatted(account, spec.platform(), spec.currency(), reason)));
        }
        assertTrue(unsupported.isEmpty(),
                "Кабинеты с валютой, не поддержанной CurrencyPolicy их платформы: " + unsupported);
    }

    @Test
    void mismatchedPolicyCallsShouldThrowUnsupportedCurrencyException() {
        assertEquals("RUB", PlatformCurrencies.code(ProviderAccount.ASGARD));
        assertEquals("rub", PlatformCurrencies.code(ProviderAccount.FIAT_CUT));
        assertEquals(1, PlatformCurrencies.numericId(ProviderAccount.VIATRUM));

        assertThrows(UnsupportedCurrencyException.class, () -> PlatformCurrencies.code(ProviderAccount.CUBE));
        assertThrows(UnsupportedCurrencyException.class, () -> PlatformCurrencies.code(ProviderAccount.VIATRUM));
        assertThrows(UnsupportedCurrencyException.class, () -> PlatformCurrencies.numericId(ProviderAccount.ASGARD));
    }

    private static Optional<String> runCatching(Runnable action) {
        try {
            action.run();
            return Optional.empty();
        } catch (Throwable t) {
            return Optional.of(t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }
}
