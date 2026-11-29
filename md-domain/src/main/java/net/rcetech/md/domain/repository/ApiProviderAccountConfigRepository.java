package net.rcetech.md.domain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.meta.dto.ApiProviderAccountConfigDTO;
import net.rcetech.md.domain.entity.ApiProviderAccountConfig;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface ApiProviderAccountConfigRepository extends JpaRepository<ApiProviderAccountConfig, Long> {

    List<ApiProviderAccountConfig> findAllByIsOnOrderByMerchantOrder(Boolean isOn);

    List<ApiProviderAccountConfigDTO> findAllByOwnerIdOrderByMerchantOrderAsc(UUID ownerId);

    Optional<ApiProviderAccountConfigDTO> findDtoById(Long id);

    @Query("select max(merchantOrder) from ApiProviderAccountConfig where ownerId=:ownerId")
    Integer findMaxMerchantOrder(UUID ownerId);

    @Modifying
    @Query("update ApiProviderAccountConfig mc set mc.merchantOrder = mc.merchantOrder + :delta " +
            "where mc.ownerId=:ownerId and mc.merchantOrder >= :start and mc.merchantOrder <= :end")
    void addOffsetToRange(UUID ownerId, int start, int end, int delta);

    @Modifying
    @Query("DELETE FROM ApiProviderAccountConfig m WHERE m.merchant NOT IN :merchants")
    @Transactional
    void deleteAllByMerchantNotIn(@Param("merchants") List<ProviderAccount> merchants);

    @Modifying
    @Query("DELETE FROM ApiProviderAccountConfig m WHERE m.ownerId = :ownerId AND m.merchant NOT IN :merchants")
    @Transactional
    int deleteAllByOwnerIdAndMerchantNotIn(@Param("ownerId") UUID ownerId, @Param("merchants") List<ProviderAccount> merchants);

    List<ApiProviderAccountConfig> findAllByMerchantInAndOwnerIdAndIsOnTrue(Set<ProviderAccount> merchants, UUID ownerId);

    Optional<ApiProviderAccountConfig> findByOwnerIdAndMerchantOrder(UUID ownerId, Integer merchantOrder);

}
