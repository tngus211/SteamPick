package com.steampick.controller;

import java.io.IOException;
import java.sql.SQLException;

import com.steampick.dto.MemberDTO;
import com.steampick.service.ReviewService;
import com.steampick.util.WebUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// JSP 화면 이동 (/main, /bundle, /game, /favorites, /mypage)
//  - 목록·상세·찜 데이터는 화면에서 fetch 로 /api/* 를 호출해 채운다
//  - /favorites, /mypage 는 LoginFilter 가 로그인 여부를 먼저 확인
@WebServlet({"/main", "/bundle", "/game", "/favorites", "/mypage"})
public class PageServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final ReviewService reviewService = new ReviewService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        switch (req.getServletPath()) {
            case "/main" -> WebUtil.forward(req, resp, "main");
            case "/bundle" -> WebUtil.forward(req, resp, "bundle");
            case "/game" -> {
                Long appId = WebUtil.parseLong(req.getParameter("appId"));
                if (appId == null || appId <= 0) {
                    WebUtil.flash(req, "warning", "잘못된 게임 주소입니다.");
                    resp.sendRedirect(req.getContextPath() + "/main");
                    return;
                }
                req.setAttribute("appId", appId);
                WebUtil.forward(req, resp, "game_detail");
            }
            case "/favorites" -> WebUtil.forward(req, resp, "favorites");
            case "/mypage" -> {
                MemberDTO m = WebUtil.loginMember(req);
                try {
                    req.setAttribute("myReviews", reviewService.listByMember(m.getMemberNo()));
                } catch (SQLException e) {
                    log("[DB 오류] 마이페이지 리뷰 조회 실패 (SQLState " + e.getSQLState() + ")");
                    req.setAttribute("loadError", "리뷰 목록을 불러오지 못했습니다.");
                }
                WebUtil.forward(req, resp, "mypage");
            }
            default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
