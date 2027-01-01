package com.busan.orora.common.exception;

/**
 * 정지·비활성화 등으로 이용이 제한된 계정의 로그인 시도
 */
public class AccountRestrictedException extends UserFacingException {

    public AccountRestrictedException() {
        super("이용이 제한된 계정입니다. 관리자에게 문의해주세요.");
    }
}
