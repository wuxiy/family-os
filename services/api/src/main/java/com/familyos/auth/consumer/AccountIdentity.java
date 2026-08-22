package com.familyos.auth.consumer;

import java.time.Instant;

/** 绑定到成员账号的平台身份（微信是第一个 provider）。 */
public record AccountIdentity(
        Long id,
        Long accountId,
        String provider,
        String providerAppId,
        String providerSubject,
        Instant createdAt) {}
