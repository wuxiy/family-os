package com.familyos.child;

import com.fasterxml.jackson.annotation.JsonAlias;

public record ChildTopicRequest(
        @JsonAlias("child_member_id") Long childMemberId,
        String title,
        String description) {}
