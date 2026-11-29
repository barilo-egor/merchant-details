package net.rcetech.md.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.UUID;

@Entity
@Table(name = "api_merchant_config", uniqueConstraints = {
        @UniqueConstraint(
                name = "uk_api_merchant_config_owner_id_merchant",
                columnNames = {"owner_id", "merchant"}
        )
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString
@EqualsAndHashCode
public class ApiProviderAccountConfig implements BaseConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Boolean isOn;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private ProviderAccount merchant;

    private Integer maxAmount;

    private Integer minAmount;

    @Column(nullable = false)
    private Integer merchantOrder;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

}
