package com.steampick.util;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

// 설정값 로더 (API 주소, 환율, 타임아웃, DB 접속 정보)
//  1) config.properties (프로젝트 안, 제출물에 포함) : 공통 설정. db.password 는 1234 로 둔다
//  2) 사용자 폴더의 steampick-local.properties (프로젝트 밖, 제출물에 안 들어감) : 내 PC 의 진짜 DB 비밀번호
//     예) C:\Users\내계정\steampick-local.properties
//         db.password=내_MySQL_비밀번호
//  같은 항목이 둘 다 있으면 2)의 값이 우선. 2) 파일이 없으면 1)만 사용 (채점자 PC)
public class AppConfig {
    public static final String LOCAL_FILE_NAME = "steampick-local.properties";
    private static final Properties props = new Properties();

    static {
        try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (in == null) {
                System.err.println("[AppConfig] config.properties 파일을 찾을 수 없습니다.");
            } else {
                props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            System.err.println("[AppConfig] 설정 파일을 읽지 못했습니다: " + e.getMessage());
        }

        Path local = Paths.get(System.getProperty("user.home"), LOCAL_FILE_NAME);
        if (Files.isRegularFile(local)) {
            try (InputStream in = Files.newInputStream(local)) {
                props.load(new InputStreamReader(in, StandardCharsets.UTF_8));   // 나중에 읽은 값이 덮어씀
                System.out.println("[AppConfig] 로컬 설정 파일을 적용했습니다: " + LOCAL_FILE_NAME);
            } catch (Exception e) {
                System.err.println("[AppConfig] 로컬 설정 파일을 읽지 못했습니다: " + e.getMessage());
            }
        }
    }

    private AppConfig() {
    }

    public static String get(String key) {
        return props.getProperty(key, "").trim();
    }

    public static String get(String key, String defaultValue) {
        String v = get(key);
        return v.isEmpty() ? defaultValue : v;
    }

    public static int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    // ===== 자주 쓰는 값 =====

    public static BigDecimal exchangeRate() {
        try {
            return new BigDecimal(get("exchange.rate.usd-to-krw", "1380"));
        } catch (NumberFormatException e) {
            return new BigDecimal("1380");
        }
    }

    public static String cheapSharkBaseUrl() {
        return get("cheapshark.base-url", "https://www.cheapshark.com/api/1.0");
    }

    public static String cheapSharkStoreId() {
        return get("cheapshark.store-id", "1");
    }

    public static String steamBaseUrl() {
        return get("steam.store.base-url", "https://store.steampowered.com/api");
    }

    public static String steamCountry() {
        return get("steam.store.cc", "kr");
    }

    public static String steamLang() {
        return get("steam.store.lang", "korean");
    }

    public static int detailRefreshMinutes() {
        return getInt("cache.detail-refresh-minutes", 60);
    }
}
