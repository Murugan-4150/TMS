package com.tms.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tms.auth.enums.AccountStatus;
import com.tms.auth.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record OwnerRegisterRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Email must be valid")
            @Size(max = 150)
            String email,

            @NotBlank(message = "Phone is required")
            @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Phone must contain 10 to 15 digits with optional leading '+'")
            String phone,

            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
            String password
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RegisterResponse(
            Long userId,
            Role role,
            AccountStatus status,
            String message,
            String devOtp
    ) {}

    public record VerifyOtpRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Email must be valid")
            String email,

            @NotBlank(message = "OTP is required")
            @Pattern(regexp = "^[0-9]{6}$", message = "OTP must be 6 digits")
            String otp
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Email must be valid")
            String email,

            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record RefreshTokenRequest(
            @NotBlank(message = "Refresh token is required")
            String refreshToken
    ) {}

    public record AuthTokenResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresInSeconds,
            Long userId,
            Role role,
            Long organizationId
    ) {}

    public record DriverInviteRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Email must be valid")
            @Size(max = 150)
            String email,

            @NotBlank(message = "Phone is required")
            @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Phone must contain 10 to 15 digits with optional leading '+'")
            String phone
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DriverInviteResponse(
            Long userId,
            Role role,
            AccountStatus status,
            Long organizationId,
            String message,
            String devInviteToken
    ) {}

    public record SetupPasswordRequest(
            @NotBlank(message = "Invite token is required")
            String token,

            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
            String password
    ) {}

    public record LinkOrganizationRequest(
            @NotNull(message = "Organization ID is required")
            @Positive(message = "Organization ID must be positive")
            Long organizationId
    ) {}

    public record UserInfoResponse(
            Long userId,
            String email,
            String phone,
            Role role,
            AccountStatus status,
            Long organizationId
    ) {}
}
