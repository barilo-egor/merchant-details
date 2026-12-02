package net.rcetech.md.integrations.platform;

import net.rcetech.md.integrations.config.CallbackConfig;
import net.rcetech.md.integrations.config.RestClientsConfig;
import net.rcetech.md.integrations.platform.bridgepay.BridgePayOrderCreationService;
import net.rcetech.md.integrations.platform.asgard.AsgardOrderCreationService;
import net.rcetech.md.integrations.platform.crocopay.CrocoPayOrderCreationService;
import net.rcetech.md.integrations.platform.cube.CubeOrderCreationService;
import net.rcetech.md.integrations.platform.levelpay.LevelPayOrderCreationService;
import net.rcetech.md.integrations.platform.paybox.PayBoxOrderCreationService;
import net.rcetech.md.integrations.platform.lotrien.LotrienOrderCreationService;
import net.rcetech.md.integrations.platform.noros.NorosOrderCreationService;
import net.rcetech.md.integrations.platform.payscrow.PayscrowOrderCreationService;
import net.rcetech.md.integrations.platform.settlex.SettleXOrderCreationService;
import net.rcetech.md.integrations.platform.tronex.TronExOrderCreationService;
import net.rcetech.md.integrations.platform.wat.WatOrderCreationService;
import net.rcetech.md.integrations.properties.BridgePayAccountProperties;
import net.rcetech.md.integrations.properties.AsgardAccountProperties;
import net.rcetech.md.integrations.properties.CrocoPayAccountProperties;
import net.rcetech.md.integrations.properties.CubeAccountProperties;
import net.rcetech.md.integrations.properties.LevelPayAccountProperties;
import net.rcetech.md.integrations.properties.LotrienAccountProperties;
import net.rcetech.md.integrations.properties.NorosAccountProperties;
import net.rcetech.md.integrations.properties.PayscrowAccountProperties;
import net.rcetech.md.integrations.properties.SettleXAccountProperties;
import net.rcetech.md.integrations.properties.TronExAccountProperties;
import net.rcetech.md.integrations.properties.WatAccountProperties;
import net.rcetech.md.integrations.platform.baypay.BayPayOrderCreationService;
import net.rcetech.md.integrations.platform.manypay.ManyPayOrderCreationService;
import net.rcetech.md.integrations.platform.paylee.PayLeeProviderService;
import net.rcetech.md.integrations.platform.goatx.GoatxOrderCreationService;
import net.rcetech.md.integrations.platform.gambit.GambitOrderCreationService;
import net.rcetech.md.integrations.platform.rspay.RSPayOrderCreationService;
import net.rcetech.md.integrations.platform.yolo.YoloOrderCreationService;
import net.rcetech.md.integrations.properties.BayPayAccountProperties;
import net.rcetech.md.integrations.properties.ManyPayAccountProperties;
import net.rcetech.md.integrations.properties.PayLeeAccountProperties;
import net.rcetech.md.integrations.properties.GoatxAccountProperties;
import net.rcetech.md.integrations.properties.GambitAccountProperties;
import net.rcetech.md.integrations.properties.RSPayBTAccountProperties;
import net.rcetech.md.integrations.properties.YoloAccountProperties;
import net.rcetech.md.integrations.properties.PayBoxAccountProperties;
import net.rcetech.md.integrations.service.ReceiptService;
import net.rcetech.md.integrations.service.RequestService;
import net.rcetech.md.integrations.service.SignatureService;
import net.rcetech.md.integrations.service.SleepingService;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.meta.provider.ProviderAccountSpec;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Создаёт сервисы площадок для аккаунтов без собственной логики: состав атрибутов берётся
 * из справочника мерчантов (площадка, префикс конфига), свойства привязываются по префиксу.
 * Аккаунт с отличающимся поведением по-прежнему описывается отдельным классом.
 */
@Component
public class ProviderServiceFactory {

    private final Environment environment;

    private final SignatureService signatureService;

    private final CallbackConfig callbackConfig;

    private final SleepingService sleepingService;

    private final ReceiptService receiptService;

    private final RequestService requestService;

    private final ObjectMapper objectMapper;

    private final Map<String, RestClient> restClientsByPrefix = new ConcurrentHashMap<>();

    public ProviderServiceFactory(Environment environment, SignatureService signatureService,
                                  CallbackConfig callbackConfig, SleepingService sleepingService,
                                  ReceiptService receiptService, RequestService requestService,
                                  ObjectMapper objectMapper) {
        this.environment = environment;
        this.signatureService = signatureService;
        this.callbackConfig = callbackConfig;
        this.sleepingService = sleepingService;
        this.receiptService = receiptService;
        this.requestService = requestService;
        this.objectMapper = objectMapper;
    }

    /**
     * Сервис мерчанта, если площадка поддерживает аккаунты без собственного класса.
     * Сервис создаётся через new вне Spring-контекста, поэтому зависимости,
     * которые у Spring-бинов приходят через @Autowired-сеттеры базового класса
     * ({@code RequestService}, {@code ObjectMapper}), инжектим здесь же.
     */
    public Optional<ProviderOrderCreationService> create(ProviderAccount merchant) {
        ProviderAccountSpec spec = ProviderAccountCatalog.of(merchant);
        return createService(merchant, spec).map(this::injectDependencies);
    }

    private Optional<ProviderOrderCreationService> createService(ProviderAccount merchant, ProviderAccountSpec spec) {
        return switch (spec.platform()) {
            case BRIDGEPAY -> Optional.of(bridgePay(merchant, spec));
            case LEVELPAY -> Optional.of(levelPay(merchant, spec));
            case ASGARD -> Optional.of(asgard(merchant, spec));
            case CROCOPAY -> Optional.of(crocoPay(merchant, spec));
            case CUBE -> Optional.of(cube(merchant, spec));
            case PAYBOX -> Optional.of(payBox(merchant, spec));
            case BAYPAY -> Optional.of(bayPay(merchant, spec));
            case MANYPAY -> Optional.of(manyPay(merchant, spec));
            case PAYLEE -> Optional.of(payLee(merchant, spec));
            case GOATX -> Optional.of(goatx(merchant, spec));
            case GAMBIT -> Optional.of(gambit(merchant, spec));
            case RSPAY -> rsPayBt(merchant, spec);
            case YOLO -> Optional.of(yolo(merchant, spec));
            case PAYSCROW -> Optional.of(payscrow(merchant, spec));
            case TRONEX -> tronEx(merchant, spec);
            case WAT -> Optional.of(wat(merchant, spec));
            case NOROS -> Optional.of(noros(merchant, spec));
            case SETTLEX -> Optional.of(settleX(merchant, spec));
            case LOTRIEN -> lotrien(merchant, spec);
            // Платформы с собственными @Service-классами (без фабричного создания).
            case BITZONE, CANPAY, CASHOUT, EVOPAY, FIATCUT, HONEYMONEY,
                    ONLYPAYS, PAYSYNC, PRISMAPAY, SMACKPAY, VIATRUM -> Optional.empty();
        };
    }

    private ProviderOrderCreationService injectDependencies(ProviderOrderCreationService service) {
        service.setRequestService(requestService);
        service.setObjectMapper(objectMapper);
        return service;
    }

    private BridgePayOrderCreationService bridgePay(ProviderAccount merchant, ProviderAccountSpec spec) {
        BridgePayAccountProperties properties = bind(merchant, spec, BridgePayAccountProperties.class, BridgePayAccountProperties::url);
        return new BridgePayOrderCreationService(merchant,
                restClient(spec, properties.url()), properties,
                signatureService, callbackConfig, sleepingService);
    }

    private LevelPayOrderCreationService levelPay(ProviderAccount merchant, ProviderAccountSpec spec) {
        LevelPayAccountProperties properties = bind(merchant, spec, LevelPayAccountProperties.class, LevelPayAccountProperties::url);
        return new LevelPayOrderCreationService(merchant,
                restClient(spec, properties.url()), callbackConfig, properties);
    }

    private AsgardOrderCreationService asgard(ProviderAccount merchant, ProviderAccountSpec spec) {
        AsgardAccountProperties properties = bind(merchant, spec, AsgardAccountProperties.class, AsgardAccountProperties::url);
        return new AsgardOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, signatureService, callbackConfig);
    }

    private CrocoPayOrderCreationService crocoPay(ProviderAccount merchant, ProviderAccountSpec spec) {
        CrocoPayAccountProperties properties = bind(merchant, spec, CrocoPayAccountProperties.class, CrocoPayAccountProperties::url);
        return new CrocoPayOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, callbackConfig);
    }

    private CubeOrderCreationService cube(ProviderAccount merchant, ProviderAccountSpec spec) {
        CubeAccountProperties properties = Binder.get(environment)
                .bind(spec.configPrefix(), Bindable.of(CubeAccountProperties.class))
                .orElse(new CubeAccountProperties(null, null, null));
        return new CubeOrderCreationService(merchant,
                restClient(spec, urlOrBase(merchant, spec, properties.url())),
                properties, callbackConfig);
    }

    private PayBoxOrderCreationService payBox(ProviderAccount merchant, ProviderAccountSpec spec) {
        PayBoxAccountProperties properties = bind(merchant, spec, PayBoxAccountProperties.class, PayBoxAccountProperties::url);
        return new PayBoxOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    private BayPayOrderCreationService bayPay(ProviderAccount merchant, ProviderAccountSpec spec) {
        BayPayAccountProperties properties = Binder.get(environment)
                .bind(spec.configPrefix(), Bindable.of(BayPayAccountProperties.class))
                .orElse(new BayPayAccountProperties(null, null));
        return new BayPayOrderCreationService(merchant,
                restClient(spec, urlOrBase(merchant, spec, properties.url())),
                properties, callbackConfig);
    }

    /**
     * Свой url аккаунта, а при отсутствии — url базовой группы платформы ({@code Platform.baseUrlConfigPrefix()}).
     * Нет url ни там, ни там — аккаунт не сконфигурирован.
     */
    private String urlOrBase(ProviderAccount merchant, ProviderAccountSpec spec, String ownUrl) {
        String basePrefix = spec.platform().baseUrlConfigPrefix();
        String url = StringUtils.hasText(ownUrl)
                ? ownUrl
                : (basePrefix != null ? environment.getProperty(basePrefix + ".url") : null);
        if (!StringUtils.hasText(url)) {
            throw new IllegalStateException(
                    "В конфиге нет url ни в группе '%s', ни в базовой группе '%s' для кабинета %s (платформа %s)".formatted(
                            spec.configPrefix(), basePrefix, merchant.name(), spec.platform()));
        }
        return url;
    }

    /** URL из базовой группы платформы для аккаунтов, не имеющих собственного поля url в конфиге. */
    private String baseUrl(ProviderAccount merchant, ProviderAccountSpec spec) {
        String basePrefix = spec.platform().baseUrlConfigPrefix();
        String url = basePrefix != null ? environment.getProperty(basePrefix + ".url") : null;
        if (!StringUtils.hasText(url)) {
            throw new IllegalStateException(
                    "В конфиге нет url группы '%s' для кабинета %s (платформа %s)".formatted(
                            basePrefix, merchant.name(), spec.platform()));
        }
        return url;
    }

    private ManyPayOrderCreationService manyPay(ProviderAccount merchant, ProviderAccountSpec spec) {
        ManyPayAccountProperties properties = bind(merchant, spec, ManyPayAccountProperties.class, ManyPayAccountProperties::url);
        return new ManyPayOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, callbackConfig);
    }

    private PayLeeProviderService payLee(ProviderAccount merchant, ProviderAccountSpec spec) {
        PayLeeAccountProperties properties = bind(merchant, spec, PayLeeAccountProperties.class, PayLeeAccountProperties::url);
        return new PayLeeProviderService(merchant,
                restClient(spec, properties.url()), properties);
    }

    private GoatxOrderCreationService goatx(ProviderAccount merchant, ProviderAccountSpec spec) {
        GoatxAccountProperties properties = bind(merchant, spec, GoatxAccountProperties.class, GoatxAccountProperties::url);
        return new GoatxOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    private GambitOrderCreationService gambit(ProviderAccount merchant, ProviderAccountSpec spec) {
        GambitAccountProperties properties = bind(merchant, spec, GambitAccountProperties.class, GambitAccountProperties::url);
        return new GambitOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    /**
     * RS_PAY живёт собственным классом RSPayOrderCreationServiceImpl (override body()); фабрика
     * создаёт только аккаунт rs-pay-bt, RestClient строится по базовому url платформы rs-pay.
     */
    private Optional<ProviderOrderCreationService> rsPayBt(ProviderAccount merchant, ProviderAccountSpec spec) {
        RSPayBTAccountProperties properties = bind(merchant, spec, RSPayBTAccountProperties.class);
        return Optional.of(new RSPayOrderCreationService(merchant,
                restClient(spec, baseUrl(merchant, spec)), properties, callbackConfig, signatureService));
    }

    private YoloOrderCreationService yolo(ProviderAccount merchant, ProviderAccountSpec spec) {
        YoloAccountProperties properties = bind(merchant, spec, YoloAccountProperties.class, YoloAccountProperties::url);
        return new YoloOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, callbackConfig);
    }

    private PayscrowOrderCreationService payscrow(ProviderAccount merchant, ProviderAccountSpec spec) {
        PayscrowAccountProperties properties = bind(merchant, spec, PayscrowAccountProperties.class, PayscrowAccountProperties::url);
        return new PayscrowOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    /**
     * TRON_EX_DEEP_LINK живёт собственным классом TronExDeepLinkCreationService (override buildResponse()).
     * У групп tron-ex-bt/qr/pdf нет url — RestClient строится по базовому url платформы (tron-ex-sim).
     */
    private Optional<ProviderOrderCreationService> tronEx(ProviderAccount merchant, ProviderAccountSpec spec) {
        TronExAccountProperties properties = bind(merchant, spec, TronExAccountProperties.class);
        return Optional.of(new TronExOrderCreationService(merchant,
                restClient(spec, baseUrl(merchant, spec)), properties, callbackConfig));
    }

    /** У групп wat-sim/wat-pdf нет url — RestClient строится по базовому url платформы (wat). */
    private WatOrderCreationService wat(ProviderAccount merchant, ProviderAccountSpec spec) {
        WatAccountProperties properties = bind(merchant, spec, WatAccountProperties.class);
        return new WatOrderCreationService(merchant,
                restClient(spec, baseUrl(merchant, spec)), properties, callbackConfig, receiptService);
    }

    private NorosOrderCreationService noros(ProviderAccount merchant, ProviderAccountSpec spec) {
        NorosAccountProperties properties = bind(merchant, spec, NorosAccountProperties.class, NorosAccountProperties::url);
        return new NorosOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    private SettleXOrderCreationService settleX(ProviderAccount merchant, ProviderAccountSpec spec) {
        SettleXAccountProperties properties = bind(merchant, spec, SettleXAccountProperties.class, SettleXAccountProperties::url);
        return new SettleXOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, callbackConfig);
    }

    /** LOTRIEN_PDF живёт собственным классом LotrienPDFOrderCreationService (override sendReceipt()). */
    private Optional<ProviderOrderCreationService> lotrien(ProviderAccount merchant, ProviderAccountSpec spec) {
        LotrienAccountProperties properties = bind(merchant, spec, LotrienAccountProperties.class, LotrienAccountProperties::url);
        return Optional.of(new LotrienOrderCreationService(merchant,
                restClient(spec, properties.url()), properties));
    }

    /** Привязка свойств без проверки url — для аккаунтов, чей RestClient строится по чужой группе. */
    private <T> T bind(ProviderAccount merchant, ProviderAccountSpec spec, Class<T> type) {
        String prefix = spec.configPrefix();
        T properties = Binder.get(environment)
                .bind(prefix, Bindable.of(type))
                .orElse(null);
        if (properties == null) {
            throw new IllegalStateException(
                    "В конфиге нет группы '%s' для мерчанта %s (площадка %s)".formatted(
                            prefix, merchant.name(), spec.platform()));
        }
        return properties;
    }

    private <T> T bind(ProviderAccount merchant, ProviderAccountSpec spec, Class<T> type, Function<T, String> url) {
        String prefix = spec.configPrefix();
        T properties = Binder.get(environment)
                .bind(prefix, Bindable.of(type))
                .orElse(null);
        if (properties == null || !StringUtils.hasText(url.apply(properties))) {
            throw new IllegalStateException(
                    "В конфиге нет группы '%s' для мерчанта %s (площадка %s)".formatted(
                            prefix, merchant.name(), spec.platform()));
        }
        return properties;
    }

    private RestClient restClient(ProviderAccountSpec spec, String url) {
        return restClientsByPrefix.computeIfAbsent(spec.configPrefix(),
                prefix -> RestClientsConfig.get30SecondsReadTimeoutRestClientBuilder().baseUrl(url).build());
    }
}
