package com.familyos.shared.web;

import com.familyos.wechat.CEndProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 功能可用性来源（CEND-AUD-002）。无论 familyos.c-end.enabled 取值如何都
 * 常驻注册：Web 需要一个显式、可测试的开关读取端点，而不是通过探测
 * /invite-codes 的 404 猜测 C 端是否开启。需要 Owner 登录（Sa-Token 过滤器）。
 */
@RestController
@RequestMapping("/api/v1/features")
public class FeatureController {

    private final CEndProperties cEndProperties;

    public FeatureController(CEndProperties cEndProperties) {
        this.cEndProperties = cEndProperties;
    }

    public record FeaturesView(boolean cEndEnabled) {}

    @GetMapping
    public FeaturesView features() {
        return new FeaturesView(cEndProperties.isEnabled());
    }
}
