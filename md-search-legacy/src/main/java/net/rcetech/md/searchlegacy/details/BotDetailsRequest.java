package net.rcetech.md.searchlegacy.details;

import net.rcetech.md.integrations.platform.ProviderMethod;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.Collections;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BotDetailsRequest implements DetailsRequest {

    protected String requestId;

    protected String id;

    @NotNull
    @Min(1)
    protected Integer amount;

    @JsonAlias("chatId")
    protected String userId;

    protected List<ProviderMethod> methods;

    protected String initiatorApp;

    protected String redirectUrl;

    protected String phone;

    /** Валюта сделки строкой (имя FiatCurrency); пусто — считается RUB. */
    protected String fiatCurrency;

    @JsonIgnore
    public List<String> getMerchantMethod(ProviderAccount merchant) {
        for (ProviderMethod merchantMethod : methods) {
            if (merchantMethod.getMerchant().equals(merchant)) {
                return merchantMethod.getMethods();
            }
        }
        return Collections.emptyList();
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ProviderMethod {

        private ProviderAccount merchant;

        private List<String> methods;

    }
}
