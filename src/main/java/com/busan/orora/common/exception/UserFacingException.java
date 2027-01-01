package com.busan.orora.common.exception;

/**
 * 사용자에게 메시지를 그대로 보여 줘도 되는 예외.
 * 이 클래스의 메시지만 API 응답에 담깁니다 (ErrorMessages 참고).
 */
public class UserFacingException extends RuntimeException {

    public UserFacingException(String message) {
        super(message);
    }
}
