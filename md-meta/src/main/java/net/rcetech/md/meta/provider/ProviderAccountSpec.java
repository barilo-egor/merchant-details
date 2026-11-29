package net.rcetech.md.meta.provider;

import net.rcetech.md.meta.enums.FiatCurrency;
import tgb.cryptoexchange.commons.enums.Provider;

import java.util.List;

/**
 * Свойства уровня конкретного кабинета ({@code ProviderAccount}): валюта, префикс конфига
 * и опциональное сужение методов ({@code methodNames}).
 * Свойства уровня провайдера ({@code amountMinorUnits}) и платформы ({@code platform}, валютная
 * политика, базовый URL) наследуются от {@link ProviderCatalog} и {@link Platform}.
 */
public record ProviderAccountSpec(Provider provider, FiatCurrency currency, String configPrefix,
                                  List<String> methodNames) {

    public ProviderAccountSpec {
        methodNames = List.copyOf(methodNames);
    }

    public Platform platform() {
        return ProviderCatalog.of(provider).platform();
    }

    public boolean amountMinorUnits() {
        return ProviderCatalog.of(provider).amountMinorUnits();
    }
}
