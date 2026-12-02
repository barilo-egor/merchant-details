package net.rcetech.md.integrations.platform.levelpay;

import com.fasterxml.jackson.annotation.JsonCreator;
import lombok.AllArgsConstructor;
import lombok.Getter;
import net.rcetech.md.integrations.platform.ProviderOrderStatus;

@AllArgsConstructor
@Getter
public enum Status implements ProviderOrderStatus {
    SUCCESS("success", "Успешно"),
    FAIL("fail", "Ошибка"),
    PENDING("pending", "Отправка");

    private final String value;

    private final String description;

    @JsonCreator
    public static Status fromValue(String value ) {
        Status[] values = Status.values();
        for (Status status : values ) {
            if (status.getValue().equals( value ) ) {
                return status;
            }
        }
        return null;
    }
}
