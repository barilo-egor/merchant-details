package net.rcetech.md.meta.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class UpdateApiProviderAccountConfigDTO {

    private Long id;

    private Boolean isOn;

    private Integer maxAmount;

    private Integer minAmount;

    private Integer newOrder;

    private Boolean swap;

    /** Валюта владельца конфига (API-клиента); пусто — проверка валюты не выполняется. */
    private String ownerFiatCurrency;

    /** Владелец конфига: конфиг должен принадлежать этому ownerId, иначе обновление отклоняется. */
    private String ownerId;

}
