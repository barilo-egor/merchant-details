package net.rcetech.md.domain.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.meta.dto.ApiProviderAccountConfigDTO;
import net.rcetech.md.meta.dto.UpdateApiProviderAccountConfigDTO;
import net.rcetech.md.domain.entity.ApiProviderAccountConfig;
import net.rcetech.md.meta.enums.FiatCurrency;
import net.rcetech.md.meta.exception.ProviderAccountConfigNotFoundException;
import net.rcetech.md.meta.exception.ProviderCurrencyMismatchException;
import net.rcetech.md.meta.exception.ServiceUnavailableException;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.domain.repository.ApiProviderAccountConfigRepository;

import java.util.*;

@Service
@Slf4j
public class ApiProviderAccountConfigService {

    private final ApiProviderAccountConfigRepository repository;

    public ApiProviderAccountConfigService(ApiProviderAccountConfigRepository repository) {
        this.repository = repository;
    }

    public List<ApiProviderAccountConfigDTO> findAllAndCreateIfNotExist(UUID ownerId) {
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        // Мерчанты, удалённые из enum (переименования), остаются строками в таблице:
        // @Enumerated(STRING) не смапит старое имя и чтение конфигов владельца упадёт.
        // Чистим такие строки перед чтением — удаление из enum больше ничего не требует.
        int deleted = repository.deleteAllByOwnerIdAndMerchantNotIn(ownerId, List.of(ProviderAccount.values()));
        if (deleted > 0) {
            log.warn("Удалены конфиги мерчантов, отсутствующих в enum, для ownerId={}: {}", ownerId, deleted);
        }
        List<ApiProviderAccountConfigDTO> configs = repository.findAllByOwnerIdOrderByMerchantOrderAsc(ownerId);
        if (configs.size() == ProviderAccount.values().length) {
            return configs;
        }
        try {
            createMissing(ownerId, configs);
        } catch (DataIntegrityViolationException e) {
            log.warn("Ошибка при создании конфигов мерчантов для ownerId={}: {}", ownerId, e.getMessage(), e);
        }
        configs = repository.findAllByOwnerIdOrderByMerchantOrderAsc(ownerId);
        if (configs.size() != ProviderAccount.values().length) {
            long currentTime = System.currentTimeMillis();
            log.error("{} Не удалось создать конфиги мерчантов для ownerId={}", currentTime, ownerId);
            throw new ServiceUnavailableException(
                    "Error occurred while creating api merchant configs: " + currentTime + ".");
        }
        return configs;
    }

    private void createMissing(UUID ownerId, List<ApiProviderAccountConfigDTO> existing) {
        EnumSet<ProviderAccount> missingMerchants = EnumSet.allOf(ProviderAccount.class);
        int maxOrder = 0;
        for (ApiProviderAccountConfigDTO config : existing) {
            missingMerchants.remove(config.merchant());
            maxOrder = Math.max(maxOrder, config.merchantOrder());
        }
        int nextOrder = maxOrder + 1;
        List<ApiProviderAccountConfig> toCreate = new ArrayList<>(missingMerchants.size());
        for (ProviderAccount merchant : missingMerchants) {
            FiatCurrency currency = ProviderAccountCatalog.of(merchant).currency();
            toCreate.add(ApiProviderAccountConfig.builder()
                    .isOn(false)
                    .merchant(merchant)
                    .maxAmount(currency.getDefaultMaxAmount())
                    .minAmount(currency.getDefaultMinAmount())
                    .merchantOrder(nextOrder++)
                    .ownerId(ownerId)
                    .build());
        }
        repository.saveAll(toCreate);
    }

    public List<ApiProviderAccountConfig> findAllTurnedByMerchantsAndOwnerId(Set<ProviderAccount> merchants, UUID ownerId) {
        return repository.findAllByMerchantInAndOwnerIdAndIsOnTrue(merchants, ownerId);
    }

    @Transactional
    public ApiProviderAccountConfigDTO update(UpdateApiProviderAccountConfigDTO dto) {
        ApiProviderAccountConfig merchantConfig = repository.findById(dto.getId())
                .orElseThrow(() -> new ProviderAccountConfigNotFoundException(
                        "Configuration for merchant with id %d not found".formatted(dto.getId())));
        requireOwnerMatchesConfig(merchantConfig, dto.getOwnerId());
        if (Boolean.TRUE.equals(dto.getIsOn())) {
            requireCurrencyMatchesOwner(merchantConfig, dto.getOwnerFiatCurrency());
        }
        if (Objects.nonNull(dto.getIsOn())) {
            merchantConfig.setIsOn(dto.getIsOn());
        }
        if (Objects.nonNull(dto.getMaxAmount())) {
            merchantConfig.setMaxAmount(dto.getMaxAmount());
        }
        if (Objects.nonNull(dto.getMinAmount())) {
            merchantConfig.setMinAmount(dto.getMinAmount());
        }
        if (Objects.nonNull(dto.getNewOrder())) {
            if (Boolean.TRUE.equals(dto.getSwap())) {
                swapOrder(merchantConfig, dto.getNewOrder());
            } else {
                changeOrder(merchantConfig, dto.getNewOrder());
            }
        }
        repository.save(merchantConfig);
        return repository.findDtoById(dto.getId()).orElseThrow();
    }

    /**
     * Конфиг должен принадлежать переданному владельцу: иначе передав чужой ownerId
     * с его валютой, можно обойти проверку валюты и менять настройки чужого клиента.
     * ownerId не передан (старый processing) — проверка не выполняется.
     */
    private void requireOwnerMatchesConfig(ApiProviderAccountConfig config, String ownerId) {
        if (!StringUtils.hasText(ownerId)) {
            return;
        }
        if (!config.getOwnerId().toString().equals(ownerId.trim())) {
            throw new IllegalArgumentException(
                    "Конфигурация %d принадлежит владельцу %s, а не %s".formatted(
                            config.getId(), config.getOwnerId(), ownerId));
        }
    }

    /**
     * Включение мерчанта владельцу с другой валютой отклоняется: владелец получал бы
     * суммы в чужой валюте. Валюта владельца не передана (старый processing) — проверка не выполняется.
     */
    private void requireCurrencyMatchesOwner(ApiProviderAccountConfig config, String ownerFiatCurrency) {
        if (!StringUtils.hasText(ownerFiatCurrency)) {
            return;
        }
        FiatCurrency ownerCurrency;
        try {
            ownerCurrency = FiatCurrency.valueOf(ownerFiatCurrency.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Неизвестная валюта владельца: " + ownerFiatCurrency);
        }
        FiatCurrency merchantCurrency = ProviderAccountCatalog.of(config.getMerchant()).currency();
        if (ownerCurrency != merchantCurrency) {
            throw new ProviderCurrencyMismatchException(
                    "Мерчант %s работает в %s, а валюта API-клиента — %s. Включение отклонено."
                            .formatted(config.getMerchant(), merchantCurrency, ownerCurrency));
        }
    }

    private void changeOrder(ApiProviderAccountConfig config, Integer newOrder) {
        int currentOrder = config.getMerchantOrder();
        if (currentOrder == newOrder) {
            return;
        }
        UUID ownerId = config.getOwnerId();
        int maxOrder = repository.findMaxMerchantOrder(ownerId);
        newOrder = Math.clamp(newOrder, 1, maxOrder);
        if (currentOrder == newOrder) {
            return;
        }
        config.setMerchantOrder(-1);
        repository.saveAndFlush(config);

        int offset = maxOrder + 10000;
        if (newOrder > currentOrder) {
            repository.addOffsetToRange(ownerId, currentOrder + 1, newOrder, offset);
            repository.addOffsetToRange(ownerId, offset + currentOrder + 1, offset + newOrder, -(offset + 1));
        } else {
            repository.addOffsetToRange(ownerId, newOrder, currentOrder - 1, offset);
            repository.addOffsetToRange(ownerId, offset + newOrder, offset + currentOrder - 1, -(offset - 1));
        }
        config.setMerchantOrder(newOrder);
    }

    private void swapOrder(ApiProviderAccountConfig config, Integer newOrder) {
        int currentOrder = config.getMerchantOrder();
        if (currentOrder == newOrder) {
            return;
        }
        ApiProviderAccountConfig other = repository.findByOwnerIdAndMerchantOrder(config.getOwnerId(), newOrder)
                .orElseThrow(() -> new ProviderAccountConfigNotFoundException(
                        "Configuration with order %d not found".formatted(newOrder)));
        config.setMerchantOrder(-1);
        repository.saveAndFlush(config);
        other.setMerchantOrder(currentOrder);
        repository.saveAndFlush(other);
        config.setMerchantOrder(newOrder);
    }

}
