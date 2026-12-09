package com.rajpolymath.dreamex.video;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FeedRankingTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FeedRanker ranker;

    private record Account(String username, String token) {
        String bearer() {
            return "Bearer " + token;
        }
    }

    private Account register() throws Exception {
        String username = "rank_" + UUID.randomUUID().toString().substring(0, 8);
        String body = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + username + "@example.com\",\"username\":\"" + username
                                + "\",\"password\":\"secret123\"}"))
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

    /** Where each of the two videos appears in the feed (searching page by page). */
    private int[] positions(Account viewer, String sort, long first, long second) throws Exception {
        int[] found = {-1, -1};
        int index = 0;
        for (int page = 0; found[0] < 0 || found[1] < 0; page++) {
            String body = mockMvc.perform(get("/api/videos").param("sort", sort).param("page", String.valueOf(page))
                            .header("Authorization", viewer.bearer()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            JsonNode list = objectMapper.readTree(body);
            if (list.isEmpty()) throw new AssertionError("Videos missing from the " + sort + " feed");
            for (JsonNode v : list) {
                if (v.get("id").asLong() == first) found[0] = index;
                if (v.get("id").asLong() == second) found[1] = index;
                index++;
            }
        }
        return found;
    }

    @Test
    void scoreRisesWithEngagementAndFallsWithAge() {
        assertThat(FeedRanker.score(5, 0, 0, 1)).isGreaterThan(FeedRanker.score(0, 0, 0, 1));
        assertThat(FeedRanker.score(0, 2, 0, 1)).isGreaterThan(FeedRanker.score(0, 0, 10, 1));
        assertThat(FeedRanker.score(3, 1, 20, 1)).isGreaterThan(FeedRanker.score(3, 1, 20, 48));
        // A day-old hit still beats a brand-new video nobody has reacted to.
        assertThat(FeedRanker.score(50, 10, 500, 24)).isGreaterThan(FeedRanker.score(0, 0, 0, 0));
    }

    @Test
    void forYouPutsTheLikedVideoAboveANewerQuietOne() throws Exception {
        Account author = register();
        long liked = postVideo(author);
        long quiet = postVideo(author); // newer
        for (int i = 0; i < 3; i++) {
            Account fan = register();
            mockMvc.perform(put("/api/videos/" + liked + "/like").header("Authorization", fan.bearer()))
                    .andExpect(status().isOk());
        }
        Account viewer = register();

        int[] newest = positions(viewer, "new", liked, quiet);
        assertThat(newest[1]).isLessThan(newest[0]);

        ranker.recompute();
        int[] ranked = positions(viewer, "top", liked, quiet);
        assertThat(ranked[0]).isLessThan(ranked[1]);
    }

    @Test
    void viewsCountOncePerPersonAndNotForTheAuthor() throws Exception {
        Account author = register();
        Account viewer = register();
        Account other = register();
        long video = postVideo(author);

        mockMvc.perform(post("/api/videos/" + video + "/view").header("Authorization", author.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/videos/" + video + "/view").header("Authorization", viewer.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/videos/" + video + "/view").header("Authorization", viewer.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/videos/" + video + "/view").header("Authorization", other.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/videos/" + video).header("Authorization", viewer.bearer()))
                .andExpect(jsonPath("$.viewCount").value(2));
        mockMvc.perform(post("/api/videos/999999999/view").header("Authorization", viewer.bearer()))
                .andExpect(status().isNotFound());
    }
}
