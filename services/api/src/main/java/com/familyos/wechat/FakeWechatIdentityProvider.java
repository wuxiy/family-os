package com.familyos.wechat;

import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;

/**
 * 本地/测试假身份：不调用微信，code 即身份。使用独立的
 * fake-wechat-miniapp 命名空间，与真实身份不可互换。
 * 仅在 local/test profile 且显式开启时注册（见 CEndConfigValidator）。
 */
public class FakeWechatIdentityProvider implements WechatIdentityProvider {

    public static final String PROVIDER = "fake-wechat-miniapp";
    static final String APP_ID = "fake-app";

    private static final int CODE_MAX_LENGTH = 64;

    @Override
    public String providerName() {
        return PROVIDER;
    }

    @Override
    public ProviderIdentity resolve(String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "平台登录凭证不能为空");
        }
        String normalized = code.trim();
        if (normalized.length() > CODE_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "平台登录凭证无效");
        }
        return new ProviderIdentity(PROVIDER, APP_ID, "fake:" + normalized);
    }
}
