package com.familyos.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthControllerUnitTest {

    @Test
    void loginWithCorrectPasswordSetsSessionCookie() {
        SessionToken sessionToken = new SessionToken();
        AuthController controller = new AuthController("secret", sessionToken);
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.login(new LoginRequest("secret"), response);

        Cookie cookie = response.getCookie("familyos_token");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getValue()).isEqualTo(sessionToken.value());
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getMaxAge()).isEqualTo(60 * 60 * 24 * 30);
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Lax");
    }

    @Test
    void loginWithWrongPasswordRejectsWithoutCookie() {
        AuthController controller = new AuthController("secret", new SessionToken());
        MockHttpServletResponse response = new MockHttpServletResponse();

        Throwable thrown = catchThrowable(() -> controller.login(new LoginRequest("nope"), response));

        assertThat(thrown)
                .isInstanceOf(BusinessException.class)
                .hasMessage("密码错误");
        assertThat(((BusinessException) thrown).code()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(response.getCookies()).isEmpty();
    }

    @Test
    void logoutClearsSessionCookie() {
        AuthController controller = new AuthController("secret", new SessionToken());
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.logout(response);

        Cookie cookie = response.getCookie("familyos_token");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getValue()).isEmpty();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getMaxAge()).isZero();
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Lax");
    }
}
