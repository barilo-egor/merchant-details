package net.rcetech.md.domain.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.domain.AbstractDataJpaTest;
import net.rcetech.md.meta.dto.ApiProviderAccountConfigDTO;
import net.rcetech.md.domain.entity.ApiProviderAccountConfig;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiProviderAccountConfigRepositoryTest extends AbstractDataJpaTest {

    @Autowired
    private ApiProviderAccountConfigRepository repository;

    @Test
    void findAllByOwnerIdOrderByMerchantOrderAscShouldProjectOwnerConfigsToDtoSortedByOrder() {
        UUID ownerId = UUID.randomUUID();
        ApiProviderAccountConfig second = repository.save(config(ownerId, ProviderAccount.values()[0], 2, true, 10, 20));
        ApiProviderAccountConfig first = repository.save(config(ownerId, ProviderAccount.values()[1], 1, false, 1, 5000));
        repository.save(config(UUID.randomUUID(), ProviderAccount.values()[2], 1, true, 1, 5000));

        List<ApiProviderAccountConfigDTO> result = repository.findAllByOwnerIdOrderByMerchantOrderAsc(ownerId);

        assertEquals(List.of(toDto(first), toDto(second)), result);
    }

    @Test
    void findDtoByIdShouldProjectConfigToDto() {
        ApiProviderAccountConfig saved = repository.save(config(UUID.randomUUID(), ProviderAccount.values()[0], 3, true, 10, 20));

        assertEquals(Optional.of(toDto(saved)), repository.findDtoById(saved.getId()));
    }

    @Test
    void findDtoByIdShouldReturnEmptyIfConfigNotExists() {
        assertEquals(Optional.empty(), repository.findDtoById(Long.MAX_VALUE));
    }

    private static ApiProviderAccountConfigDTO toDto(ApiProviderAccountConfig config) {
        return new ApiProviderAccountConfigDTO(config.getId(), config.getIsOn(), config.getMerchant(),
                config.getMaxAmount(), config.getMinAmount(), config.getMerchantOrder());
    }

    private static ApiProviderAccountConfig config(UUID ownerId, ProviderAccount merchant, int order, boolean isOn,
                                            int minAmount, int maxAmount) {
        return ApiProviderAccountConfig.builder()
                .ownerId(ownerId)
                .merchant(merchant)
                .merchantOrder(order)
                .isOn(isOn)
                .minAmount(minAmount)
                .maxAmount(maxAmount)
                .build();
    }
}
