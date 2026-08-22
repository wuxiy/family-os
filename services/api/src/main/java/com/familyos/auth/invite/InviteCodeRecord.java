package com.familyos.auth.invite;

import java.time.Instant;

/** 邀请码数据库行（不含明文；明文只在创建响应中出现一次）。 */
public record InviteCodeRecord(
        Long id,
        Long familyId,
        Long targetMemberId,
        String codeDigest,
        String codeHint,
        Instant expiresAt,
        Instant usedAt,
        Long redeemedAccountId,
        Instant disabledAt,
        Instant createdAt) {

    public boolean used() {
        return usedAt != null;
    }

    public boolean revoked() {
        return disabledAt != null;
    }

    public boolean expired(Instant now) {
        return expiresAt != null && now.isAfter(expiresAt);
    }
}
