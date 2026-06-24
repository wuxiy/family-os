package com.familyos.auth;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final String ownerPassword;
    private final SessionToken sessionToken;

    public AuthController(@Value("${familyos.owner-password}") String ownerPassword,
                          SessionToken sessionToken) {
        this.ownerPassword = ownerPassword;
        this.sessionToken = sessionToken;
    }

    @PostMapping("/login")
    public void login(@Valid @RequestBody LoginRequest req, HttpServletResponse res) {
        if (!ownerPassword.equals(req.password())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "密码错误");
        }
        Cookie cookie = new Cookie("familyos_token", sessionToken.value());
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setPath("/");
        cookie.setMaxAge(60 * 60 * 24 * 30);
        res.addCookie(cookie);
    }

    @PostMapping("/logout")
    public void logout(HttpServletResponse res) {
        Cookie cookie = new Cookie("familyos_token", "");
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        res.addCookie(cookie);
    }
}
