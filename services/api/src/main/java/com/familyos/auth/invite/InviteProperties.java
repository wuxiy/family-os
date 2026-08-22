package com.familyos.auth.invite;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 邀请码配置：HMAC 密钥、有效期与 join 失败限流窗口。 */
@ConfigurationProperties(prefix = "familyos.c-end.invite")
public class InviteProperties {

    private String pepper;
    private long ttlHours = 24;
    private int maxJoinFailures = 5;
    private long joinWindowMinutes = 10;

    public String getPepper() {
        return pepper;
    }

    public void setPepper(String pepper) {
        this.pepper = pepper;
    }

    public long getTtlHours() {
        return ttlHours;
    }

    public void setTtlHours(long ttlHours) {
        this.ttlHours = ttlHours;
    }

    public int getMaxJoinFailures() {
        return maxJoinFailures;
    }

    public void setMaxJoinFailures(int maxJoinFailures) {
        this.maxJoinFailures = maxJoinFailures;
    }

    public long getJoinWindowMinutes() {
        return joinWindowMinutes;
    }

    public void setJoinWindowMinutes(long joinWindowMinutes) {
        this.joinWindowMinutes = joinWindowMinutes;
    }
}
