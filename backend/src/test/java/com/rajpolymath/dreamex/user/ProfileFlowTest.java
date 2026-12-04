package com.rajpolymath.dreamex.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProfileFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record Account(String username, String token) {
    }

    private Account register(String prefix) throws Exception {
        String id = UUID.randomUUID().toString().substring(0, 8);
        String username = prefix + "_" + id;
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s@example.com","username":"%s","password":"secret123"}
                                """.formatted(username, username)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Account(username, objectMapper.readTree(body).get("accessToken").asText());
    }

    private String bearer(Account account) {
        return "Bearer " + account.token();
    }

    @Test
    void updateDisplayNameAndBio() throws Exception {
        Account raj = register("raj");

        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(raj))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"  Raj Polymath \",\"bio\":\"Building Dreamex\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Raj Polymath"))
                .andExpect(jsonPath("$.bio").value("Building Dreamex"))
                .andExpect(jsonPath("$.email").exists());

        // Fields not sent stay the same; an empty bio clears it.
        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(raj))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bio\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Raj Polymath"))
                .andExpect(jsonPath("$.bio").doesNotExist());
    }

    @Test
    void emptyDisplayNameFallsBackToUsername() throws Exception {
        Account raj = register("raj");
        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(raj))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value(raj.username()));
    }

    @Test
    void invalidProfileInputIsRejected() throws Exception {
        Account raj = register("raj");
        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(raj))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bio\":\"" + "x".repeat(161) + "\",\"avatarUrl\":\"http://insecure.example\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.bio").exists())
                .andExpect(jsonPath("$.fieldErrors.avatarUrl").exists());
    }

    @Test
    void publicProfileHidesEmail() throws Exception {
        Account raj = register("raj");
        Account viewer = register("viewer");

        mockMvc.perform(get("/api/users/" + raj.username()).header("Authorization", bearer(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(raj.username()))
                .andExpect(jsonPath("$.email").doesNotExist());

        mockMvc.perform(get("/api/users/nobody_" + UUID.randomUUID().toString().substring(0, 8))
                        .header("Authorization", bearer(viewer)))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchFindsPeopleByUsernameStart() throws Exception {
        Account target = register("findme");
        Account viewer = register("viewer");

        mockMvc.perform(get("/api/users/search").param("q", "@" + target.username().substring(0, 10).toUpperCase())
                        .header("Authorization", bearer(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem(target.username())))
                .andExpect(jsonPath("$[0].email").doesNotExist());

        mockMvc.perform(get("/api/users/search").param("q", "  ").header("Authorization", bearer(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void profilesNeedLogin() throws Exception {
        mockMvc.perform(get("/api/users/search").param("q", "raj")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/users/me").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reservedUsernamesCannotBeTaken() throws Exception {
        String id = UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"me" + id + "@example.com\",\"username\":\"Search\",\"password\":\"secret123\"}"))
                .andExpect(status().isConflict());
    }
}
