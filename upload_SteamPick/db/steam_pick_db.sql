-- =====================================================================
--  SteamPick - 예산 기반 스팀 게임 추천 & 즐겨찾기 & 리뷰 플랫폼
--  MySQL 8.0 / 스키마 + 샘플 데이터
--  실행: MySQL Workbench 에서 이 파일 전체 실행 (또는 mysql -u root -p < steam_pick_db.sql)
--  ※ 주의: 기존 steam_pick_db 가 있으면 그 안의 데이터를 모두 지우고 새로 만듭니다.
--          기존 데이터를 남기려면 아래 DROP DATABASE 줄을 주석 처리하세요.
-- =====================================================================

DROP DATABASE IF EXISTS steam_pick_db;
CREATE DATABASE steam_pick_db
DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE steam_pick_db;

-- 1. 회원
CREATE TABLE members (
    member_no INT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,          -- PBKDF2WithHmacSHA256 결과 (Base64)
    password_salt VARCHAR(128) NOT NULL,          -- 회원별 랜덤 Salt (Base64)
    name VARCHAR(50) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. 게임 캐시 (상세 조회·찜·리뷰된 게임만 저장)
CREATE TABLE games (
    game_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    steam_app_id BIGINT NOT NULL UNIQUE,          -- 게임 식별 기준
    cheapshark_game_id VARCHAR(100) NULL,
    deal_id VARCHAR(255) NULL,                    -- 없으면 구매 링크 미노출
    title VARCHAR(200) NOT NULL,

    -- CheapShark (USD)
    sale_price_usd DECIMAL(10, 2) NULL,
    normal_price_usd DECIMAL(10, 2) NULL,
    savings_percent DECIMAL(5, 2) NULL,
    metacritic_score INT NULL,                    -- 정보 없음은 NULL
    thumb_url VARCHAR(500) NULL,

    -- Steam Store (KRW, 한국 스토어 실제 가격)
    steam_price_krw INT NULL,                     -- 현재가
    steam_normal_price_krw INT NULL,              -- 정가
    steam_discount_percent INT NULL,
    is_free BOOLEAN NOT NULL DEFAULT FALSE,
    short_description TEXT NULL,
    header_image_url VARCHAR(500) NULL,
    screenshots_json TEXT NULL,                   -- 스크린샷 URL 목록 (JSON 배열)

    -- 역대 최저가 (CheapShark /games?id= 의 cheapestPriceEver, 전체 스토어 기준)
    --  상세 화면에서 지금 가격과 비교해 "지금 사도 될까?" 판단에 사용
    cheapest_price_usd DECIMAL(10, 2) NULL,
    cheapest_price_date DATE NULL,

    last_synced_at DATETIME NULL,                 -- 마지막 외부 API 조회 시각
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 3. 장르 (Steam appdetails 의 genres 를 저장)
CREATE TABLE genres (
    genre_id INT AUTO_INCREMENT PRIMARY KEY,
    genre_name VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE game_genres (
    game_id BIGINT NOT NULL,
    genre_id INT NOT NULL,
    PRIMARY KEY (game_id, genre_id),
    FOREIGN KEY (game_id) REFERENCES games(game_id) ON DELETE CASCADE,
    FOREIGN KEY (genre_id) REFERENCES genres(genre_id) ON DELETE CASCADE
);

-- 4. 즐겨찾기 (회원당 같은 게임 1번만)
CREATE TABLE favorites (
    member_no INT NOT NULL,
    game_id BIGINT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (member_no, game_id),
    FOREIGN KEY (member_no) REFERENCES members(member_no) ON DELETE CASCADE,
    FOREIGN KEY (game_id) REFERENCES games(game_id) ON DELETE RESTRICT
);

-- 5. 리뷰 (회원당 같은 게임 1개)
CREATE TABLE reviews (
    review_id INT AUTO_INCREMENT PRIMARY KEY,
    game_id BIGINT NOT NULL,
    member_no INT NOT NULL,
    rating TINYINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    content TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_review_member_game UNIQUE (member_no, game_id),
    FOREIGN KEY (game_id) REFERENCES games(game_id) ON DELETE RESTRICT,
    FOREIGN KEY (member_no) REFERENCES members(member_no) ON DELETE CASCADE
);

CREATE INDEX idx_reviews_game_created ON reviews(game_id, created_at);
CREATE INDEX idx_reviews_member_created ON reviews(member_no, created_at);

-- =====================================================================
--  샘플 데이터
--  테스트 계정 비밀번호: 둘 다 test1234!
--  (PBKDF2WithHmacSHA256, 600,000회, 256비트, Base64 - PasswordUtil 로 검증됨)
-- =====================================================================

INSERT INTO members (user_id, password_hash, password_salt, name, email) VALUES
('test1', 'ZPmnQPgYOCDkO4CrYY+1I9MDysc5QxMFjJL7oaZQkpY=', '3YN3C6U2aQN/+wE3JCZydw==', '테스트1', 'test1@example.com'),
('test2', 'AVN3hBTiyeil6wiFJoMrgDEVou+pBigC4L3C/uGIttU=', '8siHmzyQ3dmG/eBv3TknrQ==', '테스트2', 'test2@example.com');

-- 샘플 게임 3종: 2026-12-18 기준 가격·장르·설명을 미리 넣어 둠 (인터넷이 안 되는 시연 환경 대비)
--  last_synced_at 을 과거 시각으로 두었으므로, 인터넷이 되면 상세 페이지를 열 때 최신 정보로 다시 받아 온다
--  deal_id 는 시간이 지나면 바뀌므로 비워 둠 (온라인에서 다시 조회하면 구매 링크가 생김)
INSERT INTO games (steam_app_id, cheapshark_game_id, title,
                   sale_price_usd, normal_price_usd, savings_percent, metacritic_score, thumb_url,
                   steam_price_krw, steam_normal_price_krw, steam_discount_percent, is_free,
                   short_description, header_image_url,
                   cheapest_price_usd, cheapest_price_date, last_synced_at) VALUES
(620, '36', 'Portal 2',
 1.99, 9.99, 80.08, 95, 'https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/620/bd23943dcd0280aa2cdc066e2f86d2185cfd4cce/capsule_231x87.jpg',
 2200, 11000, 80, FALSE,
 '''지속적 실험 계획''은 친구들과 함께 협동하여 푸는 퍼즐을 디자인할 수 있도록 확장되었습니다!',
 'https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/620/faffc0f560786e2f05104a8d2fac837c6969bf13/header.jpg',
 0.99, '2019-06-26', '2026-12-18 00:00:00'),
(413150, '150036', 'Stardew Valley',
 8.99, 14.99, 40.03, 89, 'https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/413150/capsule_231x87.jpg',
 9600, 16000, 40, FALSE,
 'You''ve inherited your grandfather''s old farm plot in Stardew Valley. Armed with hand-me-down tools and a few coins, you set out to begin your new life. Can you learn to live off the land and turn these overgrown fields into a thriving home?',
 'https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/413150/header.jpg',
 5.99, '2019-12-26', '2026-12-18 00:00:00'),
(367520, '165363', 'Hollow Knight',
 7.49, 14.99, 50.03, 87, 'https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/367520/fba7289f4c7e90ae9c0caa87e4225f3f9111d7dd/capsule_231x87.jpg',
 8250, 16500, 50, FALSE,
 '할로우 나이트에서 자신만의 길을 구축하세요! 크게 파괴된 곤충과 영웅의 왕국을 통한 서사 액션 어드벤처입니다. 손으로 그린 클래식 2D 스타일로 구불구불한 동굴을 탐험하고 오염된 생물과 싸우고 이상한 곤충들과 친구가 되어 보세요.',
 'https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/367520/3c3489495136b26b34f8a9543c7f5645b99d388c/header.jpg',
 2.99, '2024-04-11', '2026-12-18 00:00:00');

INSERT INTO genres (genre_name) VALUES ('액션'), ('어드벤처'), ('인디'), ('RPG'), ('시뮬레이션');

INSERT INTO game_genres (game_id, genre_id) VALUES
(1, 1), (1, 2),            -- Portal 2: 액션, 어드벤처
(2, 3), (2, 4), (2, 5),    -- Stardew Valley: 인디, RPG, 시뮬레이션
(3, 1), (3, 2), (3, 3);    -- Hollow Knight: 액션, 어드벤처, 인디

INSERT INTO favorites (member_no, game_id) VALUES
(1, 2), (1, 3);

INSERT INTO reviews (game_id, member_no, rating, content) VALUES
(1, 1, 5, '퍼즐이 정말 잘 짜여 있어요. 협동 모드 추천.'),
(2, 2, 4, '시간 순삭 농장 게임. 할인할 때 사면 좋아요.');
