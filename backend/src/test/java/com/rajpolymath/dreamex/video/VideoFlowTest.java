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

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class VideoFlowTest {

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
        String username = "vid_" + UUID.randomUUID().toString().substring(0, 8);
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s@example.com","username":"%s","password":"secret123"}
                                """.formatted(username, username)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Account(username, objectMapper.readTree(body).get("accessToken").asText());
    }

    private JsonNode ticket(Account account, String type) throws Exception {
        String body = mockMvc.perform(post("/api/uploads/ticket").param("type", type)
                        .header("Authorization", account.bearer()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private String createJson(String publicId) {
        return """
                {"publicId":"%s","caption":"  My first video  ","durationSeconds":12.5,"width":1080,"height":1920}
                """.formatted(publicId);
    }

    @Test
    void uploadTicketPointsAtCloudinary() throws Exception {
        Account raj = register();
        mockMvc.perform(post("/api/uploads/ticket").param("type", "video").header("Authorization", raj.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uploadUrl").value("https://api.cloudinary.com/v1_1/dreamex-test/video/upload"))
                .andExpect(jsonPath("$.apiKey").value("123456789"))
                .andExpect(jsonPath("$.publicId", startsWith("dreamex/videos/u")))
                .andExpect(jsonPath("$.signature").isNotEmpty())
                .andExpect(jsonPath("$.maxBytes").value(104857600));

        mockMvc.perform(post("/api/uploads/ticket").param("type", "music").header("Authorization", raj.bearer()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/uploads/ticket")).andExpect(status().isUnauthorized());
    }

    @Test
    void postVideoThenListIt() throws Exception {
        Account raj = register();
        String publicId = ticket(raj, "video").get("publicId").asText();

        String created = mockMvc.perform(post("/api/videos").header("Authorization", raj.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(createJson(publicId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.caption").value("My first video"))
                .andExpect(jsonPath("$.videoUrl", startsWith("https://res.cloudinary.com/dreamex-test/video/upload/")))
                .andExpect(jsonPath("$.thumbnailUrl", startsWith("https://res.cloudinary.com/dreamex-test/")))
                .andExpect(jsonPath("$.author.username").value(raj.username()))
                .andExpect(jsonPath("$.author.email").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(get("/api/videos/" + id).header("Authorization", raj.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durationSeconds").value(12.5));

        mockMvc.perform(get("/api/users/" + raj.username() + "/videos").header("Authorization", raj.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));

        mockMvc.perform(get("/api/videos").header("Authorization", raj.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) id)));

        // The same file cannot be posted twice.
        mockMvc.perform(post("/api/videos").header("Authorization", raj.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(createJson(publicId)))
                .andExpect(status().isConflict());
    }

    @Test
    void cannotPostSomeoneElsesUpload() throws Exception {
        Account owner = register();
        Account thief = register();
        String publicId = ticket(owner, "video").get("publicId").asText();

        mockMvc.perform(post("/api/videos").header("Authorization", thief.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(createJson(publicId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/videos").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(createJson("random/file")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheAuthorCanDeleteAVideo() throws Exception {
        Account owner = register();
        Account other = register();
        String publicId = ticket(owner, "video").get("publicId").asText();
        String created = mockMvc.perform(post("/api/videos").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(createJson(publicId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(delete("/api/videos/" + id).header("Authorization", other.bearer()))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/videos/" + id).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/videos/" + id).header("Authorization", owner.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownVideoOrUserIs404() throws Exception {
        Account raj = register();
        mockMvc.perform(get("/api/videos/999999999").header("Authorization", raj.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/nobody_" + UUID.randomUUID().toString().substring(0, 8) + "/videos")
                        .header("Authorization", raj.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void setAndRemoveProfilePhoto() throws Exception {
        Account raj = register();
        String publicId = ticket(raj, "avatar").get("publicId").asText();

        mockMvc.perform(put("/api/users/me/avatar").header("Authorization", raj.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"publicId\":\"" + publicId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl", startsWith("https://res.cloudinary.com/dreamex-test/image/upload/")));

        String videoId = ticket(raj, "video").get("publicId").asText();
        mockMvc.perform(put("/api/users/me/avatar").header("Authorization", raj.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"publicId\":\"" + videoId + "\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/users/me/avatar").header("Authorization", raj.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").doesNotExist());
    }
}
