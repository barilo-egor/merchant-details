package net.rcetech.md.integrations.platform.gambit;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import net.rcetech.md.integrations.platform.ProviderOrderStatus;
import net.rcetech.md.integrations.platform.UnwrappedCallback;

@EqualsAndHashCode(callSuper = true)
@Data
public class Callback extends UnwrappedCallback {

    private CallbackData data;

    @Override
    public String getId() {
        return data.getId();
    }

    @Override
    public ProviderOrderStatus getStatus() {
        return data.getStatus();
    }

    @Data
    public static class CallbackData {

        @JsonProperty("merchant_order_id")
        private String id;

        private Status status;
    }

}
