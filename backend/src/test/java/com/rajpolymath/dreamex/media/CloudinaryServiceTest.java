package com.rajpolymath.dreamex.media;

import com.rajpolymath.dreamex.common.error.ServiceUnavailableException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CloudinaryServiceTest {

    private final Clock clock = Clock.fixed(Instant.ofEpochSecond(1_700_000_000L), ZoneOffset.UTC);
    private final CloudinaryService service =
            new CloudinaryService("cloudinary://123456789:test-secret@dreamex-test", clock);

    @Test
    void signsLikeCloudinary() {
        String signature = service.sign(Map.of("timestamp", "1700000000", "public_id", "dreamex/videos/u5/abc"));
        assertThat(signature).isEqualTo("ab958a506cde1d821fca993f5ffa0f38c6a54907");
    }

    @Test
    void ticketIsForTheUsersOwnFolder() {
        UploadTicket ticket = service.ticket(MediaKind.VIDEO, 5L);

        assertThat(ticket.uploadUrl()).isEqualTo("https://api.cloudinary.com/v1_1/dreamex-test/video/upload");
        assertThat(ticket.apiKey()).isEqualTo("123456789");
        assertThat(ticket.timestamp()).isEqualTo(1_700_000_000L);
        assertThat(ticket.publicId()).matches("dreamex/videos/u5/[a-f0-9]{32}");
        assertThat(ticket.signature()).isEqualTo(service.sign(Map.of(
                "public_id", ticket.publicId(), "timestamp", "1700000000")));
        assertThat(service.belongsTo(ticket.publicId(), MediaKind.VIDEO, 5L)).isTrue();
        assertThat(service.belongsTo(ticket.publicId(), MediaKind.VIDEO, 6L)).isFalse();
        assertThat(service.belongsTo(ticket.publicId(), MediaKind.AVATAR, 5L)).isFalse();
        assertThat(service.belongsTo("dreamex/videos/u5/../u6/x", MediaKind.VIDEO, 5L)).isFalse();
    }

    @Test
    void buildsMediaLinks() {
        assertThat(service.videoUrl("dreamex/videos/u5/abc"))
                .isEqualTo("https://res.cloudinary.com/dreamex-test/video/upload/q_auto/dreamex/videos/u5/abc.mp4");
        assertThat(service.thumbnailUrl("dreamex/videos/u5/abc")).endsWith("/dreamex/videos/u5/abc.jpg");
        assertThat(service.avatarUrl("dreamex/avatars/u5/abc")).contains("/image/upload/").contains("g_face");
    }

    @Test
    void forgivesCopyPasteSlips() {
        CloudinaryService pasted = new CloudinaryService(
                " CLOUDINARY_URL=cloudinary://111:sec ret@my-cloud\n", clock);
        assertThat(pasted.isConfigured()).isTrue();
        assertThat(pasted.ticket(MediaKind.VIDEO, 1L).apiKey()).isEqualTo("111");
        assertThat(pasted.ticket(MediaKind.VIDEO, 1L).uploadUrl()).contains("/my-cloud/");
    }

    @Test
    void missingSettingsSwitchUploadsOff() {
        CloudinaryService off = new CloudinaryService("", clock);
        assertThat(off.isConfigured()).isFalse();
        assertThatThrownBy(() -> off.ticket(MediaKind.VIDEO, 1L)).isInstanceOf(ServiceUnavailableException.class);
    }
}
