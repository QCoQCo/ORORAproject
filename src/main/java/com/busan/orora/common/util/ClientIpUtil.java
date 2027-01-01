package com.busan.orora.common.util;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.springframework.security.web.util.matcher.IpAddressMatcher;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 요청 횟수 제한에 쓸 실제 사용자 IP를 구합니다.
 *
 * 운영 서버는 Cloudflare 뒤에 있어 getRemoteAddr()에는 Cloudflare(또는 Docker 게이트웨이) IP가 들어옵니다.
 * 이 경우에만 Cloudflare가 넣어 주는 CF-Connecting-IP를 사용합니다.
 * 그 밖의 곳에서 직접 온 요청의 헤더는 위조할 수 있으므로 무시합니다.
 */
public final class ClientIpUtil {

    private static final String CLOUDFLARE_IP_HEADER = "CF-Connecting-IP";

    /** IP 형식만 허용 (다른 문자열이 기록되지 않도록) */
    private static final Pattern IP_FORMAT = Pattern.compile("^[0-9a-fA-F:.]{3,45}$");

    /** 내부망(Docker 게이트웨이, 같은 서버의 프록시)과 Cloudflare 공개 대역 (https://www.cloudflare.com/ips/) */
    private static final List<IpAddressMatcher> TRUSTED_PROXIES = Stream.of(
            "127.0.0.0/8", "::1/128", "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16",
            "173.245.48.0/20", "103.21.244.0/22", "103.22.200.0/22", "103.31.4.0/22", "141.101.64.0/18",
            "108.162.192.0/18", "190.93.240.0/20", "188.114.96.0/20", "197.234.240.0/22", "198.41.128.0/17",
            "162.158.0.0/15", "104.16.0.0/13", "104.24.0.0/14", "172.64.0.0/13", "131.0.72.0/22",
            "2400:cb00::/32", "2606:4700::/32", "2803:f800::/32", "2405:b500::/32", "2405:8100::/32",
            "2a06:98c0::/29", "2c0f:f248::/32")
            .map(IpAddressMatcher::new).toList();

    private ClientIpUtil() {
    }

    public static String getClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        String forwardedIp = request.getHeader(CLOUDFLARE_IP_HEADER);
        if (forwardedIp != null && IP_FORMAT.matcher(forwardedIp).matches()
                && TRUSTED_PROXIES.stream().anyMatch(proxy -> proxy.matches(remoteAddr))) {
            return forwardedIp;
        }
        return remoteAddr;
    }
}
