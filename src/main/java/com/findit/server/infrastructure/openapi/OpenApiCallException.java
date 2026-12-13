package com.findit.server.infrastructure.openapi;

/** 오픈 API 호출의 전송 실패나 해석할 수 없는 응답. 재시도할 수 있다. 메시지에 인증키가 들어가지 않는다. */
public class OpenApiCallException extends RuntimeException {

    public OpenApiCallException(String message) {
        super(message);
    }
}
