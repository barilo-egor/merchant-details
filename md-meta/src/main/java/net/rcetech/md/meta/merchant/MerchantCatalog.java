package net.rcetech.md.meta.merchant;

import net.rcetech.md.meta.enums.FiatCurrency;
import tgb.cryptoexchange.commons.enums.Merchant;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Справочник мерчантов: единственный источник данных о мерчанте — площадка, валюта,
 * префикс конфига ({@link MerchantSpec}). Реестр построен исчерпывающим switch по
 * enum Merchant из commons: добавление, переименование или удаление значения ломает
 * компиляцию, пока не заведена/удалена спека, — второй enum и проверка 1:1 в тестах
 * не нужны. Валюта определяется аккаунтом мерчанта у провайдера; при заведении
 * тенгового мерчанта меняется только строка справочника.
 */
public final class MerchantCatalog {

    private static final Map<Merchant, MerchantSpec> SPECS = build();

    private MerchantCatalog() {
    }

    private static Map<Merchant, MerchantSpec> build() {
        EnumMap<Merchant, MerchantSpec> specs = new EnumMap<>(Merchant.class);
        for (Merchant merchant : Merchant.values()) {
            specs.put(merchant, spec(merchant));
        }
        return specs;
    }

    /**
     * Исчерпывающий switch без default: новое, переименованное или удалённое значение
     * в enum Merchant падает компиляцией здесь же — заведи или удали спеку вместе с ним.
     */
    private static MerchantSpec spec(Merchant merchant) {
        return switch (merchant) {
            // --- bridgepay ---
            case ALFA_TEAM -> rub(Platform.BRIDGEPAY, "alfa-team");
            case ALFA_TEAM_QR -> rub(Platform.BRIDGEPAY, "alfa-team-qr");
            case ALFA_TEAM_WT -> rub(Platform.BRIDGEPAY, "alfa-team-white-triangle");
            // --- asgard ---
            case ASGARD -> rub(Platform.ASGARD, "asgard");
            case ASGARD_HIGH_CHECK -> rub(Platform.ASGARD, "asgard-high-check");
            case ASGARD_SIM -> rub(Platform.ASGARD, "asgard-sim");
            case ASGARD_WT -> rub(Platform.ASGARD, "asgard-wt");
            // --- crocopay ---
            case BASE_51 -> rub(Platform.CROCOPAY, "base51");
            case BASE_51_HIGH_CHECK -> rub(Platform.CROCOPAY, "base51-high-check");
            case BASE_51_LOW_CHECK -> rub(Platform.CROCOPAY, "base51-low-check");
            case BASE_51_SIM -> rub(Platform.CROCOPAY, "base51-sim");
            // --- baypay ---
            case BAY_PAY -> rub(Platform.BAYPAY, "bay-pay");
            case BAY_PAY_HIGH_CHECK -> rub(Platform.BAYPAY, "bay-pay-high-check");
            case BAY_PAY_LOW_CHECK -> rub(Platform.BAYPAY, "bay-pay-low-check");
            // --- paybox ---
            case BIT_BOLIDE -> rub(Platform.PAYBOX, "bit-bolide");
            case BIT_BOLIDE_DEEP_LINK -> rub(Platform.PAYBOX, "bit-bolide-deep-link");
            case BIT_BOLIDE_WT -> rub(Platform.PAYBOX, "bit-bolide-wt");
            // --- bitzone ---
            case BIT_ZONE -> rub(Platform.BITZONE, "bit-zone");
            // --- paybox ---
            case BUCKS_PAY -> rub(Platform.PAYBOX, "bucks-pay");
            case BUCKS_PAY_SIM -> rub(Platform.PAYBOX, "bucks-pay-sim");
            // --- canpay ---
            case CANPAY -> rub(Platform.CANPAY, "can-pay");
            // --- cashout ---
            case CASH_OUT -> rub(Platform.CASHOUT, "cashout");
            // --- crocopay ---
            case CROCO_PAY -> rub(Platform.CROCOPAY, "croco-pay");
            // --- cube ---
            case CUBE -> rub(Platform.CUBE, "cube");
            case CUBE_HIGH_CHECK -> rub(Platform.CUBE, "cube-high-check");
            case CUBE_LOW_CHECK -> rub(Platform.CUBE, "cube-low-check");
            case CUBE_SIM -> rub(Platform.CUBE, "cube-sim");
            // --- bridgepay ---
            case DEORA -> rub(Platform.BRIDGEPAY, "deora");
            case DEORA_LOW_CHECK -> rub(Platform.BRIDGEPAY, "deora-low-check");
            case DEORA_PDF -> rub(Platform.BRIDGEPAY, "deora-pdf");
            case DEORA_SIM -> rub(Platform.BRIDGEPAY, "deora-sim");
            // --- evopay ---
            case EVO_PAY -> rub(Platform.EVOPAY, "evo-pay");
            // --- bridgepay ---
            case EXTASY_PAY -> rubWithMethods(Platform.BRIDGEPAY, "extasy-pay", "SBP", "TO_CARD");
            case EXTASY_PAY_PDF -> rubWithMethods(Platform.BRIDGEPAY, "extasy-pay-pdf", "SBP", "TO_CARD");
            case EXTASY_PAY_QR_NSPK -> rubWithMethods(Platform.BRIDGEPAY, "extasy-pay-qr-nspk", "SBP_QR");
            case EXTASY_PAY_QR_VIET -> rubWithMethods(Platform.BRIDGEPAY, "extasy-pay-qr-viet", "VIET_QR");
            // --- fiatcut ---
            case FIAT_CUT -> rub(Platform.FIATCUT, "fiat-cut");
            // --- gambit ---
            case GAMBIT -> rub(Platform.GAMBIT, "gambit");
            case GAMBIT_SIM -> rub(Platform.GAMBIT, "gambit-sim");
            // --- bridgepay ---
            case GEO_TRANSFER -> rub(Platform.BRIDGEPAY, "geo-transfer");
            // --- goatx ---
            case GOAT_X -> rub(Platform.GOATX, "goatx");
            case GOAT_X_SIM -> rub(Platform.GOATX, "goatx-sim");
            // --- paybox ---
            case HELLBIT -> rub(Platform.PAYBOX, "hell-bit");
            case HELLBIT_BT -> rub(Platform.PAYBOX, "hell-bit-bt");
            case HELLBIT_RECEIPT -> rub(Platform.PAYBOX, "hell-bit-receipt");
            // --- gambit ---
            case HESOYAM -> rub(Platform.GAMBIT, "hesoyam");
            case HESOYAM_SIM -> rub(Platform.GAMBIT, "hesoyam-sim");
            // --- honeymoney ---
            case HONEY_MONEY -> rub(Platform.HONEYMONEY, "honey-money");
            // --- lotrien ---
            case LOTRIEN -> rub(Platform.LOTRIEN, "lotrien");
            case LOTRIEN_PDF -> rub(Platform.LOTRIEN, "lotrien");
            // --- manypay ---
            case MANY_PAY -> rub(Platform.MANYPAY, "many-pay");
            case MANY_PAY_HIGH_CHECK -> rub(Platform.MANYPAY, "many-pay-high-check");
            case MANY_PAY_LOW_CHECK -> rub(Platform.MANYPAY, "many-pay-low-check");
            // --- levelpay ---
            case MERIDIAN_PAY -> rubMinorUnits(Platform.LEVELPAY, "meridian-pay");
            case MERIDIAN_PAY_HIGH_CHECK -> rubMinorUnits(Platform.LEVELPAY, "meridian-pay-high-check");
            case MERIDIAN_PAY_LOW_CHECK -> rubMinorUnits(Platform.LEVELPAY, "meridian-pay-low-check");
            case MERIDIAN_PAY_NSPK -> rubMinorUnits(Platform.LEVELPAY, "meridian-pay-nspk");
            case MERIDIAN_PAY_SIM -> rubMinorUnits(Platform.LEVELPAY, "meridian-pay-sim");
            // --- noros ---
            case NOROS -> rub(Platform.NOROS, "noros");
            case NOROS_HIGH_CHECK -> rub(Platform.NOROS, "noros-high-check");
            // --- onlypays ---
            case ONLY_PAYS -> rub(Platform.ONLYPAYS, "only-pays");
            // --- bridgepay ---
            case ONYX_PAY -> rub(Platform.BRIDGEPAY, "onyx-pay");
            // --- payscrow ---
            case PAYSCROW -> rub(Platform.PAYSCROW, "payscrow");
            case PAYSCROW_HIGH_CHECK -> rub(Platform.PAYSCROW, "payscrow-high-check");
            case PAYSCROW_LOW -> rub(Platform.PAYSCROW, "payscrow-low");
            case PAYSCROW_SIM -> rub(Platform.PAYSCROW, "payscrow-sim");
            case PAYSCROW_TRANSGRAN -> rub(Platform.PAYSCROW, "payscrow-transgran");
            case PAYSCROW_WHITE_TRIANGLE -> rub(Platform.PAYSCROW, "payscrow-white-triangle");
            // --- paysync ---
            case PAYSYNC -> rub(Platform.PAYSYNC, "paysync");
            // --- paylee ---
            case PAY_LEE -> rub(Platform.PAYLEE, "pay-lee");
            case PAY_LEE_QR -> rub(Platform.PAYLEE, "pay-lee-qr");
            // --- levelpay ---
            case PLATA_18 -> rub(Platform.LEVELPAY, "plata18");
            case PLATA_PAYMENT -> rub(Platform.LEVELPAY, "plata-payment");
            // --- paybox ---
            case PRIME_WALLET -> rub(Platform.PAYBOX, "prime-wallet");
            case PRIME_WALLET_HIGH_CHECK -> rub(Platform.PAYBOX, "prime-wallet-high-check");
            case PRIME_WALLET_LOW_CHECK -> rub(Platform.PAYBOX, "prime-wallet-low-check");
            // --- prismapay ---
            case PRISMA_PAY -> rub(Platform.PRISMAPAY, "prisma-pay");
            // --- paybox ---
            case PW_PAY -> rub(Platform.PAYBOX, "pw-pay");
            // --- bridgepay ---
            case ROSTRAST -> rub(Platform.BRIDGEPAY, "rostrast");
            // --- rspay ---
            case RS_PAY -> rub(Platform.RSPAY, "rs-pay");
            case RS_PAY_BT -> rub(Platform.RSPAY, "rs-pay-bt");
            // --- settlex ---
            case SETTLE_X -> rub(Platform.SETTLEX, "settle-x");
            case SETTLE_X_15 -> rub(Platform.SETTLEX, "settle-x15");
            // --- smackpay ---
            case SMACK_PAY -> rub(Platform.SMACKPAY, "smack-pay");
            // --- bridgepay ---
            case SOUZ -> rub(Platform.BRIDGEPAY, "souz");
            case SOUZ_PDF -> rub(Platform.BRIDGEPAY, "souz-pdf");
            case SOUZ_SBP_QR -> rub(Platform.BRIDGEPAY, "souz-sbp-qr");
            case SOUZ_SIM -> rub(Platform.BRIDGEPAY, "souz-sim");
            case STORM_TRADE -> rub(Platform.BRIDGEPAY, "storm-trade");
            case STORM_TRADE_13 -> rub(Platform.BRIDGEPAY, "storm-trade13");
            // --- tronex ---
            case TRON_EX_BT -> rub(Platform.TRONEX, "tron-ex-bt");
            case TRON_EX_DEEP_LINK -> rub(Platform.TRONEX, "tron-ex-dl");
            case TRON_EX_PDF -> rub(Platform.TRONEX, "tron-ex-pdf");
            case TRON_EX_QR -> rub(Platform.TRONEX, "tron-ex-qr");
            case TRON_EX_SIM -> rub(Platform.TRONEX, "tron-ex-sim");
            // --- viatrum ---
            case VIATRUM -> rub(Platform.VIATRUM, "viatrum");
            // --- wat ---
            case WAT -> rub(Platform.WAT, "wat");
            case WAT_PDF -> rub(Platform.WAT, "wat-pdf");
            case WAT_SIM -> rub(Platform.WAT, "wat-sim");
            // --- yolo ---
            case YOLO -> rub(Platform.YOLO, "yolo");
            case YOLO_SIM -> rub(Platform.YOLO, "yolo-sim");
        };
    }

    private static MerchantSpec rub(Platform platform, String configPrefix) {
        return new MerchantSpec(platform, FiatCurrency.RUB, configPrefix, List.of(), false);
    }

    /** Имена методов мерчанта, отличающиеся от всех методов площадки (подмножество); пусто — все методы площадки. */
    private static MerchantSpec rubWithMethods(Platform platform, String configPrefix, String... methodNames) {
        return new MerchantSpec(platform, FiatCurrency.RUB, configPrefix, List.of(methodNames), false);
    }

    /** Сумма от площадки приходит в минорных единицах (копейках) — делить на 100 при ответе. */
    private static MerchantSpec rubMinorUnits(Platform platform, String configPrefix) {
        return new MerchantSpec(platform, FiatCurrency.RUB, configPrefix, List.of(), true);
    }

    public static MerchantSpec of(Merchant merchant) {
        MerchantSpec spec = SPECS.get(merchant);
        if (spec == null) {
            throw new IllegalArgumentException("Нет записи справочника для мерчанта " + merchant);
        }
        return spec;
    }
}
