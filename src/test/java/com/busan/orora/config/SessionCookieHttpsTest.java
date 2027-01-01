package com.busan.orora.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.busan.orora.user.dto.UserDto;
import com.busan.orora.user.service.LoginAttemptService;
import com.busan.orora.user.service.UserService;

/**
 * 운영 설정(prod)으로 실제 톰캣을 띄워 세션 쿠키 속성과 이동 주소를 확인합니다.
 * (세션 쿠키 설정은 MockMvc에는 적용되지 않음)
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("prod")
class SessionCookieHttpsTest {

    private static final int SEVEN_DAYS = 7 * 24 * 60 * 60;

    @LocalServerPort
    private int port;

    @Autowired
    private AuthenticationSuccessHandler socialLoginSuccessHandler;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private LoginAttemptService loginAttemptService;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @Test
    void 일반_로그인_쿠키는_브라우저를_닫으면_사라지고_HTTPS에서만_전송된다() throws Exception {
        String cookie = sessionCookieAfterLogin(false);

        assertSecureAttributes(cookie);
        assertFalse(cookie.contains("Max-Age"), cookie);
    }

    @Test
    void 로그인_유지_쿠키는_7일이고_HTTPS에서만_전송된다() throws Exception {
        String cookie = sessionCookieAfterLogin(true);

        assertSecureAttributes(cookie);
        assertTrue(cookie.contains("Max-Age=" + SEVEN_DAYS), cookie);
    }

    @Test
    void 로그인이_필요하면_http_주소가_아닌_경로로_이동한다() throws Exception {
        HttpResponse<Void> response = client.send(
                HttpRequest.newBuilder(uri("/pages/admin/management")).build(),
                HttpResponse.BodyHandlers.discarding());

        assertEquals(302, response.statusCode());
        assertEquals("/pages/login/login", response.headers().firstValue("Location").orElseThrow());
    }

    @Test
    void 소셜_로그인_세션은_12시간_유지된다() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();

        socialLoginSuccessHandler.onAuthenticationSuccess(request, new MockHttpServletResponse(),
                new TestingAuthenticationToken("user", null));

        assertEquals(12 * 60 * 60, request.getSession().getMaxInactiveInterval());
    }

    private void assertSecureAttributes(String cookie) {
        assertTrue(cookie.contains("Secure"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Lax"), cookie);
    }

    /** 같은 이름의 쿠키가 여러 번 오면 브라우저는 마지막 값을 사용 */
    private String sessionCookieAfterLogin(boolean keepLogin) throws Exception {
        UserDto user = new UserDto();
        user.setId(1L);
        user.setLoginId("tester");
        user.setRoleCode("MEMBER");
        when(loginAttemptService.allowAttempt(any(), any())).thenReturn(true);
        when(userService.login(any(), any())).thenReturn(user);

        HttpResponse<Void> response = client.send(HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"loginId\":\"tester\",\"password\":\"pw\",\"keepLogin\":" + keepLogin + "}"))
                .build(), HttpResponse.BodyHandlers.discarding());

        List<String> cookies = response.headers().allValues("Set-Cookie").stream()
                .filter(cookie -> cookie.startsWith("JSESSIONID=")).toList();
        return cookies.get(cookies.size() - 1);
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
