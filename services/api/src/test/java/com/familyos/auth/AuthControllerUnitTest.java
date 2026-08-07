package com.familyos.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import org.junit.jupiter.api.Test;

class AuthControllerUnitTest {

    private final LoginAttemptGuard guard = mock(LoginAttemptGuard.class);
    private final AuthController controller =
            new AuthController(new OwnerPasswordChecker("secret"), guard);

    @Test
    void loginWithWrongPasswordRejectsAndRecordsFailure() {
        Throwable thrown = catchThrowable(() -> controller.login(new LoginRequest("nope")));

        assertThat(thrown)
                .isInstanceOf(BusinessException.class)
                .hasMessage("密码错误");
        assertThat(((BusinessException) thrown).code()).isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(guard).recordFailure();
        verify(guard, never()).reset();
    }

    @Test
    void lockedAccountRejectsEvenCorrectPassword() {
        when(guard.isLocked()).thenReturn(true);

        Throwable thrown = catchThrowable(() -> controller.login(new LoginRequest("secret")));

        assertThat(thrown)
                .isInstanceOf(BusinessException.class)
                .hasMessage("尝试次数过多，账号已锁定，请稍后再试");
        assertThat(((BusinessException) thrown).code()).isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(guard, never()).recordFailure();
    }
}
