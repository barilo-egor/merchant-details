package net.rcetech.md.integrations.platform;

import net.rcetech.md.meta.detailsapi.enums.RequestMethod;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.meta.provider.ProviderAccountSpec;
import org.springframework.stereotype.Component;
import tgb.cryptoexchange.commons.enums.Provider;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Реестр платформ: у каждой платформы — свои методы и статусы. Данные о кабинете
 * выводятся из иерархии справочников: платформа даёт полный набор, кабинет может сузить
 * его ({@code ProviderAccountSpec.methodNames()}).
 * Выбор метода по категории для платформ с несколькими методами одной категории
 * задан декларативно на {@code Platform} ({@link #explicitCategoryMethods}) — порядок
 * объявления констант enum'а на результат не влияет.
 */
@Component
public class PlatformRegistry {

    public List<ProviderOrderStatus> statuses(ProviderAccount merchant) {
        return List.of(switch (ProviderAccountCatalog.of(merchant).platform()) {
            case ASGARD -> net.rcetech.md.integrations.platform.asgard.Status.values();
            case BAYPAY -> net.rcetech.md.integrations.platform.baypay.Status.values();
            case BITZONE -> net.rcetech.md.integrations.platform.bitzone.Status.values();
            case BRIDGEPAY -> net.rcetech.md.integrations.platform.bridgepay.Status.values();
            case CANPAY -> net.rcetech.md.integrations.platform.canpay.Status.values();
            case CASHOUT -> net.rcetech.md.integrations.platform.cashout.Status.values();
            case CROCOPAY -> net.rcetech.md.integrations.platform.crocopay.Status.values();
            case CUBE -> net.rcetech.md.integrations.platform.cube.Status.values();
            case EVOPAY -> net.rcetech.md.integrations.platform.evopay.Status.values();
            case FIATCUT -> net.rcetech.md.integrations.platform.fiatcut.Status.values();
            case GAMBIT -> net.rcetech.md.integrations.platform.gambit.Status.values();
            case GOATX -> net.rcetech.md.integrations.platform.goatx.Status.values();
            case HONEYMONEY -> net.rcetech.md.integrations.platform.honeymoney.Status.values();
            case LEVELPAY -> net.rcetech.md.integrations.platform.levelpay.Status.values();
            case LOTRIEN -> net.rcetech.md.integrations.platform.lotrien.Status.values();
            case MANYPAY -> net.rcetech.md.integrations.platform.manypay.Status.values();
            case NOROS -> net.rcetech.md.integrations.platform.noros.Status.values();
            case ONLYPAYS -> net.rcetech.md.integrations.platform.onlypays.Status.values();
            case PAYBOX -> net.rcetech.md.integrations.platform.paybox.Status.values();
            case PAYLEE -> net.rcetech.md.integrations.platform.paylee.Status.values();
            case PAYSCROW -> net.rcetech.md.integrations.platform.payscrow.Status.values();
            case PAYSYNC -> net.rcetech.md.integrations.platform.paysync.Status.values();
            case PRISMAPAY -> net.rcetech.md.integrations.platform.prismapay.Status.values();
            case RSPAY -> net.rcetech.md.integrations.platform.rspay.Status.values();
            case SETTLEX -> net.rcetech.md.integrations.platform.settlex.Status.values();
            case SMACKPAY -> net.rcetech.md.integrations.platform.smackpay.Status.values();
            case TRONEX -> net.rcetech.md.integrations.platform.tronex.Status.values();
            case VIATRUM -> net.rcetech.md.integrations.platform.viatrum.Status.values();
            case WAT -> net.rcetech.md.integrations.platform.wat.Status.values();
            case YOLO -> net.rcetech.md.integrations.platform.yolo.Status.values();
        });
    }

    public List<ProviderMethod> methods(ProviderAccount merchant) {
        ProviderAccountSpec spec = ProviderAccountCatalog.of(merchant);
        List<ProviderMethod> platformMethods = List.of(switch (spec.platform()) {
            case ASGARD -> net.rcetech.md.integrations.platform.asgard.Method.values();
            case BAYPAY -> net.rcetech.md.integrations.platform.baypay.Method.values();
            case BITZONE -> net.rcetech.md.integrations.platform.bitzone.Method.values();
            case BRIDGEPAY -> net.rcetech.md.integrations.platform.bridgepay.Method.values();
            case CANPAY -> net.rcetech.md.integrations.platform.canpay.Method.values();
            case CASHOUT -> net.rcetech.md.integrations.platform.cashout.Method.values();
            case CROCOPAY -> net.rcetech.md.integrations.platform.crocopay.Method.values();
            case CUBE -> net.rcetech.md.integrations.platform.cube.Method.values();
            case EVOPAY -> net.rcetech.md.integrations.platform.evopay.Method.values();
            case FIATCUT -> net.rcetech.md.integrations.platform.fiatcut.Method.values();
            // У провайдеров gambit и hesoyam разные наборы методов (methodUid'ы) — разбиение по провайдеру.
            case GAMBIT -> spec.provider() == Provider.HESOYAM
                    ? net.rcetech.md.integrations.platform.gambit.HesoyamMethod.values()
                    : net.rcetech.md.integrations.platform.gambit.GambitMethod.values();
            case GOATX -> net.rcetech.md.integrations.platform.goatx.Method.values();
            case HONEYMONEY -> net.rcetech.md.integrations.platform.honeymoney.Method.values();
            case LEVELPAY -> net.rcetech.md.integrations.platform.levelpay.Method.values();
            case LOTRIEN -> net.rcetech.md.integrations.platform.lotrien.Method.values();
            case MANYPAY -> net.rcetech.md.integrations.platform.manypay.Method.values();
            case NOROS -> net.rcetech.md.integrations.platform.noros.Method.values();
            case ONLYPAYS -> net.rcetech.md.integrations.platform.onlypays.Method.values();
            case PAYBOX -> net.rcetech.md.integrations.platform.paybox.Method.values();
            case PAYLEE -> net.rcetech.md.integrations.platform.paylee.Method.values();
            case PAYSCROW -> net.rcetech.md.integrations.platform.payscrow.Method.values();
            case PAYSYNC -> net.rcetech.md.integrations.platform.paysync.Method.values();
            case PRISMAPAY -> net.rcetech.md.integrations.platform.prismapay.Method.values();
            case RSPAY -> net.rcetech.md.integrations.platform.rspay.Method.values();
            case SETTLEX -> net.rcetech.md.integrations.platform.settlex.Method.values();
            case SMACKPAY -> net.rcetech.md.integrations.platform.smackpay.Method.values();
            case TRONEX -> net.rcetech.md.integrations.platform.tronex.Method.values();
            case VIATRUM -> net.rcetech.md.integrations.platform.viatrum.Method.values();
            case WAT -> net.rcetech.md.integrations.platform.wat.Method.values();
            case YOLO -> net.rcetech.md.integrations.platform.yolo.Method.values();
        });
        List<String> override = spec.methodNames();
        if (override.isEmpty()) {
            return platformMethods;
        }
        Map<String, ProviderMethod> byName = platformMethods.stream()
                .collect(Collectors.toMap(ProviderMethod::name, Function.identity()));
        return override.stream()
                .map(name -> {
                    ProviderMethod method = byName.get(name);
                    if (method == null) {
                        throw new IllegalStateException(
                                "Метод %s из справочника отсутствует у площадки %s".formatted(
                                        name, spec.platform()));
                    }
                    return method;
                })
                .toList();
    }

    /**
     * Явное соответствие «категория → метод» для площадок, у которых несколько методов
     * одной категории. Пусто — берётся первый метод категории в объявлении платформы.
     */
    public Map<RequestMethod, String> explicitCategoryMethods(ProviderAccount merchant) {
        return ProviderAccountCatalog.of(merchant).platform().explicitCategoryMethods();
    }
}
