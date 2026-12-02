package net.rcetech.md.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.meta.enums.RequiredReceipt;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "merchant_config")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "successStatuses")
@EqualsAndHashCode(exclude = "successStatuses")
public class ProviderAccountConfig implements BaseConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "merchant_config_seq")
    @SequenceGenerator(name = "merchant_config_seq", sequenceName = "merchant_config_seq", allocationSize = 50)
    private Long id;

    private Boolean isOn;

    @Column(name = "merchant", unique = true, nullable = false)
    @Enumerated(EnumType.STRING)
    private ProviderAccount merchant;

    private Boolean isAutoWithdrawalOn;

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    @JoinTable(
            name = "merchant_config_success_statuses",
            joinColumns = @JoinColumn(name = "merchant_config_id"),
            inverseJoinColumns = @JoinColumn(name = "success_statuses_id")
    )
    private List<ProviderSuccessStatus> successStatuses;

    private Integer maxAmount;

    private Integer minAmount;

    @Column(name = "merchant_order", unique = true, nullable = false)
    private Integer merchantOrder;

    @Builder.Default
    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    @JoinTable(
            name = "merchant_config_confirm_configs",
            joinColumns = @JoinColumn(name = "merchant_config_id"),
            inverseJoinColumns = @JoinColumn(name = "confirm_configs_id")
    )
    private List<AutoConfirmConfig> confirmConfigs = new ArrayList<>();

    private Long groupChatId;

    @Column(nullable = false, columnDefinition = "INTEGER DEFAULT 0")
    private Integer minDealsCount;

    @Enumerated(EnumType.STRING)
    private RequiredReceipt requiredReceipt;

}
