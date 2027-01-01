package com.busan.orora.config;

import com.busan.orora.common.exception.AccountRestrictedException;
import com.busan.orora.common.util.SessionUtil;
import com.busan.orora.user.dto.UserDto;
import com.busan.orora.user.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.util.Collections;
import java.util.Map;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    /** 정지·비활성화된 계정의 소셜 로그인 실패 오류 코드 */
    public static final String ACCOUNT_RESTRICTED = "account_restricted";

    @Autowired
    private UserService userService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);

        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        String loginTypeCode = getLoginTypeCode(registrationId);

        Map<String, Object> attributes = oAuth2User.getAttributes();
        String providerUserId = getProviderUserId(attributes, registrationId);
        String email = getEmail(attributes, registrationId);
        String username = getUsername(attributes, registrationId);

        // 사용자 생성 또는 업데이트
        UserDto user;
        try {
            user = userService.createOrUpdateSocialUser(email, username, loginTypeCode, providerUserId);
        } catch (AccountRestrictedException e) {
            // 정지·비활성화된 계정: 로그인 실패로 처리 (SecurityConfig의 실패 핸들러가 안내 페이지로 이동)
            throw new OAuth2AuthenticationException(new OAuth2Error(ACCOUNT_RESTRICTED, e.getMessage(), null),
                    e.getMessage(), e);
        }

        // 세션에 사용자 정보 저장
        try {
            ServletRequestAttributes requestAttributes = (ServletRequestAttributes) RequestContextHolder
                    .getRequestAttributes();
            if (requestAttributes != null) {
                HttpServletRequest request = requestAttributes.getRequest();
                HttpSession session = request.getSession();
                session.setAttribute("loggedInUser", user);
                // 새로 로그인하면 항상 실제 권한으로 시작
                session.removeAttribute(SessionUtil.VIEW_AS_MEMBER);
            }
        } catch (Exception e) {
            // 세션 저장 실패 시 로그만 남기고 계속 진행
            // 로그인은 성공했으므로 예외를 무시
        }

        // 권한 설정
        String role = user.getRoleCode() != null ? user.getRoleCode() : "MEMBER";
        SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + role);

        return new DefaultOAuth2User(
                Collections.singleton(authority),
                attributes,
                getUsernameAttributeName(registrationId));
    }

    private String getLoginTypeCode(String registrationId) {
        if ("kakao".equalsIgnoreCase(registrationId)) {
            return "KAK";
        } else if ("google".equalsIgnoreCase(registrationId)) {
            return "GOO";
        }
        return "NOR";
    }

    private String getProviderUserId(Map<String, Object> attributes, String registrationId) {
        if ("kakao".equalsIgnoreCase(registrationId)) {
            Object kakaoId = attributes.get("id");
            return kakaoId != null ? kakaoId.toString() : null;
        } else if ("google".equalsIgnoreCase(registrationId)) {
            Object sub = attributes.get("sub");
            return sub != null ? sub.toString() : null;
        }
        return null;
    }

    /**
     * 소셜 계정의 이메일을 반환합니다.
     * 이메일이 같으면 기존 계정과 연결되므로, 제공자가 인증(verified)한 이메일만 사용합니다.
     * 인증되지 않은 이메일은 남의 이메일을 등록해 기존 계정에 로그인하는 데 쓰일 수 있어,
     * 제공자 ID 기반의 임시 이메일로 대체하여 별도 계정으로 처리합니다.
     */
    private String getEmail(Map<String, Object> attributes, String registrationId) {
        if ("kakao".equalsIgnoreCase(registrationId)) {
            Object kakaoAccountObj = attributes.get("kakao_account");
            if (kakaoAccountObj instanceof Map<?, ?> kakaoAccount) {
                Object emailObj = kakaoAccount.get("email");
                // 카카오는 이메일 동의(스코프)가 없거나 사용자가 동의하지 않으면 이메일이 없을 수 있음
                if (emailObj instanceof String email && !email.trim().isEmpty()
                        && isTrue(kakaoAccount.get("is_email_verified"))) {
                    return email;
                }
            }
            // 이메일이 없거나 인증되지 않았으면 카카오 ID를 사용하여 임시 이메일 생성
            Object kakaoId = attributes.get("id");
            if (kakaoId != null) {
                return "kakao_" + kakaoId.toString() + "@kakao.local";
            }
            // ID도 없으면 타임스탬프 기반 임시 이메일
            return "kakao_" + System.currentTimeMillis() + "@kakao.local";
        } else if ("google".equalsIgnoreCase(registrationId)) {
            Object emailObj = attributes.get("email");
            if (emailObj instanceof String email && !email.trim().isEmpty()
                    && isTrue(attributes.get("email_verified"))) {
                return email;
            }
            // 이메일이 없거나 인증되지 않았으면 구글 ID(sub)를 사용하여 임시 이메일 생성
            Object sub = attributes.get("sub");
            return sub != null ? "google_" + sub.toString() + "@google.local" : null;
        }
        return null;
    }

    /**
     * 제공자 응답의 인증 여부 값이 true인지 확인합니다. (Boolean 또는 "true" 문자열)
     */
    private boolean isTrue(Object value) {
        return Boolean.TRUE.equals(value) || "true".equalsIgnoreCase(String.valueOf(value));
    }

    private String getUsername(Map<String, Object> attributes, String registrationId) {
        if ("kakao".equalsIgnoreCase(registrationId)) {
            // 1) 최신 응답 형태: kakao_account.profile.nickname (profile_nickname 스코프)
            Object kakaoAccountObj = attributes.get("kakao_account");
            if (kakaoAccountObj instanceof Map<?, ?> kakaoAccount) {
                Object profileObj = kakaoAccount.get("profile");
                if (profileObj instanceof Map<?, ?> profile) {
                    Object nicknameObj = profile.get("nickname");
                    if (nicknameObj instanceof String nickname && !nickname.trim().isEmpty()) {
                        return nickname;
                    }
                }
            }

            // 2) 구 응답 형태: properties.nickname
            Object propertiesObj = attributes.get("properties");
            if (propertiesObj instanceof Map<?, ?> properties) {
                Object nicknameObj = properties.get("nickname");
                if (nicknameObj instanceof String nickname && !nickname.trim().isEmpty()) {
                    return nickname;
                }
            }

            // 3) 닉네임이 없으면 이메일 앞부분으로 대체
            if (kakaoAccountObj instanceof Map<?, ?> kakaoAccount) {
                Object emailObj = kakaoAccount.get("email");
                if (emailObj instanceof String email && email.contains("@")) {
                    return email.split("@")[0];
                }
            }
            return "카카오사용자";
        } else if ("google".equalsIgnoreCase(registrationId)) {
            String name = (String) attributes.get("name");
            if (name != null && !name.isEmpty()) {
                return name;
            }
            String email = (String) attributes.get("email");
            if (email != null) {
                return email.split("@")[0];
            }
            return "구글사용자";
        }
        return "사용자";
    }

    private String getUsernameAttributeName(String registrationId) {
        if ("kakao".equalsIgnoreCase(registrationId)) {
            return "id";
        } else if ("google".equalsIgnoreCase(registrationId)) {
            return "sub";
        }
        return "id";
    }
}
