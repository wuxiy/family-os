package com.familyos.wechat;

import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.api.impl.WxMaServiceImpl;
import cn.binarywang.wx.miniapp.config.impl.WxMaDefaultConfigImpl;
import com.familyos.auth.consumer.ClientIpResolver;
import com.familyos.shared.config.SecurityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * C 端 Bean 装配。仅在 familyos.c-end.enabled=true 时注册；
 * 关闭时不要求任何微信或邀请码配置，既有 Web 部署可照常启动。
 * （配置属性绑定在 SaTokenSecurityConfig 常驻启用。）
 */
@Configuration
@ConditionalOnProperty(prefix = "familyos.c-end", name = "enabled", havingValue = "true")
public class CEndConfiguration {

    private static final Logger log = LoggerFactory.getLogger(CEndConfiguration.class);

    @Bean
    public ClientIpResolver clientIpResolver(SecurityProperties properties) {
        return new ClientIpResolver(properties);
    }

    @Bean
    @ConditionalOnProperty(prefix = "familyos.c-end.wechat", name = "fake-enabled", havingValue = "true")
    public WechatIdentityProvider fakeWechatIdentityProvider() {
        log.warn("C 端微信假模式已开启（仅限 local/test）：真实登录不可用");
        return new FakeWechatIdentityProvider();
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "familyos.c-end.wechat",
            name = "fake-enabled",
            havingValue = "false",
            matchIfMissing = true)
    public WechatIdentityProvider wxMaWechatIdentityProvider(CEndProperties properties) {
        WxMaDefaultConfigImpl config = new WxMaDefaultConfigImpl();
        config.setAppid(properties.getWechat().getAppId());
        config.setSecret(properties.getWechat().getSecret());
        WxMaService service = new WxMaServiceImpl();
        service.setWxMaConfig(config);
        return new WxMaWechatIdentityProvider(service);
    }
}
