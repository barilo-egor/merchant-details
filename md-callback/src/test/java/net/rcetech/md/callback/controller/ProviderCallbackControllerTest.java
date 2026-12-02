package net.rcetech.md.callback.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.integrations.platform.CallbackDecryptService;
import net.rcetech.md.integrations.properties.PayLeePropertiesImpl;
import net.rcetech.md.callback.callback.ProviderCallbackService;
import net.rcetech.md.meta.exception.BadRequestException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ProviderCallbackController.class)
@ExtendWith(MockitoExtension.class)
class ProviderCallbackControllerTest {

    @MockitoBean
    private Map<ProviderAccount, CallbackDecryptService> callbackDecryptServiceMap;

    @MockitoBean
    private ProviderCallbackService merchantCallbackService;

    @MockitoBean
    private PayLeePropertiesImpl payLeeProperties;

    @Autowired
    private MockMvc mockMvc;

    @ValueSource(strings = {
            "qwerty123", "f820e164-97f9-4098-9b4d-74707bcbee1b", ""
    })
    @ParameterizedTest
    void callbackShouldReturn403IfWrongSecret(String secret) throws Exception {
        mockMvc.perform(post("/merchant-details/callback")
                        .queryParam("merchant", ProviderAccount.ALFA_TEAM.name())
                        .queryParam("secret", secret)
                        .content("body"))
                .andExpect(status().isForbidden());
    }

    @CsvSource(delimiter = ';', textBlock = """
            ALFA_TEAM;{"someField":"someValue"}
            SETTLE_X;{"someField2":"someValue2"}
            """)
    @ParameterizedTest
    void callbackShouldReturn200IfSecretAccessed(ProviderAccount merchant, String body) throws Exception {
        mockMvc.perform(post("/merchant-details/callback")
                        .queryParam("merchant", merchant.name())
                        .queryParam("secret", "test-callback-secret")
                        .content(body))
                .andExpect(status().isOk());
        verify(merchantCallbackService).updateStatus(merchant, body);
    }

    @ValueSource(strings = {
            "qwerty123", "f820e164-97f9-4098-9b4d-74707bcbee1b", ""
    })
    @ParameterizedTest
    void crocoPayShouldReturn403IfWrongSecret(String secret) throws Exception {
        mockMvc.perform(post("/merchant-details/callback/crocoPay")
                        .queryParam("dealId", String.valueOf(1000))
                        .queryParam("secret", secret)
                        .content("body"))
                .andExpect(status().isForbidden());
    }

    @CsvSource(textBlock = """
            {"someField":"someValue"},52915
            {"someField2":"someValue2"},12506
            """)
    @ParameterizedTest
    void crocoPayShouldReturn200IfSecretAccessed(String body, Long dealId) throws Exception {
        mockMvc.perform(post("/merchant-details/callback/" + ProviderAccount.CROCO_PAY)
                        .queryParam("secret", "test-callback-secret")
                        .queryParam("dealId", String.valueOf(dealId))
                        .content(body))
                .andExpect(status().isOk());
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(merchantCallbackService).updateStatus(eq(ProviderAccount.CROCO_PAY), bodyCaptor.capture());
        assertEquals("{\"id\":\"" + dealId + "\",\"status\":\"SUCCESS\"}", bodyCaptor.getValue());
    }

    @Test
    @DisplayName("BadRequestException должен превращаться в ответ 400 с текстом ошибки.")
    void callbackShouldReturn400IfBadRequestException() throws Exception {
        doThrow(new BadRequestException("Некорректный callback")).when(merchantCallbackService)
                .updateStatus(ProviderAccount.ALFA_TEAM, "body");

        mockMvc.perform(post("/merchant-details/callback")
                        .queryParam("merchant", ProviderAccount.ALFA_TEAM.name())
                        .queryParam("secret", "test-callback-secret")
                        .content("body"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Некорректный callback"));
    }
}
