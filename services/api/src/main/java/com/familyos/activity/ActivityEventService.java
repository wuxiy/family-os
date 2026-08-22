package com.familyos.activity;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * 事件写入门面。调用方必须已处于业务事务中，事件与业务变更同事务提交或回滚。
 * metadata 只允许最小结构化引用（id、状态、分数等），不保存日记正文等敏感内容。
 */
@Service
public class ActivityEventService {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final ActivityEventRepository events;
    private final Clock clock;

    public ActivityEventService(ActivityEventRepository events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    public void record(Long familyId, ActorRef actor, String eventType, String entityType, long entityId) {
        record(familyId, actor, eventType, entityType, String.valueOf(entityId), Map.of());
    }

    public void record(
            Long familyId,
            ActorRef actor,
            String eventType,
            String entityType,
            long entityId,
            Map<String, Object> metadata) {
        record(familyId, actor, eventType, entityType, String.valueOf(entityId), metadata);
    }

    public void record(
            Long familyId,
            ActorRef actor,
            String eventType,
            String entityType,
            String entityId,
            Map<String, Object> metadata) {
        Long accountId = actor instanceof ActorRef.Member member ? member.accountId() : null;
        Long memberId = actor instanceof ActorRef.Member member ? member.memberId() : null;
        String metadataJson;
        try {
            metadataJson = JSON.writeValueAsString(metadata == null ? Map.of() : metadata);
        } catch (Exception e) {
            metadataJson = "{}";
        }
        events.append(new FamilyActivityEvent(
                null,
                familyId,
                actor.actorType(),
                accountId,
                memberId,
                eventType,
                entityType,
                entityId,
                metadataJson,
                Instant.now(clock)));
    }
}
