package com.familyos.auth.consumer;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * member 白名单拦截器注册：只作用于 /api/**，精确排除两个 C 端公开端点。
 * 与拦截器本身同为 familyos.c-end.enabled 条件装配。
 */
@Configuration
@ConditionalOnProperty(prefix = "familyos.c-end", name = "enabled", havingValue = "true")
public class MemberAccessWebConfig implements WebMvcConfigurer {

    private final MemberAccessInterceptor memberAccessInterceptor;

    public MemberAccessWebConfig(MemberAccessInterceptor memberAccessInterceptor) {
        this.memberAccessInterceptor = memberAccessInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(memberAccessInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/v1/c/auth/wechat-login", "/api/v1/c/auth/join");
    }
}
