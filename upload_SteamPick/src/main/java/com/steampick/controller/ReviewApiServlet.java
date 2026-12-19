package com.steampick.controller;

import java.io.IOException;
import java.util.Map;

import com.google.gson.JsonObject;
import com.steampick.dto.ReviewDTO;
import com.steampick.service.ReviewService;
import com.steampick.service.ServiceException;
import com.steampick.util.JsonResponse;
import com.steampick.util.WebUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// POST   /api/reviews              리뷰 작성 {appId, rating, content}
// PUT    /api/reviews/{reviewId}   리뷰 수정 (본인만) {rating, content}
// DELETE /api/reviews/{reviewId}   리뷰 삭제 (본인만)
// (리뷰 목록 조회는 GET /api/games/{appId}/reviews)
@WebServlet("/api/reviews/*")
public class ReviewApiServlet extends BaseApiServlet {
    private static final long serialVersionUID = 1L;
    private final ReviewService reviewService = new ReviewService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        JsonResponse.fail(resp, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "리뷰 목록은 /api/games/{appId}/reviews 로 조회하세요.");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handle(resp, () -> {
            int memberNo = requireLogin(req);
            if (WebUtil.pathParts(req).length != 0) throw new ServiceException(404, "요청한 주소를 찾을 수 없습니다.");
            JsonObject body = JsonResponse.readBody(req);
            if (body == null) throw new ServiceException(400, "요청 형식이 올바르지 않습니다.");
            ReviewDTO r = reviewService.create(memberNo, WebUtil.jsonLong(body, "appId"),
                    WebUtil.jsonInt(body, "rating"), WebUtil.jsonString(body, "content"));
            JsonResponse.created(resp, r, "리뷰를 등록했습니다.");
        });
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handle(resp, () -> {
            int memberNo = requireLogin(req);
            int reviewId = parseReviewId(req);
            JsonObject body = JsonResponse.readBody(req);
            if (body == null) throw new ServiceException(400, "요청 형식이 올바르지 않습니다.");
            ReviewDTO r = reviewService.update(memberNo, reviewId,
                    WebUtil.jsonInt(body, "rating"), WebUtil.jsonString(body, "content"));
            JsonResponse.ok(resp, r, "리뷰를 수정했습니다.");
        });
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handle(resp, () -> {
            int memberNo = requireLogin(req);
            int reviewId = parseReviewId(req);
            reviewService.delete(memberNo, reviewId);
            JsonResponse.ok(resp, Map.of("reviewId", reviewId), "리뷰를 삭제했습니다.");
        });
    }

    private int parseReviewId(HttpServletRequest req) throws ServiceException {
        String[] parts = WebUtil.pathParts(req);
        Integer id = parts.length == 1 ? WebUtil.parseInt(parts[0]) : null;
        if (id == null || id <= 0) throw new ServiceException(404, "리뷰를 찾을 수 없습니다.");
        return id;
    }
}
