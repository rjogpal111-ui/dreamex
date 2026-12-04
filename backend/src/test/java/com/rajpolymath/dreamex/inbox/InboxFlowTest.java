package com.rajpolymath.dreamex.inbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InboxFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record Account(String username, String token) {
        String bearer() {
            return "Bearer " + token;
        }
    }

    private Account register() throws Exception {
        String username = "inb_" + UUID.randomUUID().toString().substring(0, 8);
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s@example.com","username":"%s","password":"secret123"}
                                """.formatted(username, username)))
                .andExpect(status().isCreated())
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

    @Test
    void likeCommentAndFollowCreateNotifications() throws Exception {
        Account creator = register();
        Account fan = register();
        long video = postVideo(creator);

        mockMvc.perform(put("/api/videos/" + video + "/like").header("Authorization", fan.bearer()));
        // Unlike and like again: still one like notification.
        mockMvc.perform(delete("/api/videos/" + video + "/like").header("Authorization", fan.bearer()));
        mockMvc.perform(put("/api/videos/" + video + "/like").header("Authorization", fan.bearer()));
        mockMvc.perform(post("/api/videos/" + video + "/comments").header("Authorization", fan.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Great!\"}"));
        mockMvc.perform(put("/api/users/" + creator.username() + "/follow").header("Authorization", fan.bearer()));
        // Your own like makes no notification.
        mockMvc.perform(put("/api/videos/" + video + "/like").header("Authorization", creator.bearer()));

        mockMvc.perform(get("/api/inbox/unread").header("Authorization", creator.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifications").value(3))
                .andExpect(jsonPath("$.messages").value(0));

        mockMvc.perform(get("/api/notifications").header("Authorization", creator.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].type").value("FOLLOW"))
                .andExpect(jsonPath("$[0].actor.username").value(fan.username()))
                .andExpect(jsonPath("$[1].type").value("COMMENT"))
                .andExpect(jsonPath("$[1].text").value("Great!"))
                .andExpect(jsonPath("$[1].videoId").value(video))
                .andExpect(jsonPath("$[2].type").value("LIKE"))
                .andExpect(jsonPath("$[2].read").value(false));

        mockMvc.perform(post("/api/notifications/read-all").header("Authorization", creator.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/inbox/unread").header("Authorization", creator.bearer()))
                .andExpect(jsonPath("$.notifications").value(0));

        // The fan got nothing.
        mockMvc.perform(get("/api/notifications").header("Authorization", fan.bearer()))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void directMessages() throws Exception {
        Account raj = register();
        Account priya = register();

        mockMvc.perform(post("/api/messages/" + priya.username()).header("Authorization", raj.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\" Hi Priya! \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value("Hi Priya!"))
                .andExpect(jsonPath("$.fromMe").value(true));
        mockMvc.perform(post("/api/messages/" + priya.username()).header("Authorization", raj.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Seen my video?\"}"));

        mockMvc.perform(get("/api/inbox/unread").header("Authorization", priya.bearer()))
                .andExpect(jsonPath("$.messages").value(2));

        mockMvc.perform(get("/api/messages").header("Authorization", priya.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].with.username").value(raj.username()))
                .andExpect(jsonPath("$[0].lastMessage").value("Seen my video?"))
                .andExpect(jsonPath("$[0].lastFromMe").value(false))
                .andExpect(jsonPath("$[0].unreadCount").value(2));

        // Opening the chat shows newest first and marks them read.
        mockMvc.perform(get("/api/messages/" + raj.username()).header("Authorization", priya.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].body").value("Seen my video?"))
                .andExpect(jsonPath("$[0].fromMe").value(false));
        mockMvc.perform(get("/api/inbox/unread").header("Authorization", priya.bearer()))
                .andExpect(jsonPath("$.messages").value(0));

        mockMvc.perform(post("/api/messages/" + raj.username()).header("Authorization", priya.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Yes, loved it\"}"));
        mockMvc.perform(get("/api/messages").header("Authorization", raj.bearer()))
                .andExpect(jsonPath("$[0].lastMessage").value("Yes, loved it"))
                .andExpect(jsonPath("$[0].unreadCount").value(1));
    }

    @Test
    void messageRules() throws Exception {
        Account raj = register();
        mockMvc.perform(post("/api/messages/" + raj.username()).header("Authorization", raj.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"me\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/messages/nobody_" + UUID.randomUUID().toString().substring(0, 8))
                        .header("Authorization", raj.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"hi\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/messages")).andExpect(status().isUnauthorized());
    }
}
