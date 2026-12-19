package com.steampick.util;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

// 외부 API GET 호출 (연결 3초 / 응답 5초 타임아웃(느린 요청은 따로 지정), 재시도 없음)
public class HttpApiUtil {

    // 외부 API 호출 실패 (네트워크 오류, 타임아웃, 4xx/5xx 응답)
    public static class ApiException extends Exception {
        private static final long serialVersionUID = 1L;
        private final int statusCode;   // HTTP 응답 코드 (네트워크 오류면 0)

        public ApiException(String message, int statusCode) {
            super(message);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }

        public boolean isTooManyRequests() {
            return statusCode == 429;
        }
    }

    // 응답 본문 + 필요한 헤더 값
    public static class ApiResponse {
        private final int status;
        private final String body;
        private final HttpResponse<String> raw;

        ApiResponse(HttpResponse<String> raw) {
            this.raw = raw;
            this.status = raw.statusCode();
            this.body = raw.body();
        }

        public int getStatus() {
            return status;
        }

        public String getBody() {
            return body;
        }

        public String header(String name) {
            return raw.headers().firstValue(name).orElse(null);
        }
    }

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(AppConfig.getInt("http.connect-timeout", 3000)))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private HttpApiUtil() {
    }

    // 동기 호출
    public static ApiResponse get(String url) throws ApiException {
        return await(getAsync(url));
    }

    // 응답 대기 시간을 따로 지정하는 동기 호출 (응답이 느린 요청용)
    public static ApiResponse get(String url, int readTimeoutMs) throws ApiException {
        return await(getAsync(url, readTimeoutMs));
    }

    // 비동기 호출: 여러 API 를 동시에 요청할 때 사용 (결과는 await() 로 꺼낸다)
    public static CompletableFuture<ApiResponse> getAsync(String url) {
        return getAsync(url, AppConfig.getInt("http.read-timeout", 5000));
    }

    public static CompletableFuture<ApiResponse> getAsync(String url, int readTimeoutMs) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(readTimeoutMs))
                .header("User-Agent", AppConfig.get("http.user-agent", "SteamPick/1.0 (JSP student project)"))
                .header("Accept", "application/json")
                .GET()
                .build();
        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(response -> {
                    if (response.statusCode() >= 400) {
                        throw new CompletionException(
                                new ApiException("외부 API 오류 응답: " + response.statusCode(), response.statusCode()));
                    }
                    return new ApiResponse(response);
                });
    }

    // 비동기 호출 결과 기다리기 (네트워크 오류·타임아웃·4xx/5xx 는 ApiException 으로 변환)
    public static ApiResponse await(CompletableFuture<ApiResponse> call) throws ApiException {
        try {
            return call.join();
        } catch (CompletionException | CancellationException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof ApiException) throw (ApiException) cause;
            throw new ApiException("외부 API 연결 실패: " + cause.getClass().getSimpleName(), 0);
        }
    }

    // 쿼리스트링 만들기 (값은 UTF-8 URL 인코딩: "Deal Rating" -> "Deal+Rating")
    public static String query(Map<String, String> params) {
        StringJoiner sj = new StringJoiner("&");
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (e.getValue() == null) continue;
            sj.add(e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8));
        }
        return sj.toString();
    }
}
