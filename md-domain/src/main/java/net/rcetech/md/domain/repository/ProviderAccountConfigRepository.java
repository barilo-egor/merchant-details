package net.rcetech.md.domain.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.domain.entity.ProviderAccountConfig;

import java.util.List;

@Repository
public interface ProviderAccountConfigRepository extends JpaRepository<ProviderAccountConfig, Long>, JpaSpecificationExecutor<ProviderAccountConfig> {

    List<ProviderAccountConfig> findAllByIsOnOrderByMerchantOrder(Boolean isOn);

    @Query("select max(merchantOrder) from ProviderAccountConfig")
    Integer findMaxMerchantOrder();

    @Query("SELECT DISTINCT m.groupChatId FROM ProviderAccountConfig m WHERE m.groupChatId IS NOT NULL")
    List<Long> findDistinctGroupChatIdByGroupChatIdNotNull();

    List<ProviderAccountConfig> findAllByMinDealsCountLessThanEqual(Integer minDealsCount);

    @Modifying
    @Query("update ProviderAccountConfig mc set mc.merchantOrder = mc.merchantOrder + :delta " +
            "where mc.merchantOrder >= :start and mc.merchantOrder <= :end")
    void addOffsetToRange(int start, int end, int delta);

    @Modifying
    @Query(value = "DELETE FROM merchant_config_success_statuses WHERE merchant_config_id IN " +
            "(SELECT id FROM merchant_config WHERE merchant NOT IN (:merchantNames))", nativeQuery = true)
    @Transactional
    void deleteSuccessStatusLinksByMerchantNotIn(@Param("merchantNames") List<String> merchantNames);

    @Modifying
    @Query(value = "DELETE FROM merchant_config_confirm_configs WHERE merchant_config_id IN " +
            "(SELECT id FROM merchant_config WHERE merchant NOT IN (:merchantNames))", nativeQuery = true)
    @Transactional
    void deleteConfirmConfigLinksByMerchantNotIn(@Param("merchantNames") List<String> merchantNames);

    @Modifying
    @Query("DELETE FROM ProviderAccountConfig m WHERE m.merchant NOT IN :merchants")
    @Transactional
    int deleteAllByMerchantNotIn(@Param("merchants") List<ProviderAccount> merchants);


}
