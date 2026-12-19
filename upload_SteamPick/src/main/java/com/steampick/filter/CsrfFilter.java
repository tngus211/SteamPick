package com.steampick.filter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import com.steampick.util.JsonResponse;
import com.steampick.util.WebUtil;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// CSRF 방지
//  - 세션마다 랜덤 토큰을 만들고 JSP 의 <meta name="csrf-token">, 폼의 hidden(_csrf) 에 넣는다
//  - POST / PUT / DELETE 요청은 X-CSRF-Token 헤더(fetch) 또는 _csrf 파라미터(폼)가 일치해야 통과
public class CsrfFilter implements Filter {
    public static final String SESSION_KEY = "csrfToken";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        HttpSession session = req.getSession();
        String token = (String) session.getAttribute(SESSION_KEY);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(SESSION_KEY, token);
        }

        String method = req.getMethod();
        boolean changing = "POST".equals(method) || "PUT".equals(method)
                || "DELETE".equals(method) || "PATCH".equals(method);
        if (changing) {
            String sent = req.getHeader("X-CSRF-Token");
            if (sent == null) sent = req.getParameter("_csrf");
            if (sent == null || !MessageDigest.isEqual(
                    sent.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
                reject(req, resp);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void reject(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String msg = "보안 토큰이 만료되었습니다. 페이지를 새로고침한 뒤 다시 시도해 주세요.";
        if (req.getServletPath().startsWith("/api/")) {
            JsonResponse.fail(resp, HttpServletResponse.SC_FORBIDDEN, msg);
        } else {
            WebUtil.flash(req, "warning", msg);
            resp.sendRedirect(req.getContextPath() + "/main");
        }
    }
}
