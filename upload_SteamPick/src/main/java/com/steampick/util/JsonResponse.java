package com.steampick.util;

import java.io.IOException;
import java.io.PrintWriter;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// {success, data, message} 형식의 JSON 응답 작성 도우미
public class JsonResponse {
    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    private JsonResponse() {
    }

    public static void ok(HttpServletResponse resp, Object data) throws IOException {
        write(resp, HttpServletResponse.SC_OK, true, data, "");
    }

    public static void ok(HttpServletResponse resp, Object data, String message) throws IOException {
        write(resp, HttpServletResponse.SC_OK, true, data, message);
    }

    public static void created(HttpServletResponse resp, Object data, String message) throws IOException {
        write(resp, HttpServletResponse.SC_CREATED, true, data, message);
    }

    // 실패 응답: 예외 메시지·SQL·스택 트레이스는 절대 넣지 않고, 사용자용 문구만 넣는다
    public static void fail(HttpServletResponse resp, int status, String message) throws IOException {
        write(resp, status, false, null, message);
    }

    private static void write(HttpServletResponse resp, int status, boolean success, Object data, String message)
            throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json; charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");

        JsonObject root = new JsonObject();
        root.addProperty("success", success);
        root.add("data", GSON.toJsonTree(data));
        root.addProperty("message", message == null ? "" : message);

        PrintWriter out = resp.getWriter();
        out.write(GSON.toJson(root));
        out.flush();
    }

    // fetch 로 보낸 JSON 본문 읽기 (PUT/DELETE 는 getParameter()로 읽을 수 없음)
    // 본문이 없거나 JSON이 아니면 null
    public static JsonObject readBody(HttpServletRequest req) {
        try {
            var el = JsonParser.parseReader(req.getReader());
            return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
        } catch (IOException | JsonParseException | IllegalStateException e) {
            return null;
        }
    }

    public static Gson gson() {
        return GSON;
    }
}
