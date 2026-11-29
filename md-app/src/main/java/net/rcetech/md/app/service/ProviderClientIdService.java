package net.rcetech.md.app.service;

import lombok.extern.slf4j.Slf4j;
import net.rcetech.md.domain.entity.ProviderClientId;
import net.rcetech.md.domain.repository.ProviderClientIdRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Соответствия наш id (OrderCreationRequest.userId) -> client_id мерчанта,
 * единая таблица merchant_client_id (md-domain), разбиение по merchant.
 * Строка ищется по user_id, если её нет — под пользователя занимается свободная строка.
 * Устойчиво к одновременной работе нескольких инстансов: claim построчный атомарный,
 * при потере гонки берётся следующая свободная строка или строка, назначенная параллельно.
 *
 * <p>Переходный период, пока живы старые таблицы занятости (smack_pay_client_id,
 * can_pay_client_id): на проде выкат идёт через docker rollout — старый и новый
 * инстансы работают параллельно, старый пишет в старые таблицы, новый — в
 * merchant_client_id. V5 копирует строки один раз на старте нового инстанса,
 * поэтому client_id, занятый старым инстансом уже после копирования, выглядел бы в
 * merchant_client_id свободным и мог бы достаться второму пользователю. Поэтому
 * claim нового инстанса координируется через старую таблицу: строка занимается
 * и там, в одной транзакции со строкой merchant_client_id (update ... where
 * user_id is null по legacy-строке — тот же мьютекс, что использует старый код).
 * Строка, занятая старым инстансом после копирования, синхронизируется в
 * merchant_client_id и пропускается, а пользователь, впервые занявший строку на
 * старом инстансе, получает её же на новом (adoptLegacyBinding), а не вторую.
 * При удалении legacy-таблиц (следующая миграция) предварительно синхронизировать
 * занятые строки в merchant_client_id и убрать LEGACY_TABLES с координацией.
 */
@Service
@Slf4j
public class ProviderClientIdService {

    /** Старые таблицы занятости client_id: удаляются миграцией после стабилизации на проде. */
    private static final Map<ProviderAccount, String> LEGACY_TABLES = Map.of(
            ProviderAccount.SMACK_PAY, "smack_pay_client_id",
            ProviderAccount.CANPAY, "can_pay_client_id");

    /** Верхняя граница попыток занятия строки: защита от бесконечного цикла при аномалиях изоляции. */
    private static final int MAX_CLAIM_ATTEMPTS = 10;

    private final ProviderClientIdRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public ProviderClientIdService(ProviderClientIdRepository repository,
                                   JdbcTemplate jdbcTemplate,
                                   TransactionTemplate transactionTemplate) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
    }

    public Optional<String> findOrAssign(ProviderAccount merchant, String userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return repository.findByIdMerchantAndUserId(merchant, userId)
                .map(row -> row.getId().getClientId())
                .or(() -> adoptLegacyBinding(merchant, userId))
                .or(() -> claimFreeRow(merchant, userId));
    }

    /**
     * Пользователь впервые занял строку на старом инстансе во время rollout:
     * binding есть в старой таблице, а merchant_client_id о нём ещё не знает.
     * Занимаем ту же строку, чтобы у пользователя не появилось второе client_id.
     */
    private Optional<String> adoptLegacyBinding(ProviderAccount merchant, String userId) {
        String legacyTable = LEGACY_TABLES.get(merchant);
        if (legacyTable == null) {
            return Optional.empty();
        }
        List<String> legacyClientIds = jdbcTemplate.queryForList(
                "select client_id from " + legacyTable + " where user_id = ?", String.class, userId);
        if (legacyClientIds.isEmpty()) {
            return Optional.empty();
        }
        String clientId = legacyClientIds.get(0);
        if (repository.claim(merchant, clientId, userId) > 0) {
            return Optional.of(clientId);
        }
        // строку успел занять другой инстанс — обычный claim разберётся
        log.warn("Binding userId {} из {} (client_id {}) не перенесён в merchant_client_id: строка занята",
                userId, legacyTable, clientId);
        return Optional.empty();
    }

    private Optional<String> claimFreeRow(ProviderAccount merchant, String userId) {
        for (int attempt = 1; attempt <= MAX_CLAIM_ATTEMPTS; attempt++) {
            Optional<ProviderClientId> free =
                    repository.findFirstByIdMerchantAndUserIdIsNullOrderByIdClientIdAsc(merchant);
            if (free.isEmpty()) {
                log.warn("Для userId {} в merchant_client_id ({}) не осталось свободных строк",
                        userId, merchant);
                return Optional.empty();
            }
            String clientId = free.get().getId().getClientId();
            try {
                Optional<String> claimed = transactionTemplate.execute(status ->
                        claimRow(merchant, userId, clientId));
                if (claimed.isPresent()) {
                    return claimed;
                }
            } catch (DuplicateKeyException e) {
                // пользователя уже записал параллельный инстанс в merchant_client_id,
                // либо он занял другую строку в legacy-таблице (гонка со старым инстансом)
                return repository.findByIdMerchantAndUserId(merchant, userId)
                        .map(row -> row.getId().getClientId())
                        .or(() -> adoptLegacyBinding(merchant, userId));
            }
        }
        log.error("Не удалось занять строку client_id для userId {} ({}) за {} попыток",
                userId, merchant, MAX_CLAIM_ATTEMPTS);
        return Optional.empty();
    }

    /**
     * Один claim — одна транзакция: строки merchant_client_id и legacy-таблицы
     * блокируются и занимаются вместе, поэтому гонку с параллельным старым
     * инстансом (его claim — update ... where user_id is null по legacy-строке)
     * выигрывает ровно один.
     */
    private Optional<String> claimRow(ProviderAccount merchant, String userId, String clientId) {
        if (repository.claim(merchant, clientId, userId) == 0) {
            return Optional.empty();
        }
        String legacyTable = LEGACY_TABLES.get(merchant);
        if (legacyTable == null) {
            return Optional.of(clientId);
        }
        if (jdbcTemplate.update("update " + legacyTable
                + " set user_id = ? where client_id = ? and user_id is null", userId, clientId) > 0) {
            return Optional.of(clientId);
        }
        // Строки в legacy нет (client_id добавлен после V5 напрямую) — claim валиден.
        // Иначе строку занял старый инстанс уже после копирования V5 — смотрим, кто там.
        List<String> legacyUsers = jdbcTemplate.queryForList(
                "select user_id from " + legacyTable + " where client_id = ? for update",
                String.class, clientId);
        if (legacyUsers.isEmpty() || legacyUsers.get(0) == null) {
            return Optional.of(clientId);
        }
        if (legacyUsers.get(0).equals(userId)) {
            return Optional.of(clientId);
        }
        // строка принадлежит пользователю старого инстанса — синхронизируем её
        // реального владельца в merchant_client_id и берём следующую свободную
        repository.assignUser(merchant, clientId, legacyUsers.get(0));
        return Optional.empty();
    }
}
