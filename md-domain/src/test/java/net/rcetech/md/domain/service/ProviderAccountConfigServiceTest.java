package net.rcetech.md.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Example;
import org.springframework.data.repository.query.FluentQuery;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import tgb.cryptoexchange.commons.enums.CryptoCurrency;
import tgb.cryptoexchange.commons.enums.DeliveryType;
import net.rcetech.md.meta.constants.AutoConfirmType;
import net.rcetech.md.meta.dto.AutoConfirmConfigDTO;
import net.rcetech.md.meta.dto.UpdateProviderAccountConfigDTO;
import net.rcetech.md.domain.entity.AutoConfirmConfig;
import net.rcetech.md.domain.entity.ProviderAccountConfig;
import net.rcetech.md.domain.entity.ProviderSuccessStatus;
import net.rcetech.md.meta.exception.BadRequestException;
import net.rcetech.md.meta.exception.ProviderAccountConfigNotFoundException;
import net.rcetech.md.domain.repository.AutoConfirmConfigRepository;
import net.rcetech.md.domain.repository.ProviderAccountConfigRepository;
import net.rcetech.md.domain.repository.ProviderSuccessStatusRepository;

import java.util.*;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProviderAccountConfigServiceTest {

    @Mock
    private ProviderAccountConfigRepository merchantConfigRepository;

    @Mock
    private ProviderSuccessStatusRepository merchantSuccessStatusRepository;

    @Mock
    private AutoConfirmConfigRepository autoConfirmConfigRepository;

    @InjectMocks
    private ProviderAccountConfigService merchantConfigService;

    @Captor
    private ArgumentCaptor<Example<ProviderAccountConfig>> merchantConfigExampleCaptor;

    @Test
    void initShouldCreateForAllMerchants() {
        when(merchantConfigRepository.findBy(
                Mockito.<Example<ProviderAccountConfig>>any(),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.empty());
        when(merchantConfigRepository.findMaxMerchantOrder()).thenReturn(1);
        merchantConfigService.init();
        verify(merchantConfigRepository, times(ProviderAccount.values().length)).findMaxMerchantOrder();
        verify(merchantConfigRepository, times(ProviderAccount.values().length)).save(any(ProviderAccountConfig.class));
    }

    @Test
    void initShouldCreateConfigsWithLimitsFromCatalogCurrency() {
        // Лимиты нового конфига — масштаб валюты мерчанта из справочника,
        // а не рублёвые литералы: KZT-мерчант не должен создаваться с 1..5000.
        when(merchantConfigRepository.findBy(
                Mockito.<Example<ProviderAccountConfig>>any(),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.empty());
        when(merchantConfigRepository.findMaxMerchantOrder()).thenReturn(1);
        ArgumentCaptor<ProviderAccountConfig> captor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        merchantConfigService.init();
        verify(merchantConfigRepository, times(ProviderAccount.values().length)).save(captor.capture());
        List<ProviderAccountConfig> saved = captor.getAllValues();
        for (ProviderAccountConfig config : saved) {
            var currency = net.rcetech.md.meta.provider.ProviderAccountCatalog.of(config.getMerchant()).currency();
            assertEquals(currency.getDefaultMaxAmount(), config.getMaxAmount(),
                    "Максимальный лимит " + config.getMerchant() + " должен быть из " + currency);
            assertEquals(currency.getDefaultMinAmount(), config.getMinAmount(),
                    "Минимальный лимит " + config.getMerchant() + " должен быть из " + currency);
        }
    }

    @Test
    void initShouldNotCreate() {
        when(merchantConfigRepository.findBy(
                Mockito.<Example<ProviderAccountConfig>>any(),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.of(ProviderAccountConfig.builder().build()));
        merchantConfigService.init();
        verify(merchantConfigRepository, times(0)).findMaxMerchantOrder();
        verify(merchantConfigRepository, times(0)).save(any(ProviderAccountConfig.class));
    }

    @Test
    void initShouldCreateForNotExistingMerchantAndNotCreateForExisting() {
        Set<ProviderAccount> existsMerchants = new HashSet<>();
        existsMerchants.add(ProviderAccount.ALFA_TEAM);
        existsMerchants.add(ProviderAccount.ONLY_PAYS);
        existsMerchants.add(ProviderAccount.EVO_PAY);
        when(merchantConfigRepository.findBy(
                argThat((ArgumentMatcher<Example<ProviderAccountConfig>>)
                        argument -> Objects.nonNull(argument) && existsMerchants.contains(argument.getProbe().getMerchant())),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.of(ProviderAccountConfig.builder().build()));
        when(merchantConfigRepository.findBy(
                argThat((ArgumentMatcher<Example<ProviderAccountConfig>>)
                        argument -> Objects.nonNull(argument) && !existsMerchants.contains(argument.getProbe().getMerchant())),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.empty());
        merchantConfigService.init();
        int expected = ProviderAccount.values().length - 3;
        verify(merchantConfigRepository, times(expected)).findMaxMerchantOrder();
        verify(merchantConfigRepository, times(expected)).save(any(ProviderAccountConfig.class));
    }

    @Test
    void initShouldCreateDefaultMerchantConfig() {
        when(merchantConfigRepository.findBy(
                argThat((ArgumentMatcher<Example<ProviderAccountConfig>>)
                        argument -> Objects.nonNull(argument) && ProviderAccount.ALFA_TEAM.equals(argument.getProbe().getMerchant())),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.empty());
        when(merchantConfigRepository.findBy(
                argThat((ArgumentMatcher<Example<ProviderAccountConfig>>)
                        argument -> Objects.nonNull(argument) && !ProviderAccount.ALFA_TEAM.equals(argument.getProbe().getMerchant())),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.of(ProviderAccountConfig.builder().build()));
        when(merchantConfigRepository.findMaxMerchantOrder()).thenReturn(23);
        ArgumentCaptor<ProviderAccountConfig> merchantConfigCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        merchantConfigService.init();
        verify(merchantConfigRepository).save(merchantConfigCaptor.capture());
        ProviderAccountConfig actual = merchantConfigCaptor.getValue();
        assertAll(
                () -> assertFalse(actual.getIsOn()),
                () -> assertEquals(ProviderAccount.ALFA_TEAM, actual.getMerchant()),
                () -> assertFalse(actual.getIsAutoWithdrawalOn()),
                () -> assertEquals(5000, actual.getMaxAmount()),
                () -> assertEquals(1, actual.getMinAmount()),
                () -> assertEquals(24, actual.getMerchantOrder())
        );
    }

    @Test
    void initShouldCreateDefaultMerchantConfigWithFirstOrderIfMaxOrderIsNull() {
        when(merchantConfigRepository.findBy(
                argThat((ArgumentMatcher<Example<ProviderAccountConfig>>)
                        argument -> Objects.nonNull(argument) && ProviderAccount.ALFA_TEAM.equals(argument.getProbe().getMerchant())),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.empty());
        when(merchantConfigRepository.findBy(
                argThat((ArgumentMatcher<Example<ProviderAccountConfig>>)
                        argument -> Objects.nonNull(argument) && !ProviderAccount.ALFA_TEAM.equals(argument.getProbe().getMerchant())),
                Mockito.<Function<FluentQuery.FetchableFluentQuery<ProviderAccountConfig>, Optional<ProviderAccountConfig>>>any()))
                .thenReturn(Optional.of(ProviderAccountConfig.builder().build()));
        when(merchantConfigRepository.findMaxMerchantOrder()).thenReturn(null);
        ArgumentCaptor<ProviderAccountConfig> merchantConfigCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        merchantConfigService.init();
        verify(merchantConfigRepository).save(merchantConfigCaptor.capture());
        ProviderAccountConfig actual = merchantConfigCaptor.getValue();
        assertAll(
                () -> assertEquals(1, actual.getMerchantOrder())
        );
    }

    @ValueSource(strings = {"ALFA_TEAM", "ONLY_PAYS"})
    @ParameterizedTest
    void getMerchantConfigShouldFindConfigOfPassedMerchant(ProviderAccount merchant) {
        merchantConfigService.getMerchantConfig(merchant);
        verify(merchantConfigRepository).findBy(merchantConfigExampleCaptor.capture(), any());
        assertEquals(merchant, merchantConfigExampleCaptor.getValue().getProbe().getMerchant());
    }

    @ValueSource(ints = {1, 1606, 500})
    @ParameterizedTest
    void getMerchantConfigShouldFindConfigOfPassedOrder(int order) {
        merchantConfigService.getByMerchantOrder(order);
        verify(merchantConfigRepository).findBy(merchantConfigExampleCaptor.capture(), any());
        assertEquals(order, merchantConfigExampleCaptor.getValue().getProbe().getMerchantOrder());
    }

    @ValueSource(booleans = {true, false})
    @ParameterizedTest
    void findAllByIsOnOrderByMerchantOrderShouldFindByIsOn(boolean isOn) {
        merchantConfigService.findAllByIsOnOrderByMerchantOrder(isOn);
        verify(merchantConfigRepository).findAllByIsOnOrderByMerchantOrder(isOn);
    }

    @Test
    void findAllByMerchantsAndAmountShouldReturnEmptyConfigsIfEmptyMerchants() {
        List<ProviderAccountConfig> merchantConfigs = new ArrayList<>();
        merchantConfigs.add(ProviderAccountConfig.builder().merchant(ProviderAccount.ALFA_TEAM).minAmount(100).maxAmount(10000).build());
        merchantConfigs.add(ProviderAccountConfig.builder().merchant(ProviderAccount.EVO_PAY).minAmount(5000).maxAmount(150000).build());
        when(merchantConfigRepository.findAllByIsOnOrderByMerchantOrder(any())).thenReturn(merchantConfigs);
        assertTrue(merchantConfigService.findAllByMerchantsAndAmount(new ArrayList<>(), 1).isEmpty());
    }

    @Test
    void findAllShouldReturnMatchConfigIfOneOfOneMatchToOneMethod() {
        List<ProviderAccountConfig> merchantConfigs = new ArrayList<>();
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder().merchant(ProviderAccount.ALFA_TEAM).minAmount(100).maxAmount(10000).build();
        merchantConfigs.add(merchantConfig);
        when(merchantConfigRepository.findAllByIsOnOrderByMerchantOrder(any())).thenReturn(merchantConfigs);
        List<ProviderAccount> merchants = new ArrayList<>();
        merchants.add(ProviderAccount.ALFA_TEAM);
        List<ProviderAccountConfig> actual = merchantConfigService.findAllByMerchantsAndAmount(merchants, 5500);
        assertAll(
                () -> assertEquals(1, actual.size()),
                () -> assertEquals(merchantConfig, actual.getFirst())
        );
    }

    @Test
    void findAllShouldReturnNoConfigIfOneNotMatchToOneMethod() {
        List<ProviderAccountConfig> merchantConfigs = new ArrayList<>();
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder().merchant(ProviderAccount.ALFA_TEAM).minAmount(7000).maxAmount(10000).build();
        merchantConfigs.add(merchantConfig);
        when(merchantConfigRepository.findAllByIsOnOrderByMerchantOrder(any())).thenReturn(merchantConfigs);
        List<ProviderAccount> merchants = new ArrayList<>();
        merchants.add(ProviderAccount.ALFA_TEAM);
        List<ProviderAccountConfig> actual = merchantConfigService.findAllByMerchantsAndAmount(merchants, 5500);
        assertAll(
                () -> assertEquals(0, actual.size())
        );
    }

    @CsvSource("""
            ALFA_TEAM,SBP
            EVO_PAY,CARD
            BIT_ZONE,PHONE
            """)
    @ParameterizedTest
    void findAllShouldReturnNoConfigIfNoOneOfFewMatch(ProviderAccount merchant, String method) {
        List<ProviderAccountConfig> merchantConfigs = new ArrayList<>();
        ProviderAccountConfig merchantConfig1 = ProviderAccountConfig.builder().merchant(ProviderAccount.ALFA_TEAM).minAmount(7000).maxAmount(10000).build();
        ProviderAccountConfig merchantConfig2 = ProviderAccountConfig.builder().merchant(ProviderAccount.EVO_PAY).minAmount(1000).maxAmount(2000).build();
        ProviderAccountConfig merchantConfig3 = ProviderAccountConfig.builder().merchant(ProviderAccount.BIT_ZONE).minAmount(5501).maxAmount(10000).build();
        merchantConfigs.add(merchantConfig1);
        merchantConfigs.add(merchantConfig2);
        merchantConfigs.add(merchantConfig3);
        when(merchantConfigRepository.findAllByIsOnOrderByMerchantOrder(any())).thenReturn(merchantConfigs);
        List<ProviderAccount> merchants = new ArrayList<>();
        merchants.add(merchant);
        List<ProviderAccountConfig> actual = merchantConfigService.findAllByMerchantsAndAmount(merchants, 5500);
        assertAll(
                () -> assertEquals(0, actual.size())
        );
    }

    @CsvSource("""
            SBP
            CARD
            PHONE
            """)
    @ParameterizedTest
    void findAllShouldReturnMatchConfigIfOneOfFewMatchToOneMethod(String method) {
        List<ProviderAccountConfig> merchantConfigs = new ArrayList<>();
        ProviderAccountConfig merchantConfig1 = ProviderAccountConfig.builder().merchant(ProviderAccount.ALFA_TEAM).minAmount(7000).maxAmount(10000).build();
        ProviderAccountConfig merchantConfig2 = ProviderAccountConfig.builder().merchant(ProviderAccount.EVO_PAY).minAmount(1000).maxAmount(2000).build();
        ProviderAccountConfig merchantConfig3 = ProviderAccountConfig.builder().merchant(ProviderAccount.BIT_ZONE).minAmount(5501).maxAmount(10000).build();
        merchantConfigs.add(merchantConfig1);
        merchantConfigs.add(merchantConfig2);
        merchantConfigs.add(merchantConfig3);
        when(merchantConfigRepository.findAllByIsOnOrderByMerchantOrder(any())).thenReturn(merchantConfigs);
        List<ProviderAccount> merchants = new ArrayList<>();
        merchants.add(ProviderAccount.BIT_ZONE);
        List<ProviderAccountConfig> actual = merchantConfigService.findAllByMerchantsAndAmount(merchants, 5501);
        assertAll(
                () -> assertEquals(1, actual.size()),
                () -> assertEquals(merchantConfig3, actual.getFirst())
        );
    }

    @CsvSource("""
            SBP
            CARD
            PHONE
            """)
    @ParameterizedTest
    void findAllShouldReturnMatchConfigIfFewMatchToFewMethods(String method) {
        List<ProviderAccountConfig> merchantConfigs = new ArrayList<>();
        ProviderAccountConfig merchantConfig1 = ProviderAccountConfig.builder().merchant(ProviderAccount.ALFA_TEAM).minAmount(1000).maxAmount(10000).build();
        ProviderAccountConfig merchantConfig2 = ProviderAccountConfig.builder().merchant(ProviderAccount.EVO_PAY).minAmount(1000).maxAmount(2000).build();
        ProviderAccountConfig merchantConfig3 = ProviderAccountConfig.builder().merchant(ProviderAccount.BIT_ZONE).minAmount(400).maxAmount(10000).build();
        ProviderAccountConfig merchantConfig4 = ProviderAccountConfig.builder().merchant(ProviderAccount.SETTLE_X).minAmount(500).maxAmount(10000).build();
        ProviderAccountConfig merchantConfig5 = ProviderAccountConfig.builder().merchant(ProviderAccount.ONLY_PAYS).minAmount(1).maxAmount(10000).build();
        merchantConfigs.add(merchantConfig1);
        merchantConfigs.add(merchantConfig2);
        merchantConfigs.add(merchantConfig3);
        merchantConfigs.add(merchantConfig4);
        merchantConfigs.add(merchantConfig5);
        when(merchantConfigRepository.findAllByIsOnOrderByMerchantOrder(any())).thenReturn(merchantConfigs);
        List<ProviderAccount> merchants = new ArrayList<>();
        merchants.add(ProviderAccount.ALFA_TEAM);
        merchants.add(ProviderAccount.BIT_ZONE);
        merchants.add(ProviderAccount.SETTLE_X);
        List<ProviderAccountConfig> actual = merchantConfigService.findAllByMerchantsAndAmount(merchants, 1500);
        assertAll(
                () -> assertEquals(3, actual.size()),
                () -> assertEquals(merchantConfig1, actual.getFirst()),
                () -> assertEquals(merchantConfig3, actual.get(1)),
                () -> assertEquals(merchantConfig4, actual.get(2))
        );
    }

    @Test
    void deleteShouldCallDelete() {
        ProviderAccountConfig merchantConfig = new ProviderAccountConfig();
        merchantConfig.setMerchant(ProviderAccount.ALFA_TEAM);
        merchantConfig.setId(505L);
        merchantConfigService.delete(merchantConfig);
        verify(merchantConfigRepository).delete(merchantConfig);
    }

    @Test
    void changeOrderShouldLowerOrderFrom1To2() {
        ProviderAccountConfig changeOrderMerchantConfig = ProviderAccountConfig.builder()
                .merchant(ProviderAccount.ALFA_TEAM)
                .merchantOrder(1)
                .build();

        ProviderAccountConfig previousMerchantConfig = ProviderAccountConfig.builder()
                .merchant(ProviderAccount.EVO_PAY)
                .merchantOrder(2)
                .build();

        Example<ProviderAccountConfig> merchantExample = Example.of(
                ProviderAccountConfig.builder().merchant(ProviderAccount.ALFA_TEAM).build()
        );
        Example<ProviderAccountConfig> orderExample = Example.of(
                ProviderAccountConfig.builder().merchant(ProviderAccount.EVO_PAY).build()
        );
        when(merchantConfigRepository.findBy(eq(merchantExample), any())).thenReturn(Optional.of(changeOrderMerchantConfig));
        when(merchantConfigRepository.findBy(eq(orderExample), any())).thenReturn(Optional.of(previousMerchantConfig));

        merchantConfigService.changeOrder(ProviderAccount.ALFA_TEAM, ProviderAccount.EVO_PAY);

        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        verify(merchantConfigRepository, times(4)).saveAndFlush(configCaptor.capture());
        assertAll(
                () -> assertEquals(ProviderAccount.ALFA_TEAM, configCaptor.getAllValues().getFirst().getMerchant()),
                () -> assertEquals(2, configCaptor.getAllValues().getFirst().getMerchantOrder()),
                () -> assertEquals(ProviderAccount.EVO_PAY, configCaptor.getAllValues().get(1).getMerchant()),
                () -> assertEquals(1, configCaptor.getAllValues().get(1).getMerchantOrder())
        );
    }

    @Test
    void changeOrderShouldUpOrderFrom1To2() {
        ProviderAccountConfig changeOrderMerchantConfig = ProviderAccountConfig.builder()
                .merchant(ProviderAccount.ALFA_TEAM)
                .merchantOrder(4)
                .build();

        ProviderAccountConfig previousMerchantConfig = ProviderAccountConfig.builder()
                .merchant(ProviderAccount.EVO_PAY)
                .merchantOrder(3)
                .build();

        Example<ProviderAccountConfig> merchantExample = Example.of(
                ProviderAccountConfig.builder().merchant(ProviderAccount.ALFA_TEAM).build()
        );
        Example<ProviderAccountConfig> orderExample = Example.of(
                ProviderAccountConfig.builder().merchant(ProviderAccount.EVO_PAY).build()
        );
        when(merchantConfigRepository.findBy(eq(merchantExample), any())).thenReturn(Optional.of(changeOrderMerchantConfig));
        when(merchantConfigRepository.findBy(eq(orderExample), any())).thenReturn(Optional.of(previousMerchantConfig));

        merchantConfigService.changeOrder(ProviderAccount.ALFA_TEAM, ProviderAccount.EVO_PAY);

        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        verify(merchantConfigRepository, times(4)).saveAndFlush(configCaptor.capture());
        assertAll(
                () -> assertEquals(ProviderAccount.ALFA_TEAM, configCaptor.getAllValues().getFirst().getMerchant()),
                () -> assertEquals(3, configCaptor.getAllValues().getFirst().getMerchantOrder()),
                () -> assertEquals(ProviderAccount.EVO_PAY, configCaptor.getAllValues().get(1).getMerchant()),
                () -> assertEquals(4, configCaptor.getAllValues().get(1).getMerchantOrder())
        );
    }

    @Test
    void saveShouldCallSave() {
        ProviderAccountConfig merchantConfig = new ProviderAccountConfig();
        merchantConfig.setMerchant(ProviderAccount.ALFA_TEAM);
        merchantConfig.setId(505L);
        merchantConfigService.save(merchantConfig);
        verify(merchantConfigRepository).save(merchantConfig);
    }

    @Test
    void updateShouldThrowMerchantConfigNotFoundExceptionIfMerchantConfigNotFound() {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder dto = UpdateProviderAccountConfigDTO.builder();
        dto.id(123L);
        when(merchantConfigRepository.findById(123L)).thenReturn(Optional.empty());
        assertThrows(ProviderAccountConfigNotFoundException.class, () -> merchantConfigService.update(dto.build()));
    }

    @ValueSource(booleans = {true, false})
    @ParameterizedTest
    void updateShouldUpdateOnlyIsOnIfOnlyIsOnPassed(Boolean isOn) {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder dto = UpdateProviderAccountConfigDTO.builder();
        dto.id(123L);
        dto.isOn(isOn);
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder().id(123L).merchant(ProviderAccount.ALFA_TEAM).build();
        when(merchantConfigRepository.findById(123L)).thenReturn(Optional.of(merchantConfig));
        merchantConfigService.update(dto.build());
        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        verify(merchantConfigRepository).save(configCaptor.capture());
        ProviderAccountConfig actual = configCaptor.getValue();
        assertAll(
                () -> assertEquals(123L, actual.getId()),
                () -> assertEquals(isOn, actual.getIsOn()),
                () -> assertNull(actual.getIsAutoWithdrawalOn()),
                () -> assertNull(actual.getSuccessStatuses()),
                () -> assertNull(actual.getMaxAmount()),
                () -> assertNull(actual.getMinAmount()),
                () -> assertNull(actual.getGroupChatId())
        );
    }


    @ValueSource(booleans = {true, false})
    @ParameterizedTest
    void updateShouldUpdateOnlyIsAutoWithdrawalOnIfOnlyIsAutoWithdrawalOnPassed(Boolean isAutoWithdrawalOn) {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder dto = UpdateProviderAccountConfigDTO.builder();
        dto.id(123L);
        dto.isAutoWithdrawalOn(isAutoWithdrawalOn);
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder().id(123L).merchant(ProviderAccount.ALFA_TEAM).build();
        when(merchantConfigRepository.findById(123L)).thenReturn(Optional.of(merchantConfig));
        merchantConfigService.update(dto.build());
        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        verify(merchantConfigRepository).save(configCaptor.capture());
        ProviderAccountConfig actual = configCaptor.getValue();
        assertAll(
                () -> assertEquals(123L, actual.getId()),
                () -> assertEquals(isAutoWithdrawalOn, actual.getIsAutoWithdrawalOn()),
                () -> assertNull(actual.getIsOn()),
                () -> assertNull(actual.getSuccessStatuses()),
                () -> assertNull(actual.getMaxAmount()),
                () -> assertNull(actual.getMinAmount()),
                () -> assertNull(actual.getGroupChatId())
        );
    }

    @ValueSource(ints = {1000, 2500})
    @ParameterizedTest
    void updateShouldUpdateOnlyMaxAmountIfOnlyIsMaxAmountPassed(Integer maxAmount) {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder dto = UpdateProviderAccountConfigDTO.builder();
        dto.id(123L);
        dto.maxAmount(maxAmount);
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder().id(123L).merchant(ProviderAccount.ALFA_TEAM).build();
        when(merchantConfigRepository.findById(123L)).thenReturn(Optional.of(merchantConfig));
        merchantConfigService.update(dto.build());
        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        verify(merchantConfigRepository).save(configCaptor.capture());
        ProviderAccountConfig actual = configCaptor.getValue();
        assertAll(
                () -> assertEquals(123L, actual.getId()),
                () -> assertEquals(maxAmount, actual.getMaxAmount()),
                () -> assertNull(actual.getIsOn()),
                () -> assertNull(actual.getSuccessStatuses()),
                () -> assertNull(actual.getIsAutoWithdrawalOn()),
                () -> assertNull(actual.getMinAmount()),
                () -> assertNull(actual.getGroupChatId())
        );
    }

    @ValueSource(ints = {1000, 2500})
    @ParameterizedTest
    void updateShouldUpdateOnlyMinAmountIfOnlyIsMinAmountPassed(Integer minAmount) {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder dto = UpdateProviderAccountConfigDTO.builder();
        dto.id(123L);
        dto.minAmount(minAmount);
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder().id(123L).merchant(ProviderAccount.ALFA_TEAM).build();
        when(merchantConfigRepository.findById(123L)).thenReturn(Optional.of(merchantConfig));
        merchantConfigService.update(dto.build());
        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        verify(merchantConfigRepository).save(configCaptor.capture());
        ProviderAccountConfig actual = configCaptor.getValue();
        assertAll(
                () -> assertEquals(123L, actual.getId()),
                () -> assertEquals(minAmount, actual.getMinAmount()),
                () -> assertNull(actual.getIsOn()),
                () -> assertNull(actual.getSuccessStatuses()),
                () -> assertNull(actual.getIsAutoWithdrawalOn()),
                () -> assertNull(actual.getMaxAmount()),
                () -> assertNull(actual.getGroupChatId())
        );
    }

    @ValueSource(longs = {1245126626L, 23562646346L})
    @ParameterizedTest
    void updateShouldUpdateOnlyGroupChatIdIfOnlyIsGroupChatIdPassed(Long groupChatId) {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder dto = UpdateProviderAccountConfigDTO.builder();
        dto.id(123L);
        dto.groupChatId(groupChatId);
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder().id(123L).merchant(ProviderAccount.ALFA_TEAM).build();
        when(merchantConfigRepository.findById(123L)).thenReturn(Optional.of(merchantConfig));
        merchantConfigService.update(dto.build());
        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        verify(merchantConfigRepository).save(configCaptor.capture());
        ProviderAccountConfig actual = configCaptor.getValue();
        assertAll(
                () -> assertEquals(123L, actual.getId()),
                () -> assertEquals(groupChatId, actual.getGroupChatId()),
                () -> assertNull(actual.getIsOn()),
                () -> assertNull(actual.getSuccessStatuses()),
                () -> assertNull(actual.getIsAutoWithdrawalOn()),
                () -> assertNull(actual.getMaxAmount()),
                () -> assertNull(actual.getMinAmount())
        );
    }

    @Test
    void updateShouldUpdateOnlySuccessStatusesIfOnlyIsSuccessStatusesPassed() {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder dto = UpdateProviderAccountConfigDTO.builder();
        dto.id(123L);
        List<String> successStatuses = new ArrayList<>();
        successStatuses.add("SUCCESS");
        successStatuses.add("COMPLETED");
        dto.successStatuses(successStatuses);
        List<ProviderSuccessStatus> merchantSuccessStatuses = new ArrayList<>();
        merchantSuccessStatuses.add(ProviderSuccessStatus.builder().status("ANOTHER_SUCCESS").build());
        merchantSuccessStatuses.add(ProviderSuccessStatus.builder().status("ANOTHER_SUCCESS2").build());
        merchantSuccessStatuses.add(ProviderSuccessStatus.builder().status("ANOTHER_COMPLETED").build());
        merchantSuccessStatuses.add(ProviderSuccessStatus.builder().status("ANOTHER_COMPLETED2").build());
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder()
                .id(123L)
                .merchant(ProviderAccount.ALFA_TEAM)
                .successStatuses(merchantSuccessStatuses)
                .build();
        when(merchantConfigRepository.findById(123L)).thenReturn(Optional.of(merchantConfig));
        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        when(merchantSuccessStatusRepository.save(argThat(status -> Objects.nonNull(status) && status.getStatus().equals("SUCCESS"))))
                .thenReturn(ProviderSuccessStatus.builder().status("SUCCESS").build());
        when(merchantSuccessStatusRepository.save(argThat(status -> Objects.nonNull(status) && status.getStatus().equals("COMPLETED"))))
                .thenReturn(ProviderSuccessStatus.builder().status("COMPLETED").build());
        merchantConfigService.update(dto.build());
        verify(merchantSuccessStatusRepository).deleteAll(merchantSuccessStatuses);
        verify(merchantSuccessStatusRepository, times(2)).save(any(ProviderSuccessStatus.class));
        verify(merchantConfigRepository).save(configCaptor.capture());
        ProviderAccountConfig actual = configCaptor.getValue();
        assertNotNull(actual.getSuccessStatuses());
        assertEquals(2, actual.getSuccessStatuses().size());
        assertEquals("SUCCESS", actual.getSuccessStatuses().getFirst().getStatus());
        assertEquals("COMPLETED", actual.getSuccessStatuses().get(1).getStatus());
        assertAll(
                () -> assertEquals(123L, actual.getId()),
                () -> assertNull(actual.getIsOn()),
                () -> assertNull(actual.getIsAutoWithdrawalOn()),
                () -> assertNull(actual.getMaxAmount()),
                () -> assertNull(actual.getMinAmount()),
                () -> assertNull(actual.getGroupChatId())
        );
    }

    @Test
    void updateShouldUpdateOnlyAutoConfirmConfigsIfOnlyIsAutoConfirmConfigsPassed() {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder dto = UpdateProviderAccountConfigDTO.builder();
        dto.id(123L);
        List<AutoConfirmConfigDTO> dtoConfirmConfigs = new ArrayList<>();
        dtoConfirmConfigs.add(AutoConfirmConfigDTO.builder()
                .autoConfirmType(AutoConfirmType.AUTO_WITHDRAWAL)
                .cryptoCurrency(CryptoCurrency.BITCOIN)
                .deliveryType(DeliveryType.STANDARD)
                .build());
        dtoConfirmConfigs.add(AutoConfirmConfigDTO.builder()
                .autoConfirmType(AutoConfirmType.ADD_TO_POOL)
                .cryptoCurrency(CryptoCurrency.LITECOIN)
                .deliveryType(DeliveryType.VIP)
                .build());
        dto.confirmConfigs(dtoConfirmConfigs);
        List<AutoConfirmConfig> confirmConfigs = new ArrayList<>();
        confirmConfigs.add(AutoConfirmConfig.builder()
                .id(15523L)
                .autoConfirmType(AutoConfirmType.AUTO_WITHDRAWAL)
                .cryptoCurrency(CryptoCurrency.BITCOIN)
                .deliveryType(DeliveryType.STANDARD)
                .build());
        confirmConfigs.add(AutoConfirmConfig.builder()
                .id(15623L)
                .autoConfirmType(AutoConfirmType.AUTO_WITHDRAWAL)
                .cryptoCurrency(CryptoCurrency.BITCOIN)
                .deliveryType(DeliveryType.STANDARD)
                .build());
        confirmConfigs.add(AutoConfirmConfig.builder()
                .id(15624L)
                .autoConfirmType(AutoConfirmType.ADD_TO_POOL)
                .cryptoCurrency(CryptoCurrency.LITECOIN)
                .deliveryType(DeliveryType.VIP)
                .build());
        confirmConfigs.add(AutoConfirmConfig.builder()
                .id(15630L)
                .autoConfirmType(AutoConfirmType.AUTO_WITHDRAWAL)
                .cryptoCurrency(CryptoCurrency.LITECOIN)
                .deliveryType(DeliveryType.STANDARD)
                .build());
        ProviderAccountConfig merchantConfig = ProviderAccountConfig.builder()
                .id(123L)
                .merchant(ProviderAccount.ALFA_TEAM)
                .confirmConfigs(confirmConfigs)
                .build();
        when(merchantConfigRepository.findById(123L)).thenReturn(Optional.of(merchantConfig));
        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        when(autoConfirmConfigRepository.save(argThat(config -> Objects.nonNull(config)
                && config.getAutoConfirmType().equals(AutoConfirmType.AUTO_WITHDRAWAL)
                && config.getCryptoCurrency().equals(CryptoCurrency.BITCOIN)
                && config.getDeliveryType().equals(DeliveryType.STANDARD))))
                .thenReturn(AutoConfirmConfig.builder()
                        .autoConfirmType(AutoConfirmType.AUTO_WITHDRAWAL)
                        .cryptoCurrency(CryptoCurrency.BITCOIN)
                        .deliveryType(DeliveryType.STANDARD)
                        .build());
        when(autoConfirmConfigRepository.save(argThat(config -> Objects.nonNull(config)
                && config.getAutoConfirmType().equals(AutoConfirmType.ADD_TO_POOL)
                && config.getCryptoCurrency().equals(CryptoCurrency.LITECOIN)
                && config.getDeliveryType().equals(DeliveryType.VIP))))
                .thenReturn(AutoConfirmConfig.builder()
                        .autoConfirmType(AutoConfirmType.ADD_TO_POOL)
                        .cryptoCurrency(CryptoCurrency.LITECOIN)
                        .deliveryType(DeliveryType.VIP)
                        .build());
        merchantConfigService.update(dto.build());
        verify(autoConfirmConfigRepository).deleteAll(confirmConfigs);
        verify(autoConfirmConfigRepository, times(2)).save(any(AutoConfirmConfig.class));
        verify(merchantConfigRepository).save(configCaptor.capture());
        ProviderAccountConfig actual = configCaptor.getValue();
        assertNotNull(actual.getConfirmConfigs());
        assertEquals(2, actual.getConfirmConfigs().size());
        assertAll(
                () -> assertEquals(dtoConfirmConfigs.getFirst().autoConfirmType(),
                        actual.getConfirmConfigs().getFirst().getAutoConfirmType()),
                () -> assertEquals(dtoConfirmConfigs.getFirst().deliveryType(),
                        actual.getConfirmConfigs().getFirst().getDeliveryType()),
                () -> assertEquals(dtoConfirmConfigs.getFirst().cryptoCurrency(),
                        actual.getConfirmConfigs().getFirst().getCryptoCurrency()),
                () -> assertEquals(dtoConfirmConfigs.get(1).autoConfirmType(),
                        actual.getConfirmConfigs().get(1).getAutoConfirmType()),
                () -> assertEquals(dtoConfirmConfigs.get(1).deliveryType(),
                        actual.getConfirmConfigs().get(1).getDeliveryType()),
                () -> assertEquals(dtoConfirmConfigs.get(1).cryptoCurrency(),
                        actual.getConfirmConfigs().get(1).getCryptoCurrency()),
                () -> assertEquals(123L, actual.getId()),
                () -> assertNull(actual.getIsOn()),
                () -> assertNull(actual.getIsAutoWithdrawalOn()),
                () -> assertNull(actual.getMaxAmount()),
                () -> assertNull(actual.getMinAmount()),
                () -> assertNull(actual.getGroupChatId())
        );
    }

    @ValueSource(strings = {"isOn", "successStatuses", "maxAmount"})
    @ParameterizedTest
    void deleteFieldShouldThrowBadRequestIfFieldNotSupported(String field) {
        when(merchantConfigRepository.findById(1L)).thenReturn(Optional.of(ProviderAccountConfig.builder().build()));
        assertThrows(BadRequestException.class, () -> merchantConfigService.deleteField(1L, field));
    }

    @Test
    void deleteFieldShouldSetGroupChatToNull() {
        when(merchantConfigRepository.findById(1L)).thenReturn(Optional.of(ProviderAccountConfig.builder().groupChatId(123L).build()));
        ArgumentCaptor<ProviderAccountConfig> configCaptor = ArgumentCaptor.forClass(ProviderAccountConfig.class);
        merchantConfigService.deleteField(1L, "groupChatId");
        verify(merchantConfigRepository).save(configCaptor.capture());
        assertNull(configCaptor.getValue().getGroupChatId());
    }

    @Test
    void deleteAllByMerchantNotExistShouldClearJoinTablesBeforeDeletingConfigs() {
        merchantConfigService.deleteAllByMerchantNotExist();

        InOrder inOrder = inOrder(merchantConfigRepository);
        inOrder.verify(merchantConfigRepository).deleteSuccessStatusLinksByMerchantNotIn(anyList());
        inOrder.verify(merchantConfigRepository).deleteConfirmConfigLinksByMerchantNotIn(anyList());
        inOrder.verify(merchantConfigRepository).deleteAllByMerchantNotIn(anyList());
    }
}