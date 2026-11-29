package net.rcetech.md.meta.provider;

import tgb.cryptoexchange.commons.enums.Provider;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Справочник провайдеров (семейств): задаёт принадлежность каждого {@link Provider} к его
 * {@link Platform} и свойства уровня семейства ({@link ProviderSpec}).
 * Построен исчерпывающим switch по {@link Provider} без default — новое или удалённое значение
 * в commons проверяется компилятором.
 */
public final class ProviderCatalog {

    private static final Map<Provider, ProviderSpec> SPECS = buildSpecs();
    private static final Map<Platform, Set<Provider>> BY_PLATFORM = buildByPlatform(SPECS);

    private ProviderCatalog() {
    }

    private static Map<Provider, ProviderSpec> buildSpecs() {
        EnumMap<Provider, ProviderSpec> specs = new EnumMap<>(Provider.class);
        for (Provider provider : Provider.values()) {
            specs.put(provider, spec(provider));
        }
        return specs;
    }

    private static Map<Platform, Set<Provider>> buildByPlatform(Map<Provider, ProviderSpec> specs) {
        EnumMap<Platform, EnumSet<Provider>> grouped = new EnumMap<>(Platform.class);
        for (Platform platform : Platform.values()) {
            grouped.put(platform, EnumSet.noneOf(Provider.class));
        }
        specs.forEach((provider, spec) -> grouped.get(spec.platform()).add(provider));
        EnumMap<Platform, Set<Provider>> result = new EnumMap<>(Platform.class);
        grouped.forEach((platform, providers) -> result.put(platform, Collections.unmodifiableSet(providers)));
        return result;
    }

    private static ProviderSpec spec(Provider provider) {
        return switch (provider) {
            // --- bridgepay ---
            case ALFA_TEAM, DEORA, EXTASY_PAY, GEO_TRANSFER, ONYX_PAY, ROSTRAST, SOUZ, STORM_TRADE ->
                    standard(Platform.BRIDGEPAY);
            // --- paybox ---
            case BIT_BOLIDE, BUCKS_PAY, HELLBIT, PRIME_WALLET, PW_PAY ->
                    standard(Platform.PAYBOX);
            // --- crocopay ---
            case BASE_51, CROCO_PAY -> standard(Platform.CROCOPAY);
            // --- gambit ---
            case GAMBIT, HESOYAM -> standard(Platform.GAMBIT);
            // --- levelpay ---
            case MERIDIAN_PAY -> minorUnits(Platform.LEVELPAY);
            case PLATA -> standard(Platform.LEVELPAY);
            // --- 1:1 с платформой ---
            case ASGARD -> standard(Platform.ASGARD);
            case BAY_PAY -> standard(Platform.BAYPAY);
            case BIT_ZONE -> standard(Platform.BITZONE);
            case CANPAY -> standard(Platform.CANPAY);
            case CASH_OUT -> standard(Platform.CASHOUT);
            case CUBE -> standard(Platform.CUBE);
            case EVO_PAY -> standard(Platform.EVOPAY);
            case FIAT_CUT -> standard(Platform.FIATCUT);
            case GOAT_X -> standard(Platform.GOATX);
            case HONEY_MONEY -> standard(Platform.HONEYMONEY);
            case LOTRIEN -> standard(Platform.LOTRIEN);
            case MANY_PAY -> standard(Platform.MANYPAY);
            case NOROS -> standard(Platform.NOROS);
            case ONLY_PAYS -> standard(Platform.ONLYPAYS);
            case PAY_LEE -> standard(Platform.PAYLEE);
            case PAYSCROW -> standard(Platform.PAYSCROW);
            case PAYSYNC -> standard(Platform.PAYSYNC);
            case PRISMA_PAY -> standard(Platform.PRISMAPAY);
            case RS_PAY -> standard(Platform.RSPAY);
            case SETTLE_X -> standard(Platform.SETTLEX);
            case SMACK_PAY -> standard(Platform.SMACKPAY);
            case TRON_EX -> standard(Platform.TRONEX);
            case VIATRUM -> standard(Platform.VIATRUM);
            case WAT -> standard(Platform.WAT);
            case YOLO -> standard(Platform.YOLO);
        };
    }

    private static ProviderSpec standard(Platform platform) {
        return new ProviderSpec(platform, false);
    }

    /** Сумма от площадки приходит в минорных единицах (копейках) — делить на 100 при ответе. */
    private static ProviderSpec minorUnits(Platform platform) {
        return new ProviderSpec(platform, true);
    }

    public static ProviderSpec of(Provider provider) {
        ProviderSpec spec = SPECS.get(provider);
        if (spec == null) {
            throw new IllegalArgumentException("Нет записи справочника для провайдера " + provider);
        }
        return spec;
    }

    /** Все провайдеры (семейства), работающие на указанной платформе. */
    public static Set<Provider> providersOf(Platform platform) {
        Set<Provider> providers = BY_PLATFORM.get(platform);
        if (providers == null) {
            throw new IllegalArgumentException("Неизвестная платформа " + platform);
        }
        return providers;
    }
}
