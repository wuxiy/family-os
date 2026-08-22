package com.familyos.wechat;

import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.bean.WxMaJscode2SessionResult;
import com.familyos.shared.web.BusinessException;
import com.familyos.shared.web.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 真实微信小程序身份适配（WxJava）。不持久化 session_key，
 * 不把平台异常或敏感字段透出给客户端。
 */
public class WxMaWechatIdentityProvider implements WechatIdentityProvider {

    public static final String PROVIDER = "wechat-miniapp";

    private static final Logger log = LoggerFactory.getLogger(WxMaWechatIdentityProvider.class);

    private final WxMaService wxMaService;

    public WxMaWechatIdentityProvider(WxMaService wxMaService) {
        this.wxMaService = wxMaService;
    }

    @Override
    public String providerName() {
        return PROVIDER;
    }

    @Override
    public ProviderIdentity resolve(String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "平台登录凭证不能为空");
        }
        WxMaJscode2SessionResult session;
        try {
            session = wxMaService.getUserService().getSessionInfo(code.trim());
        } catch (Exception e) {
            log.warn("WeChat code2session failed: {}", e.getMessage());
            throw new BusinessException(ErrorCode.PROVIDER_ERROR, "微信登录服务暂时不可用，请稍后重试");
        }
        if (session == null || session.getOpenid() == null || session.getOpenid().isBlank()) {
            throw new BusinessException(ErrorCode.PROVIDER_ERROR, "微信登录服务暂时不可用，请稍后重试");
        }
        return new ProviderIdentity(PROVIDER, wxMaService.getWxMaConfig().getAppid(), session.getOpenid());
    }
}
