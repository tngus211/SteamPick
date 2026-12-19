package com.steampick.controller;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.steampick.dto.GameDTO;
import com.steampick.service.BundleService;
import com.steampick.service.FavoriteService;
import com.steampick.service.GameService;
import com.steampick.service.ReviewService;
import com.steampick.service.ServiceException;
import com.steampick.util.AppConfig;
import com.steampick.util.JsonResponse;
import com.steampick.util.WebUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// GET /api/games?budget=&sort=&page=&q=&genre=   게임 목록/검색 (genre: 스팀 공식 장르)
// GET /api/games/bundle?budget=&count=    예산 맞춤 묶음 추천 (배낭 문제 DP)
// GET /api/games/{appId}                  게임 상세 (역대 최저가 판단 포함)
// GET /api/games/{appId}/reviews?page=    리뷰 목록 + 평균 평점
@WebServlet("/api/games/*")
public class GameApiServlet extends BaseApiServlet {
    private static final long serialVersionUID = 1L;

    private final GameService gameService = new GameService();
    private final ReviewService reviewService = new ReviewService();
    private final FavoriteService favoriteService = new FavoriteService();
    private final BundleService bundleService = new BundleService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handle(resp, () -> {
            String[] parts = WebUtil.pathParts(req);
            if (parts.length == 0) {
                JsonResponse.ok(resp, gameService.listDeals(req.getParameter("budget"), req.getParameter("sort"),
                        req.getParameter("page"), req.getParameter("q"), req.getParameter("genre")));
            } else if (parts.length == 1 && "bundle".equals(parts[0])) {
                JsonResponse.ok(resp, bundleService.recommend(req.getParameter("budget"), req.getParameter("count")));
            } else if (parts.length == 1) {
                detail(req, resp, parseAppId(parts[0]));
            } else if (parts.length == 2 && "reviews".equals(parts[1])) {
                long appId = parseAppId(parts[0]);
                JsonResponse.ok(resp, reviewService.listByGame(appId, req.getParameter("page"), WebUtil.loginMemberNo(req)));
            } else {
                throw new ServiceException(404, "요청한 주소를 찾을 수 없습니다.");
            }
        });
    }

    private void detail(HttpServletRequest req, HttpServletResponse resp, long appId)
            throws ServiceException, java.sql.SQLException, IOException {
        GameService.Detail d = gameService.getDetail(appId);
        GameDTO g = d.game;
        Integer loginNo = WebUtil.loginMemberNo(req);
        Object[] stats = reviewService.stats(g.getGameId());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("game", g);
        data.put("notice", d.notice);
        // dealID 는 CheapShark 가 이미 URL 인코딩해서 준 값이므로 그대로 붙인다. 없으면 구매 버튼 숨김
        boolean hasDeal = g.getDealId() != null && !g.getDealId().isBlank();
        data.put("buyUrl", hasDeal ? "https://www.cheapshark.com/redirect?dealID=" + g.getDealId() : null);
        data.put("steamUrl", "https://store.steampowered.com/app/" + g.getSteamAppId());
        data.put("exchangeRate", AppConfig.exchangeRate().intValue());
        data.put("reviewCount", stats[0]);
        data.put("avgRating", stats[1]);
        data.put("loggedIn", loginNo != null);
        data.put("favorited", loginNo != null && favoriteService.isFavorited(loginNo, g.getGameId()));
        JsonResponse.ok(resp, data);
    }
}