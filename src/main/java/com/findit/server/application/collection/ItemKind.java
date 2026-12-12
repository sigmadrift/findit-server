package com.findit.server.application.collection;

/** 수집하는 물품의 종류. {@code code}는 sync_day.kind 에 들어가는 값이다. */
public enum ItemKind {
    FOUND("found"),
    LOST("lost");

    private final String code;

    ItemKind(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static ItemKind fromCode(String code) {
        for (ItemKind kind : values()) {
            if (kind.code.equals(code)) {
                return kind;
            }
        }
        throw new IllegalArgumentException("알 수 없는 kind: " + code);
    }
}
