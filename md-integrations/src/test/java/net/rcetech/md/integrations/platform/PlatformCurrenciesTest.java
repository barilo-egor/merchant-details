package net.rcetech.md.integrations.platform;

import net.rcetech.md.meta.enums.FiatCurrency;
import net.rcetech.md.meta.merchant.MerchantCatalog;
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
 * возвращает проводное значение; для площадок с неявной валютой — requireSupported()
 * пропускает и явно отмечает поддержанные.
 *
 * При добавлении мерчанта с новой валютой (например KZT) тест падает, пока для площадки
 * мерчанта не внесены собранные у провайдера значения проводки (code()/numericId())
 * и не расширена requireSupported(). Новую площадку без кода валюты в запросе нужно
 * осознанно добавить в {@link #IMPLICIT_CURRENCY}.
 */
class PlatformCurrenciesTest {

    /**
     * Площадки, у которых валюта передаётся неявно: cube — суффикс идентификатора метода,
     * viatrum — числовой id ({@code numericId()}), остальные — валюта определяется
     * кабинетом/методом площадки и в запрос не подставляется.
     */
    private static final Set<Platform> IMPLICIT_CURRENCY = Set.of(
            Platform.BAYPAY, Platform.BITZONE, Platform.CANPAY, Platform.CUBE, Platform.GOATX,
            Platform.MANYPAY, Platform.NOROS, Platform.ONLYPAYS, Platform.PAYLEE, Platform.PAYSCROW,
            Platform.SETTLEX, Platform.TRONEX, Platform.VIATRUM, Platform.WAT, Platform.YOLO);

    @Test
    void everyCatalogMerchantCurrencyPairShouldBeExplicitlySupported() {
        List<String> unsupported = new ArrayList<>();
        for (MerchantCatalog entry : MerchantCatalog.values()) {
            Merchant merchant = Merchant.valueOf(entry.name());
            if (entry.getCurrency() == FiatCurrency.RUB) {
                continue;
            }
            boolean decided = IMPLICIT_CURRENCY.contains(entry.getPlatform())
                    ? doesNotThrow(() -> PlatformCurrencies.requireSupported(merchant))
                    : doesNotThrow(() -> PlatformCurrencies.code(merchant));
            if (!decided) {
                unsupported.add("%s (%s, %s)".formatted(merchant, entry.getPlatform(), entry.getCurrency()));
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
