package net.rcetech.md.domain.entity;

import tgb.cryptoexchange.commons.enums.ProviderAccount;

public interface BaseConfig {

    Long getId();

    ProviderAccount getMerchant();

    Boolean getIsOn();

    Integer getMaxAmount();

    Integer getMinAmount();

    Integer getMerchantOrder();

    void setMerchantOrder(Integer order);
}
