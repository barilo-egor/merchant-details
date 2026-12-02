package net.rcetech.md.integrations.platform;

import net.rcetech.md.meta.enums.FiatCurrency;
import net.rcetech.md.meta.provider.Platform;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

/**
 * Мерчант работает в валюте, которую его площадка не поддерживает.
 * Ошибка создания ордера вместо тихой подмены валюты.
 */
public class UnsupportedCurrencyException extends RuntimeException {

    public UnsupportedCurrencyException(ProviderAccount merchant, Platform platform, FiatCurrency currency) {
        super("Площадка " + platform + " не поддерживает валюту " + currency + " мерчанта " + merchant);
    }
}
