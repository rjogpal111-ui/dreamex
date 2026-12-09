package com.rajpolymath.dreamex.moderation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ModerationFlowTest {

    private static final String ADMIN_USERNAME = "mod_" + UUID.randomUUID().toString().substring(0, 8);

    @DynamicPropertySource
    static void admins(DynamicPropertyRegistry registry) {
        registry.add("dreamex.admin-emails", () -> " someone@else.com, " + ADMIN_USERNAME.toUpperCase() + "@example.com");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record Account(String username, String token) {
        String bearer() {
            return "Bearer " + token;
        }
    }

    private Account register(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + username + "@example.com\",\"username\":\"" + username
                                + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Account(username, objectMapper.readTree(body).get("accessToken").asText());
    }

    private Account register() throws Exception {
        return register("usr_" + UUID.randomUUID().toString().substring(0, 8));
    }

    private Account admin() throws Exception {
        try {
            return login(ADMIN_USERNAME);
        } catch (AssertionError notYetRegistered) {
            return register(ADMIN_USERNAME);
        }
    }

    private Account login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + username + "@example.com\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new Account(username, objectMapper.readTree(body).get("accessToken").asText());
    }

    private long postVideo(Account account) throws Exception {
        String ticket = mockMvc.perform(post("/api/uploads/ticket").param("type", "video")
                        .header("Authorization", account.bearer()))
                .andReturn().getResponse().getContentAsString();
        String publicId = objectMapper.readTree(ticket).get("publicId").asText();
        String created = mockMvc.perform(post("/api/videos").header("Authorization", account.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"publicId\":\"" + publicId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(created).get("id").asLong();
    }

    private void report(Account reporter, String json) throws Exception {
        mockMvc.perform(post("/api/reports").header("Authorization", reporter.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    /** The id of the open report with this reason. */
    private long openReportId(Account admin, String reason) throws Exception {
        for (int page = 0; ; page++) {
            String body = mockMvc.perform(get("/api/admin/reports").param("page", String.valueOf(page))
                            .header("Authorization", admin.bearer()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            JsonNode list = objectMapper.readTree(body);
            if (list.isEmpty()) throw new AssertionError("No open report: " + reason);
            for (JsonNode r : list) {
                if (r.get("reason").asText().equals(reason)) return r.get("id").asLong();
            }
        }
    }

    @Test
    void onlyModeratorsSeeReports() throws Exception {
        Account someone = register();
        mockMvc.perform(get("/api/admin/reports").header("Authorization", someone.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/me").header("Authorization", someone.bearer()))
                .andExpect(jsonPath("$.admin").value(false));
        mockMvc.perform(get("/api/users/me").header("Authorization", admin().bearer()))
                .andExpect(jsonPath("$.admin").value(true));
    }

    @Test
    void dismissClosesOnlyThatReport() throws Exception {
        Account admin = admin();
        Account reporter = register();
        Account author = register();
        long video = postVideo(author);
        String reason = "dismiss-me " + UUID.randomUUID();
        report(reporter, "{\"videoId\":" + video + ",\"reason\":\"" + reason + "\"}");

        long id = openReportId(admin, reason);
        mockMvc.perform(post("/api/admin/reports/" + id + "/dismiss").header("Authorization", admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISMISSED"))
                .andExpect(jsonPath("$.resolvedByUsername").value(ADMIN_USERNAME));
        // Already dealt with.
        mockMvc.perform(post("/api/admin/reports/" + id + "/dismiss").header("Authorization", admin.bearer()))
                .andExpect(status().isBadRequest());
        // The video stays up.
        mockMvc.perform(get("/api/videos/" + video).header("Authorization", reporter.bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/reports").param("status", "closed").header("Authorization", admin.bearer()))
                .andExpect(jsonPath("$[*].id", hasItem((int) id)));
    }

    @Test
    void removeVideoTakesItDownAndClosesEveryReportAboutIt() throws Exception {
        Account admin = admin();
        Account first = register();
        Account second = register();
        Account author = register();
        long video = postVideo(author);
        String reason = "remove-me " + UUID.randomUUID();
        report(first, "{\"videoId\":" + video + ",\"reason\":\"" + reason + "\"}");
        report(second, "{\"videoId\":" + video + ",\"reason\":\"also " + reason + "\"}");

        long id = openReportId(admin, reason);
        JsonNode found = null;
        for (int page = 0; found == null; page++) {
            String body = mockMvc.perform(get("/api/admin/reports").param("page", String.valueOf(page))
                            .header("Authorization", admin.bearer()))
                    .andReturn().getResponse().getContentAsString();
            for (JsonNode r : objectMapper.readTree(body)) {
                if (r.get("id").asLong() == id) found = r;
            }
        }
        assertThat(found.get("video").get("id").asLong()).isEqualTo(video);
        assertThat(found.get("reportedUser").get("username").asText()).isEqualTo(author.username());
        assertThat(found.get("reportsOnTarget").asLong()).isEqualTo(2);

        mockMvc.perform(post("/api/admin/reports/" + id + "/remove-video").header("Authorization", admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("VIDEO_REMOVED"));
        mockMvc.perform(get("/api/videos/" + video).header("Authorization", first.bearer()))
                .andExpect(status().isNotFound());
        // The second report about the same video was closed too.
        org.junit.jupiter.api.Assertions.assertThrows(AssertionError.class,
                () -> openReportId(admin, "also " + reason));
    }

    @Test
    void banHidesThePersonAndStopsTheirLogin() throws Exception {
        Account admin = admin();
        Account reporter = register();
        Account troll = register();
        long video = postVideo(troll);
        String reason = "ban-me " + UUID.randomUUID();
        report(reporter, "{\"username\":\"" + troll.username() + "\",\"reason\":\"" + reason + "\"}");

        long id = openReportId(admin, reason);
        mockMvc.perform(post("/api/admin/reports/" + id + "/ban-user").header("Authorization", admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("USER_BANNED"))
                .andExpect(jsonPath("$.reportedUser.banned").value(true));

        // Their old token and new logins stop working.
        mockMvc.perform(get("/api/users/me").header("Authorization", troll.bearer()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("suspended")));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + troll.username() + "@example.com\",\"password\":\"secret123\"}"))
                .andExpect(status().isForbidden());
        // Their profile and videos are hidden.
        mockMvc.perform(get("/api/users/" + troll.username()).header("Authorization", reporter.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/videos").header("Authorization", reporter.bearer()))
                .andExpect(jsonPath("$[*].id", not(hasItem((int) video))));

        mockMvc.perform(post("/api/admin/users/" + troll.username() + "/unban").header("Authorization", admin.bearer()))
                .andExpect(status().isNoContent());
        login(troll.username());
        mockMvc.perform(get("/api/videos/" + video).header("Authorization", reporter.bearer()))
                .andExpect(status().isOk());
    }

    @Test
    void moderatorsCannotBeBannedFromAReport() throws Exception {
        Account admin = admin();
        Account reporter = register();
        String reason = "ban-the-mod " + UUID.randomUUID();
        report(reporter, "{\"username\":\"" + ADMIN_USERNAME + "\",\"reason\":\"" + reason + "\"}");
        long id = openReportId(admin, reason);
        mockMvc.perform(post("/api/admin/reports/" + id + "/ban-user").header("Authorization", admin.bearer()))
                .andExpect(status().isBadRequest());
    }
}
