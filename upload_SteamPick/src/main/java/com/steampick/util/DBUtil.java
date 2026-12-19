package com.steampick.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

// config.properties 의 접속 정보로 MySQL Connection 생성
public class DBUtil {
    private static final String DRIVER = "com.mysql.cj.jdbc.Driver";

    static {
        try {
            Class.forName(DRIVER);
        } catch (ClassNotFoundException e) {
            System.err.println("[DBUtil] MySQL 드라이버를 찾을 수 없습니다.");
        }
    }

    private DBUtil() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                AppConfig.get("db.url"), AppConfig.get("db.username"), AppConfig.get("db.password"));
    }

    // 트랜잭션 실패 시 롤백 (롤백 중 오류는 무시)
    public static void rollback(Connection conn) {
        if (conn == null) return;
        try {
            conn.rollback();
        } catch (SQLException ignore) {
            // 이미 끊긴 연결 등
        }
    }
}
