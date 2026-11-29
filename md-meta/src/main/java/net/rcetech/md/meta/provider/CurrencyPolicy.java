package net.rcetech.md.meta.provider;

import net.rcetech.md.meta.enums.FiatCurrency;

import java.util.Map;
import java.util.Set;

/**
 * Способ передачи валюты на уровне платформы (движка API) и список поддержанных ею валют.
 * Задаётся декларативно на {@link Platform}, чтобы у каждой площадки был один источник правды
 * по валютам и их проводным значениям.
 */
public sealed interface CurrencyPolicy permits CurrencyPolicy.Code, CurrencyPolicy.NumericId, CurrencyPolicy.Implicit {

    boolean supports(FiatCurrency currency);

    /** Валюта передаётся строковым кодом в запросе (например, "RUB" или "rub"). */
    record Code(Map<FiatCurrency, String> codes) implements CurrencyPolicy {
        public Code {
            codes = Map.copyOf(codes);
        }

        @Override
        public boolean supports(FiatCurrency currency) {
            return codes.containsKey(currency);
        }

        public String codeOf(FiatCurrency currency) {
            return codes.get(currency);
        }
    }

    /** Валюта передаётся числовым идентификатором (например, viatrum: RUB = 1). */
    record NumericId(Map<FiatCurrency, Integer> ids) implements CurrencyPolicy {
        public NumericId {
            ids = Map.copyOf(ids);
        }

        @Override
        public boolean supports(FiatCurrency currency) {
            return ids.containsKey(currency);
        }

        public Integer idOf(FiatCurrency currency) {
            return ids.get(currency);
        }
    }

    /** Валюта передаётся неявно (суффикс метода или привязка кабинета у провайдера). */
    record Implicit(Set<FiatCurrency> supported) implements CurrencyPolicy {
        public Implicit {
            supported = Set.copyOf(supported);
        }

        @Override
        public boolean supports(FiatCurrency currency) {
            return supported.contains(currency);
        }
    }

    static Code upperRub() {
        return new Code(Map.of(FiatCurrency.RUB, "RUB"));
    }

    static Code lowerRub() {
        return new Code(Map.of(FiatCurrency.RUB, "rub"));
    }

    static Implicit implicitRub() {
        return new Implicit(Set.of(FiatCurrency.RUB));
    }
}
