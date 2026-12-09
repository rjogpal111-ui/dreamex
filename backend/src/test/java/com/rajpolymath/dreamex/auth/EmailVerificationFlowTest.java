package com.rajpolymath.dreamex.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EmailVerificationFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private EmailService email;

    @BeforeEach
    void emailIsOn() {
        when(email.isConfigured()).thenReturn(true);
        when(email.send(anyString(), anyString(), anyString())).thenReturn(true);
    }

    private record Account(String username, String email, String token) {
        String bearer() {
            return "Bearer " + token;
        }
    }

    private Account register() throws Exception {
        String username = "ver_" + UUID.randomUUID().toString().substring(0, 8);
        String address = username + "@example.com";
        String body = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + address + "\",\"username\":\"" + username
                                + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.emailVerified").value(false))
                .andReturn().getResponse().getContentAsString();
        return new Account(username, address, objectMapper.readTree(body).get("accessToken").asText());
    }

    private String latestCode(String address) {
        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        verify(email, atLeastOnce()).send(eq(address), subject.capture(), anyString());
        Matcher m = Pattern.compile("(\\d{6})").matcher(subject.getAllValues().get(subject.getAllValues().size() - 1));
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void newAccountCanLookButNotPostUntilEmailIsConfirmed() throws Exception {
        Account me = register();
        Account other = register();
        String code = latestCode(me.email());
        String wrong = code.equals("000000") ? "111111" : "000000";

        // Looking around is fine.
        mockMvc.perform(get("/api/videos").header("Authorization", me.bearer())).andExpect(status().isOk());
        // Following, uploading and messaging wait for the code.
        mockMvc.perform(put("/api/users/" + other.username() + "/follow").header("Authorization", me.bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("confirm your email")));
        mockMvc.perform(post("/api/uploads/ticket").param("type", "video").header("Authorization", me.bearer()))
                .andExpect(status().isForbidden());
        // Push registration still works, so the phone gets notifications once confirmed.
        mockMvc.perform(put("/api/devices").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"fcm-" + me.username() + "\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/users/me/verify-email").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + wrong + "\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/users/me/verify-email").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true));

        mockMvc.perform(put("/api/users/" + other.username() + "/follow").header("Authorization", me.bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users/me").header("Authorization", me.bearer()))
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void resendIsLimitedToOneAMinute() throws Exception {
        Account me = register();
        mockMvc.perform(post("/api/users/me/verify-email/resend").header("Authorization", me.bearer()))
                .andExpect(status().isBadRequest());
        verify(email, times(1)).send(eq(me.email()), anyString(), anyString());
    }

    @Test
    void tooManyWrongCodesKillsTheCode() throws Exception {
        Account me = register();
        String code = latestCode(me.email());
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < EmailVerificationService.MAX_ATTEMPTS; i++) {
            mockMvc.perform(post("/api/users/me/verify-email").header("Authorization", me.bearer())
                    .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + wrong + "\"}"));
        }
        mockMvc.perform(post("/api/users/me/verify-email").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passwordResetAlsoConfirmsTheEmail() throws Exception {
        Account me = register();
        mockMvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + me.email() + "\"}")).andExpect(status().isNoContent());
        String code = latestCode(me.email());
        mockMvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + me.email() + "\",\"code\":\"" + code
                                + "\",\"newPassword\":\"brandnew123\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/users/me").header("Authorization", me.bearer()))
                .andExpect(jsonPath("$.emailVerified").value(true));
    }
}
