-- ============================================
-- 비밀번호 재설정·아이디 찾기 메일 기능 마이그레이션
-- Database: 운영 orora (HeatWave), 로컬 orora (compose.yaml)
-- 설명: 인증 코드와 요청 기록을 저장하는 테이블 추가
-- 시각은 모두 DB의 NOW() 기준으로 저장하고 비교합니다.
-- ============================================

-- DB 이름은 파일에 적지 않습니다. 실행할 때 지정하세요. (로컬: compose.yaml이 자동 실행, 수동: mysql ... <DB이름> < 파일)
-- 접속 프로그램의 기본 문자셋과 관계없이 한글이 깨지지 않게 함 (Docker 컨테이너의 기본값은 latin1)
SET NAMES utf8mb4;

-- 1. 비밀번호 재설정 인증 코드 (코드 원문은 저장하지 않음)
CREATE TABLE password_reset_codes (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT NOT NULL,
    code_hash VARCHAR(255) NOT NULL COMMENT '인증 코드의 BCrypt 해시',
    expires_at DATETIME NOT NULL COMMENT '만료 시각 (발급 후 10분)',
    attempt_count INT NOT NULL DEFAULT 0 COMMENT '확인 시도 횟수 (5회까지)',
    used_at DATETIME NULL COMMENT '사용 또는 무효화 시각',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id_used_at (user_id, used_at),
    INDEX idx_created_at (created_at),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 2. 요청 횟수 제한용 기록 (하루가 지나면 자동 삭제)
CREATE TABLE auth_request_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    purpose VARCHAR(20) NOT NULL COMMENT 'RESET_REQUEST, RESET_VERIFY, FIND_ID_REQUEST, RESET_MAIL, FIND_ID_MAIL',
    ip_address VARCHAR(45) NOT NULL,
    email VARCHAR(255) NULL COMMENT '메일을 보낸 주소 (*_MAIL 기록에만 저장)',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_purpose_ip_created_at (purpose, ip_address, created_at),
    INDEX idx_purpose_email_created_at (purpose, email, created_at),
    INDEX idx_created_at (created_at)
);

-- ============================================
-- 롤백 스크립트 (필요시 사용)
-- ============================================
-- DROP TABLE auth_request_logs;
-- DROP TABLE password_reset_codes;
