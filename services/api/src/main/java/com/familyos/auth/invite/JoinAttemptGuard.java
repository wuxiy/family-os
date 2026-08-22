package com.familyos.auth.invite;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * join 失败限流：按 来源 IP + 邀请码摘要 计数（单实例内存实现，无 Redis）。
 * 默认窗口 10 分钟内最多 5 次失败，第 6 次失败触发 429。
 */
@Component
public class JoinAttemptGuard {

    private final int maxFailures;
    private final Duration window;
    private final Clock clock;

    private record Window(int failures, long windowStartMillis) {}

    private final ConcurrentHashMap<String, Window> attempts = new ConcurrentHashMap<>();

    public JoinAttemptGuard(InviteProperties properties, Clock clock) {
        this.maxFailures = Math.max(1, properties.getMaxJoinFailures());
        this.window = Duration.ofMinutes(Math.max(1, properties.getJoinWindowMinutes()));
        this.clock = clock;
    }

    private String key(String ip, String digest) {
        return ip + "|" + digest;
    }

    /** 超限返回建议的 Retry-After 秒数，否则返回 null。 */
    public Long checkLimited(String ip, String digest) {
        Window current = attempts.get(key(ip, digest));
        if (current == null) {
            return null;
        }
        long now = clock.millis();
        if (now - current.windowStartMillis() >= window.toMillis()) {
            return null;
        }
        if (current.failures() >= maxFailures) {
            long elapsed = now - current.windowStartMillis();
            long retryAfterMillis = window.toMillis() - elapsed;
            return Math.max(1, (retryAfterMillis + 999) / 1000);
        }
        return null;
    }

    public void recordFailure(String ip, String digest) {
        attempts.compute(key(ip, digest), (k, current) -> {
            long now = clock.millis();
            if (current == null || now - current.windowStartMillis() >= window.toMillis()) {
                return new Window(1, now);
            }
            return new Window(current.failures() + 1, current.windowStartMillis());
        });
    }

    public void reset(String ip, String digest) {
        attempts.remove(key(ip, digest));
    }
}
