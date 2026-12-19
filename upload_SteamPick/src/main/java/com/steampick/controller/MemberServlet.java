package com.steampick.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

import com.steampick.dto.MemberDTO;
import com.steampick.service.MemberService;
import com.steampick.util.WebUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// /member/login, /member/signup : GET 화면 / POST 처리
// /member/logout, /member/withdraw : POST (GET 으로 데이터 변경 금지)
@WebServlet("/member/*")
public class MemberServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final MemberService memberService = new MemberService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String action = action(req);
        if (("login".equals(action) || "signup".equals(action)) && WebUtil.loginMember(req) != null) {
            resp.sendRedirect(req.getContextPath() + "/main");   // 이미 로그인 상태
            return;
        }
        switch (action) {
            case "login" -> {
                req.setAttribute("redirect", WebUtil.param(req, "redirect"));
                WebUtil.forward(req, resp, "login");
            }
            case "signup" -> {
                req.setAttribute("redirect", WebUtil.param(req, "redirect"));
                WebUtil.forward(req, resp, "signup");
            }
            // 로그아웃·탈퇴는 POST 로만 처리. 주소창으로 들어오면 메인으로
            case "logout", "withdraw" -> resp.sendRedirect(req.getContextPath() + "/main");
            default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (action(req)) {
                case "login" -> login(req, resp);
                case "signup" -> signup(req, resp);
                case "logout" -> logout(req, resp);
                case "withdraw" -> withdraw(req, resp);
                default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (SQLException e) {
            log("[DB 오류] 회원 처리 실패 (SQLState " + e.getSQLState() + ")");
            throw new ServletException("회원 처리 중 오류가 발생했습니다.");
        }
    }

    private String action(HttpServletRequest req) {
        String info = req.getPathInfo();
        return info == null ? "" : info.replaceFirst("^/", "");
    }

    private void login(HttpServletRequest req, HttpServletResponse resp) throws SQLException, ServletException, IOException {
        String userId = WebUtil.param(req, "userId");
        String password = req.getParameter("password");
        String redirect = WebUtil.param(req, "redirect");

        MemberService.LoginResult result = memberService.login(userId, password);
        if (!result.ok()) {
            if (result.error() == MemberService.LoginError.NOT_MEMBER) {
                // 가입되지 않은 아이디 → 회원가입 먼저 안내 (화면에 회원가입 버튼 표시)
                req.setAttribute("error", "등록되지 않은 아이디입니다. 회원가입 후 이용해 주세요.");
                req.setAttribute("notMember", true);
            } else {
                req.setAttribute("error", "비밀번호가 일치하지 않습니다. 다시 확인해 주세요.");
            }
            req.setAttribute("userId", userId);
            req.setAttribute("redirect", redirect);
            WebUtil.forward(req, resp, "login");
            return;
        }
        MemberDTO m = result.member();

        // 세션 고정 방지: 로그인 성공 직후 세션 ID 재발급 (CSRF 토큰 등 속성은 유지됨)
        req.getSession();
        req.changeSessionId();
        req.getSession().setAttribute(WebUtil.LOGIN_MEMBER, m);
        WebUtil.flash(req, "success", m.getName() + "님 환영합니다.");

        // 우리 사이트 내부 주소로만 이동 (외부 사이트로의 오픈 리다이렉트 방지)
        String ctx = req.getContextPath();
        if (!redirect.startsWith(ctx + "/") || redirect.startsWith("//") || redirect.contains("\\")
                || redirect.contains("\r") || redirect.contains("\n")) {
            redirect = ctx + "/main";
        }
        resp.sendRedirect(redirect);
    }

    private void signup(HttpServletRequest req, HttpServletResponse resp) throws SQLException, ServletException, IOException {
        String userId = WebUtil.param(req, "userId");
        String password = req.getParameter("password");
        String password2 = req.getParameter("password2");
        String name = WebUtil.param(req, "name");
        String email = WebUtil.param(req, "email");

        String error = memberService.signup(userId, password, password2, name, email);
        if (error != null) {
            req.setAttribute("error", error);
            req.setAttribute("userId", userId);
            req.setAttribute("redirect", WebUtil.param(req, "redirect"));
            req.setAttribute("name", name);
            req.setAttribute("email", email);
            WebUtil.forward(req, resp, "signup");
            return;
        }
        WebUtil.flash(req, "success", "회원가입이 완료되었습니다. 로그인해 주세요.");
        // 로그인이 필요해서 가입하러 온 경우, 로그인 후 원래 보던 화면으로 돌아가도록 주소 유지
        String redirect = WebUtil.param(req, "redirect");
        resp.sendRedirect(req.getContextPath() + "/member/login"
                + (redirect.isEmpty() ? "" : "?redirect=" + URLEncoder.encode(redirect, StandardCharsets.UTF_8)));
    }

    private void logout(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session != null) session.invalidate();
        resp.sendRedirect(req.getContextPath() + "/main");
    }

    private void withdraw(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        MemberDTO login = WebUtil.loginMember(req);
        if (login == null) {
            resp.sendRedirect(req.getContextPath() + "/member/login");
            return;
        }
        if (!"on".equals(req.getParameter("agree"))) {
            WebUtil.flash(req, "warning", "탈퇴 안내에 동의해 주세요.");
            resp.sendRedirect(req.getContextPath() + "/mypage");
            return;
        }
        if (!memberService.withdraw(login.getMemberNo(), req.getParameter("password"))) {
            WebUtil.flash(req, "danger", "비밀번호가 일치하지 않습니다.");
            resp.sendRedirect(req.getContextPath() + "/mypage");
            return;
        }
        req.getSession().invalidate();
        WebUtil.flash(req, "info", "회원 탈퇴가 완료되었습니다. 이용해 주셔서 감사합니다.");   // 새 세션에 안내 저장
        resp.sendRedirect(req.getContextPath() + "/main");
    }
}
