-- 부산 관광 가이드 샘플 데이터 (공통코드 적용 버전)
-- Database: 로컬 개발용 (운영 DB에는 실행하지 마세요)
-- 주의: common_code_schema.sql을 먼저 실행해야 합니다!

-- DB 이름은 파일에 적지 않습니다. 실행할 때 지정하세요. (로컬: compose.yaml이 자동 실행, 수동: mysql ... <DB이름> < 파일)
-- 접속 프로그램의 기본 문자셋과 관계없이 한글이 깨지지 않게 함 (Docker 컨테이너의 기본값은 latin1)
SET NAMES utf8mb4;

-- ============================================
-- 1. 지역 데이터 (4개)
-- ============================================
INSERT INTO regions (area_code, name, sigungu_code) VALUES
(26710, '기장군', 3),
(26410, '금정구', 2),
(26440, '해운대구', 16),
(26290, '동래구', 6),
(26320, '북구', 8),
(26350, '강서구', 1),
(26530, '사상구', 9),
(26200, '부산진구', 7),
(26260, '남구', 4),
(26380, '사하구', 10),
(26230, '동구', 5),
(26140, '서구', 11),
(26110, '중구', 15),
(26470, '연제구', 13),
(26500, '수영구', 12),
(26170, '영도구', 14);

-- ============================================
-- 2. 해시태그 데이터 (6개)
-- ============================================
INSERT INTO hashtags (name) VALUES
('해수욕장'),
('일출명소'),
('문화'),
('맛집'),
('쇼핑'),
('카페'),
('가족'),
('연인'),
('혼자'),
('친구'),
('기타');

-- ============================================
-- 3. 사용자 데이터 (6개)
-- ============================================
-- 로컬 개발용 비밀번호: 6개 계정 모두 orora1234! (BCrypt 해시로 저장, 운영 DB에서는 쓰지 않는 값)
-- 로그인 가능한 계정: admin(관리자), user001, vipuser, busan_lover / testuser는 INACTIVE, suspended_user는 SUSPENDED라 로그인 불가
-- 공통코드 사용: role_code (ADMIN, VIP, MEMBER), status_code (ACTIVE, INACTIVE, SUSPENDED), gender_code (MALE, FEMALE, OTHER)
INSERT INTO users (login_id, username, email, password_hash, role_code, status_code, phone_number, address, birth_date, gender_code, join_date, last_login) VALUES
('admin', '관리자', 'admin@busan.com', '$2y$10$kiTwd18QsdUIrV3SK2JMsODpApMXoXgR6heW7g6cVApnq3rqvhXbq', 'ADMIN', 'ACTIVE', '010-1234-5678', '부산광역시 해운대구', '1985-03-15', 'MALE', '2024-01-01', '2024-12-19 10:30:00'),
('user001', '홍길동', 'user001@gmail.com', '$2y$10$kiTwd18QsdUIrV3SK2JMsODpApMXoXgR6heW7g6cVApnq3rqvhXbq', 'MEMBER', 'ACTIVE', '010-2345-6789', '부산광역시 중구', '1990-07-22', 'MALE', '2024-02-15', '2024-12-18 14:20:00'),
('vipuser', '김영희', 'vip@example.com', '$2y$10$kiTwd18QsdUIrV3SK2JMsODpApMXoXgR6heW7g6cVApnq3rqvhXbq', 'VIP', 'ACTIVE', '010-3456-7890', '부산광역시 수영구', '1988-11-08', 'FEMALE', '2024-03-10', '2024-12-17 16:45:00'),
('testuser', '이철수', 'test@test.com', '$2y$10$kiTwd18QsdUIrV3SK2JMsODpApMXoXgR6heW7g6cVApnq3rqvhXbq', 'MEMBER', 'INACTIVE', '010-4567-8901', '부산광역시 동래구', '1995-01-30', 'MALE', '2024-04-20', '2024-11-15 09:15:00'),
('suspended_user', '박민수', 'suspended@example.com', '$2y$10$kiTwd18QsdUIrV3SK2JMsODpApMXoXgR6heW7g6cVApnq3rqvhXbq', 'MEMBER', 'SUSPENDED', '010-5678-9012', '부산광역시 해운대구', '1992-09-12', 'MALE', '2024-05-05', '2024-10-01 11:30:00'),
('busan_lover', '최지영', 'busan.lover@naver.com', '$2y$10$kiTwd18QsdUIrV3SK2JMsODpApMXoXgR6heW7g6cVApnq3rqvhXbq', 'VIP', 'ACTIVE', '010-6789-0123', '부산광역시 수영구', '1987-04-18', 'FEMALE', '2024-06-01', '2024-12-16 13:25:00');

-- ============================================
-- 4. 관광지 데이터 (6개)
-- ============================================
-- 공통코드 사용: category_code (BEACH, MOUNTAIN, CULTURE, FOOD, SHOPPING, CAFE)
-- 주의: rating_avg와 rating_count는 리뷰 테이블에서 계산하여 표시합니다.
INSERT INTO tourist_spots (region_id, title, description, link_url, category_code, is_active, view_count) VALUES
(1, '해운대 해수욕장', '부산의 대표 해수욕장으로 매년 수많은 관광객이 찾는 곳입니다.', 'https://www.busan.go.kr', 'BEACH', TRUE, 3500),
(2, '광안리 해수욕장', '광안대교의 아름다운 야경을 감상할 수 있는 해수욕장입니다.', 'https://www.busan.go.kr', 'BEACH', TRUE, 3200),
(3, '동래온천', '부산의 대표적인 온천지로 천연 온천수를 즐길 수 있습니다.', 'https://www.busan.go.kr', 'CULTURE', TRUE, 1200),
(4, '자갈치시장', '부산 대표 수산시장으로 신선한 해산물을 맛볼 수 있습니다.', 'https://www.busan.go.kr', 'FOOD', TRUE, 2200),
(1, '신세계 센텀시티', '세계 최대 규모의 백화점으로 기네스북에 등재된 대형 쇼핑몰입니다.', 'https://www.busan.go.kr', 'SHOPPING', TRUE, 2800),
(2, '카페리프 송정점', '송정해수욕장 뷰가 한눈에 보이는 카페입니다.', 'https://www.busan.go.kr', 'CAFE', TRUE, 320);

-- ============================================
-- 5. 관광지 이미지 데이터 (5개)
-- ============================================
-- rep_img_yn: Y = 대표 이미지, N = 일반 이미지
INSERT INTO tourist_spot_images (img_name, ori_img_name, tourist_spot_id, image_url, rep_img_yn) VALUES
('haeundae-beach-1-uuid.jpg', 'haeundae-beach-1.jpg', 1, '../../images/haeundae-beach-1.jpg', 'Y'),
('haeundae-beach-2-uuid.jpg', 'haeundae-beach-2.jpg', 1, '../../images/haeundae-beach-2.jpg', 'N'),
('gwangalli-beach-1-uuid.jpg', 'gwangalli-beach-1.jpg', 2, '../../images/gwangalli-beach-1.jpg', 'Y'),
('dongnae-onsen-1-uuid.jpg', 'dongnae-onsen-1.jpg', 3, '../../images/dongnae-onsen-1.jpg', 'Y'),
('jagalchi-market-1-uuid.jpg', 'jagalchi-market-1.jpg', 4, '../../images/jagalchi-market-1.jpg', 'Y');

-- ============================================
-- 6. 관광지-해시태그 연결 데이터 (5개)
-- ============================================
INSERT INTO tourist_spot_hashtags (tourist_spot_id, hashtag_id) VALUES
(1, 1), -- 해운대 해수욕장 - 해수욕장
(1, 2), -- 해운대 해수욕장 - 일출명소
(2, 1), -- 광안리 해수욕장 - 해수욕장
(4, 4), -- 자갈치시장 - 맛집
(5, 5); -- 신세계 센텀시티 - 쇼핑

-- ============================================
-- 7. 리뷰 데이터 (5개)
-- ============================================
INSERT INTO reviews (user_id, tourist_spot_id, title, content, rating, is_approved) VALUES
(2, 1, '일출이 정말 아름다워요!', '해운대 해수욕장에서 본 일출이 정말 환상적이었어요. 새벽에 가면 더욱 아름다운 경치를 볼 수 있습니다.', 5, TRUE),
(3, 2, '야경이 환상적이에요', '광안대교 야경이 정말 아름다워요. 특히 저녁 시간대에 가면 더욱 멋진 풍경을 볼 수 있습니다.', 5, TRUE),
(4, 3, '온천이 정말 좋아요', '동래온천에서 피로를 풀었어요. 천연 온천수라서 몸이 정말 편해졌습니다.', 4, TRUE),
(5, 4, '신선한 해산물 맛집', '자갈치시장에서 먹은 회가 정말 신선했어요. 가격도 합리적이고 다양한 해산물을 맛볼 수 있어서 좋았습니다.', 4, TRUE),
(6, 5, '쇼핑하기 좋은 곳', '센텀시티 백화점이 정말 넓어요. 다양한 브랜드가 있어서 쇼핑하기 좋습니다.', 4, TRUE);

-- ============================================
-- 8. 리뷰 이미지 데이터 (4개)
-- ============================================
INSERT INTO review_images (review_id, image_url, image_order, alt_text) VALUES
(1, '../../images/reviews/haeundae-sunrise-1.jpg', 1, '해운대 해수욕장 일출 풍경'),
(1, '../../images/reviews/haeundae-sunrise-2.jpg', 2, '일출과 함께한 해운대'),
(2, '../../images/reviews/gwangalli-night-1.jpg', 1, '광안대교 야경'),
(4, '../../images/reviews/jagalchi-seafood-1.jpg', 1, '자갈치시장 해산물');

-- ============================================
-- 9. 관광지 좋아요 데이터 (5개)
-- ============================================
INSERT INTO tourist_spot_likes (user_id, tourist_spot_id) VALUES
(2, 1),
(3, 2),
(4, 3),
(5, 4),
(6, 5);

-- ============================================
-- 10. 리뷰 좋아요 데이터 (5개)
-- ============================================
INSERT INTO review_likes (user_id, review_id) VALUES
(3, 1),
(4, 1),
(5, 2),
(6, 2),
(2, 3);

-- ============================================
-- 11. 리뷰 댓글 데이터 (5개)
-- ============================================
INSERT INTO review_comments (user_id, review_id, content, is_approved) VALUES
(3, 1, '저도 일출 보러 가봤는데 정말 환상적이었어요!', TRUE),
(4, 1, '새벽에 가는 게 힘들긴 하지만 정말 가치 있는 경험이에요.', TRUE),
(5, 2, '광안대교 야경 정말 멋져요!', TRUE),
(6, 2, '데이트 코스로 완벽하겠네요.', TRUE),
(2, 3, '온천 정말 좋죠!', TRUE);

-- ============================================
-- 12. 리뷰 신고 데이터 (4개)
-- ============================================
-- 공통코드 사용: status_code (PENDING, REVIEWED, RESOLVED, DISMISSED)
INSERT INTO review_reports (user_id, review_id, reason, status_code) VALUES
(1, 1, '부적절한 내용이 포함되어 있습니다.', 'PENDING'),
(2, 2, '스팸성 리뷰로 의심됩니다.', 'REVIEWED'),
(3, 3, '허위 정보가 포함되어 있습니다.', 'RESOLVED'),
(4, 4, '욕설이 포함되어 있습니다.', 'DISMISSED');

-- ============================================
-- 테스트용 조회 쿼리
-- ============================================
-- SELECT * FROM regions;
-- SELECT * FROM hashtags;
-- SELECT * FROM users;
-- SELECT * FROM user_profile_images;
-- SELECT * FROM tourist_spots;
-- SELECT * FROM tourist_spot_images;
-- SELECT * FROM tourist_spot_hashtags;
-- SELECT * FROM reviews;
-- SELECT * FROM review_images;
-- SELECT * FROM tourist_spot_likes;
-- SELECT * FROM review_likes;
-- SELECT * FROM review_comments;
-- SELECT * FROM review_reports;

-- ============================================
-- 테스트용 복잡한 조회 쿼리
-- ============================================
-- SELECT * FROM tourist_spots WHERE region_id = 1;



-- ============================================
-- 데이터베이스 비우는 쿼리 (실수로 실행되지 않도록 주석 처리. 로컬은 docker compose down -v로 초기화)
-- ============================================
-- DROP DATABASE arata_busan;


-- TRUNCATE TABLE users;
-- TRUNCATE TABLE user_profile_images;
-- TRUNCATE TABLE tourist_spots;
-- TRUNCATE TABLE tourist_spot_images;
-- TRUNCATE TABLE hashtags;
-- TRUNCATE TABLE tourist_spot_hashtags;
-- TRUNCATE TABLE reviews;
-- TRUNCATE TABLE review_images;
-- TRUNCATE TABLE tourist_spot_likes;
-- TRUNCATE TABLE review_likes;
-- TRUNCATE TABLE review_comments;
-- TRUNCATE TABLE review_reports;
