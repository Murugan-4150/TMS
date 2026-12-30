package com.tms.auth.service.impl;

import com.tms.auth.dto.AuthDtos.AuthTokenResponse;
import com.tms.auth.dto.AuthDtos.DriverInviteRequest;
import com.tms.auth.dto.AuthDtos.DriverInviteResponse;
import com.tms.auth.dto.AuthDtos.LoginRequest;
import com.tms.auth.dto.AuthDtos.OwnerRegisterRequest;
import com.tms.auth.dto.AuthDtos.RefreshTokenRequest;
import com.tms.auth.dto.AuthDtos.RegisterResponse;
import com.tms.auth.dto.AuthDtos.SetupPasswordRequest;
import com.tms.auth.dto.AuthDtos.UserInfoResponse;
import com.tms.auth.dto.AuthDtos.VerifyOtpRequest;
import com.tms.auth.entity.RefreshToken;
import com.tms.auth.entity.UserAccount;
import com.tms.auth.entity.VerificationToken;
import com.tms.auth.enums.AccountStatus;
import com.tms.auth.enums.Role;
import com.tms.auth.enums.TokenType;
import com.tms.auth.exception.DuplicateResourceException;
import com.tms.auth.exception.ForbiddenException;
import com.tms.auth.exception.InvalidRequestException;
import com.tms.auth.exception.ResourceNotFoundException;
import com.tms.auth.exception.UnauthorizedException;
import com.tms.auth.repository.RefreshTokenRepository;
import com.tms.auth.repository.UserAccountRepository;
import com.tms.auth.repository.VerificationTokenRepository;
import com.tms.auth.security.AuthPrincipal;
import com.tms.auth.security.JwtService;
import com.tms.auth.security.TokenHashUtil;
import com.tms.auth.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserAccountRepository userRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${security.jwt.refresh-expiry-days:7}")
    private long refreshExpiryDays;

    @Value("${security.otp.expiry-minutes:10}")
    private long otpExpiryMinutes;

    @Value("${security.otp.max-attempts:5}")
    private int otpMaxAttempts;

    @Value("${security.invite.expiry-hours:24}")
    private long inviteExpiryHours;

    @Value("${security.dev-tokens-in-response:false}")
    private boolean devTokensInResponse;

    @Override
    @Transactional
    public RegisterResponse registerOwner(OwnerRegisterRequest request) {
        String email = normalizeEmail(request.email());
        String phone = request.phone().trim();
        ensureUniqueCredentials(email, phone);

        UserAccount user = userRepository.save(UserAccount.builder()
                .email(email)
                .phone(phone)
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.OWNER)
                .status(AccountStatus.PENDING_VERIFICATION)
                .build());

        String rawOtp = TokenHashUtil.generateOtp6Digits();
        verificationTokenRepository.save(VerificationToken.builder()
                .user(user)
                .tokenHash(TokenHashUtil.sha256(rawOtp))
                .tokenType(TokenType.OTP_VERIFY)
                .expiresAt(nowUtc().plusMinutes(otpExpiryMinutes))
                .attempts(0)
                .consumed(false)
                .build());

        log.info("Registered pending owner userId={}", user.getId());
        return new RegisterResponse(
                user.getId(),
                user.getRole(),
                user.getStatus(),
                "Registration successful. Please verify the OTP to activate your account.",
                devTokensInResponse ? rawOtp : null
        );
    }

    @Override
    @Transactional(noRollbackFor = InvalidRequestException.class)
    public void verifyOtp(VerifyOtpRequest request) {
        String email = normalizeEmail(request.email());
        UserAccount user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new InvalidRequestException("Invalid email or OTP"));

        if (user.getStatus() == AccountStatus.ACTIVE) {
            throw new InvalidRequestException("Account is already verified");
        }
        if (user.getStatus() != AccountStatus.PENDING_VERIFICATION) {
            throw new InvalidRequestException("Account cannot be verified in status: " + user.getStatus());
        }

        VerificationToken token = verificationTokenRepository
                .findTopByUserIdAndTokenTypeAndConsumedFalseOrderByCreatedAtDesc(user.getId(), TokenType.OTP_VERIFY)
                .orElseThrow(() -> new InvalidRequestException("No active OTP found. Please register again"));

        if (token.getExpiresAt().isBefore(nowUtc())) {
            token.setConsumed(true);
            verificationTokenRepository.save(token);
            throw new InvalidRequestException("OTP has expired");
        }
        if (token.getAttempts() >= otpMaxAttempts) {
            token.setConsumed(true);
            verificationTokenRepository.save(token);
            throw new InvalidRequestException("Maximum OTP attempts exceeded");
        }

        token.setAttempts(token.getAttempts() + 1);
        if (!TokenHashUtil.constantTimeEquals(token.getTokenHash(), TokenHashUtil.sha256(request.otp()))) {
            verificationTokenRepository.save(token);
            throw new InvalidRequestException("Invalid email or OTP");
        }

        token.setConsumed(true);
        user.setStatus(AccountStatus.ACTIVE);
        verificationTokenRepository.save(token);
        userRepository.save(user);
        log.info("Verified OTP and activated userId={}", user.getId());
    }

    @Override
    @Transactional
    public AuthTokenResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        UserAccount user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new ForbiddenException("Account is not active: " + user.getStatus());
        }

        AuthTokenResponse response = issueTokenPair(user);
        log.info("Issued token pair for userId={} role={}", user.getId(), user.getRole());
        return response;
    }

    @Override
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthTokenResponse refresh(RefreshTokenRequest request) {
        String hash = TokenHashUtil.sha256(request.refreshToken());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (existing.isRevoked() || existing.getExpiresAt().isBefore(nowUtc())) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new UnauthorizedException("Refresh token is expired or revoked");
        }

        UserAccount user = existing.getUser();
        if (user.getStatus() != AccountStatus.ACTIVE) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new ForbiddenException("Account is not active");
        }

        // Rotate: revoke old refresh token and issue a fresh pair
        existing.setRevoked(true);
        refreshTokenRepository.save(existing);
        return issueTokenPair(user);
    }

    @Override
    @Transactional
    public void logout(RefreshTokenRequest request) {
        String hash = TokenHashUtil.sha256(request.refreshToken());
        refreshTokenRepository.findByTokenHash(hash).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.setRevoked(true);
                refreshTokenRepository.save(token);
                log.info("Revoked refresh token for userId={}", token.getUser().getId());
            }
        });
    }

    @Override
    @Transactional
    public DriverInviteResponse inviteDriver(DriverInviteRequest request, AuthPrincipal caller) {
        if (caller.organizationId() == null) {
            throw new InvalidRequestException("Link an organization to your account before inviting drivers");
        }

        String email = normalizeEmail(request.email());
        String phone = request.phone().trim();
        ensureUniqueCredentials(email, phone);

        UserAccount driverUser = userRepository.save(UserAccount.builder()
                .email(email)
                .phone(phone)
                .role(Role.DRIVER)
                .status(AccountStatus.PENDING_SETUP)
                .organizationId(caller.organizationId())
                .build());

        String rawInvite = TokenHashUtil.generateSecureToken();
        verificationTokenRepository.save(VerificationToken.builder()
                .user(driverUser)
                .tokenHash(TokenHashUtil.sha256(rawInvite))
                .tokenType(TokenType.DRIVER_INVITE)
                .expiresAt(nowUtc().plusHours(inviteExpiryHours))
                .attempts(0)
                .consumed(false)
                .build());

        log.info("Created driver invite userId={} orgId={}", driverUser.getId(), driverUser.getOrganizationId());
        return new DriverInviteResponse(
                driverUser.getId(),
                driverUser.getRole(),
                driverUser.getStatus(),
                driverUser.getOrganizationId(),
                "Driver invitation created. Driver must set a password using the invite token.",
                devTokensInResponse ? rawInvite : null
        );
    }

    @Override
    @Transactional
    public void setupDriverPassword(SetupPasswordRequest request) {
        String hash = TokenHashUtil.sha256(request.token());
        VerificationToken token = verificationTokenRepository
                .findByTokenHashAndTokenTypeAndConsumedFalse(hash, TokenType.DRIVER_INVITE)
                .orElseThrow(() -> new InvalidRequestException("Invalid or already used invite token"));

        if (token.getExpiresAt().isBefore(nowUtc())) {
            token.setConsumed(true);
            verificationTokenRepository.save(token);
            throw new InvalidRequestException("Invite token has expired");
        }

        UserAccount user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setStatus(AccountStatus.ACTIVE);
        token.setConsumed(true);

        userRepository.save(user);
        verificationTokenRepository.save(token);
        log.info("Activated driver account userId={}", user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public UserInfoResponse getCurrentUser(AuthPrincipal principal) {
        UserAccount user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toUserInfo(user);
    }

    @Override
    @Transactional
    public UserInfoResponse linkOrganization(Long targetUserId, Long organizationId, AuthPrincipal caller) {
        if (caller.role() != Role.ADMIN && !caller.userId().equals(targetUserId)) {
            throw new ForbiddenException("You can only link an organization to your own account");
        }

        UserAccount user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + targetUserId));

        if (caller.role() != Role.ADMIN && user.getOrganizationId() != null) {
            throw new InvalidRequestException("Account is already linked to an organization");
        }

        user.setOrganizationId(organizationId);
        UserAccount saved = userRepository.save(user);
        log.info("Linked organizationId={} to userId={}", organizationId, saved.getId());
        return toUserInfo(saved);
    }

    private AuthTokenResponse issueTokenPair(UserAccount user) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefresh = TokenHashUtil.generateSecureToken();

        refreshTokenRepository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(TokenHashUtil.sha256(rawRefresh))
                .expiresAt(nowUtc().plusDays(refreshExpiryDays))
                .revoked(false)
                .build());

        return new AuthTokenResponse(
                accessToken,
                rawRefresh,
                "Bearer",
                jwtService.getAccessExpirySeconds(),
                user.getId(),
                user.getRole(),
                user.getOrganizationId()
        );
    }

    private void ensureUniqueCredentials(String email, String phone) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with this email already exists");
        }
        if (userRepository.existsByPhone(phone)) {
            throw new DuplicateResourceException("An account with this phone number already exists");
        }
    }

    private UserInfoResponse toUserInfo(UserAccount user) {
        return new UserInfoResponse(
                user.getId(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                user.getOrganizationId()
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
