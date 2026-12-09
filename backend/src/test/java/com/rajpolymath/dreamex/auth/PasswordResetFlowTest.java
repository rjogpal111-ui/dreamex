package com.rajpolymath.dreamex.auth;

import com.rajpolymath.dreamex.mail.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PasswordResetFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmailService email;

    @BeforeEach
    void emailIsOn() {
        when(email.isConfigured()).thenReturn(true);
        when(email.send(anyString(), anyString(), anyString())).thenReturn(true);
    }

    private String register() throws Exception {
        String username = "rst_" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + username + "@example.com\",\"username\":\"" + username
                                + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        return username + "@example.com";
    }

    private String codeSentTo(String address) {
        // Sign-up also emails a confirmation code, so pick the latest reset email.
        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        verify(email, atLeastOnce()).send(org.mockito.ArgumentMatchers.eq(address), subject.capture(), anyString());
        String latest = subject.getAllValues().stream().filter(s -> s.contains("reset")).reduce((a, b) -> b)
                .orElseThrow();
        Matcher m = Pattern.compile("(\\d{6})").matcher(latest);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private String resetJson(String address, String code, String password) {
        return "{\"email\":\"" + address + "\",\"code\":\"" + code + "\",\"newPassword\":\"" + password + "\"}";
    }

    @Test
    void resetWithEmailedCode() throws Exception {
        String address = register();
        mockMvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + address.toUpperCase() + "\"}"))
                .andExpect(status().isNoContent());
        String code = codeSentTo(address);
        String wrong = code.equals("000000") ? "111111" : "000000";

        mockMvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson(address, wrong, "brandnew123")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson(address, code, "brandnew123")))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + address + "\",\"password\":\"brandnew123\"}"))
                .andExpect(status().isOk());
        // A code works only once.
        mockMvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson(address, code, "another123")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tooManyWrongCodesKillsTheCode() throws Exception {
        String address = register();
        mockMvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + address + "\"}"));
        String code = codeSentTo(address);
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < PasswordResetService.MAX_ATTEMPTS; i++) {
            mockMvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                    .content(resetJson(address, wrong, "brandnew123")));
        }
        mockMvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content(resetJson(address, code, "brandnew123")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownEmailLooksTheSameAndSendsNothing() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody-" + UUID.randomUUID() + "@example.com\"}"))
                .andExpect(status().isNoContent());
        verify(email, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void phoneCanRegisterForPushNotifications() throws Exception {
        String username = "dev_" + UUID.randomUUID().toString().substring(0, 8);
        String body = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + username + "@example.com\",\"username\":\"" + username
                                + "\",\"password\":\"secret123\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body).get("accessToken").asText();

        mockMvc.perform(put("/api/devices").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"fcm-token-" + username + "\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/devices/remove").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"fcm-token-" + username + "\"}"))
                .andExpect(status().isNoContent());
    }
}
