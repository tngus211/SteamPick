package com.steampick.util;

import java.io.IOException;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.steampick.dto.MemberDTO;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 서블릿에서 공통으로 쓰는 기능
public class WebUtil {
    private static final String VIEW_PREFIX = "/WEB-INF/views/";
    public static final String LOGIN_MEMBER = "loginMember";

    private WebUtil() {
    }

    // forward(req, resp, "main") -> /WEB-INF/views/main.jsp
    public static void forward(HttpServletRequest req, HttpServletResponse resp, String view)
            throws ServletException, IOException {
        req.getRequestDispatcher(VIEW_PREFIX + view + ".jsp").forward(req, resp);
    }

    public static MemberDTO loginMember(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (MemberDTO) session.getAttribute(LOGIN_MEMBER);
    }

    // 로그인한 회원번호 (로그인 안 했으면 null)
    public static Integer loginMemberNo(HttpServletRequest req) {
        MemberDTO m = loginMember(req);
        return m == null ? null : m.getMemberNo();
    }

    public static String param(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    // 리다이렉트 후 한 번만 보여줄 알림 (type: success, danger, warning, info)
    public static void flash(HttpServletRequest req, String type, String message) {
        HttpSession session = req.getSession();
        session.setAttribute("flashType", type);
        session.setAttribute("flashMsg", message);
    }

    // 숫자 파싱 (실패하면 null)
    public static Long parseLong(String v) {
        if (v == null || v.isBlank()) return null;
        try {
            return Long.parseLong(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Integer parseInt(String v) {
        if (v == null || v.isBlank()) return null;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // "/123" 같은 pathInfo 를 잘라서 배열로: "/620/reviews" -> ["620", "reviews"]
    public static String[] pathParts(HttpServletRequest req) {
        String info = req.getPathInfo();
        if (info == null || info.equals("/")) return new String[0];
        return info.substring(1).split("/");
    }

    // JSON 본문의 값 꺼내기 (없거나 형식이 틀리면 null)
    public static String jsonString(JsonObject body, String key) {
        if (body == null) return null;
        JsonElement el = body.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) return null;
        return el.getAsString();
    }

    public static Long jsonLong(JsonObject body, String key) {
        return parseLong(jsonString(body, key));
    }

    public static Integer jsonInt(JsonObject body, String key) {
        return parseInt(jsonString(body, key));
    }
}
