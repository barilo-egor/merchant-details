package net.rcetech.md.integrations.platform;

import net.rcetech.md.meta.provider.CurrencyPolicy;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.meta.provider.ProviderAccountSpec;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

/**
 * Проводное значение валюты в запросе к платформе (код, числовой id или проверка неявной поддержки).
 * Правила и список поддержанных валют берутся из {@link CurrencyPolicy} на {@code Platform},
 * а валюта кабинета — из {@link ProviderAccountCatalog}.
 */
public final class PlatformCurrencies {

    private PlatformCurrencies() {
    }

    /**
     * Код валюты в проводном формате платформы (например, "RUB" или "rub").
     */
    public static String code(ProviderAccount account) {
        ProviderAccountSpec spec = ProviderAccountCatalog.of(account);
        if (spec.platform().currencyPolicy() instanceof CurrencyPolicy.Code codePolicy) {
            String code = codePolicy.codeOf(spec.currency());
            if (code != null) {
                return code;
            }
        }
        throw new UnsupportedCurrencyException(account, spec.platform(), spec.currency());
    }

    /**
     * Числовой id валюты у платформы (например, viatrum: RUB = 1).
     */
    public static int numericId(ProviderAccount account) {
        ProviderAccountSpec spec = ProviderAccountCatalog.of(account);
        if (spec.platform().currencyPolicy() instanceof CurrencyPolicy.NumericId numericPolicy) {
            Integer id = numericPolicy.idOf(spec.currency());
            if (id != null) {
                return id;
            }
        }
        throw new UnsupportedCurrencyException(account, spec.platform(), spec.currency());
    }

    /**
     * Проверка поддержки валюты для платформ, передающих валюту неявно
     * (cube: суффикс идентификатора метода и т. п.).
     */
    public static void requireSupported(ProviderAccount account) {
        ProviderAccountSpec spec = ProviderAccountCatalog.of(account);
        if (!spec.platform().currencyPolicy().supports(spec.currency())) {
            throw new UnsupportedCurrencyException(account, spec.platform(), spec.currency());
        }
    }
}
