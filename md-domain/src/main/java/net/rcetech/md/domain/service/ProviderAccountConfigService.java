package net.rcetech.md.domain.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.meta.dto.AutoConfirmConfigDTO;
import net.rcetech.md.meta.dto.ProviderAccountConfigFilter;
import net.rcetech.md.meta.dto.UpdateProviderAccountConfigDTO;
import net.rcetech.md.domain.entity.AutoConfirmConfig;
import net.rcetech.md.domain.entity.ProviderAccountConfig;
import net.rcetech.md.domain.entity.ProviderSuccessStatus;
import net.rcetech.md.meta.enums.RequiredReceipt;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.meta.exception.BadRequestException;
import net.rcetech.md.meta.exception.ProviderAccountConfigNotFoundException;
import net.rcetech.md.domain.repository.AutoConfirmConfigRepository;
import net.rcetech.md.domain.repository.ProviderAccountConfigRepository;
import net.rcetech.md.domain.repository.ProviderAccountConfigSpecifications;
import net.rcetech.md.domain.repository.ProviderSuccessStatusRepository;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ProviderAccountConfigService {

    private static final String NOT_FOUND = " not found";

    private final ProviderAccountConfigRepository repository;

    private final ProviderSuccessStatusRepository merchantSuccessStatusRepository;

    private final AutoConfirmConfigRepository autoConfirmConfigRepository;

    public ProviderAccountConfigService(ProviderAccountConfigRepository repository,
                                 ProviderSuccessStatusRepository merchantSuccessStatusRepository,
                                 AutoConfirmConfigRepository autoConfirmConfigRepository) {
        this.repository = repository;
        this.merchantSuccessStatusRepository = merchantSuccessStatusRepository;
        this.autoConfirmConfigRepository = autoConfirmConfigRepository;
    }

    @PostConstruct
    public void init() {
        // Мерчанты, удалённые из enum (переименования), остаются строками в таблице:
        // @Enumerated(STRING) не смапит старое имя и чтение списка конфигов упадёт.
        // Чистим такие строки (включая связи в join-таблицах без ON DELETE CASCADE)
        // до создания отсутствующих и до любых чтений.
        int deleted = deleteRemovedMerchantConfigs();
        if (deleted > 0) {
            log.warn("Удалены конфиги мерчантов, отсутствующих в enum: {}", deleted);
        }
        for (ProviderAccount merchant : ProviderAccount.values()) {
            Optional<ProviderAccountConfig> merchantConfig = getMerchantConfig(merchant);
            if (merchantConfig.isEmpty()) {
                create(merchant);
            }
        }
    }

    private int deleteRemovedMerchantConfigs() {
        List<ProviderAccount> accounts = List.of(ProviderAccount.values());
        List<String> accountNames = accounts.stream().map(Enum::name).toList();
        repository.deleteSuccessStatusLinksByMerchantNotIn(accountNames);
        repository.deleteConfirmConfigLinksByMerchantNotIn(accountNames);
        return repository.deleteAllByMerchantNotIn(accounts);
    }

    private void create(ProviderAccount merchant) {
        Integer maxValue = repository.findMaxMerchantOrder();
        repository.save(
                ProviderAccountConfig.builder()
                        .isOn(false)
                        .merchant(merchant)
                        .isAutoWithdrawalOn(false)
                        .maxAmount(ProviderAccountCatalog.of(merchant).currency().getDefaultMaxAmount())
                        .minAmount(ProviderAccountCatalog.of(merchant).currency().getDefaultMinAmount())
                        .merchantOrder(Objects.nonNull(maxValue) ? maxValue + 1 : 1)
                        .minDealsCount(0)
                        .requiredReceipt(RequiredReceipt.NOT_REQUIRED)
                        .build()
        );
    }

    public Optional<ProviderAccountConfig> getMerchantConfig(ProviderAccount merchant) {
        return repository.findBy(
                Example.of(ProviderAccountConfig.builder().merchant(merchant).build()),
                FluentQuery.FetchableFluentQuery::one
        );
    }

    public Optional<ProviderAccountConfig> getByMerchantOrder(Integer order) {
        return repository.findBy(
                Example.of(ProviderAccountConfig.builder().merchantOrder(order).build()),
                FluentQuery.FetchableFluentQuery::one
        );
    }

    public <T> Page<T> findAll(ProviderAccountConfigFilter filter, Pageable pageable, Class<T> projectionType) {
        return repository.findBy(ProviderAccountConfigSpecifications.matches(filter),
                query -> query.as(projectionType).page(pageable));
    }

    public List<ProviderAccountConfig> findAllByIsOnOrderByMerchantOrder(Boolean isOn) {
        return repository.findAllByIsOnOrderByMerchantOrder(isOn);
    }

    public List<Long> findAllGroupChatIds() {
        return repository.findDistinctGroupChatIdByGroupChatIdNotNull();
    }

    public List<ProviderAccountConfig> findAllByMerchantsAndAmount(Collection<ProviderAccount> merchants, Integer amount) {
        return findAllByIsOnOrderByMerchantOrder(true).stream()
                .filter(config -> merchants.contains(config.getMerchant()))
                .filter(config -> amount <= config.getMaxAmount() && amount >= config.getMinAmount())
                .toList();
    }

    public void delete(ProviderAccountConfig config) {
        repository.delete(config);
    }

    private ProviderAccountConfig getMerchantConfigElseNotFound(ProviderAccount merchant) {
        return getMerchantConfig(merchant).orElseThrow(
                () -> new ProviderAccountConfigNotFoundException("Configuration for merchant " + merchant.name() + NOT_FOUND)
        );
    }

    @Transactional(readOnly = true)
    public List<ProviderAccount> findMerchantsByMinDealsCount(Integer minDealsCount) {
        List<ProviderAccountConfig> merchantConfigs = repository.findAllByMinDealsCountLessThanEqual(minDealsCount);
        return merchantConfigs.stream().map(ProviderAccountConfig::getMerchant).collect(Collectors.toList());
    }

    @Transactional
    public void changeOrder(ProviderAccount merchant, Integer newOrder) {
        ProviderAccountConfig config = getMerchantConfigElseNotFound(merchant);
        int currentOrder = config.getMerchantOrder();
        int maxOrder = repository.findMaxMerchantOrder();
        if (currentOrder == newOrder) {
            return;
        }
        if (newOrder > maxOrder) {
            newOrder = maxOrder;
        }
        if (newOrder < 1) {
            newOrder = 1;
        }
        config.setMerchantOrder(-1);
        repository.saveAndFlush(config);

        int offset = maxOrder + 10000;
        if (newOrder > currentOrder) {
            repository.addOffsetToRange(currentOrder + 1, newOrder, offset);
            repository.addOffsetToRange(offset + currentOrder + 1, offset + newOrder, -(offset + 1));
        } else {
            repository.addOffsetToRange(newOrder, currentOrder - 1, offset);
            repository.addOffsetToRange(offset + newOrder, offset + currentOrder - 1, -(offset - 1));
        }
        config.setMerchantOrder(newOrder);
        repository.save(config);
    }

    public void changeOrder(ProviderAccount merchantFirst, ProviderAccount merchantSecond) {
        ProviderAccountConfig configFirst = getMerchantConfigElseNotFound(merchantFirst);
        ProviderAccountConfig configSecond = getMerchantConfigElseNotFound(merchantSecond);

        final Integer firstOrder = configFirst.getMerchantOrder();
        final Integer secondOrder = configSecond.getMerchantOrder();

        configFirst.setMerchantOrder(-1);
        configSecond.setMerchantOrder(-2);
        repository.saveAndFlush(configFirst);
        repository.saveAndFlush(configSecond);

        configFirst.setMerchantOrder(secondOrder);
        configSecond.setMerchantOrder(firstOrder);
        repository.saveAndFlush(configFirst);
        repository.saveAndFlush(configSecond);
    }

    public void save(ProviderAccountConfig config) {
        repository.save(config);
    }

    @Transactional
    public void update(UpdateProviderAccountConfigDTO dto) {
        ProviderAccountConfig merchantConfig = repository.findById(dto.id())
                .orElseThrow(() -> new ProviderAccountConfigNotFoundException(
                        "Configuration for merchant with id" + dto.id() + NOT_FOUND));
        if (Objects.nonNull(dto.isOn())) {
            merchantConfig.setIsOn(dto.isOn());
        }
        if (Objects.nonNull(dto.isAutoWithdrawalOn())) {
            merchantConfig.setIsAutoWithdrawalOn(dto.isAutoWithdrawalOn());
        }
        if (Objects.nonNull(dto.successStatuses())) {
            List<ProviderSuccessStatus> oldStatuses = merchantConfig.getSuccessStatuses();
            merchantConfig.setSuccessStatuses(new ArrayList<>());
            merchantSuccessStatusRepository.deleteAll(oldStatuses);
            for (String successStatus : dto.successStatuses()) {
                ProviderSuccessStatus newSuccessStatus = new ProviderSuccessStatus();
                newSuccessStatus.setStatus(successStatus);
                merchantConfig.getSuccessStatuses().add(merchantSuccessStatusRepository.save(newSuccessStatus));
            }
        }
        if (Objects.nonNull(dto.maxAmount())) {
            merchantConfig.setMaxAmount(dto.maxAmount());
        }
        if (Objects.nonNull(dto.minAmount())) {
            merchantConfig.setMinAmount(dto.minAmount());
        }
        if (Objects.nonNull(dto.groupChatId())) {
            merchantConfig.setGroupChatId(dto.groupChatId());
        }
        if (Objects.nonNull(dto.minDealsCount())) {
            merchantConfig.setMinDealsCount(dto.minDealsCount());
        }
        if (Objects.nonNull(dto.requiredReceipt())) {
            merchantConfig.setRequiredReceipt(dto.requiredReceipt());
        }
        if (Objects.nonNull(dto.confirmConfigs())) {
            List<AutoConfirmConfig> confirmConfigs = merchantConfig.getConfirmConfigs();
            merchantConfig.setConfirmConfigs(new ArrayList<>());
            autoConfirmConfigRepository.deleteAll(confirmConfigs);
            for (AutoConfirmConfigDTO confirmConfigDTO : dto.confirmConfigs()) {
                AutoConfirmConfig autoConfirmConfig = new AutoConfirmConfig();
                autoConfirmConfig.setAutoConfirmType(confirmConfigDTO.autoConfirmType());
                autoConfirmConfig.setDeliveryType(confirmConfigDTO.deliveryType());
                autoConfirmConfig.setCryptoCurrency(confirmConfigDTO.cryptoCurrency());
                merchantConfig.getConfirmConfigs().add(autoConfirmConfigRepository.save(autoConfirmConfig));
            }
        }
        repository.save(merchantConfig);
    }

    public void deleteField(Long id, String field) {
        ProviderAccountConfig merchantConfig = repository.findById(id)
                .orElseThrow(() -> new ProviderAccountConfigNotFoundException(
                        "Configuration for merchant with id" + id + NOT_FOUND));
        if ("groupChatId".equals(field)) {
            merchantConfig.setGroupChatId(null);
        } else {
            throw new BadRequestException("Deleting field \"" + field + "\" unsupported.");
        }
        repository.save(merchantConfig);
    }

    @Transactional
    public void deleteAllByMerchantNotExist() {
        deleteRemovedMerchantConfigs();
    }

    @Transactional
    public void resetMerchantOrder() {
        List<ProviderAccountConfig> configs = repository.findAll(Sort.by("merchantOrder"));
        if (configs.isEmpty()) {
            return;
        }
        for (int i = 0; i < configs.size(); i++) {
            configs.get(i).setMerchantOrder(-(i + 1));
        }
        repository.saveAllAndFlush(configs);
        for (int i = 0; i < configs.size(); i++) {
            configs.get(i).setMerchantOrder(i + 1);
        }
        repository.saveAll(configs);
    }


}
