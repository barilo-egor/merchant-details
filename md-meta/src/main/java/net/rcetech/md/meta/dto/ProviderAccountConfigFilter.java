package net.rcetech.md.meta.dto;

import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.List;

/**
 * Фильтр поиска конфигов мерчантов: пустые поля не ограничивают выборку.
 */
public record ProviderAccountConfigFilter(
        List<ProviderAccount> merchants,
        Integer merchantOrder
) {
}
