package net.rcetech.md.domain.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.transaction.annotation.Transactional;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.domain.AbstractDataJpaTest;
import org.springframework.context.annotation.Import;
import net.rcetech.md.meta.dto.ApiProviderAccountConfigDTO;
import net.rcetech.md.meta.dto.UpdateApiProviderAccountConfigDTO;
import net.rcetech.md.meta.exception.ProviderCurrencyMismatchException;
import net.rcetech.md.domain.repository.ApiProviderAccountConfigRepository;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Transactional
@Import(ApiProviderAccountConfigService.class)
class ApiProviderAccountConfigServiceIntegrationTest extends AbstractDataJpaTest {

    @Autowired
    private ApiProviderAccountConfigService service;

    @Autowired
    private ApiProviderAccountConfigRepository repository;

    @Autowired
    private TestEntityManager testEntityManager;

    @Test
    void findAllAndCreateIfNotExistShouldCreateConfigsOnceAndReturnThemOnNextCall() {
        UUID ownerId = UUID.randomUUID();

        List<ApiProviderAccountConfigDTO> created = service.findAllAndCreateIfNotExist(ownerId);
        List<ApiProviderAccountConfigDTO> loaded = service.findAllAndCreateIfNotExist(ownerId);

        ApiProviderAccountConfigDTO first = created.getFirst();
        assertAll(
                () -> assertEquals(ProviderAccount.values().length, created.size()),
                () -> assertEquals(created, loaded),
                () -> assertNotNull(first.id()),
                () -> assertEquals(Boolean.FALSE, first.isOn()),
                () -> assertEquals(1, first.minAmount()),
                () -> assertEquals(5000, first.maxAmount()),
                () -> assertEquals(1, first.merchantOrder())
        );
    }

    @Test
    void updateShouldReturnUpdatedValues() {
        ApiProviderAccountConfigDTO target = service.findAllAndCreateIfNotExist(UUID.randomUUID()).getFirst();
        UpdateApiProviderAccountConfigDTO dto = new UpdateApiProviderAccountConfigDTO();
        dto.setId(target.id());
        dto.setIsOn(true);
        dto.setMinAmount(100);
        dto.setMaxAmount(777);
        dto.setNewOrder(3);
        dto.setSwap(false);

        ApiProviderAccountConfigDTO updated = service.update(dto);

        assertEquals(new ApiProviderAccountConfigDTO(target.id(), true, target.merchant(), 777, 100, 3), updated);
        assertEquals(updated, repository.findDtoById(target.id()).orElseThrow());
    }

    @Test
    void updateShouldSwapOrderWithConfigOnNewOrder() {
        List<ApiProviderAccountConfigDTO> configs = service.findAllAndCreateIfNotExist(UUID.randomUUID());
        ApiProviderAccountConfigDTO target = configs.get(0);
        ApiProviderAccountConfigDTO other = configs.get(4);
        UpdateApiProviderAccountConfigDTO dto = new UpdateApiProviderAccountConfigDTO();
        dto.setId(target.id());
        dto.setNewOrder(other.merchantOrder());
        dto.setSwap(true);

        ApiProviderAccountConfigDTO updated = service.update(dto);

        assertEquals(other.merchantOrder(), updated.merchantOrder());
        assertEquals(target.merchantOrder(), repository.findDtoById(other.id()).orElseThrow().merchantOrder());
    }

    @Test
    void updateShouldRejectConfigOfAnotherOwner() {
        UUID owner = UUID.randomUUID();
        ApiProviderAccountConfigDTO target = service.findAllAndCreateIfNotExist(owner).getFirst();
        UpdateApiProviderAccountConfigDTO dto = new UpdateApiProviderAccountConfigDTO();
        dto.setId(target.id());
        dto.setOwnerId(UUID.randomUUID().toString()); // чужой владелец — обход валютной проверки
        dto.setIsOn(true);

        assertThrows(IllegalArgumentException.class, () -> service.update(dto));
        assertFalse(repository.findDtoById(target.id()).orElseThrow().isOn());
    }

    @Test
    void updateShouldAcceptOwnOwnerAndRejectForeignCurrency() {
        UUID owner = UUID.randomUUID();
        ApiProviderAccountConfigDTO target = service.findAllAndCreateIfNotExist(owner).getFirst();

        UpdateApiProviderAccountConfigDTO own = new UpdateApiProviderAccountConfigDTO();
        own.setId(target.id());
        own.setOwnerId(owner.toString());
        own.setIsOn(true);
        assertDoesNotThrow(() -> service.update(own));

        UpdateApiProviderAccountConfigDTO foreign = new UpdateApiProviderAccountConfigDTO();
        foreign.setId(target.id());
        foreign.setOwnerId(owner.toString());
        foreign.setOwnerFiatCurrency("KZT"); // все мерчанты справочника — RUB
        foreign.setIsOn(true);
        assertThrows(ProviderCurrencyMismatchException.class, () -> service.update(foreign));
    }

    @Test
    void findAllAndCreateIfNotExistShouldDeleteConfigsOfMerchantsRemovedFromEnum() {
        UUID ownerId = UUID.randomUUID();
        // Строка мерчанта, которого больше нет в enum (как EXTASY_PAY_QR после переименования):
        // через JPA её не вставить — @Enumerated не смапит имя, поэтому нативным INSERT.
        testEntityManager.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO api_merchant_config (is_on, merchant, max_amount, min_amount, merchant_order, owner_id)
                        VALUES (false, 'NOT_IN_ENUM_MERCHANT', 5000, 1, 1, ?1)
                        """)
                .setParameter(1, ownerId)
                .executeUpdate();

        List<ApiProviderAccountConfigDTO> configs = service.findAllAndCreateIfNotExist(ownerId);

        assertAll(
                () -> assertEquals(ProviderAccount.values().length, configs.size()),
                () -> assertEquals((long) ProviderAccount.values().length, configsInDb(ownerId))
        );
    }

    private long configsInDb(UUID ownerId) {
        Object count = testEntityManager.getEntityManager()
                .createNativeQuery("SELECT COUNT(*) FROM api_merchant_config WHERE owner_id = ?1")
                .setParameter(1, ownerId)
                .getSingleResult();
        return ((Number) count).longValue();
    }
}
