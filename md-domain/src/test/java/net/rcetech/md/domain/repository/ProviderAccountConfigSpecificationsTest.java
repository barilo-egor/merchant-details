package net.rcetech.md.domain.repository;

import net.rcetech.md.domain.AbstractDataJpaTest;
import net.rcetech.md.domain.entity.AutoConfirmConfig;
import net.rcetech.md.domain.entity.ProviderAccountConfig;
import net.rcetech.md.domain.entity.ProviderSuccessStatus;
import net.rcetech.md.meta.constants.AutoConfirmType;
import net.rcetech.md.meta.dto.ProviderAccountConfigFilter;
import net.rcetech.md.meta.projection.AutoConfirmConfigProjection;
import net.rcetech.md.meta.projection.ProviderAccountConfigProjection;
import net.rcetech.md.meta.projection.ProviderSuccessStatusProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import tgb.cryptoexchange.commons.enums.CryptoCurrency;
import tgb.cryptoexchange.commons.enums.DeliveryType;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProviderAccountConfigSpecificationsTest extends AbstractDataJpaTest {

    @Autowired
    private ProviderAccountConfigRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        repository.save(config(ProviderAccount.ALFA_TEAM, 1));
        repository.save(config(ProviderAccount.SETTLE_X, 2));
        repository.save(config(ProviderAccount.BIT_ZONE, 3));
    }

    @Test
    @DisplayName("Без фильтра должны вернуться все конфиги.")
    void matchesShouldReturnAllConfigsIfFilterIsNull() {
        assertEquals(List.of(ProviderAccount.ALFA_TEAM, ProviderAccount.SETTLE_X, ProviderAccount.BIT_ZONE), merchants(find(null)));
    }

    @Test
    @DisplayName("Пустой фильтр не должен ограничивать выборку.")
    void matchesShouldReturnAllConfigsIfFilterIsEmpty() {
        assertEquals(List.of(ProviderAccount.ALFA_TEAM, ProviderAccount.SETTLE_X, ProviderAccount.BIT_ZONE),
                merchants(find(new ProviderAccountConfigFilter(List.of(), null))));
    }

    @Test
    @DisplayName("Должны вернуться только конфиги мерчантов из фильтра.")
    void matchesShouldFilterByMerchants() {
        assertEquals(List.of(ProviderAccount.ALFA_TEAM, ProviderAccount.BIT_ZONE),
                merchants(find(new ProviderAccountConfigFilter(List.of(ProviderAccount.BIT_ZONE, ProviderAccount.ALFA_TEAM), null))));
    }

    @Test
    @DisplayName("Должен вернуться только конфиг с порядком из фильтра.")
    void matchesShouldFilterByMerchantOrder() {
        assertEquals(List.of(ProviderAccount.SETTLE_X), merchants(find(new ProviderAccountConfigFilter(null, 2))));
    }

    @Test
    @DisplayName("Условия фильтра должны объединяться через И.")
    void matchesShouldCombineConditions() {
        assertEquals(List.of(), merchants(find(new ProviderAccountConfigFilter(List.of(ProviderAccount.ALFA_TEAM), 2))));
    }

    @Test
    @DisplayName("Проекция должна содержать успешные статусы и настройки автоподтверждения.")
    void projectionShouldContainNestedCollections() {
        ProviderAccountConfigProjection projection = find(new ProviderAccountConfigFilter(List.of(ProviderAccount.SETTLE_X), null))
                .getContent().getFirst();

        AutoConfirmConfigProjection confirmConfig = projection.getConfirmConfigs().getFirst();
        assertAll(
                () -> assertEquals(2, projection.getMerchantOrder()),
                () -> assertEquals(List.of("SUCCESS", "COMPLETED"), projection.getSuccessStatuses().stream()
                        .map(ProviderSuccessStatusProjection::getStatus)
                        .toList()),
                () -> assertEquals(1, projection.getConfirmConfigs().size()),
                () -> assertEquals(CryptoCurrency.BITCOIN, confirmConfig.getCryptoCurrency()),
                () -> assertEquals(AutoConfirmType.AUTO_WITHDRAWAL, confirmConfig.getAutoConfirmType()),
                () -> assertEquals(DeliveryType.VIP, confirmConfig.getDeliveryType())
        );
    }

    private Page<ProviderAccountConfigProjection> find(ProviderAccountConfigFilter filter) {
        return repository.findBy(ProviderAccountConfigSpecifications.matches(filter), query -> query
                .as(ProviderAccountConfigProjection.class)
                .page(PageRequest.of(0, 10, Sort.by("merchantOrder"))));
    }

    private static List<ProviderAccount> merchants(Page<ProviderAccountConfigProjection> page) {
        return page.getContent().stream().map(ProviderAccountConfigProjection::getMerchant).toList();
    }

    private static ProviderAccountConfig config(ProviderAccount merchant, int order) {
        List<ProviderSuccessStatus> successStatuses = new ArrayList<>();
        successStatuses.add(ProviderSuccessStatus.builder().status("SUCCESS").build());
        successStatuses.add(ProviderSuccessStatus.builder().status("COMPLETED").build());
        List<AutoConfirmConfig> confirmConfigs = new ArrayList<>();
        confirmConfigs.add(AutoConfirmConfig.builder()
                .cryptoCurrency(CryptoCurrency.BITCOIN)
                .autoConfirmType(AutoConfirmType.AUTO_WITHDRAWAL)
                .deliveryType(DeliveryType.VIP)
                .build());
        return ProviderAccountConfig.builder()
                .merchant(merchant)
                .merchantOrder(order)
                .isOn(true)
                .minAmount(1)
                .maxAmount(5000)
                .minDealsCount(0)
                .successStatuses(successStatuses)
                .confirmConfigs(confirmConfigs)
                .build();
    }
}
