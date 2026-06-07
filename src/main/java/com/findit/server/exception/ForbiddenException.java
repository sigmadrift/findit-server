package com.findit.server.exception;

/** 인증은 되었으나 해당 리소스에 대한 권한이 없을 때(예: 남의 글 수정/삭제). */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
