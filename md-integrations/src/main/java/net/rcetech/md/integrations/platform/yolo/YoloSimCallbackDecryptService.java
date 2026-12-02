package net.rcetech.md.integrations.platform.yolo;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.config.CallbackConfig;

@Service
@Slf4j
public class YoloSimCallbackDecryptService extends YoloCallbackDecryptService {

    public YoloSimCallbackDecryptService(CallbackConfig callbackConfig) {
        super(callbackConfig);
    }

    @Override
    public ProviderAccount getMerchant() {
        return ProviderAccount.YOLO_SIM;
    }

}
