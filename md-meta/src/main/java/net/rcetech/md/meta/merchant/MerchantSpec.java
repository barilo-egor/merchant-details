package net.rcetech.md.meta.merchant;

import net.rcetech.md.meta.enums.FiatCurrency;

import java.util.List;

/**
 * Метаданные мерчанта из справочника: площадка, валюта, префикс конфига.
 * Единственный enum-ключ мерчанта — Merchant из commons; справочник второго
 * перечисления не заводит, отличия от умолчаний (имена методов, минорные единицы
 * суммы) — данные, а не override.
 */
public record MerchantSpec(Platform platform, FiatCurrency currency, String configPrefix,
                           List<String> methodNames, boolean amountMinorUnits) {

    public MerchantSpec {
        methodNames = List.copyOf(methodNames);
    }
}
