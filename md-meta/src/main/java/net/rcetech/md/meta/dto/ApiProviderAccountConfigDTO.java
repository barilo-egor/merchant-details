package net.rcetech.md.meta.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiProviderAccountConfigDTO(
        Long id,
        Boolean isOn,
        ProviderAccount merchant,
        Integer maxAmount,
        Integer minAmount,
        Integer merchantOrder
) {
}
