package net.rcetech.md.domain.repository;

import net.rcetech.md.domain.entity.ProviderClientId;
import net.rcetech.md.domain.entity.ProviderClientIdId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.Optional;

@Repository
public interface ProviderClientIdRepository extends JpaRepository<ProviderClientId, ProviderClientIdId> {

    Optional<ProviderClientId> findByIdMerchantAndUserId(ProviderAccount merchant, String userId);

    Optional<ProviderClientId> findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(ProviderAccount merchant);

    @Modifying
    @Transactional
    @Query("update ProviderClientId c set c.userId = :userId "
            + "where c.id.merchant = :merchant and c.id.clientId = :clientId and c.userId is null")
    int claim(@Param("merchant") ProviderAccount merchant, @Param("clientId") String clientId,
              @Param("userId") String userId);

    /** Безусловная привязка строки: строка уже заблокирована claim'ом, свободность проверять не нужно. */
    @Modifying
    @Transactional
    @Query("update ProviderClientId c set c.userId = :userId "
            + "where c.id.merchant = :merchant and c.id.clientId = :clientId")
    int assignUser(@Param("merchant") ProviderAccount merchant, @Param("clientId") String clientId,
                   @Param("userId") String userId);
}
