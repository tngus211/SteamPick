package com.steampick.controller;

import java.io.IOException;
import java.sql.SQLException;

import com.steampick.service.ServiceException;
import com.steampick.util.JsonResponse;
import com.steampick.util.WebUtil;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// JSON API 서블릿 공통: 예외를 상태 코드 + 사용자용 문구로 바꿔서 응답
//  (예외 메시지, SQL, 스택 트레이스는 응답에 넣지 않고 서버 로그에만 남김)
public abstract class BaseApiServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @FunctionalInterface
    protected interface Action {
        void run() throws ServiceException, SQLException, IOException;
    }

    protected void handle(HttpServletResponse resp, Action action) throws IOException {
        try {
            action.run();
        } catch (ServiceException e) {
            JsonResponse.fail(resp, e.getStatus(), e.getMessage());
        } catch (SQLException e) {
            log("[DB 오류] " + e.getClass().getSimpleName() + " (SQLState " + e.getSQLState() + ")");
            JsonResponse.fail(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");
        } catch (RuntimeException e) {
            log("[서버 오류]", e);
            JsonResponse.fail(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다.");
        }
    }

    // 로그인한 회원번호, 없으면 401
    protected int requireLogin(HttpServletRequest req) throws ServiceException {
        Integer no = WebUtil.loginMemberNo(req);
        if (no == null) throw new ServiceException(HttpServletResponse.SC_UNAUTHORIZED, "로그인이 필요합니다.");
        return no;
    }

    protected long parseAppId(String s) throws ServiceException {
        Long id = WebUtil.parseLong(s);
        if (id == null || id <= 0) throw new ServiceException(400, "잘못된 게임 번호입니다.");
        return id;
    }
}
