package com.steampick.service;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.steampick.dao.ReviewDAO;
import com.steampick.dto.ReviewDTO;

// 리뷰 CRUD (본인 확인, 회원당 게임별 1개, 평점 1~5, 내용 1000자)
public class ReviewService {
    public static final int PAGE_SIZE = 10;
    private static final int MAX_CONTENT = 1000;

    private final ReviewDAO reviewDAO = new ReviewDAO();
    private final GameService gameService = new GameService();

    // 게임별 리뷰 목록 + 평균 평점 (loginNo: 로그인 안 했으면 null)
    public Map<String, Object> listByGame(long appId, String pageStr, Integer loginNo) throws ServiceException, SQLException {
        int page = 0;
        if (pageStr != null && !pageStr.isBlank()) {
            try {
                page = Integer.parseInt(pageStr.trim());
            } catch (NumberFormatException e) {
                page = -1;
            }
            // 너무 큰 값은 page * PAGE_SIZE 계산이 int 범위를 넘으므로 함께 거른다
            if (page < 0 || page > 100_000) throw new ServiceException(400, "페이지 번호가 올바르지 않습니다.");
        }

        Map<String, Object> data = new LinkedHashMap<>();
        Long gameId = gameService.findGameId(appId);
        List<ReviewDTO> items = new ArrayList<>();
        int count = 0;
        BigDecimal avg = null;
        boolean hasMine = false;

        if (gameId != null) {
            Object[] stats = reviewDAO.stats(gameId);
            count = (Integer) stats[0];
            avg = (BigDecimal) stats[1];
            items = reviewDAO.listByGame(gameId, page * PAGE_SIZE, PAGE_SIZE);
            for (ReviewDTO r : items) r.setMine(loginNo != null && r.getMemberNo() == loginNo);
            hasMine = loginNo != null && reviewDAO.existsByMemberAndGame(loginNo, gameId);
        }

        data.put("items", items);
        data.put("page", page);
        data.put("totalPages", (count + PAGE_SIZE - 1) / PAGE_SIZE);
        data.put("reviewCount", count);
        data.put("avgRating", avg);
        data.put("hasMyReview", hasMine);
        return data;
    }

    public Object[] stats(Long gameId) throws SQLException {
        if (gameId == null) return new Object[] { 0, null };
        return reviewDAO.stats(gameId);
    }

    public ReviewDTO create(int memberNo, Long appId, Integer rating, String content) throws ServiceException, SQLException {
        if (appId == null || appId <= 0) throw new ServiceException(400, "잘못된 게임 번호입니다.");
        String text = validate(rating, content);
        long gameId = gameService.ensureGame(appId);
        if (reviewDAO.existsByMemberAndGame(memberNo, gameId)) {
            throw new ServiceException(409, "이미 이 게임에 리뷰를 작성했습니다. 기존 리뷰를 수정해 주세요.");
        }
        int id;
        try {
            id = reviewDAO.insert(gameId, memberNo, rating, text);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ServiceException(409, "이미 이 게임에 리뷰를 작성했습니다.");
        }
        ReviewDTO r = reviewDAO.findById(id);
        if (r != null) r.setMine(true);
        return r;
    }

    public ReviewDTO update(int memberNo, int reviewId, Integer rating, String content) throws ServiceException, SQLException {
        String text = validate(rating, content);
        checkOwner(memberNo, reviewId);
        if (!reviewDAO.update(reviewId, memberNo, rating, text)) {
            throw new ServiceException(403, "본인이 작성한 리뷰만 수정할 수 있습니다.");
        }
        ReviewDTO r = reviewDAO.findById(reviewId);
        if (r != null) r.setMine(true);
        return r;
    }

    public void delete(int memberNo, int reviewId) throws ServiceException, SQLException {
        checkOwner(memberNo, reviewId);
        if (!reviewDAO.delete(reviewId, memberNo)) {
            throw new ServiceException(403, "본인이 작성한 리뷰만 삭제할 수 있습니다.");
        }
    }

    public List<ReviewDTO> listByMember(int memberNo) throws SQLException {
        return reviewDAO.listByMember(memberNo);
    }

    // 없는 리뷰 404, 남의 리뷰 403
    private void checkOwner(int memberNo, int reviewId) throws ServiceException, SQLException {
        ReviewDTO r = reviewDAO.findById(reviewId);
        if (r == null) throw new ServiceException(404, "리뷰를 찾을 수 없습니다.");
        if (r.getMemberNo() != memberNo) throw new ServiceException(403, "본인이 작성한 리뷰만 수정·삭제할 수 있습니다.");
    }

    private String validate(Integer rating, String content) throws ServiceException {
        if (rating == null || rating < 1 || rating > 5) throw new ServiceException(400, "평점은 1~5 사이로 선택하세요.");
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) throw new ServiceException(400, "리뷰 내용을 입력하세요.");
        if (text.length() > MAX_CONTENT) throw new ServiceException(400, "리뷰 내용은 1000자 이하로 입력하세요.");
        return text;
    }
}
