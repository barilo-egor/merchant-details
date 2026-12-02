package net.rcetech.md.domain.service;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!test & clear-merchants")
public class StartupClearProviderAccountConfigService implements CommandLineRunner {

    private final ProviderAccountConfigService merchantConfigService;

    public StartupClearProviderAccountConfigService(ProviderAccountConfigService merchantConfigService) {
        this.merchantConfigService = merchantConfigService;
    }

    @Override
    public void run(String... args) {
        merchantConfigService.deleteAllByMerchantNotExist();
        merchantConfigService.resetMerchantOrder();
    }

}
