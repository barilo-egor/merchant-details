package net.rcetech.md.integrations.platform;

import net.rcetech.md.meta.merchant.MerchantCatalog;
import net.rcetech.md.meta.merchant.MerchantSpec;
import net.rcetech.md.meta.merchant.Platform;
import org.junit.jupiter.api.Test;
import tgb.cryptoexchange.commons.enums.Merchant;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Страж против «тихих» валют: у каждой пары «площадка + валюта» из справочника должно быть
 * явное решение в PlatformCurrencies. Для площадок с кодом валюты в запросе — code()
 * возвращает проводное значение; для площадок с числовым id (viatrum) — numericId();
 * для площадок с неявной валютой — requireSupported() пропускает и явно отмечает поддержанные.
 *
 * При добавлении мерчанта с новой валютой (например KZT) или новой площадки тест падает,
 * пока для площадки не внесены собранные у провайдера значения проводки (code()/numericId())
 * и не расширена requireSupported(). Новую площадку без кода валюты в запросе нужно
 * осознанно добавить в {@link #IMPLICIT_CURRENCY}.
 */
class PlatformCurrenciesTest {

    /** Площадки, передающие валюту числовым идентификатором через {@link PlatformCurrencies#numericId(Merchant)}. */
    private static final Set<Platform> NUMERIC_ID_CURRENCY = Set.of(Platform.VIATRUM);

    /**
     * Площадки, у которых валюта передаётся неявно: cube — суффикс идентификатора метода,
     * остальные — валюта определяется кабинетом/методом площадки и в запрос не подставляется.
     */
    private static final Set<Platform> IMPLICIT_CURRENCY = Set.of(
            Platform.BAYPAY, Platform.BITZONE, Platform.CANPAY, Platform.CUBE, Platform.GOATX,
            Platform.MANYPAY, Platform.NOROS, Platform.ONLYPAYS, Platform.PAYLEE, Platform.PAYSCROW,
            Platform.SETTLEX, Platform.TRONEX, Platform.WAT, Platform.YOLO);

    @Test
    void everyCatalogMerchantCurrencyPairShouldBeExplicitlySupported() {
        List<String> unsupported = new ArrayList<>();
        for (Merchant merchant : Merchant.values()) {
            MerchantSpec spec = MerchantCatalog.of(merchant);
            boolean decided;
            if (NUMERIC_ID_CURRENCY.contains(spec.platform())) {
                decided = doesNotThrow(() -> PlatformCurrencies.numericId(merchant));
            } else if (IMPLICIT_CURRENCY.contains(spec.platform())) {
                decided = doesNotThrow(() -> PlatformCurrencies.requireSupported(merchant));
            } else {
                decided = doesNotThrow(() -> PlatformCurrencies.code(merchant));
            }
            if (!decided) {
                unsupported.add("%s (%s, %s)".formatted(merchant, spec.platform(), spec.currency()));
            }
        }
        assertTrue(unsupported.isEmpty(),
                "Пары «площадка + валюта» без явной поддержки в PlatformCurrencies — "
                        + "внеси значения проводки (code()/numericId()) и расширь requireSupported(); "
                        + "для площадки без кода валюты в запросе добавь её в IMPLICIT_CURRENCY: " + unsupported);
    }

    private static boolean doesNotThrow(Runnable action) {
        try {
            action.run();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
