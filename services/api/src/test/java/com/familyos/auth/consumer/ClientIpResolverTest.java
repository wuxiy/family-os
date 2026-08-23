package com.familyos.auth.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.familyos.shared.config.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClientIpResolverTest {

    private static HttpServletRequest request(String remoteAddr, String forwardedFor) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn(remoteAddr);
        when(request.getHeader("X-Forwarded-For")).thenReturn(forwardedFor);
        return request;
    }

    private static ClientIpResolver resolver(String... trustedProxies) {
        SecurityProperties properties = new SecurityProperties();
        properties.setTrustedProxies(List.of(trustedProxies));
        return new ClientIpResolver(properties);
    }

    @Test
    void directClientSpoofedHeaderIsIgnored() {
        ClientIpResolver resolver = resolver();
        assertThat(resolver.clientIp(request("203.0.113.9", "1.2.3.4"))).isEqualTo("203.0.113.9");
        assertThat(resolver.clientIp(request("203.0.113.9", null))).isEqualTo("203.0.113.9");
    }

    @Test
    void trustedProxyHeaderIsUsed() {
        ClientIpResolver resolver = resolver("172.18.0.5");
        assertThat(resolver.clientIp(request("172.18.0.5", "198.51.100.7"))).isEqualTo("198.51.100.7");
        // 可信代理但缺失 header → 回退 remoteAddr
        assertThat(resolver.clientIp(request("172.18.0.5", null))).isEqualTo("172.18.0.5");
        assertThat(resolver.clientIp(request("172.18.0.5", "  "))).isEqualTo("172.18.0.5");
    }

    @Test
    void trustedProxyCidrSupportsIpv4Ranges() {
        ClientIpResolver resolver = resolver("172.18.0.0/16");
        assertThat(resolver.clientIp(request("172.18.0.5", "198.51.100.7"))).isEqualTo("198.51.100.7");
        // 网段外直连：不信任，忽略伪造 header
        assertThat(resolver.clientIp(request("172.19.0.5", "198.51.100.7"))).isEqualTo("172.19.0.5");
    }

    @Test
    void multiHopChainReturnsRightmostUntrustedHop() {
        ClientIpResolver resolver = resolver("10.0.0.1", "10.0.0.2");
        // 客户端 → 代理A(可信,追加) → 代理B(可信,追加) → API
        assertThat(resolver.clientIp(request("10.0.0.2", "198.51.100.7, 10.0.0.1")))
                .isEqualTo("198.51.100.7");
        // 全部可信 → 回退 remoteAddr
        assertThat(resolver.clientIp(request("10.0.0.2", "10.0.0.1, 10.0.0.2"))).isEqualTo("10.0.0.2");
    }

    @Test
    void invalidOrEmptyHopEntriesAreSkipped() {
        ClientIpResolver resolver = resolver("10.0.0.1");
        assertThat(resolver.clientIp(request("10.0.0.1", "not-an-ip, , 198.51.100.7, 10.0.0.1")))
                .isEqualTo("198.51.100.7");
        // 只有非法值 → 回退 remoteAddr
        assertThat(resolver.clientIp(request("10.0.0.1", "garbage"))).isEqualTo("10.0.0.1");
    }

    @Test
    void ipv6TrustedProxyMatchesExactAddress() {
        ClientIpResolver resolver = resolver("fd00:db8::1");
        assertThat(resolver.clientIp(request("fd00:db8::1", "198.51.100.7"))).isEqualTo("198.51.100.7");
        assertThat(resolver.clientIp(request("fd00:db8::2", "198.51.100.7"))).isEqualTo("fd00:db8::2");
    }
}
