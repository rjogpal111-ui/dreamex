package com.rajpolymath.dreamex.media;

import com.rajpolymath.dreamex.common.error.BadRequestException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@RestController
@RequestMapping("/api/uploads")
public class UploadController {

    private final CloudinaryService cloudinary;

    public UploadController(CloudinaryService cloudinary) {
        this.cloudinary = cloudinary;
    }

    /** A one-time permission slip to upload one video (type=video) or profile photo (type=avatar). */
    @PostMapping("/ticket")
    public UploadTicket ticket(@AuthenticationPrincipal Long userId,
                               @RequestParam(name = "type", defaultValue = "video") String type) {
        MediaKind kind = switch (type.toLowerCase(Locale.ROOT)) {
            case "video" -> MediaKind.VIDEO;
            case "avatar" -> MediaKind.AVATAR;
            default -> throw new BadRequestException("type must be video or avatar");
        };
        return cloudinary.ticket(kind, userId);
    }
}
