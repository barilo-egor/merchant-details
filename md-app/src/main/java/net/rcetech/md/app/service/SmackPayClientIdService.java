package net.rcetech.md.app.service;

import net.rcetech.md.integrations.platform.smackpay.SmackPayClientIds;
import org.springframework.stereotype.Service;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.Optional;

@Service
public class SmackPayClientIdService implements SmackPayClientIds {

    private final ProviderClientIdService merchantClientIdService;

    public SmackPayClientIdService(ProviderClientIdService merchantClientIdService) {
        this.merchantClientIdService = merchantClientIdService;
    }

    @Override
    public Optional<String> findOrAssignClientId(String userId) {
        return merchantClientIdService.findOrAssign(ProviderAccount.SMACK_PAY, userId);
    }
}
