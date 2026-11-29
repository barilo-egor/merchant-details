-- Мерчанты, удалённые из enum при переезде extasy на bridgepay (27.11):
-- EXTASY_PAY_QR, EXTASY_PAY_RECEIPT, EXTASY_PAY_RECEIPT_3.
-- Строки с этими именами не смапятся @Enumerated(STRING) и ломают чтение:
-- merchant_config — на старте, api_merchant_config — при чтении конфигов владельца.
-- Дальнейшие удаления из enum чистятся кодом (MerchantConfigService.init,
-- ApiMerchantConfigService.findAllAndCreateIfNotExist) и отдельной миграции не требуют.
delete from merchant_config
 where merchant in ('EXTASY_PAY_QR', 'EXTASY_PAY_RECEIPT', 'EXTASY_PAY_RECEIPT_3');

delete from api_merchant_config
 where merchant in ('EXTASY_PAY_QR', 'EXTASY_PAY_RECEIPT', 'EXTASY_PAY_RECEIPT_3');
