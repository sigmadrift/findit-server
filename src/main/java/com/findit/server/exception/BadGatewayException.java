package com.findit.server.exception;

/** 바깥 서비스(로그인 제공자 등)가 응답하지 않거나 알 수 없는 응답을 줬다. 502 로 응답한다. */
public class BadGatewayException extends RuntimeException {

    public BadGatewayException(String message) {
        super(message);
    }
}
