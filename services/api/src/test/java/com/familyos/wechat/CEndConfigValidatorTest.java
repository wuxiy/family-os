package com.familyos.wechat;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.familyos.auth.invite.InviteProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** AUTH-08：C 端配置 fail-closed 校验，任何失败都阻止启动且不自动降级。 */
class CEndConfigValidatorTest {

    private static final String STRONG_PEPPER = "unit-test-pepper-0123456789abcdef";

    @Test
    void disabledRequiresNothing() {
        MockEnvironment env = new MockEnvironment();
        assertThatCode(new CEndConfigValidator(properties(false, null, false), invite(null), env)::validate)
                .doesNotThrowAnyException();
        // 关闭时即使配置残缺也不阻断既有 Web 部署
        assertThatCode(new CEndConfigValidator(properties(false, null, true), invite("weak"), env)::validate)
                .doesNotThrowAnyException();
    }

    @Test
    void enabledRequiresStrongPepper() {
        MockEnvironment env = new MockEnvironment().withProperty("spring.profiles.active", "test");
        CEndProperties props = properties(true, null, true);
        assertThatThrownBy(new CEndConfigValidator(props, invite(null), env)::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FAMILYOS_INVITE_CODE_PEPPER");
        assertThatThrownBy(new CEndConfigValidator(props, invite("changeme"), env)::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("弱值");
        assertThatThrownBy(new CEndConfigValidator(props, invite("short"), env)::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("弱值");
        assertThatCode(new CEndConfigValidator(props, invite(STRONG_PEPPER), env)::validate)
                .doesNotThrowAnyException();
    }

    @Test
    void fakeModeOnlyAllowedInLocalOrTestProfiles() {
        CEndProperties props = properties(true, null, true);
        InviteProperties invite = invite(STRONG_PEPPER);

        MockEnvironment prod = new MockEnvironment();
        assertThatThrownBy(new CEndConfigValidator(props, invite, prod)::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("local/test");

        MockEnvironment local = new MockEnvironment().withProperty("spring.profiles.active", "local");
        assertThatCode(new CEndConfigValidator(props, invite, local)::validate).doesNotThrowAnyException();

        MockEnvironment test = new MockEnvironment().withProperty("spring.profiles.active", "test");
        assertThatCode(new CEndConfigValidator(props, invite, test)::validate).doesNotThrowAnyException();
    }

    @Test
    void realModeRequiresWechatCredentials() {
        InviteProperties invite = invite(STRONG_PEPPER);
        MockEnvironment env = new MockEnvironment();

        assertThatThrownBy(new CEndConfigValidator(properties(true, null, false), invite, env)::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FAMILYOS_WECHAT_APPID");
        assertThatThrownBy(new CEndConfigValidator(properties(true, "wx123", false), invite, env)::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FAMILYOS_WECHAT_APPID");
        assertThatCode(new CEndConfigValidator(properties(true, "wx123", "secret-value-1", false), invite, env)::validate)
                .doesNotThrowAnyException();
    }

    private static CEndProperties properties(boolean enabled, String appId, boolean fakeEnabled) {
        return properties(enabled, appId, null, fakeEnabled);
    }

    private static CEndProperties properties(boolean enabled, String appId, String secret, boolean fakeEnabled) {
        CEndProperties props = new CEndProperties();
        props.setEnabled(enabled);
        props.getWechat().setAppId(appId);
        props.getWechat().setSecret(secret);
        props.getWechat().setFakeEnabled(fakeEnabled);
        return props;
    }

    private static InviteProperties invite(String pepper) {
        InviteProperties invite = new InviteProperties();
        invite.setPepper(pepper);
        return invite;
    }
}
