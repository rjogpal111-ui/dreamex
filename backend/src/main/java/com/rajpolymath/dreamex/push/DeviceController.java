package com.rajpolymath.dreamex.push;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DeviceController {

    private final DeviceTokenRepository devices;

    public DeviceController(DeviceTokenRepository devices) {
        this.devices = devices;
    }

    public record DeviceRequest(@NotBlank @Size(max = 512) String token) {
    }

    /** The app calls this after login so this phone gets pop-up notifications. */
    @PutMapping("/api/devices")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void register(@AuthenticationPrincipal Long userId, @Valid @RequestBody DeviceRequest request) {
        String token = request.token().trim();
        devices.findByToken(token).ifPresentOrElse(
                d -> d.assignTo(userId),
                () -> devices.save(new DeviceToken(userId, token)));
    }

    /** The app calls this on logout so this phone stops getting notifications. */
    @PostMapping("/api/devices/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void remove(@Valid @RequestBody DeviceRequest request) {
        devices.deleteByTokenValue(request.token().trim());
    }
}
