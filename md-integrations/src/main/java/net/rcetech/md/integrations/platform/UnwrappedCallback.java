package net.rcetech.md.integrations.platform;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.Objects;
import java.util.Optional;

public abstract class UnwrappedCallback implements ProviderCallback {

    public abstract String getId();

    public abstract ProviderOrderStatus getStatus();

    @Override
    @JsonIgnore
    public Optional<String> getMerchantOrderId() {
        return Optional.ofNullable(getId());
    }

    @Override
    @JsonIgnore
    public Optional<String> getStatusName() {
        ProviderOrderStatus status = getStatus();
        if (Objects.isNull(status)) {
            return Optional.empty();
        }
        return Optional.ofNullable(status.name());
    }

    @Override
    @JsonIgnore
    public Optional<String> getStatusDescription() {
        ProviderOrderStatus status = getStatus();
        if (Objects.isNull(status)) {
            return Optional.empty();
        }
        return Optional.ofNullable(status.getDescription());
    }
}
