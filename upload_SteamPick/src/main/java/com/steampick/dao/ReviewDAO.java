package com.steampick.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.steampick.dto.ReviewDTO;
import com.steampick.util.DBUtil;

// reviews 테이블
//  - 수정/삭제는 WHERE review_id = ? AND member_no = ? 로 본인 리뷰만 변경
public class ReviewDAO {

    private static final String SELECT_JOIN =
            "SELECT r.review_id, r.game_id, r.member_no, r.rating, r.content, "
            + "DATE_FORMAT(r.created_at, '%Y-%m-%d %H:%i') AS created_str, "
            + "DATE_FORMAT(r.updated_at, '%Y-%m-%d %H:%i') AS updated_str, "
            + "(r.updated_at > r.created_at) AS edited, "
            + "m.user_id, m.name, g.steam_app_id, g.title "
            + "FROM reviews r "
            + "JOIN members m ON m.member_no = r.member_no "
            + "JOIN games g ON g.game_id = r.game_id ";

    // 같은 회원이 같은 게임에 또 쓰면 SQLIntegrityConstraintViolationException (uq_review_member_game)
    public int insert(long gameId, int memberNo, int rating, String content) throws SQLException {
        String sql = "INSERT INTO reviews (game_id, member_no, rating, content) VALUES (?, ?, ?, ?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, gameId);
            ps.setInt(2, memberNo);
            ps.setInt(3, rating);
            ps.setString(4, content);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public boolean update(int reviewId, int memberNo, int rating, String content) throws SQLException {
        String sql = "UPDATE reviews SET rating = ?, content = ? WHERE review_id = ? AND member_no = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, rating);
            ps.setString(2, content);
            ps.setInt(3, reviewId);
            ps.setInt(4, memberNo);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean delete(int reviewId, int memberNo) throws SQLException {
        String sql = "DELETE FROM reviews WHERE review_id = ? AND member_no = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, reviewId);
            ps.setInt(2, memberNo);
            return ps.executeUpdate() == 1;
        }
    }

    public ReviewDTO findById(int reviewId) throws SQLException {
        String sql = SELECT_JOIN + "WHERE r.review_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, reviewId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public boolean existsByMemberAndGame(int memberNo, long gameId) throws SQLException {
        String sql = "SELECT 1 FROM reviews WHERE member_no = ? AND game_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberNo);
            ps.setLong(2, gameId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // 게임별 리뷰 목록 (최신순, 페이지 단위)
    public List<ReviewDTO> listByGame(long gameId, int offset, int limit) throws SQLException {
        String sql = SELECT_JOIN + "WHERE r.game_id = ? ORDER BY r.created_at DESC, r.review_id DESC LIMIT ? OFFSET ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, gameId);
            ps.setInt(2, limit);
            ps.setInt(3, offset);
            return mapList(ps);
        }
    }

    // 내가 쓴 리뷰 (마이페이지)
    public List<ReviewDTO> listByMember(int memberNo) throws SQLException {
        String sql = SELECT_JOIN + "WHERE r.member_no = ? ORDER BY r.created_at DESC, r.review_id DESC";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberNo);
            return mapList(ps);
        }
    }

    // [리뷰 수, 평균 평점(소수 1자리, 리뷰 없으면 null)]
    public Object[] stats(long gameId) throws SQLException {
        String sql = "SELECT COUNT(*), ROUND(AVG(rating), 1) FROM reviews WHERE game_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, gameId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Object[] { rs.getInt(1), rs.getBigDecimal(2) };
            }
        }
    }

    private List<ReviewDTO> mapList(PreparedStatement ps) throws SQLException {
        List<ReviewDTO> list = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    private ReviewDTO map(ResultSet rs) throws SQLException {
        ReviewDTO r = new ReviewDTO();
        r.setReviewId(rs.getInt("review_id"));
        r.setGameId(rs.getLong("game_id"));
        r.setMemberNo(rs.getInt("member_no"));
        r.setRating(rs.getInt("rating"));
        r.setContent(rs.getString("content"));
        r.setCreatedAt(rs.getString("created_str"));
        r.setUpdatedAt(rs.getString("updated_str"));
        r.setEdited(rs.getBoolean("edited"));
        r.setWriterId(rs.getString("user_id"));
        r.setWriterName(rs.getString("name"));
        r.setSteamAppId(rs.getLong("steam_app_id"));
        r.setGameTitle(rs.getString("title"));
        return r;
    }
}
