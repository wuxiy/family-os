package com.familyos.wechat;

/**
 * 将平台登录 code 解析为规范化平台身份。认证服务只依赖此接口，
 * 不直接耦合 WxJava 或任何单一平台 SDK。
 */
public interface WechatIdentityProvider {

    /** provider 命名空间，见 ADR 0002：真实与假微信严格隔离。 */
    String providerName();

    /**
     * 用平台 code 换取身份。
     *
     * @throws com.familyos.shared.web.BusinessException PROVIDER_ERROR（502，可重试）
     *         当平台服务失败或响应不可解析时；绝不创建身份。
     */
    ProviderIdentity resolve(String code);
}
