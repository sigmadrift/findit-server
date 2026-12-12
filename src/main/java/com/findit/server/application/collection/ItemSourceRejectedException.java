package com.findit.server.application.collection;

/** 출처가 요청을 거부했다(키 미등록, 한도 초과 등). 같은 요청을 다시 보내도 결과가 같으므로 재시도하지 않는다. */
public class ItemSourceRejectedException extends RuntimeException {

    public ItemSourceRejectedException(String message) {
        super(message);
    }
}
