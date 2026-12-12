package com.findit.server.application.collection;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 출처·종류·날짜 하나의 마지막 수집 결과(sync_day 한 행).
 *
 * @param totalCount 출처가 알려준 전체 건수. 첫 페이지도 받지 못했으면 null.
 */
public record SyncDay(String source, ItemKind kind, LocalDate ymd, Integer totalCount, int fetched,
                      Status status, Instant finishedAt) {

    public enum Status {
        DONE("done"),
        FAILED("failed");

        private final String code;

        Status(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }

        public static Status fromCode(String code) {
            return DONE.code.equals(code) ? DONE : FAILED;
        }
    }
}
