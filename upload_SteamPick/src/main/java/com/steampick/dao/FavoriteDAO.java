package com.steampick.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.steampick.dto.GameDTO;
import com.steampick.util.DBUtil;

// favorites 테이블 (PK(member_no, game_id) 로 같은 게임 중복 찜 방지)
public class FavoriteDAO {

    // 이미 찜한 게임이면 SQLIntegrityConstraintViolationException 발생
    public void insert(int memberNo, long gameId) throws SQLException {
        String sql = "INSERT INTO favorites (member_no, game_id) VALUES (?, ?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberNo);
            ps.setLong(2, gameId);
            ps.executeUpdate();
        }
    }

    public boolean delete(int memberNo, long gameId) throws SQLException {
        String sql = "DELETE FROM favorites WHERE member_no = ? AND game_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberNo);
            ps.setLong(2, gameId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean exists(int memberNo, long gameId) throws SQLException {
        String sql = "SELECT 1 FROM favorites WHERE member_no = ? AND game_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberNo);
            ps.setLong(2, gameId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // 내가 찜한 게임 목록 (최근 찜한 순)
    public List<GameDTO> listGames(int memberNo) throws SQLException {
        String sql = "SELECT g.* FROM favorites f JOIN games g ON g.game_id = f.game_id "
                + "WHERE f.member_no = ? ORDER BY f.created_at DESC, g.game_id DESC";
        List<GameDTO> list = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, memberNo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(GameDAO.map(rs));
            }
        }
        return list;
    }
}
