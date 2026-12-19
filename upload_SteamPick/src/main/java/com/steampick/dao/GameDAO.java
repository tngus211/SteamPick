package com.steampick.dao;

import java.lang.reflect.Type;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.steampick.dto.GameDTO;
import com.steampick.util.DBUtil;
import com.steampick.util.JsonResponse;

// games, genres, game_genres 테이블
public class GameDAO {
    private static final Type STRING_LIST = new TypeToken<List<String>>() { }.getType();

    public GameDTO findByAppId(long appId) throws SQLException {
        String sql = "SELECT * FROM games WHERE steam_app_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, appId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                GameDTO g = map(rs);
                g.setGenres(findGenres(conn, g.getGameId()));
                return g;
            }
        }
    }

    public Long findGameId(long appId) throws SQLException {
        String sql = "SELECT game_id FROM games WHERE steam_app_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, appId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    // steam_app_id 기준 INSERT 또는 UPDATE + 장르 저장 (한 트랜잭션)
    public long upsert(GameDTO g) throws SQLException {
        String sql = "INSERT INTO games (steam_app_id, cheapshark_game_id, deal_id, title, "
                + "sale_price_usd, normal_price_usd, savings_percent, metacritic_score, thumb_url, "
                + "steam_price_krw, steam_normal_price_krw, steam_discount_percent, is_free, "
                + "short_description, header_image_url, screenshots_json, "
                + "cheapest_price_usd, cheapest_price_date, last_synced_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE "
                + "cheapshark_game_id = VALUES(cheapshark_game_id), deal_id = VALUES(deal_id), title = VALUES(title), "
                + "sale_price_usd = VALUES(sale_price_usd), normal_price_usd = VALUES(normal_price_usd), "
                + "savings_percent = VALUES(savings_percent), metacritic_score = VALUES(metacritic_score), "
                + "thumb_url = VALUES(thumb_url), steam_price_krw = VALUES(steam_price_krw), "
                + "steam_normal_price_krw = VALUES(steam_normal_price_krw), "
                + "steam_discount_percent = VALUES(steam_discount_percent), is_free = VALUES(is_free), "
                + "short_description = VALUES(short_description), header_image_url = VALUES(header_image_url), "
                + "screenshots_json = VALUES(screenshots_json), "
                + "cheapest_price_usd = VALUES(cheapest_price_usd), cheapest_price_date = VALUES(cheapest_price_date), "
                + "last_synced_at = VALUES(last_synced_at)";

        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int i = 1;
                ps.setLong(i++, g.getSteamAppId());
                ps.setString(i++, g.getCheapsharkGameId());
                ps.setString(i++, g.getDealId());
                ps.setString(i++, g.getTitle());
                ps.setBigDecimal(i++, g.getSalePriceUsd());
                ps.setBigDecimal(i++, g.getNormalPriceUsd());
                ps.setBigDecimal(i++, g.getSavingsPercent());
                setInt(ps, i++, g.getMetacriticScore());
                ps.setString(i++, g.getThumbUrl());
                setInt(ps, i++, g.getSteamPriceKrw());
                setInt(ps, i++, g.getSteamNormalPriceKrw());
                setInt(ps, i++, g.getSteamDiscountPercent());
                ps.setBoolean(i++, g.isFree());
                ps.setString(i++, g.getShortDescription());
                ps.setString(i++, g.getHeaderImageUrl());
                ps.setString(i++, g.getScreenshots().isEmpty() ? null : JsonResponse.gson().toJson(g.getScreenshots()));
                ps.setBigDecimal(i++, g.getCheapestPriceUsd());
                ps.setDate(i++, g.getCheapestPriceDate() == null ? null : Date.valueOf(g.getCheapestPriceDate()));
                ps.setTimestamp(i++, g.getLastSyncedAt() == null ? null : Timestamp.valueOf(g.getLastSyncedAt()));
                ps.executeUpdate();
            }

            long gameId;
            try (PreparedStatement ps = conn.prepareStatement("SELECT game_id FROM games WHERE steam_app_id = ?")) {
                ps.setLong(1, g.getSteamAppId());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    gameId = rs.getLong(1);
                }
            }

            // 장르를 새로 받아 온 경우에만 교체 (Steam 호출 실패 시 기존 장르 유지)
            if (!g.getGenres().isEmpty()) {
                saveGenres(conn, gameId, g.getGenres());
            }

            conn.commit();
            g.setGameId(gameId);
            return gameId;
        } catch (SQLException e) {
            DBUtil.rollback(conn);
            throw e;
        } finally {
            if (conn != null) conn.close();
        }
    }

    private void saveGenres(Connection conn, long gameId, List<String> genres) throws SQLException {
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM game_genres WHERE game_id = ?")) {
            del.setLong(1, gameId);
            del.executeUpdate();
        }
        try (PreparedStatement insGenre = conn.prepareStatement("INSERT IGNORE INTO genres (genre_name) VALUES (?)");
             PreparedStatement findGenre = conn.prepareStatement("SELECT genre_id FROM genres WHERE genre_name = ?");
             PreparedStatement link = conn.prepareStatement("INSERT IGNORE INTO game_genres (game_id, genre_id) VALUES (?, ?)")) {
            for (String name : genres) {
                insGenre.setString(1, name);
                insGenre.executeUpdate();

                findGenre.setString(1, name);
                try (ResultSet rs = findGenre.executeQuery()) {
                    if (!rs.next()) continue;
                    link.setLong(1, gameId);
                    link.setInt(2, rs.getInt(1));
                    link.executeUpdate();
                }
            }
        }
    }

    private List<String> findGenres(Connection conn, long gameId) throws SQLException {
        String sql = "SELECT ge.genre_name FROM game_genres gg JOIN genres ge ON ge.genre_id = gg.genre_id "
                + "WHERE gg.game_id = ? ORDER BY ge.genre_id";
        List<String> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, gameId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(rs.getString(1));
            }
        }
        return list;
    }

    // 여러 게임의 장르를 한 번에 조회 (steam_app_id -> 장르 목록). DB 에 장르가 없는 게임은 결과에 없음
    public Map<Long, List<String>> findGenresByAppIds(Collection<Long> appIds) throws SQLException {
        Map<Long, List<String>> result = new HashMap<>();
        if (appIds == null || appIds.isEmpty()) return result;
        StringBuilder in = new StringBuilder();
        for (int k = 0; k < appIds.size(); k++) in.append(k == 0 ? "?" : ",?");
        String sql = "SELECT g.steam_app_id, ge.genre_name FROM games g "
                + "JOIN game_genres gg ON gg.game_id = g.game_id "
                + "JOIN genres ge ON ge.genre_id = gg.genre_id "
                + "WHERE g.steam_app_id IN (" + in + ") ORDER BY ge.genre_id";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int i = 1;
            for (Long id : appIds) ps.setLong(i++, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getString(2));
                }
            }
        }
        return result;
    }

    // games 테이블 한 행 -> GameDTO (FavoriteDAO 에서도 사용)
    static GameDTO map(ResultSet rs) throws SQLException {
        GameDTO g = new GameDTO();
        g.setGameId(rs.getLong("game_id"));
        g.setSteamAppId(rs.getLong("steam_app_id"));
        g.setCheapsharkGameId(rs.getString("cheapshark_game_id"));
        g.setDealId(rs.getString("deal_id"));
        g.setTitle(rs.getString("title"));
        g.setSalePriceUsd(rs.getBigDecimal("sale_price_usd"));
        g.setNormalPriceUsd(rs.getBigDecimal("normal_price_usd"));
        g.setSavingsPercent(rs.getBigDecimal("savings_percent"));
        g.setMetacriticScore(getInt(rs, "metacritic_score"));
        g.setThumbUrl(rs.getString("thumb_url"));
        g.setSteamPriceKrw(getInt(rs, "steam_price_krw"));
        g.setSteamNormalPriceKrw(getInt(rs, "steam_normal_price_krw"));
        g.setSteamDiscountPercent(getInt(rs, "steam_discount_percent"));
        g.setFree(rs.getBoolean("is_free"));
        g.setShortDescription(rs.getString("short_description"));
        g.setHeaderImageUrl(rs.getString("header_image_url"));
        g.setScreenshots(parseList(rs.getString("screenshots_json")));
        g.setCheapestPriceUsd(rs.getBigDecimal("cheapest_price_usd"));
        Date low = rs.getDate("cheapest_price_date");
        g.setCheapestPriceDate(low == null ? null : low.toString());
        Timestamp synced = rs.getTimestamp("last_synced_at");
        g.setLastSyncedAt(synced == null ? null : synced.toLocalDateTime());
        return g;
    }

    private static List<String> parseList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            List<String> list = JsonResponse.gson().fromJson(json, STRING_LIST);
            return list == null ? new ArrayList<>() : list;
        } catch (JsonParseException e) {
            return new ArrayList<>();
        }
    }

    static Integer getInt(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }

    private static void setInt(PreparedStatement ps, int idx, Integer v) throws SQLException {
        if (v == null) ps.setNull(idx, Types.INTEGER);
        else ps.setInt(idx, v);
    }
}