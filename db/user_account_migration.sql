-- ============================================
-- 소셜 계정 연결, 기간 정지, 신고 상태 통일 마이그레이션
-- Database: 운영 orora (HeatWave), 로컬 orora (compose.yaml)
-- 설명:
--   1. 소셜 로그인 계정을 이메일이 아닌 제공자 ID로 찾기 위한 컬럼
--   2. 1·3·7·30일 정지의 해제 시각 컬럼
--   3. 신고 반려 상태를 공통코드(REPORT_STATUS)에 있는 DISMISSED로 통일
-- 실행 시점: 새 버전 배포 전 (기존 버전의 앱도 그대로 동작함)
--            새 버전은 이 컬럼이 없으면 소셜 로그인, 프로필 수정, 사용자 관리가 실패하므로 반드시 먼저 실행
-- ============================================

-- DB 이름은 파일에 적지 않습니다. 실행할 때 지정하세요. (로컬: compose.yaml이 자동 실행, 수동: mysql ... <DB이름> < 파일)
-- 접속 프로그램의 기본 문자셋과 관계없이 한글이 깨지지 않게 함 (Docker 컨테이너의 기본값은 latin1)
SET NAMES utf8mb4;

-- 1, 2. users 테이블에 컬럼 추가
-- 기존 소셜 계정의 kakao_id, google_id는 비어 있다가, 다음 소셜 로그인 때 이메일로 찾아 채워집니다.
ALTER TABLE users
    ADD COLUMN kakao_id VARCHAR(100) NULL COMMENT '카카오 회원 번호 (카카오 로그인을 한 계정만)' AFTER login_type_code,
    ADD COLUMN google_id VARCHAR(100) NULL COMMENT '구글 계정 ID(sub) (구글 로그인을 한 계정만)' AFTER kakao_id,
    ADD COLUMN suspended_until DATETIME NULL COMMENT '기간 정지가 끝나는 시각(UTC), SUSPENDED인데 NULL이면 무기한 정지' AFTER status_code,
    ADD UNIQUE KEY uk_users_kakao_id (kakao_id),
    ADD UNIQUE KEY uk_users_google_id (google_id);

-- 3. 신고 반려 상태 통일 (수정 시각은 그대로 유지)
UPDATE review_reports SET status_code = 'DISMISSED', updated_at = updated_at WHERE status_code = 'REJECTED';
UPDATE comment_reports SET status_code = 'DISMISSED', updated_at = updated_at WHERE status_code = 'REJECTED';

-- ============================================
-- 확인용
-- ============================================
-- SHOW COLUMNS FROM users;
-- SELECT status_code, COUNT(*) FROM review_reports GROUP BY status_code;
-- SELECT status_code, COUNT(*) FROM comment_reports GROUP BY status_code;

-- ============================================
-- 롤백 스크립트 (필요시 사용)
-- 앱을 이전 버전으로 먼저 되돌린 뒤 실행합니다. (새 버전은 이 컬럼이 없으면 동작하지 않음)
-- 컬럼이 남아 있어도 이전 버전의 앱은 정상 동작하므로, 급하면 앱만 되돌려도 됩니다.
-- 주의: 기간 정지 중인 계정은 해제 시각이 사라져 무기한 정지가 됩니다.
-- ============================================
-- UPDATE review_reports SET status_code = 'REJECTED', updated_at = updated_at WHERE status_code = 'DISMISSED';
-- UPDATE comment_reports SET status_code = 'REJECTED', updated_at = updated_at WHERE status_code = 'DISMISSED';
-- ALTER TABLE users
--     DROP KEY uk_users_kakao_id,
--     DROP KEY uk_users_google_id,
--     DROP COLUMN kakao_id,
--     DROP COLUMN google_id,
--     DROP COLUMN suspended_until;
