package net.rcetech.md.integrations.platform;

import net.rcetech.md.integrations.config.CallbackConfig;
import net.rcetech.md.integrations.service.ReceiptService;
import net.rcetech.md.integrations.service.RequestService;
import net.rcetech.md.integrations.service.SignatureService;
import net.rcetech.md.integrations.service.SleepingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Фабрика создаёт сервисы через new вне Spring-контекста: @Autowired-сеттеры
 * базового {@link ProviderOrderCreationService} не срабатывают, зависимости
 * инжектит сама фабрика.
 * Регрессия: сервис EXTASY_PAY на сервере падал с NPE «objectMapper is null»
 * при создании ордера.
 */
class ProviderServiceFactoryTest {

    private ProviderServiceFactory factory(MockEnvironment environment) {
        return new ProviderServiceFactory(environment,
                mock(SignatureService.class), mock(CallbackConfig.class),
                mock(SleepingService.class), mock(ReceiptService.class),
                mock(RequestService.class), mock(ObjectMapper.class));
    }

    @Test
    void createdServiceShouldHaveObjectMapperAndRequestServiceInjected() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("extasy-pay.url", "https://api.example.com");
        environment.setProperty("extasy-pay.key", "key");
        environment.setProperty("extasy-pay.secret", "secret");

        Optional<ProviderOrderCreationService> service = factory(environment).create(ProviderAccount.EXTASY_PAY);

        assertTrue(service.isPresent());
        assertNotNull(ReflectionTestUtils.getField(service.get(), "objectMapper"));
        assertNotNull(ReflectionTestUtils.getField(service.get(), "requestService"));
    }

    @Test
    void referencedUrlAccountsShouldHaveDependenciesInjectedToo() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("rs-pay-bt.apiKey", "key");
        environment.setProperty("rs-pay-bt.secret", "secret");
        environment.setProperty("rs-pay.url", "https://api.example.com");

        Optional<ProviderOrderCreationService> service = factory(environment).create(ProviderAccount.RS_PAY_BT);

        assertTrue(service.isPresent());
        assertNotNull(ReflectionTestUtils.getField(service.get(), "objectMapper"));
        assertNotNull(ReflectionTestUtils.getField(service.get(), "requestService"));
    }

    @Test
    void optionalReturningBranchesShouldHaveDependenciesInjectedToo() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("lotrien.url", "https://api.example.com");

        Optional<ProviderOrderCreationService> service = factory(environment).create(ProviderAccount.LOTRIEN_PDF);

        assertTrue(service.isPresent());
        assertNotNull(ReflectionTestUtils.getField(service.get(), "objectMapper"));
        assertNotNull(ReflectionTestUtils.getField(service.get(), "requestService"));
    }

    @Test
    void cubeAccountsShouldTakeUrlFromBaseGroupLikeBeforeTheFactory() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("cube.url", "https://cube.example.com");
        environment.setProperty("cube-sim.key", "key");
        environment.setProperty("cube-sim.privateKey", "privateKey");

        Optional<ProviderOrderCreationService> service = factory(environment).create(ProviderAccount.CUBE_SIM);

        assertTrue(service.isPresent());
        assertNotNull(ReflectionTestUtils.getField(service.get(), "objectMapper"));
        assertNotNull(ReflectionTestUtils.getField(service.get(), "requestService"));
    }

    @Test
    void cubeAccountsShouldBeCreatedEvenWithoutOwnGroup() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("cube.url", "https://cube.example.com");

        Optional<ProviderOrderCreationService> service = factory(environment).create(ProviderAccount.CUBE_HIGH_CHECK);

        assertTrue(service.isPresent());
    }

    @Test
    void bayPayAccountsShouldTakeUrlFromBaseGroupLikeBeforeTheFactory() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("bay-pay.url", "https://baypay.example.com");
        environment.setProperty("bay-pay-high-check.apiKey", "key");

        Optional<ProviderOrderCreationService> service = factory(environment).create(ProviderAccount.BAY_PAY_HIGH_CHECK);

        assertTrue(service.isPresent());
    }

    @Test
    void cubeAccountsShouldFailWithoutUrlInBaseGroupEither() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("cube-sim.key", "key");

        assertThrows(IllegalStateException.class, () -> factory(environment).create(ProviderAccount.CUBE_SIM));
    }

    /**
     * Страж против «молчаливых null» у фабричных сервисов: фабрика создаёт сервисы через {@code new}
     * и вручную вызывает ровно два сеттера ({@code setRequestService}, {@code setObjectMapper}).
     * Любой новый {@code @Autowired} или {@code @Value} на поле/методе в иерархии
     * {@link ProviderOrderCreationService} у фабричного сервиса останется {@code null} — тест упадёт.
     */
    @Test
    void providerOrderCreationServiceHierarchyShouldHaveNoUnexpectedPostConstructionInjections() throws ClassNotFoundException {
        Set<String> knownInjectedSetters = Set.of(
                ProviderOrderCreationService.class.getName() + "#setRequestService",
                ProviderOrderCreationService.class.getName() + "#setObjectMapper"
        );
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
                return true;
            }
        };
        scanner.addIncludeFilter(new AssignableTypeFilter(ProviderOrderCreationService.class));

        Set<BeanDefinition> candidates = scanner.findCandidateComponents("net.rcetech.md.integrations.platform");
        assertTrue(candidates.size() >= 30,
                "Ожидалось не менее 30 классов в иерархии ProviderOrderCreationService, найдено: " + candidates.size());

        List<String> unexpected = new ArrayList<>();
        int matchedKnown = 0;
        for (BeanDefinition candidate : candidates) {
            Class<?> cls = Class.forName(candidate.getBeanClassName());
            for (Field field : cls.getDeclaredFields()) {
                if (field.isAnnotationPresent(Autowired.class) || field.isAnnotationPresent(Value.class)) {
                    unexpected.add("field " + cls.getName() + "#" + field.getName());
                }
            }
            for (Method method : cls.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Autowired.class) || method.isAnnotationPresent(Value.class)) {
                    String signature = cls.getName() + "#" + method.getName();
                    if (knownInjectedSetters.contains(signature)) {
                        matchedKnown++;
                    } else {
                        unexpected.add("method " + signature);
                    }
                }
            }
        }
        assertEquals(knownInjectedSetters.size(), matchedKnown,
                "Ожидалось найти все известные @Autowired-сеттеры базового класса");
        assertTrue(unexpected.isEmpty(),
                "Обнаружены @Autowired/@Value в иерархии ProviderOrderCreationService, не прокинутые через ProviderServiceFactory: "
                        + unexpected);
    }
}
