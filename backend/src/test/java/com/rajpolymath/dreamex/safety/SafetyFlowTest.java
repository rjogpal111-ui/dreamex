package com.rajpolymath.dreamex.safety;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SafetyFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record Account(String username, String email, String token) {
        String bearer() {
            return "Bearer " + token;
        }
    }

    private Account register() throws Exception {
        String username = "saf_" + UUID.randomUUID().toString().substring(0, 8);
        String email = username + "@example.com";
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","username":"%s","password":"secret123"}
                                """.formatted(email, username)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Account(username, email, objectMapper.readTree(body).get("accessToken").asText());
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

    @Test
    void blockingHidesVideosAndStopsMessagesAndFollows() throws Exception {
        Account me = register();
        Account troll = register();
        long trollVideo = postVideo(troll);
        mockMvc.perform(put("/api/users/" + troll.username() + "/follow").header("Authorization", me.bearer()));

        mockMvc.perform(get("/api/videos").header("Authorization", me.bearer()))
                .andExpect(jsonPath("$[*].id", hasItem((int) trollVideo)));

        mockMvc.perform(put("/api/users/" + troll.username() + "/block").header("Authorization", me.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/videos").header("Authorization", me.bearer()))
                .andExpect(jsonPath("$[*].id", not(hasItem((int) trollVideo))));
        mockMvc.perform(get("/api/users/" + troll.username()).header("Authorization", me.bearer()))
                .andExpect(jsonPath("$.blockedByMe").value(true))
                .andExpect(jsonPath("$.followedByMe").value(false));
        mockMvc.perform(post("/api/messages/" + me.username()).header("Authorization", troll.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"hey\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/users/" + me.username() + "/follow").header("Authorization", troll.bearer()))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/users/" + troll.username() + "/block").header("Authorization", me.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/videos").header("Authorization", me.bearer()))
                .andExpect(jsonPath("$[*].id", hasItem((int) trollVideo)));

        mockMvc.perform(put("/api/users/" + me.username() + "/block").header("Authorization", me.bearer()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportVideoOrUser() throws Exception {
        Account me = register();
        Account other = register();
        long video = postVideo(other);

        mockMvc.perform(post("/api/reports").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"videoId\":" + video + ",\"reason\":\"Spam\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/reports").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + other.username() + "\",\"reason\":\"Rude messages\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/reports").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"?\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changePassword() throws Exception {
        Account me = register();
        mockMvc.perform(post("/api/users/me/password").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrongpass\",\"newPassword\":\"newsecret456\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users/me/password").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"secret123\",\"newPassword\":\"newsecret456\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + me.email() + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + me.email() + "\",\"password\":\"newsecret456\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void deleteAccountRemovesEverything() throws Exception {
        Account me = register();
        Account friend = register();
        long myVideo = postVideo(me);
        long friendVideo = postVideo(friend);
        mockMvc.perform(put("/api/videos/" + friendVideo + "/like").header("Authorization", me.bearer()));
        mockMvc.perform(post("/api/videos/" + friendVideo + "/comments").header("Authorization", me.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"bye\"}"));
        mockMvc.perform(put("/api/users/" + friend.username() + "/follow").header("Authorization", me.bearer()));
        mockMvc.perform(post("/api/messages/" + friend.username()).header("Authorization", me.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"hi\"}"));
        mockMvc.perform(put("/api/videos/" + myVideo + "/like").header("Authorization", friend.bearer()));

        mockMvc.perform(post("/api/users/me/delete").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"nope1234\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users/me/delete").header("Authorization", me.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"secret123\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/videos/" + myVideo).header("Authorization", friend.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/" + me.username()).header("Authorization", friend.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/videos/" + friendVideo).header("Authorization", friend.bearer()))
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.commentCount").value(0));
        mockMvc.perform(get("/api/users/" + friend.username()).header("Authorization", friend.bearer()))
                .andExpect(jsonPath("$.followerCount").value(0));
        mockMvc.perform(get("/api/messages").header("Authorization", friend.bearer()))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + me.email() + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isUnauthorized());
    }
}
