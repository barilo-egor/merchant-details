package net.rcetech.md.domain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tgb.cryptoexchange.commons.enums.Merchant;
import net.rcetech.md.meta.dto.ApiMerchantConfigDTO;
import net.rcetech.md.domain.entity.ApiMerchantConfig;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface ApiMerchantConfigRepository extends JpaRepository<ApiMerchantConfig, Long> {

    List<ApiMerchantConfig> findAllByIsOnOrderByMerchantOrder(Boolean isOn);

    List<ApiMerchantConfigDTO> findAllByOwnerIdOrderByMerchantOrderAsc(UUID ownerId);

    Optional<ApiMerchantConfigDTO> findDtoById(Long id);

    @Query("select max(merchantOrder) from ApiMerchantConfig where ownerId=:ownerId")
    Integer findMaxMerchantOrder(UUID ownerId);

    @Modifying
    @Query("update ApiMerchantConfig mc set mc.merchantOrder = mc.merchantOrder + :delta " +
            "where mc.ownerId=:ownerId and mc.merchantOrder >= :start and mc.merchantOrder <= :end")
    void addOffsetToRange(UUID ownerId, int start, int end, int delta);

    @Modifying
    @Query("DELETE FROM ApiMerchantConfig m WHERE m.merchant NOT IN :merchants")
    @Transactional
    void deleteAllByMerchantNotIn(@Param("merchants") List<Merchant> merchants);

    @Modifying
    @Query("DELETE FROM ApiMerchantConfig m WHERE m.ownerId = :ownerId AND m.merchant NOT IN :merchants")
    @Transactional
    int deleteAllByOwnerIdAndMerchantNotIn(@Param("ownerId") UUID ownerId, @Param("merchants") List<Merchant> merchants);

    List<ApiMerchantConfig> findAllByMerchantInAndOwnerIdAndIsOnTrue(Set<Merchant> merchants, UUID ownerId);

    Optional<ApiMerchantConfig> findByOwnerIdAndMerchantOrder(UUID ownerId, Integer merchantOrder);

}
