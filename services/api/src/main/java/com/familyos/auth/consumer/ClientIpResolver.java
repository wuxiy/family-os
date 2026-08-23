package com.familyos.auth.consumer;

import com.familyos.shared.config.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 来源 IP 解析（CEND-AUD-006）：仅当请求直连地址属于显式配置的可信反向
 * 代理（精确 IP 或 IPv4 CIDR）时才解析 X-Forwarded-For；否则一律使用
 * remoteAddr，防止直连伪造 header 绕过按 IP 的失败限流。
 *
 * 多级代理链从右向左取第一个非可信地址作为客户端；空值与非法值跳过，
 * 解析不出有效地址时回退 remoteAddr。
 */
public final class ClientIpResolver {

    private final List<String> trustedProxies;

    public ClientIpResolver(SecurityProperties properties) {
        this.trustedProxies = List.copyOf(properties.getTrustedProxies());
    }

    public String clientIp(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        if (!isTrustedProxy(remote)) {
            return remote;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) {
            return remote;
        }
        String[] hops = forwarded.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
            String hop = hops[i].trim();
            if (!isValidIp(hop) || isTrustedProxy(hop)) {
                continue;
            }
            return hop;
        }
        return remote;
    }

    private boolean isTrustedProxy(String address) {
        for (String entry : trustedProxies) {
            String trimmed = entry.trim();
            if (trimmed.contains("/")) {
                if (matchesIpv4Cidr(trimmed, address)) {
                    return true;
                }
            } else if (trimmed.equals(address)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesIpv4Cidr(String cidr, String address) {
        String[] parts = cidr.split("/");
        if (parts.length != 2) {
            return false;
        }
        long network = ipv4ToLong(parts[0]);
        long candidate = ipv4ToLong(address);
        if (network < 0 || candidate < 0) {
            return false;
        }
        int prefix;
        try {
            prefix = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return false;
        }
        if (prefix < 0 || prefix > 32) {
            return false;
        }
        long mask = prefix == 0 ? 0 : (-1L << (32 - prefix)) & 0xFFFFFFFFL;
        return (network & mask) == (candidate & mask);
    }

    private static long ipv4ToLong(String value) {
        String[] octets = value.split("\\.");
        if (octets.length != 4) {
            return -1;
        }
        long result = 0;
        for (String octet : octets) {
            int parsed;
            try {
                parsed = Integer.parseInt(octet);
            } catch (NumberFormatException e) {
                return -1;
            }
            if (parsed < 0 || parsed > 255) {
                return -1;
            }
            result = (result << 8) | parsed;
        }
        return result;
    }

    private static boolean isValidIp(String value) {
        if (value.isEmpty() || value.contains("/")) {
            return false;
        }
        if (value.chars().filter(ch -> ch == '.').count() == 3) {
            return ipv4ToLong(value) >= 0;
        }
        // IPv6：仅做字符集粗校验（十六进制 + 冒号），精确解析交给部署配置。
        return value.matches("[0-9a-fA-F:]+") && value.indexOf(':') >= 0;
    }
}
