package com.tms.auth.security;

import com.tms.auth.enums.Role;

public record AuthPrincipal(
        Long userId,
        String email,
        Role role,
        Long organizationId
) {}
