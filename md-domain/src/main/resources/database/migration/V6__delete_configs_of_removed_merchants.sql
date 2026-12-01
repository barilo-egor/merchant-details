-- Мерчанты, удалённые из enum при переезде extasy на bridgepay (27.11):
-- EXTASY_PAY_QR, EXTASY_PAY_RECEIPT, EXTASY_PAY_RECEIPT_3.
-- Строки с этими именами не смапятся @Enumerated(STRING) и ломают чтение:
-- merchant_config — на старте, api_merchant_config — при чтении конфигов владельца.
-- Дальнейшие удаления из enum чистятся кодом (ProviderAccountConfigService.init,
-- ApiProviderAccountConfigService.findAllAndCreateIfNotExist) и отдельной миграции не требуют.
-- Сначала очищаем join-таблицы (внешние ключи без ON DELETE CASCADE).
delete from merchant_config_success_statuses
 where merchant_config_id in (
     select id from merchant_config
      where merchant in ('EXTASY_PAY_QR', 'EXTASY_PAY_RECEIPT', 'EXTASY_PAY_RECEIPT_3')
 );

delete from merchant_config_confirm_configs
 where merchant_config_id in (
     select id from merchant_config
      where merchant in ('EXTASY_PAY_QR', 'EXTASY_PAY_RECEIPT', 'EXTASY_PAY_RECEIPT_3')
 );

delete from merchant_config
 where merchant in ('EXTASY_PAY_QR', 'EXTASY_PAY_RECEIPT', 'EXTASY_PAY_RECEIPT_3');

delete from api_merchant_config
 where merchant in ('EXTASY_PAY_QR', 'EXTASY_PAY_RECEIPT', 'EXTASY_PAY_RECEIPT_3');
