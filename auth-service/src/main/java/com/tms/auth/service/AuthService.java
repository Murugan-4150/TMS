package com.tms.auth.service;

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
import com.tms.auth.security.AuthPrincipal;

public interface AuthService {

    RegisterResponse registerOwner(OwnerRegisterRequest request);

    void verifyOtp(VerifyOtpRequest request);

    AuthTokenResponse login(LoginRequest request);

    AuthTokenResponse refresh(RefreshTokenRequest request);

    void logout(RefreshTokenRequest request);

    DriverInviteResponse inviteDriver(DriverInviteRequest request, AuthPrincipal caller);

    void setupDriverPassword(SetupPasswordRequest request);

    UserInfoResponse getCurrentUser(AuthPrincipal principal);

    UserInfoResponse linkOrganization(Long targetUserId, Long organizationId, AuthPrincipal caller);
}
