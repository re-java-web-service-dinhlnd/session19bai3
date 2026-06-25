package com.session19_bai3.controller;

import com.session19_bai3.dto.LogoutAllDevicesRequest;
import com.session19_bai3.dto.LogoutRequest;
import com.session19_bai3.dto.MessageResponse;
import com.session19_bai3.dto.TokenRefreshRequest;
import com.session19_bai3.dto.TokenRefreshResponse;
import com.session19_bai3.entity.RefreshToken;
import com.session19_bai3.exception.TokenRefreshException;
import com.session19_bai3.service.RefreshTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private RefreshTokenService refreshTokenService;

    @PostMapping("/refreshtoken")
    public ResponseEntity<?> refreshToken(@RequestBody TokenRefreshRequest request) {
        String requestRefreshToken = request.getRefreshToken();

        return refreshTokenService.findByToken(requestRefreshToken)
                .map(refreshTokenService::verifyExpiration)
                .map(refreshToken -> {
                    String newAccessToken = "generated-access-token";
                    return ResponseEntity.ok(new TokenRefreshResponse(newAccessToken, requestRefreshToken));
                })
                .orElseThrow(() -> new TokenRefreshException(requestRefreshToken,
                        "Refresh token is not in database!"));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestBody LogoutRequest request) {
        RefreshToken refreshToken = refreshTokenService.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new TokenRefreshException(request.getRefreshToken(),
                        "Refresh token is not in database!"));

        Long userId = refreshToken.getUser().getId();
        String deviceId = request.getDeviceId();

        if (deviceId != null && !deviceId.isBlank()) {
            refreshTokenService.deleteByUserIdAndDeviceId(userId, deviceId);
        } else {
            refreshTokenService.deleteByUserIdAndDeviceId(userId, refreshToken.getDeviceId());
        }

        return ResponseEntity.ok(new MessageResponse("Log out successful for current device!"));
    }

    @PostMapping("/logoutAllDevices")
    public ResponseEntity<?> logoutAllDevices(@RequestBody LogoutAllDevicesRequest request) {
        RefreshToken refreshToken = refreshTokenService.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new TokenRefreshException(request.getRefreshToken(),
                        "Refresh token is not in database!"));

        Long userId = refreshToken.getUser().getId();
        refreshTokenService.deleteAllByUserId(userId);

        return ResponseEntity.ok(new MessageResponse("Log out successful from all devices!"));
    }
}
