package com.steampick.controller;

import java.io.IOException;
import java.util.Map;

import com.google.gson.JsonObject;
import com.steampick.service.FavoriteService;
import com.steampick.service.ServiceException;
import com.steampick.util.JsonResponse;
import com.steampick.util.WebUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// GET    /api/favorites?budget=   내 찜 목록 + 총액 + 예산 비교
// POST   /api/favorites           찜 추가 {appId}
// DELETE /api/favorites/{appId}   찜 해제
@WebServlet("/api/favorites/*")
public class FavoriteApiServlet extends BaseApiServlet {
    private static final long serialVersionUID = 1L;
    private final FavoriteService favoriteService = new FavoriteService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handle(resp, () -> {
            int memberNo = requireLogin(req);
            if (WebUtil.pathParts(req).length != 0) throw new ServiceException(404, "요청한 주소를 찾을 수 없습니다.");
            JsonResponse.ok(resp, favoriteService.list(memberNo, req.getParameter("budget")));
        });
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handle(resp, () -> {
            int memberNo = requireLogin(req);
            if (WebUtil.pathParts(req).length != 0) throw new ServiceException(404, "요청한 주소를 찾을 수 없습니다.");
            JsonObject body = JsonResponse.readBody(req);
            long appId = parseAppId(WebUtil.jsonString(body, "appId"));
            favoriteService.add(memberNo, appId);
            JsonResponse.created(resp, Map.of("appId", appId, "favorited", true), "찜 목록에 추가했습니다.");
        });
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        handle(resp, () -> {
            int memberNo = requireLogin(req);
            String[] parts = WebUtil.pathParts(req);
            if (parts.length != 1) throw new ServiceException(404, "요청한 주소를 찾을 수 없습니다.");
            long appId = parseAppId(parts[0]);
            favoriteService.remove(memberNo, appId);
            JsonResponse.ok(resp, Map.of("appId", appId, "favorited", false), "찜을 해제했습니다.");
        });
    }
}
