package com.familyos.wechat;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * C 端功能总开关与微信配置。enabled 默认 false：关闭时不注册任何 C 端
 * 端点，也不要求微信配置（ADR 0002）。邀请码配置见
 * {@code com.familyos.auth.invite.InviteProperties}。
 */
@ConfigurationProperties(prefix = "familyos.c-end")
public class CEndProperties {

    private boolean enabled = false;
    private Wechat wechat = new Wechat();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Wechat getWechat() {
        return wechat;
    }

    public void setWechat(Wechat wechat) {
        this.wechat = wechat;
    }

    public static class Wechat {
        private String appId;
        private String secret;
        private boolean fakeEnabled = false;

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public boolean isFakeEnabled() {
            return fakeEnabled;
        }

        public void setFakeEnabled(boolean fakeEnabled) {
            this.fakeEnabled = fakeEnabled;
        }
    }
}
