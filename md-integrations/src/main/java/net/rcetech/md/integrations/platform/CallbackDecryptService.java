package net.rcetech.md.integrations.platform;

import tgb.cryptoexchange.commons.enums.ProviderAccount;

public interface CallbackDecryptService {

    ProviderAccount getMerchant();

    String decrypt(String callbackBody);

}
