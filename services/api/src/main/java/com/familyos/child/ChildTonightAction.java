package com.familyos.child;

public record ChildTonightAction(
        String title,
        String trigger,
        String script,
        String fallback) {}
