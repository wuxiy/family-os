package com.familyos.auth.consumer;

import java.time.Instant;

/** C 端成员账号（familyId 由成员派生）。 */
public record MemberAccount(
        Long id,
        Long memberId,
        Long familyId,
        String displayName,
        String role,
        boolean disabled,
        Instant lastLoginAt,
        Instant createdAt) {}
