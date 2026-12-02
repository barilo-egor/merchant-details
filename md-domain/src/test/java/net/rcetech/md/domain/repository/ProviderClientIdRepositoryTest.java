package net.rcetech.md.domain.repository;

import net.rcetech.md.domain.AbstractDataJpaTest;
import net.rcetech.md.domain.entity.ProviderClientId;
import net.rcetech.md.domain.entity.ProviderClientIdId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ProviderClientIdRepositoryTest extends AbstractDataJpaTest {

    @Autowired
    private ProviderClientIdRepository repository;

    @Autowired
    private TestEntityManager testEntityManager;

    private static ProviderClientId clientId(ProviderAccount merchant, String clientId, String userId) {
        return ProviderClientId.builder()
                .id(new ProviderClientIdId(clientId, merchant))
                .userId(userId)
                .build();
    }

    @Test
    void findByMerchantAndUserIdShouldReturnEmptyForUnknownUser() {
        repository.saveAndFlush(clientId(ProviderAccount.CANPAY, "c1", null));

        assertEquals(Optional.empty(), repository.findByIdMerchantAndUserId(ProviderAccount.CANPAY, "u1"));
    }

    @Test
    void findByMerchantAndUserIdShouldReturnRowByUserId() {
        repository.saveAndFlush(clientId(ProviderAccount.CANPAY, "c1", "u1"));

        Optional<ProviderClientId> found = repository.findByIdMerchantAndUserId(ProviderAccount.CANPAY, "u1");

        assertTrue(found.isPresent());
        assertEquals("c1", found.get().getId().getClientId());
    }

    @Test
    void sameUserShouldBeAllowedOnDifferentMerchants() {
        repository.saveAndFlush(clientId(ProviderAccount.SMACK_PAY, "s1", "u1"));
        repository.saveAndFlush(clientId(ProviderAccount.CANPAY, "c1", "u1"));

        assertTrue(repository.findByIdMerchantAndUserId(ProviderAccount.SMACK_PAY, "u1").isPresent());
        assertTrue(repository.findByIdMerchantAndUserId(ProviderAccount.CANPAY, "u1").isPresent());
    }

    @Test
    void findFirstFreeShouldReturnLowestFreeRow() {
        repository.saveAndFlush(clientId(ProviderAccount.CANPAY, "c1", "u1"));
        repository.saveAndFlush(clientId(ProviderAccount.CANPAY, "c2", null));
        repository.saveAndFlush(clientId(ProviderAccount.CANPAY, "c3", null));

        assertEquals("c2", repository
                .findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(ProviderAccount.CANPAY)
                .orElseThrow().getId().getClientId());
    }

    @Test
    void sameClientIdShouldBeAllowedOnDifferentMerchants() {
        repository.saveAndFlush(clientId(ProviderAccount.SMACK_PAY, "shared", "u1"));
        assertDoesNotThrow(() -> repository.saveAndFlush(clientId(ProviderAccount.CANPAY, "shared", "u2")));
    }
}
