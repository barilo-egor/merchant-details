package net.rcetech.md.integrations.service;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.platform.ProviderMethod;
import net.rcetech.md.integrations.platform.PlatformRegistry;
import net.rcetech.md.meta.detailsapi.enums.RequestMethod;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.meta.exception.ProviderMethodNotFoundException;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Сервис для работы с категориями мерчантов({@link RequestMethod}).
 * Данные берутся из {@link PlatformRegistry} (справочник + методы площадок);
 * у площадки с несколькими методами одной категории выбор задан явно —
 * порядок объявления констант enum'а на результат не влияет.
 */
@Service
public class RequestMethodService {

    private final Map<RequestMethod, Map<ProviderAccount, ProviderMethod>> merchantMethods = new EnumMap<>(RequestMethod.class);

    private final Map<RequestMethod, Set<ProviderAccount>> merchants = new EnumMap<>(RequestMethod.class);

    private final PlatformRegistry platformRegistry;

    public RequestMethodService(PlatformRegistry platformRegistry) {
        this.platformRegistry = platformRegistry;
    }

    @PostConstruct
    public void init() {
        for (ProviderAccount merchant : ProviderAccount.values()) {
            Map<RequestMethod, String> explicit = platformRegistry.explicitCategoryMethods(merchant);
            Map<RequestMethod, List<String>> duplicatesWithoutExplicit = new EnumMap<>(RequestMethod.class);
            Set<RequestMethod> explicitFound = EnumSet.noneOf(RequestMethod.class);
            for (ProviderMethod merchantMethod : platformRegistry.methods(merchant)) {
                Optional<RequestMethod> requestMethod = merchantMethod.getRequestMethod();
                if (requestMethod.isEmpty()) {
                    continue;
                }
                RequestMethod category = requestMethod.get();
                Map<ProviderAccount, ProviderMethod> byMerchant = merchantMethods.computeIfAbsent(
                        category, m -> new EnumMap<>(ProviderAccount.class));
                if (explicit.containsKey(category)) {
                    // Явное соответствие: для категории участвует только указанный метод,
                    // независимо от порядка объявления enum'а.
                    if (merchantMethod.name().equals(explicit.get(category))) {
                        byMerchant.put(merchant, merchantMethod);
                        explicitFound.add(category);
                    }
                } else if (byMerchant.containsKey(merchant)) {
                    duplicatesWithoutExplicit.computeIfAbsent(category, c -> new ArrayList<>())
                            .add(merchantMethod.name());
                } else {
                    byMerchant.put(merchant, merchantMethod);
                }
            }
            Set<RequestMethod> notFound = explicit.isEmpty() ? EnumSet.noneOf(RequestMethod.class) : EnumSet.copyOf(explicit.keySet());
            notFound.removeAll(explicitFound);
            if (!notFound.isEmpty()) {
                throw new IllegalStateException(
                        ("Явные методы %s для мерчанта %s не найдены среди методов площадки %s "
                                + "(проверьте explicitCategoryMethods в PlatformRegistry)").formatted(
                                notFound, merchant, ProviderAccountCatalog.of(merchant).platform()));
            }
            if (!duplicatesWithoutExplicit.isEmpty()) {
                throw new IllegalStateException(
                        ("У мерчанта %s несколько методов одной категории без явного соответствия "
                                + "(задайте explicitCategoryMethods в PlatformRegistry): %s").formatted(
                                merchant, duplicatesWithoutExplicit));
            }
        }
        for (Map.Entry<RequestMethod, Map<ProviderAccount, ProviderMethod>> entry : merchantMethods.entrySet()) {
            merchants.put(entry.getKey(), entry.getValue().keySet());
        }
    }

    /**
     * Получение списка названий методов мерчанта по запрошенным категориям.
     *
     * @param merchant       мерчант, методы которого необходимо получить
     * @param requestMethods запрашиваемые категории
     * @return список названий({@link ProviderMethod#name()}) методов мерчантов
     */
    public List<String> getMerchantMethods(ProviderAccount merchant, List<RequestMethod> requestMethods) {
        List<String> methods = new ArrayList<>();
        for (RequestMethod requestMethod : requestMethods) {
            methods.add(getMerchantMethod(merchant, requestMethod));
        }
        return methods;
    }

    /**
     * Получение названия метода мерчанта по запрошенной категории.
     *
     * @param merchant      мерчант, метод которого необходимо получить
     * @param requestMethod запрашиваемая категория
     * @return название({@link ProviderMethod#name()}) метода мерчанта
     * @throws ProviderMethodNotFoundException если метод для мерчанта не найден
     */
    public String getMerchantMethod(ProviderAccount merchant, RequestMethod requestMethod) {
        return Optional.ofNullable(merchantMethods.get(requestMethod))
                .map(methods -> methods.get(merchant))
                .map(ProviderMethod::name)
                .orElseThrow(() -> new ProviderMethodNotFoundException(
                        "Method not found for merchant " + merchant + " and category " + requestMethod
                ));
    }

    /**
     * Получение множества мерчантов, у которых есть методы по запрашиваемым категориям.
     *
     * @param requestMethods запрашиваемые категории
     * @return множество мерчантов
     */
    public Set<ProviderAccount> getMerchants(List<RequestMethod> requestMethods) {
        return requestMethods.stream()
                .flatMap(method -> merchants.get(method).stream())
                .collect(Collectors.toSet());
    }
}
