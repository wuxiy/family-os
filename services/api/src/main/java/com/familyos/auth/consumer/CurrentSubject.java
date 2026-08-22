package com.familyos.auth.consumer;

import com.familyos.activity.ActorRef;

/**
 * 当前请求主体。Owner 只来自既有 Web Cookie 会话；MemberSubject 来自
 * 小程序 familyos_token 头会话。Owner 的微信身份也按普通 member 处理。
 */
public sealed interface CurrentSubject {

    Long familyId();

    ActorRef actor();

    boolean isMember();

    record OwnerSubject(Long familyId) implements CurrentSubject {

        @Override
        public ActorRef actor() {
            return ActorRef.owner();
        }

        @Override
        public boolean isMember() {
            return false;
        }
    }

    record MemberSubject(Long familyId, Long accountId, Long memberId) implements CurrentSubject {

        @Override
        public ActorRef actor() {
            return ActorRef.member(accountId, memberId);
        }

        @Override
        public boolean isMember() {
            return true;
        }
    }
}
