package com.familyos.wechat;

import com.familyos.auth.invite.InviteProperties;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * C 端配置 fail-closed 校验（AUTH-08）。任何一项不满足都在启动阶段抛出异常，
 * 绝不自动降级：
 *
 * <ul>
 *   <li>C 端关闭：无任何要求，既有 Web 部署行为不变。</li>
 *   <li>C 端开启：邀请码 HMAC 密钥必须存在且为强值。</li>
 *   <li>假模式：仅 local/test profile 可显式开启。</li>
 *   <li>真实模式：AppID/Secret 缺失即启动失败。</li>
 * </ul>
 */
@Component
public class CEndConfigValidator implements InitializingBean {

    /** 已知弱密钥；真实部署必须提供足够熵的独立密钥。 */
    private static final Set<String> WEAK_PEPPERS = Set.of(
            "changeme", "pepper", "secret", "test", "familyos", "familyos-pepper",
            "invite-pepper", "1234567890123456", "abcdefghijklmnop");

    private static final int MIN_PEPPER_LENGTH = 16;

    private final CEndProperties properties;
    private final InviteProperties inviteProperties;
    private final Environment environment;

    public CEndConfigValidator(CEndProperties properties, InviteProperties inviteProperties, Environment environment) {
        this.properties = properties;
        this.inviteProperties = inviteProperties;
        this.environment = environment;
    }

    @Override
    public void afterPropertiesSet() {
        validate();
    }

    public void validate() {
        if (!properties.isEnabled()) {
            return;
        }
        requireStrongPepper();
        if (properties.getWechat().isFakeEnabled()) {
            requireFakeAllowedProfile();
        } else {
            requireWechatCredentials();
        }
    }

    private void requireStrongPepper() {
        String pepper = inviteProperties.getPepper();
        if (pepper == null || pepper.isBlank()) {
            throw new IllegalStateException(
                    "C 端已启用：必须配置 FAMILYOS_INVITE_CODE_PEPPER（邀请码 HMAC 密钥）");
        }
        String normalized = pepper.trim();
        if (normalized.length() < MIN_PEPPER_LENGTH
                || WEAK_PEPPERS.contains(normalized.toLowerCase(Locale.ROOT))) {
            throw new IllegalStateException(
                    "C 端已启用：FAMILYOS_INVITE_CODE_PEPPER 为弱值，请更换至少 16 位的独立随机密钥");
        }
    }

    private void requireFakeAllowedProfile() {
        if (!environment.acceptsProfiles(Profiles.of("local", "test"))) {
            throw new IllegalStateException(
                    "微信假模式只允许在 local/test 环境开启；生产环境请提供真实 AppID/Secret");
        }
    }

    private void requireWechatCredentials() {
        if (isBlank(properties.getWechat().getAppId()) || isBlank(properties.getWechat().getSecret())) {
            throw new IllegalStateException(
                    "C 端已启用且未开启假模式：必须配置 FAMILYOS_WECHAT_APPID 与 FAMILYOS_WECHAT_SECRET");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
