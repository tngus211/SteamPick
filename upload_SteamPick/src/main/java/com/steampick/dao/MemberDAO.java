package com.steampick.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.steampick.dto.MemberDTO;
import com.steampick.util.DBUtil;

// members 테이블 (모든 쿼리 PreparedStatement 사용)
public class MemberDAO {

    private static final String SELECT_COLUMNS =
            "SELECT member_no, user_id, password_hash, password_salt, name, email, "
            + "DATE_FORMAT(created_at, '%Y-%m-%d') AS created_str FROM members ";

    public MemberDTO findByUserId(String userId) throws SQLException {
        String sql = SELECT_COLUMNS + "WHERE user_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public MemberDTO findByNo(int memberNo) throws SQLException {
        String sql = SELECT_COLUMNS + "WHERE member_no = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public boolean existsUserId(String userId) throws SQLException {
        return exists("SELECT 1 FROM members WHERE user_id = ?", userId);
    }

    public boolean existsEmail(String email) throws SQLException {
        return exists("SELECT 1 FROM members WHERE email = ?", email);
    }

    private boolean exists(String sql, String value) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void insert(MemberDTO m) throws SQLException {
        String sql = "INSERT INTO members (user_id, password_hash, password_salt, name, email) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, m.getUserId());
            ps.setString(2, m.getPasswordHash());
            ps.setString(3, m.getPasswordSalt());
            ps.setString(4, m.getName());
            ps.setString(5, m.getEmail());
            ps.executeUpdate();
        }
    }

    // 탈퇴: favorites, reviews 는 FK ON DELETE CASCADE 로 함께 삭제됨
    public boolean delete(int memberNo) throws SQLException {
        String sql = "DELETE FROM members WHERE member_no = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberNo);
            return ps.executeUpdate() == 1;
        }
    }

    private MemberDTO map(ResultSet rs) throws SQLException {
        MemberDTO m = new MemberDTO();
        m.setMemberNo(rs.getInt("member_no"));
        m.setUserId(rs.getString("user_id"));
        m.setPasswordHash(rs.getString("password_hash"));
        m.setPasswordSalt(rs.getString("password_salt"));
        m.setName(rs.getString("name"));
        m.setEmail(rs.getString("email"));
        m.setCreatedAt(rs.getString("created_str"));
        return m;
    }
}
