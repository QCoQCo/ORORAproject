package com.busan.orora.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.busan.orora.user.service.UserService;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger logger = LoggerFactory.getLogger(SecurityConfig.class);

    private static final String LOGIN_PAGE = "/pages/login/login";

    /** 소셜 로그인 세션 유지 시간: 12시간 (초 단위) */
    private static final int SOCIAL_LOGIN_SESSION_SECONDS = 12 * 60 * 60;

    @Autowired(required = false)
    private CustomOAuth2UserService customOAuth2UserService;

    @Autowired(required = false)
    private ClientRegistrationRepository clientRegistrationRepository;

    @Autowired
    private UserService userService;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // CSRF 비활성화 (세션 기반 인증 사용 시 필요)
                .authorizeHttpRequests(auth -> auth
                        // 정적 리소스 허용
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/upload/**", "/lang/**").permitAll()
                        // 관리자 영역은 ADMIN 권한 필요
                        // (아래 permitAll 규칙보다 먼저 선언해야 함: 먼저 일치하는 규칙이 적용됨)
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/admin/**", "/pages/admin/**").hasRole("ADMIN")
                        // 페이지 허용
                        .requestMatchers("/", "/login/**", "/signup/**").permitAll()
                        .requestMatchers("/pages/login/**").permitAll()
                        .requestMatchers("/pages/**").permitAll()
                        // OAuth2 허용
                        .requestMatchers("/oauth2/**").permitAll()
                        // 공개 API 허용 (조회만 허용, 쓰기 요청은 아래 authenticated 규칙을 따름)
                        .requestMatchers("/api/auth/**").permitAll() // 인증 관련 API
                        .requestMatchers(HttpMethod.GET, "/api/regions/**").permitAll() // 지역 API
                        .requestMatchers(HttpMethod.GET, "/api/tag-spots").permitAll() // 해시태그 API
                        .requestMatchers(HttpMethod.GET, "/api/tourist-spots/**").permitAll() // 관광지 조회 API
                        .requestMatchers(HttpMethod.GET, "/api/reviews").permitAll() // 리뷰 조회 API (GET)
                        .requestMatchers(HttpMethod.GET, "/api/reviews/*/comments").permitAll() // 리뷰 댓글 조회 API (GET)
                        .requestMatchers(HttpMethod.GET, "/api/public/**").permitAll() // 공개 프로필/공개 데이터 API (GET)
                        .requestMatchers(HttpMethod.GET, "/api/users/*/reviews").permitAll() // 사용자 작성 리뷰 조회 (GET)
                        .requestMatchers(HttpMethod.GET, "/api/users/*/liked-reviews").permitAll() // 사용자 좋아요 누른 리뷰 조회 (GET)
                        .requestMatchers(HttpMethod.GET, "/api/search/**").permitAll() // 검색 API
                        // 나머지 API는 인증 필요 (리뷰 작성, 좋아요 등)
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex.authenticationEntryPoint(loginEntryPoint()));

        // OAuth2 로그인 설정
        // ClientRegistrationRepository가 있을 때만 OAuth2 로그인 활성화
        if (clientRegistrationRepository != null) {
            logger.info("OAuth2 ClientRegistrationRepository found. Enabling OAuth2 login.");
            try {
                boolean hasKakao = clientRegistrationRepository.findByRegistrationId("kakao") != null;
                boolean hasGoogle = clientRegistrationRepository.findByRegistrationId("google") != null;
                logger.info("Registered OAuth2 clients: {} {}", 
                    hasKakao ? "kakao" : "", hasGoogle ? "google" : "");
            } catch (Exception e) {
                logger.debug("Error checking registered clients", e);
            }
            http.oauth2Login(oauth2 -> {
                oauth2.loginPage(LOGIN_PAGE);
                oauth2.successHandler(authenticationSuccessHandler());
                oauth2.failureHandler(oauth2FailureHandler());
                if (customOAuth2UserService != null) {
                    oauth2.userInfoEndpoint(userInfo -> userInfo
                            .userService(customOAuth2UserService));
                }
            });
        } else {
            logger.warn("OAuth2 ClientRegistrationRepository not found. OAuth2 login is disabled.");
        }

        // 세션의 로그인 사용자 상태(정지·권한 변경)를 매 요청마다 DB와 맞춤
        // (세션에서 인증 정보를 읽은 뒤, 익명 사용자 처리와 권한 검사 전에 실행)
        http.addFilterBefore(new SessionUserRefreshFilter(userService), AnonymousAuthenticationFilter.class);

        http.sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .maximumSessions(1)
                .maxSessionsPreventsLogin(false));

        return http.build();
    }

    @Bean
    public AuthenticationSuccessHandler authenticationSuccessHandler() {
        SimpleUrlAuthenticationSuccessHandler handler = new SimpleUrlAuthenticationSuccessHandler() {
            @Override
            public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                    Authentication authentication) throws IOException, ServletException {
                request.getSession().setMaxInactiveInterval(SOCIAL_LOGIN_SESSION_SECONDS);
                super.onAuthenticationSuccess(request, response, authentication);
            }
        };
        handler.setDefaultTargetUrl("/");
        handler.setUseReferer(false);
        return handler;
    }

    /**
     * 로그인이 필요한 요청을 로그인 페이지로 보냅니다.
     * 앱은 프록시 뒤에서 HTTP로 요청을 받아 전체 주소를 만들면 http://가 되므로, 경로만 보내 접속 중인 주소(HTTPS)를 유지합니다.
     */
    private AuthenticationEntryPoint loginEntryPoint() {
        LoginUrlAuthenticationEntryPoint entryPoint = new LoginUrlAuthenticationEntryPoint(LOGIN_PAGE);
        entryPoint.setFavorRelativeUris(true);
        return entryPoint;
    }

    /**
     * 소셜 로그인 실패 시 로그인 페이지로 이동 (정지·비활성화 계정은 별도 안내)
     */
    private AuthenticationFailureHandler oauth2FailureHandler() {
        return (request, response, exception) -> {
            boolean restricted = exception instanceof OAuth2AuthenticationException oauth2Exception
                    && CustomOAuth2UserService.ACCOUNT_RESTRICTED.equals(oauth2Exception.getError().getErrorCode());
            if (!restricted) {
                logger.warn("소셜 로그인 실패: {}", exception.getMessage());
            }
            response.sendRedirect(request.getContextPath() + LOGIN_PAGE + "?error="
                    + (restricted ? "restricted" : "social"));
        };
    }
}
