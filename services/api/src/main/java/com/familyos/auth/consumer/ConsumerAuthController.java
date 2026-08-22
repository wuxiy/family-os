package com.familyos.auth.consumer;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.stp.StpUtil;

/**
 * C 端认证端点。仅 wechat-login 与 join 可匿名访问（精确放行，见
 * SaTokenSecurityConfig）；/me 与 /logout 必须持有 member 会话，
 * Owner 会话访问返回 403。
 */
@RestController
@RequestMapping("/api/v1/c/auth")
@ConditionalOnProperty(prefix = "familyos.c-end", name = "enabled", havingValue = "true")
public class ConsumerAuthController {

    private final ConsumerAuthService service;
    private final CurrentSubjectResolver subjects;

    public ConsumerAuthController(ConsumerAuthService service, CurrentSubjectResolver subjects) {
        this.service = service;
        this.subjects = subjects;
    }

    public record WechatLoginRequest(@NotBlank String code) {}

    public record JoinRequest(@NotBlank String inviteCode, @NotBlank String wechatCode) {}

    @PostMapping("/wechat-login")
    public ConsumerAuthService.LoginResult wechatLogin(@Valid @RequestBody WechatLoginRequest req) {
        return service.wechatLogin(req.code());
    }

    @PostMapping("/join")
    public ConsumerAuthService.LoginResult join(@Valid @RequestBody JoinRequest req, HttpServletRequest request) {
        return service.join(req.inviteCode(), req.wechatCode(), clientIp(request));
    }

    @GetMapping("/me")
    public ConsumerAuthService.CSessionMe me() {
        return service.me(requireMember());
    }

    @PostMapping("/logout")
    public void logout() {
        requireMember();
        if (StpUtil.isLogin()) {
            StpUtil.logout();
        }
    }

    private CurrentSubject.MemberSubject requireMember() {
        CurrentSubject subject = subjects.current();
        if (!subject.isMember()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "请使用家庭成员账号访问");
        }
        return (CurrentSubject.MemberSubject) subject;
    }

    static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
