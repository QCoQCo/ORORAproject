package com.busan.orora.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientIpUtilTest {

    @ParameterizedTest(name = "{0}에서 온 요청, 헤더 {1} → {2}")
    @CsvSource({
            "104.16.1.1,   203.0.113.9,  203.0.113.9", // Cloudflare
            "2606:4700::1, 2001:db8::9,  2001:db8::9", // Cloudflare (IPv6)
            "172.17.0.1,   203.0.113.9,  203.0.113.9", // Docker 게이트웨이
            "198.51.100.7, 203.0.113.9,  198.51.100.7", // 서버로 직접 온 요청의 위조된 헤더
            "104.16.1.1,   not-an-ip!,   104.16.1.1",
            "104.16.1.1,   ,             104.16.1.1" })
    void 프록시를_거친_요청만_헤더의_IP를_사용한다(String remoteAddr, String header, String expected) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        if (header != null) {
            request.addHeader("CF-Connecting-IP", header);
        }

        assertEquals(expected, ClientIpUtil.getClientIp(request));
    }
}
