package net.rcetech.md.app.service;

import net.rcetech.md.app.AbstractMySqlTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Координация claim'а client_id с legacy-таблицами на время параллельной работы
 * старого инстанса на проде (docker rollout): см. ProviderClientIdService.
 */
class ProviderClientIdServiceIntegrationTest extends AbstractMySqlTest {

    @Autowired
    private ProviderClientIdService service;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void insertRows() {
        insertMerchantRow(ProviderAccount.SMACK_PAY, "c1");
        insertMerchantRow(ProviderAccount.SMACK_PAY, "c2");
        insertLegacyRow("smack_pay_client_id", "c1");
        insertLegacyRow("smack_pay_client_id", "c2");
        insertMerchantRow(ProviderAccount.CANPAY, "k1");
        insertLegacyRow("can_pay_client_id", "k1");
    }

    @AfterEach
    void cleanTables() {
        jdbcTemplate.update("delete from merchant_client_id");
        jdbcTemplate.update("delete from smack_pay_client_id");
        jdbcTemplate.update("delete from can_pay_client_id");
    }

    private void insertMerchantRow(ProviderAccount merchant, String clientId) {
        jdbcTemplate.update("insert into merchant_client_id (client_id, merchant, user_id) values (?, ?, null)",
                clientId, merchant.name());
    }

    private void insertLegacyRow(String table, String clientId) {
        jdbcTemplate.update("insert into " + table + " (client_id, user_id) values (?, null)", clientId);
    }

    private String merchantUser(ProviderAccount merchant, String clientId) {
        return jdbcTemplate.queryForObject(
                "select user_id from merchant_client_id where client_id = ? and merchant = ?",
                String.class, clientId, merchant.name());
    }

    private String legacyUser(String table, String clientId) {
        return jdbcTemplate.queryForObject(
                "select user_id from " + table + " where client_id = ?", String.class, clientId);
    }

    @Test
    void claimShouldOccupyRowInMerchantAndLegacyTables() {
        assertEquals(Optional.of("c1"), service.findOrAssign(ProviderAccount.SMACK_PAY, "u1"));

        assertEquals("u1", merchantUser(ProviderAccount.SMACK_PAY, "c1"));
        assertEquals("u1", legacyUser("smack_pay_client_id", "c1"));
    }

    @Test
    void canpayClaimShouldOccupyRowInCanPayTable() {
        assertEquals(Optional.of("k1"), service.findOrAssign(ProviderAccount.CANPAY, "u1"));

        assertEquals("u1", merchantUser(ProviderAccount.CANPAY, "k1"));
        assertEquals("u1", legacyUser("can_pay_client_id", "k1"));
    }

    @Test
    void rowClaimedByOldInstanceAfterCopyShouldBeSkippedAndMirrored() {
        // старый инстанс занял c1 уже после копирования V5
        jdbcTemplate.update("update smack_pay_client_id set user_id = 'uOld' where client_id = 'c1'");

        assertEquals(Optional.of("c2"), service.findOrAssign(ProviderAccount.SMACK_PAY, "u1"));

        // занятая старым инстансом строка синхронизирована, а не выдана второму пользователю
        assertEquals("uOld", merchantUser(ProviderAccount.SMACK_PAY, "c1"));
        assertEquals("uOld", legacyUser("smack_pay_client_id", "c1"));
        assertEquals("u1", merchantUser(ProviderAccount.SMACK_PAY, "c2"));
    }

    @Test
    void userFirstBoundByOldInstanceShouldAdoptSameRow() {
        // во время rollout пользователь впервые занял строку на старом инстансе
        jdbcTemplate.update("update smack_pay_client_id set user_id = 'u1' where client_id = 'c1'");

        assertEquals(Optional.of("c1"), service.findOrAssign(ProviderAccount.SMACK_PAY, "u1"));

        assertEquals("u1", merchantUser(ProviderAccount.SMACK_PAY, "c1"));
        assertEquals("u1", legacyUser("smack_pay_client_id", "c1"));
    }

    @Test
    void legacyRowAbsentShouldKeepClaimValid() {
        // client_id добавлен в merchant_client_id напрямую, уже после V5:
        // в legacy-таблице строки c9 нет, claim всё равно валиден
        jdbcTemplate.update("delete from merchant_client_id where merchant = 'SMACK_PAY'");
        insertMerchantRow(ProviderAccount.SMACK_PAY, "c9");

        assertEquals(Optional.of("c9"), service.findOrAssign(ProviderAccount.SMACK_PAY, "u1"));

        assertEquals("u1", merchantUser(ProviderAccount.SMACK_PAY, "c9"));
    }

    @Test
    void concurrentClaimWithOldInstanceShouldNotAssignRowToTwoUsers() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Optional<String>> assigned = new AtomicReference<>();
        // "старый инстанс": тот же атомарный claim, что в SmackPayClientIdService на master
        Thread oldInstance = new Thread(() -> {
            await(start);
            jdbcTemplate.update("update smack_pay_client_id set user_id = 'uOld' "
                    + "where client_id = 'c1' and user_id is null");
        });
        Thread newInstance = new Thread(() -> {
            await(start);
            assigned.set(service.findOrAssign(ProviderAccount.SMACK_PAY, "uNew"));
        });
        oldInstance.start();
        newInstance.start();
        start.countDown();
        oldInstance.join(10_000);
        newInstance.join(10_000);

        // в обеих таблицах у строки один и тот же владелец — двойной выдачи не было
        String merchantUser = merchantUser(ProviderAccount.SMACK_PAY, "c1");
        String legacyUser = legacyUser("smack_pay_client_id", "c1");
        assertNotNull(merchantUser);
        assertEquals(merchantUser, legacyUser);
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(5, SECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
