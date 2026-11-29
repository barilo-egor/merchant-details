package net.rcetech.md.meta.provider;

import net.rcetech.md.meta.enums.FiatCurrency;
import tgb.cryptoexchange.commons.enums.Provider;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Справочник кабинетов провайдеров: хранит только свойства уровня конкретного кабинета
 * ({@code currency}, {@code configPrefix}, опционально {@code methodNames}).
 * Провайдер вычисляется из {@link Provider#of(ProviderAccount)}, платформа и свойства семейства —
 * из {@link ProviderCatalog}, свойства движка — из {@link Platform}.
 * Реестр построен исчерпывающим switch по {@link ProviderAccount} без default:
 * добавление, переименование или удаление значения в commons ломает компиляцию.
 */
public final class ProviderAccountCatalog {

    private static final Map<ProviderAccount, ProviderAccountSpec> SPECS = build();

    private ProviderAccountCatalog() {
    }

    private static Map<ProviderAccount, ProviderAccountSpec> build() {
        EnumMap<ProviderAccount, ProviderAccountSpec> specs = new EnumMap<>(ProviderAccount.class);
        for (ProviderAccount account : ProviderAccount.values()) {
            Provider provider = Provider.of(account);
            AccountConfig config = config(account);
            specs.put(account, new ProviderAccountSpec(provider, config.currency(), config.configPrefix(), config.methodNames()));
        }
        return specs;
    }

    private record AccountConfig(FiatCurrency currency, String configPrefix, List<String> methodNames) {
    }

    /**
     * Исчерпывающий switch без default: новое, переименованное или удалённое значение
     * в enum ProviderAccount падает компиляцией здесь же — заведи или удали запись вместе с ним.
     */
    private static AccountConfig config(ProviderAccount account) {
        return switch (account) {
            // --- alfa-team ---
            case ALFA_TEAM -> rub("alfa-team");
            case ALFA_TEAM_QR -> rub("alfa-team-qr");
            case ALFA_TEAM_WT -> rub("alfa-team-white-triangle");
            // --- asgard ---
            case ASGARD -> rub("asgard");
            case ASGARD_HIGH_CHECK -> rub("asgard-high-check");
            case ASGARD_SIM -> rub("asgard-sim");
            case ASGARD_WT -> rub("asgard-wt");
            // --- base51 ---
            case BASE_51 -> rub("base51");
            case BASE_51_HIGH_CHECK -> rub("base51-high-check");
            case BASE_51_LOW_CHECK -> rub("base51-low-check");
            case BASE_51_SIM -> rub("base51-sim");
            // --- bay-pay ---
            case BAY_PAY -> rub("bay-pay");
            case BAY_PAY_HIGH_CHECK -> rub("bay-pay-high-check");
            case BAY_PAY_LOW_CHECK -> rub("bay-pay-low-check");
            // --- bit-bolide ---
            case BIT_BOLIDE -> rub("bit-bolide");
            case BIT_BOLIDE_DEEP_LINK -> rub("bit-bolide-deep-link");
            case BIT_BOLIDE_WT -> rub("bit-bolide-wt");
            // --- bit-zone ---
            case BIT_ZONE -> rub("bit-zone");
            // --- bucks-pay ---
            case BUCKS_PAY -> rub("bucks-pay");
            case BUCKS_PAY_SIM -> rub("bucks-pay-sim");
            // --- can-pay ---
            case CANPAY -> rub("can-pay");
            // --- cashout ---
            case CASH_OUT -> rub("cashout");
            // --- croco-pay ---
            case CROCO_PAY -> rub("croco-pay");
            // --- cube ---
            case CUBE -> rub("cube");
            case CUBE_HIGH_CHECK -> rub("cube-high-check");
            case CUBE_LOW_CHECK -> rub("cube-low-check");
            case CUBE_SIM -> rub("cube-sim");
            // --- deora ---
            case DEORA -> rub("deora");
            case DEORA_LOW_CHECK -> rub("deora-low-check");
            case DEORA_PDF -> rub("deora-pdf");
            case DEORA_SIM -> rub("deora-sim");
            // --- evo-pay ---
            case EVO_PAY -> rub("evo-pay");
            // --- extasy-pay ---
            case EXTASY_PAY -> rubWithMethods("extasy-pay", "SBP", "TO_CARD");
            case EXTASY_PAY_PDF -> rubWithMethods("extasy-pay-pdf", "SBP", "TO_CARD");
            case EXTASY_PAY_QR_NSPK -> rubWithMethods("extasy-pay-qr-nspk", "SBP_QR");
            case EXTASY_PAY_QR_VIET -> rubWithMethods("extasy-pay-qr-viet", "VIET_QR");
            // --- fiat-cut ---
            case FIAT_CUT -> rub("fiat-cut");
            // --- gambit ---
            case GAMBIT -> rub("gambit");
            case GAMBIT_SIM -> rub("gambit-sim");
            // --- geo-transfer ---
            case GEO_TRANSFER -> rub("geo-transfer");
            // --- goatx ---
            case GOAT_X -> rub("goatx");
            case GOAT_X_SIM -> rub("goatx-sim");
            // --- hell-bit ---
            case HELLBIT -> rub("hell-bit");
            case HELLBIT_BT -> rub("hell-bit-bt");
            case HELLBIT_RECEIPT -> rub("hell-bit-receipt");
            // --- hesoyam ---
            case HESOYAM -> rub("hesoyam");
            case HESOYAM_SIM -> rub("hesoyam-sim");
            // --- honey-money ---
            case HONEY_MONEY -> rub("honey-money");
            // --- lotrien ---
            case LOTRIEN -> rub("lotrien");
            case LOTRIEN_PDF -> rub("lotrien");
            // --- many-pay ---
            case MANY_PAY -> rub("many-pay");
            case MANY_PAY_HIGH_CHECK -> rub("many-pay-high-check");
            case MANY_PAY_LOW_CHECK -> rub("many-pay-low-check");
            // --- meridian-pay ---
            case MERIDIAN_PAY -> rub("meridian-pay");
            case MERIDIAN_PAY_HIGH_CHECK -> rub("meridian-pay-high-check");
            case MERIDIAN_PAY_LOW_CHECK -> rub("meridian-pay-low-check");
            case MERIDIAN_PAY_NSPK -> rub("meridian-pay-nspk");
            case MERIDIAN_PAY_SIM -> rub("meridian-pay-sim");
            // --- noros ---
            case NOROS -> rub("noros");
            case NOROS_HIGH_CHECK -> rub("noros-high-check");
            // --- only-pays ---
            case ONLY_PAYS -> rub("only-pays");
            // --- onyx-pay ---
            case ONYX_PAY -> rub("onyx-pay");
            // --- payscrow ---
            case PAYSCROW -> rub("payscrow");
            case PAYSCROW_HIGH_CHECK -> rub("payscrow-high-check");
            case PAYSCROW_LOW -> rub("payscrow-low");
            case PAYSCROW_SIM -> rub("payscrow-sim");
            case PAYSCROW_TRANSGRAN -> rub("payscrow-transgran");
            case PAYSCROW_WHITE_TRIANGLE -> rub("payscrow-white-triangle");
            // --- paysync ---
            case PAYSYNC -> rub("paysync");
            // --- pay-lee ---
            case PAY_LEE -> rub("pay-lee");
            case PAY_LEE_QR -> rub("pay-lee-qr");
            // --- plata ---
            case PLATA_18 -> rub("plata18");
            case PLATA_PAYMENT -> rub("plata-payment");
            // --- prime-wallet ---
            case PRIME_WALLET -> rub("prime-wallet");
            case PRIME_WALLET_HIGH_CHECK -> rub("prime-wallet-high-check");
            case PRIME_WALLET_LOW_CHECK -> rub("prime-wallet-low-check");
            // --- prisma-pay ---
            case PRISMA_PAY -> rub("prisma-pay");
            // --- pw-pay ---
            case PW_PAY -> rub("pw-pay");
            // --- rostrast ---
            case ROSTRAST -> rub("rostrast");
            // --- rs-pay ---
            case RS_PAY -> rub("rs-pay");
            case RS_PAY_BT -> rub("rs-pay-bt");
            // --- settle-x ---
            case SETTLE_X -> rub("settle-x");
            case SETTLE_X_15 -> rub("settle-x15");
            // --- smack-pay ---
            case SMACK_PAY -> rub("smack-pay");
            // --- souz ---
            case SOUZ -> rub("souz");
            case SOUZ_PDF -> rub("souz-pdf");
            case SOUZ_SBP_QR -> rub("souz-sbp-qr");
            case SOUZ_SIM -> rub("souz-sim");
            // --- storm-trade ---
            case STORM_TRADE -> rub("storm-trade");
            case STORM_TRADE_13 -> rub("storm-trade13");
            // --- tron-ex ---
            case TRON_EX_BT -> rub("tron-ex-bt");
            case TRON_EX_DEEP_LINK -> rub("tron-ex-dl");
            case TRON_EX_PDF -> rub("tron-ex-pdf");
            case TRON_EX_QR -> rub("tron-ex-qr");
            case TRON_EX_SIM -> rub("tron-ex-sim");
            // --- viatrum ---
            case VIATRUM -> rub("viatrum");
            // --- wat ---
            case WAT -> rub("wat");
            case WAT_PDF -> rub("wat-pdf");
            case WAT_SIM -> rub("wat-sim");
            // --- yolo ---
            case YOLO -> rub("yolo");
            case YOLO_SIM -> rub("yolo-sim");
        };
    }

    private static AccountConfig rub(String configPrefix) {
        return new AccountConfig(FiatCurrency.RUB, configPrefix, List.of());
    }

    /** Имена методов кабинета, отличающиеся от всех методов платформы (подмножество); пусто — все методы платформы. */
    private static AccountConfig rubWithMethods(String configPrefix, String... methodNames) {
        return new AccountConfig(FiatCurrency.RUB, configPrefix, List.of(methodNames));
    }

    public static ProviderAccountSpec of(ProviderAccount account) {
        ProviderAccountSpec spec = SPECS.get(account);
        if (spec == null) {
            throw new IllegalArgumentException("Нет записи справочника для кабинета " + account);
        }
        return spec;
    }
}
