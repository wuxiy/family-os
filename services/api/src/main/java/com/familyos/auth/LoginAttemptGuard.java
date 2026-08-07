package com.familyos.auth;

import cn.dev33.satoken.stp.StpUtil;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * In-memory failed-login counter. After {@value #MAX_FAILURES} consecutive
 * failures the owner account is disabled via Sa-Token for
 * {@value #LOCK_SECONDS} seconds. Adequate for the single-instance,
 * single-account deployment; the lock itself is enforced by
 * {@link StpUtil#isDisable(Object)} at login time.
 */
@Component
public class LoginAttemptGuard {

    static final int MAX_FAILURES = 5;
    static final long LOCK_SECONDS = 600;

    private final AtomicInteger failures = new AtomicInteger();

    public void recordFailure() {
        if (failures.incrementAndGet() >= MAX_FAILURES) {
            StpUtil.disable(AuthController.OWNER_ID, LOCK_SECONDS);
            failures.set(0);
        }
    }

    public void reset() {
        failures.set(0);
    }

    public boolean isLocked() {
        return StpUtil.isDisable(AuthController.OWNER_ID);
    }
}
