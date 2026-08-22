package com.familyos.wechat;

/**
 * 平台身份的规范化表示。provider 与账号模型解耦：真实微信是
 * wechat-miniapp，本地假身份是 fake-wechat-miniapp，两者不可互换。
 */
public record ProviderIdentity(String provider, String providerAppId, String providerSubject) {}
