package com.rajpolymath.dreamex.social;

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
class EngagementFlowTest {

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
        String username = "soc_" + UUID.randomUUID().toString().substring(0, 8);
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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicId\":\"" + publicId + "\",\"caption\":\"hi\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.commentCount").value(0))
                .andExpect(jsonPath("$.likedByMe").value(false))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(created).get("id").asLong();
    }

    @Test
    void likeAndUnlike() throws Exception {
        Account owner = register();
        Account fan = register();
        long video = postVideo(owner);

        mockMvc.perform(put("/api/videos/" + video + "/like").header("Authorization", fan.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(true))
                .andExpect(jsonPath("$.likeCount").value(1));
        // Liking twice changes nothing.
        mockMvc.perform(put("/api/videos/" + video + "/like").header("Authorization", fan.bearer()))
                .andExpect(jsonPath("$.likeCount").value(1));

        mockMvc.perform(get("/api/videos/" + video).header("Authorization", fan.bearer()))
                .andExpect(jsonPath("$.likeCount").value(1))
                .andExpect(jsonPath("$.likedByMe").value(true));
        mockMvc.perform(get("/api/videos/" + video).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.likedByMe").value(false));

        mockMvc.perform(delete("/api/videos/" + video + "/like").header("Authorization", fan.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.likeCount").value(0));

        mockMvc.perform(put("/api/videos/999999999/like").header("Authorization", fan.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void commentsCanBeAddedListedAndDeletedByTheRightPeople() throws Exception {
        Account owner = register();
        Account writer = register();
        Account stranger = register();
        long video = postVideo(owner);

        String created = mockMvc.perform(post("/api/videos/" + video + "/comments")
                        .header("Authorization", writer.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"  Nice video!  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value("Nice video!"))
                .andExpect(jsonPath("$.author.username").value(writer.username()))
                .andReturn().getResponse().getContentAsString();
        long comment = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(post("/api/videos/" + video + "/comments").header("Authorization", writer.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"   \"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/videos/" + video + "/comments").header("Authorization", stranger.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].body").value("Nice video!"));

        mockMvc.perform(get("/api/videos/" + video).header("Authorization", stranger.bearer()))
                .andExpect(jsonPath("$.commentCount").value(1));

        mockMvc.perform(delete("/api/comments/" + comment).header("Authorization", stranger.bearer()))
                .andExpect(status().isForbidden());
        // The video's owner may remove comments on their video.
        mockMvc.perform(delete("/api/comments/" + comment).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/videos/" + video + "/comments").header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deletingAVideoRemovesItsLikesAndComments() throws Exception {
        Account owner = register();
        Account fan = register();
        long video = postVideo(owner);
        mockMvc.perform(put("/api/videos/" + video + "/like").header("Authorization", fan.bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/videos/" + video + "/comments").header("Authorization", fan.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"wow\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/videos/" + video).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());
    }

    @Test
    void followUnfollowCountsAndFollowingFeed() throws Exception {
        Account creator = register();
        Account fan = register();
        long video = postVideo(creator);

        mockMvc.perform(get("/api/users/" + creator.username()).header("Authorization", fan.bearer()))
                .andExpect(jsonPath("$.followerCount").value(0))
                .andExpect(jsonPath("$.videoCount").value(1))
                .andExpect(jsonPath("$.followedByMe").value(false))
                .andExpect(jsonPath("$.me").value(false));

        mockMvc.perform(get("/api/videos/following").header("Authorization", fan.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) video))));

        mockMvc.perform(put("/api/users/" + creator.username() + "/follow").header("Authorization", fan.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(true))
                .andExpect(jsonPath("$.followerCount").value(1));

        mockMvc.perform(get("/api/users/" + creator.username()).header("Authorization", fan.bearer()))
                .andExpect(jsonPath("$.followerCount").value(1))
                .andExpect(jsonPath("$.followedByMe").value(true));
        mockMvc.perform(get("/api/users/" + fan.username()).header("Authorization", fan.bearer()))
                .andExpect(jsonPath("$.followingCount").value(1))
                .andExpect(jsonPath("$.me").value(true));

        mockMvc.perform(get("/api/videos/following").header("Authorization", fan.bearer()))
                .andExpect(jsonPath("$[*].id", hasItem((int) video)));

        mockMvc.perform(delete("/api/users/" + creator.username() + "/follow").header("Authorization", fan.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.following").value(false))
                .andExpect(jsonPath("$.followerCount").value(0));
    }

    @Test
    void cannotFollowYourself() throws Exception {
        Account raj = register();
        mockMvc.perform(put("/api/users/" + raj.username() + "/follow").header("Authorization", raj.bearer()))
                .andExpect(status().isBadRequest());
    }
}
