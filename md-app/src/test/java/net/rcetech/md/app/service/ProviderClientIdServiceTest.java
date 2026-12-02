package net.rcetech.md.app.service;

import net.rcetech.md.domain.entity.ProviderClientId;
import net.rcetech.md.domain.entity.ProviderClientIdId;
import net.rcetech.md.domain.repository.ProviderClientIdRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProviderClientIdServiceTest {

    @Mock
    private ProviderClientIdRepository repository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private ProviderClientIdService service;

    private static String legacyTable(ProviderAccount merchant) {
        return merchant == ProviderAccount.SMACK_PAY ? "smack_pay_client_id" : "can_pay_client_id";
    }

    private static ProviderClientId clientId(ProviderAccount merchant, String clientId, String userId) {
        return ProviderClientId.builder()
                .id(new ProviderClientIdId(clientId, merchant))
                .userId(userId)
                .build();
    }

    /** Заглушка транзакционного шаблона: колбэк выполняется сразу, как в реальной транзакции. */
    private void stubTransactionTemplate() {
        when(transactionTemplate.execute(any())).thenAnswer(invocation ->
                ((TransactionCallback<Optional<String>>) invocation.getArgument(0)).doInTransaction(null));
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void findOrAssignShouldReturnExistingClientId(ProviderAccount merchant) {
        when(repository.findByIdMerchantAndUserId(merchant, "u1"))
                .thenReturn(Optional.of(clientId(merchant, "c1", "u1")));

        assertEquals(Optional.of("c1"), service.findOrAssign(merchant, "u1"));
        verify(repository, never()).claim(any(), anyString(), anyString());
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void findOrAssignShouldClaimFreeRowAndOccupyItInLegacyTable(ProviderAccount merchant) {
        stubTransactionTemplate();
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty());
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1"))).thenReturn(List.of());
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant))
                .thenReturn(Optional.of(clientId(merchant, "c1", null)));
        when(repository.claim(merchant, "c1", "u1")).thenReturn(1);
        when(jdbcTemplate.update(anyString(), eq("u1"), eq("c1"))).thenReturn(1);

        assertEquals(Optional.of("c1"), service.findOrAssign(merchant, "u1"));
        verify(jdbcTemplate).update(startsWith("update " + legacyTable(merchant)), eq("u1"), eq("c1"));
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void findOrAssignShouldRetryNextFreeRowWhenClaimLost(ProviderAccount merchant) {
        stubTransactionTemplate();
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty());
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1"))).thenReturn(List.of());
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant))
                .thenReturn(Optional.of(clientId(merchant, "c1", null)),
                        Optional.of(clientId(merchant, "c2", null)));
        when(repository.claim(merchant, "c1", "u1")).thenReturn(0);
        when(repository.claim(merchant, "c2", "u1")).thenReturn(1);
        when(jdbcTemplate.update(anyString(), eq("u1"), eq("c2"))).thenReturn(1);

        assertEquals(Optional.of("c2"), service.findOrAssign(merchant, "u1"));
        verify(jdbcTemplate, never()).update(anyString(), eq("u1"), eq("c1"));
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void findOrAssignShouldReturnEmptyWhenNoFreeRows(ProviderAccount merchant) {
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty());
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1"))).thenReturn(List.of());
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant)).thenReturn(Optional.empty());

        assertEquals(Optional.empty(), service.findOrAssign(merchant, "u1"));
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void findOrAssignShouldReturnRowAssignedByAnotherInstance(ProviderAccount merchant) {
        stubTransactionTemplate();
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty(),
                Optional.of(clientId(merchant, "c1", "u1")));
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1"))).thenReturn(List.of());
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant))
                .thenReturn(Optional.of(clientId(merchant, "c2", null)));
        when(repository.claim(merchant, "c2", "u1")).thenThrow(new DuplicateKeyException("u1 уже записан"));

        assertEquals(Optional.of("c1"), service.findOrAssign(merchant, "u1"));
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void rowClaimedByOldInstanceAfterCopyShouldBeSkippedAndMirrored(ProviderAccount merchant) {
        stubTransactionTemplate();
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty());
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1"))).thenReturn(List.of());
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant))
                .thenReturn(Optional.of(clientId(merchant, "c1", null)),
                        Optional.of(clientId(merchant, "c2", null)));
        when(repository.claim(merchant, "c1", "u1")).thenReturn(1);
        // строку c1 успел занять старый инстанс уже после копирования V5
        when(jdbcTemplate.update(anyString(), eq("u1"), eq("c1"))).thenReturn(0);
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("c1")))
                .thenReturn(List.of("uOld"));
        when(repository.assignUser(merchant, "c1", "uOld")).thenReturn(1);
        when(repository.claim(merchant, "c2", "u1")).thenReturn(1);
        when(jdbcTemplate.update(anyString(), eq("u1"), eq("c2"))).thenReturn(1);

        assertEquals(Optional.of("c2"), service.findOrAssign(merchant, "u1"));
        verify(repository).assignUser(merchant, "c1", "uOld");
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void legacyRowAssignedToSameUserShouldBeClaimed(ProviderAccount merchant) {
        stubTransactionTemplate();
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty());
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1"))).thenReturn(List.of());
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant))
                .thenReturn(Optional.of(clientId(merchant, "c1", null)));
        when(repository.claim(merchant, "c1", "u1")).thenReturn(1);
        when(jdbcTemplate.update(anyString(), eq("u1"), eq("c1"))).thenReturn(0);
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("c1"))).thenReturn(List.of("u1"));

        assertEquals(Optional.of("c1"), service.findOrAssign(merchant, "u1"));
        verify(repository, never()).assignUser(any(), anyString(), anyString());
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void legacyRowAbsentShouldKeepClaimValid(ProviderAccount merchant) {
        stubTransactionTemplate();
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty());
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1"))).thenReturn(List.of());
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant))
                .thenReturn(Optional.of(clientId(merchant, "c1", null)));
        when(repository.claim(merchant, "c1", "u1")).thenReturn(1);
        when(jdbcTemplate.update(anyString(), eq("u1"), eq("c1"))).thenReturn(0);
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("c1"))).thenReturn(List.of());

        assertEquals(Optional.of("c1"), service.findOrAssign(merchant, "u1"));
    }

    @Test
    void claimForMerchantWithoutLegacyTableShouldSkipCoordination() {
        stubTransactionTemplate();
        when(repository.findByIdMerchantAndUserId(ProviderAccount.EXTASY_PAY, "u1")).thenReturn(Optional.empty());
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(ProviderAccount.EXTASY_PAY))
                .thenReturn(Optional.of(clientId(ProviderAccount.EXTASY_PAY, "c1", null)));
        when(repository.claim(ProviderAccount.EXTASY_PAY, "c1", "u1")).thenReturn(1);

        assertEquals(Optional.of("c1"), service.findOrAssign(ProviderAccount.EXTASY_PAY, "u1"));
        verifyNoInteractions(jdbcTemplate);
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void userFirstBoundByOldInstanceShouldAdoptSameRow(ProviderAccount merchant) {
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty());
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1"))).thenReturn(List.of("c5"));
        when(repository.claim(merchant, "c5", "u1")).thenReturn(1);

        assertEquals(Optional.of("c5"), service.findOrAssign(merchant, "u1"));
        verify(repository, never())
                .findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(any());
    }

    @ParameterizedTest
    @EnumSource(value = ProviderAccount.class, names = {"SMACK_PAY", "CANPAY"})
    void duplicateKeyFromLegacyClaimShouldFallBackToAdopt(ProviderAccount merchant) {
        stubTransactionTemplate();
        when(repository.findByIdMerchantAndUserId(merchant, "u1")).thenReturn(Optional.empty());
        // после отката гонки adopt находит строку пользователя в legacy-таблице
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("u1")))
                .thenReturn(List.of(), List.of("c5"));
        when(repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant))
                .thenReturn(Optional.of(clientId(merchant, "c1", null)));
        when(repository.claim(merchant, "c1", "u1")).thenThrow(new DuplicateKeyException("u1 уже в legacy"));
        when(repository.claim(merchant, "c5", "u1")).thenReturn(1);

        assertEquals(Optional.of("c5"), service.findOrAssign(merchant, "u1"));
        verify(repository, times(1)).findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant);
    }

    @Test
    void findOrAssignShouldReturnEmptyForNullUserId() {
        assertEquals(Optional.empty(), service.findOrAssign(ProviderAccount.CANPAY, null));
        assertEquals(Optional.empty(), service.findOrAssign(ProviderAccount.SMACK_PAY, null));
    }
}
