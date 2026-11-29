package net.rcetech.md.meta.provider;

import net.rcetech.md.meta.detailsapi.enums.RequestMethod;
import net.rcetech.md.meta.enums.FiatCurrency;

import java.util.Map;

/**
 * Платформа (движок API) — общий код интеграции с провайдером (пакет {@code platform/<имя>} в md-integrations).
 * Провайдеры одной платформы используют общий протокол запросов/ответов и общий набор DTO.
 * Свойства уровня протокола (валютная политика, базовый префикс URL, явные методы категорий) живут здесь.
 */
public enum Platform {

    ASGARD(CurrencyPolicy.upperRub(), null, Map.of()),
    BAYPAY(CurrencyPolicy.implicitRub(), "bay-pay", Map.of()),
    BITZONE(CurrencyPolicy.implicitRub(), null, Map.of()),
    BRIDGEPAY(CurrencyPolicy.upperRub(), null, Map.of()),
    CANPAY(CurrencyPolicy.implicitRub(), null, Map.of()),
    CASHOUT(CurrencyPolicy.upperRub(), null, Map.of()),
    CROCOPAY(CurrencyPolicy.upperRub(), null, Map.of()),
    CUBE(CurrencyPolicy.implicitRub(), "cube", Map.of()),
    EVOPAY(CurrencyPolicy.upperRub(), null, Map.of()),
    FIATCUT(CurrencyPolicy.lowerRub(), null, Map.of()),
    GAMBIT(CurrencyPolicy.upperRub(), null, Map.of()),
    GOATX(CurrencyPolicy.implicitRub(), null, Map.of()),
    HONEYMONEY(CurrencyPolicy.upperRub(), null, Map.of()),
    LEVELPAY(CurrencyPolicy.lowerRub(), null, Map.of()),
    LOTRIEN(CurrencyPolicy.upperRub(), null, Map.of()),
    MANYPAY(CurrencyPolicy.implicitRub(), null, Map.of()),
    NOROS(CurrencyPolicy.implicitRub(), null, Map.of()),
    ONLYPAYS(CurrencyPolicy.implicitRub(), null, Map.of()),
    PAYBOX(CurrencyPolicy.upperRub(), null, Map.of(
            RequestMethod.CARD, "CARD_RECEIPT",
            RequestMethod.SBP, "SBP_RECEIPT")),
    PAYLEE(CurrencyPolicy.implicitRub(), null, Map.of()),
    PAYSCROW(CurrencyPolicy.implicitRub(), null, Map.of()),
    PAYSYNC(CurrencyPolicy.upperRub(), null, Map.of()),
    PRISMAPAY(CurrencyPolicy.upperRub(), null, Map.of()),
    RSPAY(CurrencyPolicy.upperRub(), "rs-pay", Map.of()),
    SETTLEX(CurrencyPolicy.implicitRub(), null, Map.of()),
    SMACKPAY(CurrencyPolicy.upperRub(), null, Map.of()),
    TRONEX(CurrencyPolicy.implicitRub(), "tron-ex-sim", Map.of()),
    VIATRUM(new CurrencyPolicy.NumericId(Map.of(FiatCurrency.RUB, 1)), null, Map.of()),
    WAT(CurrencyPolicy.implicitRub(), "wat", Map.of()),
    YOLO(CurrencyPolicy.implicitRub(), null, Map.of());

    private final CurrencyPolicy currencyPolicy;
    private final String baseUrlConfigPrefix;
    private final Map<RequestMethod, String> explicitCategoryMethods;

    Platform(CurrencyPolicy currencyPolicy, String baseUrlConfigPrefix,
             Map<RequestMethod, String> explicitCategoryMethods) {
        this.currencyPolicy = currencyPolicy;
        this.baseUrlConfigPrefix = baseUrlConfigPrefix;
        this.explicitCategoryMethods = Map.copyOf(explicitCategoryMethods);
    }

    public CurrencyPolicy currencyPolicy() {
        return currencyPolicy;
    }

    /** Префикс базовой группы конфига с общим url для аккаунтов платформы, либо {@code null}, если url свой у каждого аккаунта. */
    public String baseUrlConfigPrefix() {
        return baseUrlConfigPrefix;
    }

    /** Явное соответствие «категория → имя метода» для платформ с несколькими методами одной категории; пусто — первый по порядку. */
    public Map<RequestMethod, String> explicitCategoryMethods() {
        return explicitCategoryMethods;
    }
}
