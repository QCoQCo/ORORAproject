package com.busan.orora.user.service;

import com.busan.orora.common.exception.UserFacingException;
import java.util.regex.Pattern;

/**
 * 회원가입·비밀번호 재설정 입력값 검사.
 * 화면(signup.js, reset-password.js)과 같은 규칙이며, API를 직접 호출해도 지켜지도록 서버에서 다시 확인합니다.
 * 규칙에 맞지 않으면 사용자 안내 문구를 담은 IllegalArgumentException을 던집니다.
 */
public final class UserInputValidator {

    private static final Pattern PASSWORD = Pattern
            .compile("^(?=.*[A-Za-z])(?=.*\\d)(?=.*[@$!%*#?&])[A-Za-z\\d@$!%*#?&]{6,15}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE = Pattern.compile("^01[0-9]{8,9}$");

    private UserInputValidator() {
    }

    public static void validatePassword(String password) {
        require(password != null && PASSWORD.matcher(password).matches(),
                "비밀번호는 6-15자, 영문, 숫자, 특수문자(@$!%*#?&)를 포함해야 합니다.");
    }

    public static void validateLoginId(String loginId) {
        require(loginId != null && loginId.equals(loginId.trim()) && loginId.length() >= 4 && loginId.length() <= 20,
                "아이디는 4자 이상 20자 이하로 입력해주세요.");
    }

    public static void validateUsername(String username) {
        require(username != null && !username.isBlank(), "이름을 입력해주세요.");
        require(username.length() <= 50, "이름은 50자 이하로 입력해주세요.");
    }

    public static void validateEmail(String email) {
        require(email != null && email.length() <= 255 && EMAIL.matcher(email).matches(),
                "올바른 이메일 형식으로 입력해주세요.");
    }

    /** 선택 항목이라 비어 있으면 통과 */
    public static void validatePhoneNumber(String phoneNumber) {
        require(phoneNumber == null || phoneNumber.isEmpty() || PHONE.matcher(phoneNumber).matches(),
                "올바른 휴대폰 번호 형식으로 입력해주세요.");
    }

    /** 선택 항목이라 비어 있으면 통과 */
    public static void validateAddress(String address) {
        require(address == null || address.length() <= 80, "주소는 80자 이하로 입력해주세요.");
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new UserFacingException(message);
        }
    }
}
