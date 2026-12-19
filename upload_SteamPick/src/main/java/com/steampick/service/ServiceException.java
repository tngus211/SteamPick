package com.steampick.service;

// 서비스 계층에서 "사용자에게 보여줄 오류"를 HTTP 상태 코드와 함께 던질 때 사용
//  400 잘못된 요청, 401 로그인 필요, 403 권한 없음, 404 없음, 409 중복, 502 외부 API 오류
public class ServiceException extends Exception {
    private static final long serialVersionUID = 1L;
    private final int status;

    public ServiceException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
