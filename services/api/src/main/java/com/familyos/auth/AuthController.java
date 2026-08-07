package com.familyos.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String OWNER_ID = "owner";

    private final OwnerPasswordChecker passwordChecker;
    private final LoginAttemptGuard loginAttemptGuard;

    public AuthController(OwnerPasswordChecker passwordChecker,
                          LoginAttemptGuard loginAttemptGuard) {
        this.passwordChecker = passwordChecker;
        this.loginAttemptGuard = loginAttemptGuard;
    }

    @PostMapping("/login")
    public void login(@Valid @RequestBody LoginRequest req) {
        if (loginAttemptGuard.isLocked()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "尝试次数过多，账号已锁定，请稍后再试");
        }
        if (!passwordChecker.matches(req.password())) {
            loginAttemptGuard.recordFailure();
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "密码错误");
        }
        loginAttemptGuard.reset();
        StpUtil.login(OWNER_ID);
    }

    @PostMapping("/logout")
    public void logout() {
        // Idempotent: logging out without an active session is a no-op.
        if (StpUtil.isLogin()) {
            StpUtil.logout();
        }
    }
}
