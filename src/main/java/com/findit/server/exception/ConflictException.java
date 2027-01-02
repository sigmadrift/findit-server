package com.findit.server.exception;

/** 이미 처리된 요청을 다시 보냈다(예: 같은 글을 두 번 신고). 409 로 응답한다. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
