package com.tms.auth.controller;

import com.tms.auth.dto.AuthDtos.AuthTokenResponse;
import com.tms.auth.dto.AuthDtos.DriverInviteRequest;
import com.tms.auth.dto.AuthDtos.DriverInviteResponse;
import com.tms.auth.dto.AuthDtos.LinkOrganizationRequest;
import com.tms.auth.dto.AuthDtos.LoginRequest;
import com.tms.auth.dto.AuthDtos.OwnerRegisterRequest;
import com.tms.auth.dto.AuthDtos.RefreshTokenRequest;
import com.tms.auth.dto.AuthDtos.RegisterResponse;
import com.tms.auth.dto.AuthDtos.SetupPasswordRequest;
import com.tms.auth.dto.AuthDtos.UserInfoResponse;
import com.tms.auth.dto.AuthDtos.VerifyOtpRequest;
import com.tms.auth.security.AuthPrincipal;
import com.tms.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/owner/register")
    public ResponseEntity<RegisterResponse> registerOwner(@Valid @RequestBody OwnerRegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerOwner(request));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<Map<String, String>> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        authService.verifyOtp(request);
        return ResponseEntity.ok(Map.of("message", "Account verified successfully"));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthTokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthTokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/driver/invite")
    public ResponseEntity<DriverInviteResponse> inviteDriver(
            @Valid @RequestBody DriverInviteRequest request,
            @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.inviteDriver(request, principal));
    }

    @PostMapping("/driver/setup-password")
    public ResponseEntity<Map<String, String>> setupDriverPassword(
            @Valid @RequestBody SetupPasswordRequest request
    ) {
        authService.setupDriverPassword(request);
        return ResponseEntity.ok(Map.of("message", "Password set and driver account activated"));
    }

    @GetMapping("/me")
    public ResponseEntity<UserInfoResponse> getCurrentUser(@AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal));
    }

    @PatchMapping("/users/{userId}/organization")
    public ResponseEntity<UserInfoResponse> linkOrganization(
            @PathVariable Long userId,
            @Valid @RequestBody LinkOrganizationRequest request,
            @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return ResponseEntity.ok(authService.linkOrganization(userId, request.organizationId(), principal));
    }
}
