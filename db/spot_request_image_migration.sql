-- ============================================
-- 관광지 추가 신청 이미지 컬럼 길이 마이그레이션
-- Database: 운영 orora (HeatWave), 로컬 orora (compose.yaml)
-- 설명: 화면에서는 이미지를 10장까지 첨부할 수 있지만, 쉼표로 이어 저장하는 컬럼이 짧아 7장부터 신청이 실패하던 문제 수정
--       (10장 기준 image_url 629자, img_name 419자)
-- 실행 시점: 새 버전 배포 전 (기존 버전의 앱도 그대로 동작함)
-- ============================================

-- DB 이름은 파일에 적지 않습니다. 실행할 때 지정하세요. (로컬: compose.yaml이 자동 실행, 수동: mysql ... <DB이름> < 파일)
-- 접속 프로그램의 기본 문자셋과 관계없이 한글이 깨지지 않게 함 (Docker 컨테이너의 기본값은 latin1)
SET NAMES utf8mb4;

ALTER TABLE spot_requests
    MODIFY image_url VARCHAR(1000) COMMENT '신청한 사진 URL (여러 장이면 쉼표로 구분, 사진 추가 신청의 경우 필수)',
    MODIFY img_name VARCHAR(500) COMMENT '저장된 파일명 (여러 장이면 쉼표로 구분)';

-- ============================================
-- 롤백 스크립트 (필요시 사용)
-- 이미지를 7장 이상 첨부한 신청이 있으면 "Data too long" 오류로 되돌려지지 않습니다.
-- 그 경우 늘어난 길이를 그대로 두어도 이전 버전의 앱은 정상 동작합니다.
-- ============================================
-- ALTER TABLE spot_requests
--     MODIFY image_url VARCHAR(500) COMMENT '신청한 사진 URL (사진 추가 신청의 경우 필수)',
--     MODIFY img_name VARCHAR(255) COMMENT '저장된 파일명';
