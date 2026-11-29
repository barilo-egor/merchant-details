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
import net.rcetech.md.integrations.platform.paylee.PayLeeMerchantService;
import net.rcetech.md.integrations.platform.goatx.GoatxMerchantOrderCreationService;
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
import net.rcetech.md.meta.merchant.MerchantCatalog;
import net.rcetech.md.meta.merchant.MerchantSpec;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import tgb.cryptoexchange.commons.enums.Merchant;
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
public class MerchantServiceFactory {

    private final Environment environment;

    private final SignatureService signatureService;

    private final CallbackConfig callbackConfig;

    private final SleepingService sleepingService;

    private final ReceiptService receiptService;

    private final RequestService requestService;

    private final ObjectMapper objectMapper;

    private final Map<String, RestClient> restClientsByPrefix = new ConcurrentHashMap<>();

    public MerchantServiceFactory(Environment environment, SignatureService signatureService,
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
    public Optional<MerchantOrderCreationService> create(Merchant merchant) {
        MerchantSpec spec = MerchantCatalog.of(merchant);
        return createService(merchant, spec).map(this::injectDependencies);
    }

    private Optional<MerchantOrderCreationService> createService(Merchant merchant, MerchantSpec spec) {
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
            default -> Optional.empty();
        };
    }

    private MerchantOrderCreationService injectDependencies(MerchantOrderCreationService service) {
        service.setRequestService(requestService);
        service.setObjectMapper(objectMapper);
        return service;
    }

    private BridgePayOrderCreationService bridgePay(Merchant merchant, MerchantSpec spec) {
        BridgePayAccountProperties properties = bind(merchant, spec, BridgePayAccountProperties.class, BridgePayAccountProperties::url);
        return new BridgePayOrderCreationService(merchant,
                restClient(spec, properties.url()), properties,
                signatureService, callbackConfig, sleepingService);
    }

    private LevelPayOrderCreationService levelPay(Merchant merchant, MerchantSpec spec) {
        LevelPayAccountProperties properties = bind(merchant, spec, LevelPayAccountProperties.class, LevelPayAccountProperties::url);
        return new LevelPayOrderCreationService(merchant,
                restClient(spec, properties.url()), callbackConfig, properties);
    }

    private AsgardOrderCreationService asgard(Merchant merchant, MerchantSpec spec) {
        AsgardAccountProperties properties = bind(merchant, spec, AsgardAccountProperties.class, AsgardAccountProperties::url);
        return new AsgardOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, signatureService, callbackConfig);
    }

    private CrocoPayOrderCreationService crocoPay(Merchant merchant, MerchantSpec spec) {
        CrocoPayAccountProperties properties = bind(merchant, spec, CrocoPayAccountProperties.class, CrocoPayAccountProperties::url);
        return new CrocoPayOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, callbackConfig);
    }

    private CubeOrderCreationService cube(Merchant merchant, MerchantSpec spec) {
        CubeAccountProperties properties = Binder.get(environment)
                .bind(spec.configPrefix(), Bindable.of(CubeAccountProperties.class))
                .orElse(new CubeAccountProperties(null, null, null));
        return new CubeOrderCreationService(merchant,
                restClient(spec, urlOrBase(merchant, spec, MerchantCatalog.of(Merchant.CUBE).configPrefix(), properties.url())),
                properties, callbackConfig);
    }

    private PayBoxOrderCreationService payBox(Merchant merchant, MerchantSpec spec) {
        PayBoxAccountProperties properties = bind(merchant, spec, PayBoxAccountProperties.class, PayBoxAccountProperties::url);
        return new PayBoxOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    private BayPayOrderCreationService bayPay(Merchant merchant, MerchantSpec spec) {
        BayPayAccountProperties properties = Binder.get(environment)
                .bind(spec.configPrefix(), Bindable.of(BayPayAccountProperties.class))
                .orElse(new BayPayAccountProperties(null, null));
        return new BayPayOrderCreationService(merchant,
                restClient(spec, urlOrBase(merchant, spec, MerchantCatalog.of(Merchant.BAY_PAY).configPrefix(), properties.url())),
                properties, callbackConfig);
    }

    /**
     * Свой url аккаунта, а при отсутствии — url базовой группы площадки: варианты
     * cube/bay-pay всегда ходили через RestClient базовой группы (как сейчас wat/tronex),
     * в подгруппах конфига только ключи. Нет url ни там, ни там — аккаунт не сконфигурирован.
     */
    private String urlOrBase(Merchant merchant, MerchantSpec spec, String basePrefix, String ownUrl) {
        String url = StringUtils.hasText(ownUrl)
                ? ownUrl
                : environment.getProperty(basePrefix + ".url");
        if (!StringUtils.hasText(url)) {
            throw new IllegalStateException(
                    "В конфиге нет url ни в группе '%s', ни в базовой группе '%s' для мерчанта %s (площадка %s)".formatted(
                            spec.configPrefix(), basePrefix, merchant.name(), spec.platform()));
        }
        return url;
    }

    private ManyPayOrderCreationService manyPay(Merchant merchant, MerchantSpec spec) {
        ManyPayAccountProperties properties = bind(merchant, spec, ManyPayAccountProperties.class, ManyPayAccountProperties::url);
        return new ManyPayOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, callbackConfig);
    }

    private PayLeeMerchantService payLee(Merchant merchant, MerchantSpec spec) {
        PayLeeAccountProperties properties = bind(merchant, spec, PayLeeAccountProperties.class, PayLeeAccountProperties::url);
        return new PayLeeMerchantService(merchant,
                restClient(spec, properties.url()), properties);
    }

    private GoatxMerchantOrderCreationService goatx(Merchant merchant, MerchantSpec spec) {
        GoatxAccountProperties properties = bind(merchant, spec, GoatxAccountProperties.class, GoatxAccountProperties::url);
        return new GoatxMerchantOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    private GambitOrderCreationService gambit(Merchant merchant, MerchantSpec spec) {
        GambitAccountProperties properties = bind(merchant, spec, GambitAccountProperties.class, GambitAccountProperties::url);
        return new GambitOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    /**
     * RS_PAY живёт собственным классом RSPayOrderCreationServiceImpl (override body()); фабрика
     * создаёт только аккаунт rs-pay-bt. У группы rs-pay-bt нет url — RestClient строится
     * по url группы rs-pay (так же работал общий бин rsPayRestClient).
     */
    private Optional<MerchantOrderCreationService> rsPayBt(Merchant merchant, MerchantSpec spec) {
        RSPayBTAccountProperties properties = bind(merchant, spec, RSPayBTAccountProperties.class);
        String rsPayPrefix = MerchantCatalog.of(Merchant.RS_PAY).configPrefix();
        String url = environment.getProperty(rsPayPrefix + ".url");
        if (!StringUtils.hasText(url)) {
            throw new IllegalStateException(
                    "В конфиге нет url группы '%s' для мерчанта %s (площадка %s)".formatted(
                            rsPayPrefix, merchant.name(), spec.platform()));
        }
        return Optional.of(new RSPayOrderCreationService(merchant,
                restClient(spec, url), properties, callbackConfig, signatureService));
    }

    private YoloOrderCreationService yolo(Merchant merchant, MerchantSpec spec) {
        YoloAccountProperties properties = bind(merchant, spec, YoloAccountProperties.class, YoloAccountProperties::url);
        return new YoloOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, callbackConfig);
    }

    private PayscrowOrderCreationService payscrow(Merchant merchant, MerchantSpec spec) {
        PayscrowAccountProperties properties = bind(merchant, spec, PayscrowAccountProperties.class, PayscrowAccountProperties::url);
        return new PayscrowOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    /**
     * TRON_EX_DEEP_LINK живёт собственным классом TronExDeepLinkCreationService (override buildResponse()).
     * У групп tron-ex-bt/qr/pdf нет url — RestClient строится по url группы tron-ex-sim
     * (так же работал общий бин tronExRestClient).
     */
    private Optional<MerchantOrderCreationService> tronEx(Merchant merchant, MerchantSpec spec) {
        TronExAccountProperties properties = bind(merchant, spec, TronExAccountProperties.class);
        String simPrefix = MerchantCatalog.of(Merchant.TRON_EX_SIM).configPrefix();
        String url = environment.getProperty(simPrefix + ".url");
        if (!StringUtils.hasText(url)) {
            throw new IllegalStateException(
                    "В конфиге нет url группы '%s' для мерчанта %s (площадка %s)".formatted(
                            simPrefix, merchant.name(), spec.platform()));
        }
        return Optional.of(new TronExOrderCreationService(merchant,
                restClient(spec, url), properties, callbackConfig));
    }

    /**
     * У групп wat-sim/wat-pdf нет url — RestClient строится по url группы wat
     * (так же работал общий бин watRestClient).
     */
    private WatOrderCreationService wat(Merchant merchant, MerchantSpec spec) {
        WatAccountProperties properties = bind(merchant, spec, WatAccountProperties.class);
        String watPrefix = MerchantCatalog.of(Merchant.WAT).configPrefix();
        String url = environment.getProperty(watPrefix + ".url");
        if (!StringUtils.hasText(url)) {
            throw new IllegalStateException(
                    "В конфиге нет url группы '%s' для мерчанта %s (площадка %s)".formatted(
                            watPrefix, merchant.name(), spec.platform()));
        }
        return new WatOrderCreationService(merchant,
                restClient(spec, url), properties, callbackConfig, receiptService);
    }

    private NorosOrderCreationService noros(Merchant merchant, MerchantSpec spec) {
        NorosAccountProperties properties = bind(merchant, spec, NorosAccountProperties.class, NorosAccountProperties::url);
        return new NorosOrderCreationService(merchant,
                restClient(spec, properties.url()), properties);
    }

    private SettleXOrderCreationService settleX(Merchant merchant, MerchantSpec spec) {
        SettleXAccountProperties properties = bind(merchant, spec, SettleXAccountProperties.class, SettleXAccountProperties::url);
        return new SettleXOrderCreationService(merchant,
                restClient(spec, properties.url()), properties, callbackConfig);
    }

    /** LOTRIEN_PDF живёт собственным классом LotrienPDFOrderCreationService (override sendReceipt()). */
    private Optional<MerchantOrderCreationService> lotrien(Merchant merchant, MerchantSpec spec) {
        LotrienAccountProperties properties = bind(merchant, spec, LotrienAccountProperties.class, LotrienAccountProperties::url);
        return Optional.of(new LotrienOrderCreationService(merchant,
                restClient(spec, properties.url()), properties));
    }

    /** Привязка свойств без проверки url — для аккаунтов, чей RestClient строится по чужой группе. */
    private <T> T bind(Merchant merchant, MerchantSpec spec, Class<T> type) {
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

    private <T> T bind(Merchant merchant, MerchantSpec spec, Class<T> type, Function<T, String> url) {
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

    private RestClient restClient(MerchantSpec spec, String url) {
        return restClientsByPrefix.computeIfAbsent(spec.configPrefix(),
                prefix -> RestClientsConfig.get30SecondsReadTimeoutRestClientBuilder().baseUrl(url).build());
    }
}
