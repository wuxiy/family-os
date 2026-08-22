package com.familyos.activity;

/**
 * 操作归因：owner 无 C 端账号；member 携带 member_accounts 与家庭成员 id。
 * 作为参数穿越业务服务，保证事件与业务变更同事务写入。
 */
public sealed interface ActorRef {

    record Owner() implements ActorRef {}

    record Member(Long accountId, Long memberId) implements ActorRef {}

    static ActorRef owner() {
        return new Owner();
    }

    static ActorRef member(Long accountId, Long memberId) {
        return new Member(accountId, memberId);
    }

    default String actorType() {
        return this instanceof Owner ? "owner" : "member";
    }
}
