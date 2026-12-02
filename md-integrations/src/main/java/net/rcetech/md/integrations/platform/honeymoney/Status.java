package net.rcetech.md.integrations.platform.honeymoney;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.rcetech.md.integrations.platform.ProviderOrderStatus;

@AllArgsConstructor
@Getter
public enum Status implements ProviderOrderStatus {
    PENDING("В процессе"),
    DENIED("Отклонено"),
    SUCCESSFUL("Успешно");

    private final String description;
}
