package net.rcetech.md.callback.kafka;

import lombok.Data;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

@Data
public class ProviderCallbackEvent {

    private String merchantOrderId;

    private String status;

    private String statusDescription;

    private ProviderAccount merchant;
}
