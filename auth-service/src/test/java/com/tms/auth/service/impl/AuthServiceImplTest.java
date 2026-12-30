package com.tms.auth.service.impl;

import com.tms.auth.dto.AuthDtos.AuthTokenResponse;
import com.tms.auth.dto.AuthDtos.DriverInviteRequest;
import com.tms.auth.dto.AuthDtos.DriverInviteResponse;
import com.tms.auth.dto.AuthDtos.LoginRequest;
import com.tms.auth.dto.AuthDtos.OwnerRegisterRequest;
import com.tms.auth.dto.AuthDtos.RefreshTokenRequest;
import com.tms.auth.dto.AuthDtos.RegisterResponse;
import com.tms.auth.dto.AuthDtos.SetupPasswordRequest;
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
import com.tms.auth.exception.UnauthorizedException;
import com.tms.auth.repository.RefreshTokenRepository;
import com.tms.auth.repository.UserAccountRepository;
import com.tms.auth.repository.VerificationTokenRepository;
import com.tms.auth.security.AuthPrincipal;
import com.tms.auth.security.JwtService;
import com.tms.auth.security.TokenHashUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserAccountRepository userRepository;
    @Mock
    private VerificationTokenRepository verificationTokenRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        String testSecret = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
        jwtService = new JwtService(testSecret, 15);
        authService = new AuthServiceImpl(
                userRepository, verificationTokenRepository, refreshTokenRepository, passwordEncoder, jwtService
        );
        ReflectionTestUtils.setField(authService, "refreshExpiryDays", 7L);
        ReflectionTestUtils.setField(authService, "otpExpiryMinutes", 10L);
        ReflectionTestUtils.setField(authService, "otpMaxAttempts", 5);
        ReflectionTestUtils.setField(authService, "inviteExpiryHours", 24L);
        ReflectionTestUtils.setField(authService, "devTokensInResponse", true);
    }

    @Test
    void registerOwner_validRequest_hashesPasswordAndStoresHashedOtp() {
        when(userRepository.existsByEmailIgnoreCase("owner@tms.in")).thenReturn(false);
        when(userRepository.existsByPhone("+919876543210")).thenReturn(false);
        when(userRepository.save(any(UserAccount.class))).thenAnswer(inv -> {
            UserAccount u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        RegisterResponse res = authService.registerOwner(
                new OwnerRegisterRequest("Owner@TMS.in", "+919876543210", "StrongPass@1")
        );

        assertThat(res.userId()).isEqualTo(1L);
        assertThat(res.role()).isEqualTo(Role.OWNER);
        assertThat(res.status()).isEqualTo(AccountStatus.PENDING_VERIFICATION);
        assertThat(res.devOtp()).matches("^[0-9]{6}$");

        ArgumentCaptor<VerificationToken> tokenCap = ArgumentCaptor.forClass(VerificationToken.class);
        verify(verificationTokenRepository).save(tokenCap.capture());
        assertThat(tokenCap.getValue().getTokenHash()).isEqualTo(TokenHashUtil.sha256(res.devOtp()));
    }

    @Test
    void registerOwner_duplicateEmail_throwsConflict() {
        when(userRepository.existsByEmailIgnoreCase("owner@tms.in")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerOwner(
                new OwnerRegisterRequest("owner@tms.in", "+919876543210", "StrongPass@1")))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void verifyOtp_validOtp_activatesAccount() {
        UserAccount user = buildUser(1L, Role.OWNER, AccountStatus.PENDING_VERIFICATION, null);
        VerificationToken token = VerificationToken.builder()
                .user(user)
                .tokenHash(TokenHashUtil.sha256("123456"))
                .tokenType(TokenType.OTP_VERIFY)
                .expiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5))
                .attempts(0)
                .consumed(false)
                .build();

        when(userRepository.findByEmailIgnoreCase("owner@tms.in")).thenReturn(Optional.of(user));
        when(verificationTokenRepository.findTopByUserIdAndTokenTypeAndConsumedFalseOrderByCreatedAtDesc(1L, TokenType.OTP_VERIFY))
                .thenReturn(Optional.of(token));

        authService.verifyOtp(new VerifyOtpRequest("owner@tms.in", "123456"));

        assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(token.isConsumed()).isTrue();
    }

    @Test
    void verifyOtp_wrongOtp_incrementsAttemptsAndRejects() {
        UserAccount user = buildUser(1L, Role.OWNER, AccountStatus.PENDING_VERIFICATION, null);
        VerificationToken token = VerificationToken.builder()
                .user(user)
                .tokenHash(TokenHashUtil.sha256("123456"))
                .tokenType(TokenType.OTP_VERIFY)
                .expiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5))
                .attempts(0)
                .consumed(false)
                .build();

        when(userRepository.findByEmailIgnoreCase("owner@tms.in")).thenReturn(Optional.of(user));
        when(verificationTokenRepository.findTopByUserIdAndTokenTypeAndConsumedFalseOrderByCreatedAtDesc(1L, TokenType.OTP_VERIFY))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> authService.verifyOtp(new VerifyOtpRequest("owner@tms.in", "000000")))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(token.getAttempts()).isEqualTo(1);
        assertThat(user.getStatus()).isEqualTo(AccountStatus.PENDING_VERIFICATION);
    }

    @Test
    void login_activeUser_issuesJwtAndRefreshToken() {
        UserAccount user = buildUser(1L, Role.OWNER, AccountStatus.ACTIVE, 10L);
        when(userRepository.findByEmailIgnoreCase("owner@tms.in")).thenReturn(Optional.of(user));

        AuthTokenResponse res = authService.login(new LoginRequest("owner@tms.in", "StrongPass@1"));

        assertThat(res.accessToken()).isNotBlank();
        assertThat(res.refreshToken()).isNotBlank();
        assertThat(res.organizationId()).isEqualTo(10L);
        AuthPrincipal parsed = jwtService.parseAccessToken(res.accessToken());
        assertThat(parsed.userId()).isEqualTo(1L);
        assertThat(parsed.organizationId()).isEqualTo(10L);
    }

    @Test
    void login_unverifiedUser_throwsForbidden() {
        UserAccount user = buildUser(1L, Role.OWNER, AccountStatus.PENDING_VERIFICATION, null);
        when(userRepository.findByEmailIgnoreCase("owner@tms.in")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("owner@tms.in", "StrongPass@1")))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void login_wrongPassword_throwsUnauthorized() {
        UserAccount user = buildUser(1L, Role.OWNER, AccountStatus.ACTIVE, null);
        when(userRepository.findByEmailIgnoreCase("owner@tms.in")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("owner@tms.in", "WrongPass@1")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    void refresh_validToken_rotatesToken() {
        UserAccount user = buildUser(1L, Role.OWNER, AccountStatus.ACTIVE, 10L);
        RefreshToken existing = RefreshToken.builder()
                .user(user)
                .tokenHash(TokenHashUtil.sha256("old-refresh"))
                .expiresAt(LocalDateTime.now(ZoneOffset.UTC).plusDays(2))
                .revoked(false)
                .build();
        when(refreshTokenRepository.findByTokenHash(TokenHashUtil.sha256("old-refresh")))
                .thenReturn(Optional.of(existing));

        AuthTokenResponse res = authService.refresh(new RefreshTokenRequest("old-refresh"));

        assertThat(existing.isRevoked()).isTrue();
        assertThat(res.refreshToken()).isNotEqualTo("old-refresh");
    }

    @Test
    void refresh_revokedToken_throwsUnauthorized() {
        RefreshToken revoked = RefreshToken.builder()
                .user(buildUser(1L, Role.OWNER, AccountStatus.ACTIVE, 10L))
                .tokenHash(TokenHashUtil.sha256("old-refresh"))
                .expiresAt(LocalDateTime.now(ZoneOffset.UTC).plusDays(2))
                .revoked(true)
                .build();
        when(refreshTokenRepository.findByTokenHash(TokenHashUtil.sha256("old-refresh")))
                .thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("old-refresh")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void inviteDriver_ownerWithOrg_createsPendingSetupDriver() {
        AuthPrincipal caller = new AuthPrincipal(1L, "owner@tms.in", Role.OWNER, 10L);
        when(userRepository.existsByEmailIgnoreCase("driver@tms.in")).thenReturn(false);
        when(userRepository.existsByPhone("+919800000001")).thenReturn(false);
        when(userRepository.save(any(UserAccount.class))).thenAnswer(inv -> {
            UserAccount u = inv.getArgument(0);
            u.setId(2L);
            return u;
        });

        DriverInviteResponse res = authService.inviteDriver(
                new DriverInviteRequest("driver@tms.in", "+919800000001"), caller);

        assertThat(res.role()).isEqualTo(Role.DRIVER);
        assertThat(res.status()).isEqualTo(AccountStatus.PENDING_SETUP);
        assertThat(res.organizationId()).isEqualTo(10L);
        assertThat(res.devInviteToken()).isNotBlank();
    }

    @Test
    void setupDriverPassword_validInvite_activatesDriver() {
        UserAccount driver = buildUser(2L, Role.DRIVER, AccountStatus.PENDING_SETUP, 10L);
        VerificationToken token = VerificationToken.builder()
                .user(driver)
                .tokenHash(TokenHashUtil.sha256("invite-xyz"))
                .tokenType(TokenType.DRIVER_INVITE)
                .expiresAt(LocalDateTime.now(ZoneOffset.UTC).plusHours(5))
                .consumed(false)
                .build();
        when(verificationTokenRepository.findByTokenHashAndTokenTypeAndConsumedFalse(
                TokenHashUtil.sha256("invite-xyz"), TokenType.DRIVER_INVITE))
                .thenReturn(Optional.of(token));

        authService.setupDriverPassword(new SetupPasswordRequest("invite-xyz", "DriverPass@1"));

        assertThat(driver.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(passwordEncoder.matches("DriverPass@1", driver.getPasswordHash())).isTrue();
        assertThat(token.isConsumed()).isTrue();
    }

    @Test
    void linkOrganization_ownerCannotLinkOtherUser_throwsForbidden() {
        AuthPrincipal caller = new AuthPrincipal(1L, "owner@tms.in", Role.OWNER, null);

        assertThatThrownBy(() -> authService.linkOrganization(99L, 10L, caller))
                .isInstanceOf(ForbiddenException.class);
    }

    private UserAccount buildUser(Long id, Role role, AccountStatus status, Long orgId) {
        return UserAccount.builder()
                .id(id)
                .email("owner@tms.in")
                .phone("+919876543210")
                .passwordHash(passwordEncoder.encode("StrongPass@1"))
                .role(role)
                .status(status)
                .organizationId(orgId)
                .build();
    }
}
