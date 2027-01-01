package com.busan.orora.user.dto;

/*
CREATE TABLE users (
    id INT PRIMARY KEY AUTO_INCREMENT,
    login_id VARCHAR(50) NOT NULL UNIQUE, -- 사용자가 직접 설정한 로그인 ID
    username VARCHAR(50) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role_code VARCHAR(50) DEFAULT 'MEMBER' COMMENT '사용자 역할 코드 (USER_ROLE 그룹 참조)',
    status_code VARCHAR(50) DEFAULT 'ACTIVE' COMMENT '사용자 상태 코드 (USER_STATUS 그룹 참조)',
    phone_number VARCHAR(20),
    address VARCHAR(80),
    birth_date DATE,
    gender_code VARCHAR(50) COMMENT '성별 코드 (GENDER 그룹 참조)',
    join_date DATE NOT NULL,
    last_login TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_login_id (login_id),
    INDEX idx_email (email),
    INDEX idx_role_code (role_code),
    INDEX idx_status_code (status_code),
    INDEX idx_gender_code (gender_code)
);
주의: 프로필 이미지는 user_profile_images 테이블에 별도로 저장됩니다.
*/

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDto {
    private Long id;
    private String loginId;
    private String username;
    private String email;
    @JsonIgnore // API 응답에 포함되지 않도록 함
    private String passwordHash;
    private String loginTypeCode; // 로그인 타입 코드 (LOGIN_TYPE 그룹 참조: NOR, KAK, GOO)
    private String roleCode;
    private String statusCode;
    // DB 시각은 UTC이므로 시간대(Z)를 붙여 보냄 (없으면 화면에서 한국 시간으로 잘못 해석됨)
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime suspendedUntil; // 기간 정지가 끝나는 시각 (관리자 사용자 목록에서만 조회)
    private String profileImage; // deprecated: user_profile_images 테이블 사용 권장
    private String phoneNumber;
    private String address;
    private LocalDateTime birthDate;
    private String genderCode;
    private LocalDateTime joinDate;
    private LocalDateTime lastLogin;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
