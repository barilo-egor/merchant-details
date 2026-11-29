package net.rcetech.md.meta.projection;

import net.rcetech.md.meta.enums.RequiredReceipt;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.List;

/**
 * Конфиг мерчанта для отображения.
 */
public interface ProviderAccountConfigProjection {
    Long getId();
    Boolean getIsOn();
    ProviderAccount getMerchant();
    Boolean getIsAutoWithdrawalOn();
    List<ProviderSuccessStatusProjection> getSuccessStatuses();
    Integer getMaxAmount();
    Integer getMinAmount();
    Integer getMerchantOrder();
    List<AutoConfirmConfigProjection> getConfirmConfigs();
    Long getGroupChatId();
    Integer getMinDealsCount();
    RequiredReceipt getRequiredReceipt();
}
