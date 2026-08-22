package com.familyos.activity;

import java.time.Instant;

/**
 * 只追加的家庭操作事件（V15 family_activity_events）。第一期仅做审计与
 * 第二期通知事实来源；metadata 只保存最小引用，不复制敏感正文。
 */
public record FamilyActivityEvent(
        Long id,
        Long familyId,
        String actorType,
        Long actorAccountId,
        Long actorMemberId,
        String eventType,
        String entityType,
        String entityId,
        String metadataJson,
        Instant occurredAt) {}
