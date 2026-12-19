package com.steampick.filter;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import com.steampick.util.WebUtil;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 로그인이 필요한 화면(/favorites, /mypage)은 로그인 페이지로 보낸 뒤 원래 화면으로 돌아오게 한다
// (JSON API 는 각 서블릿에서 401 로 응답)
public class LoginFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        if (WebUtil.loginMember(req) != null) {
            chain.doFilter(request, response);
            return;
        }
        String back = req.getContextPath() + req.getServletPath();
        if (req.getQueryString() != null) back += "?" + req.getQueryString();   // 조건(쿼리스트링)까지 유지
        // 안내 문구("로그인 후 이용할 수 있습니다.")는 로그인 화면이 redirect 값을 보고 표시
        resp.sendRedirect(req.getContextPath() + "/member/login?redirect="
                + URLEncoder.encode(back, StandardCharsets.UTF_8));
    }
}
