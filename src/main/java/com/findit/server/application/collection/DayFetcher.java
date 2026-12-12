package com.findit.server.application.collection;

import java.time.LocalDate;

/**
 * 한 출처의 한 종류 물품을 날짜·페이지 단위로 받아 오는 수집기.
 *
 * <p>실패는 예외로 알린다. 빈 목록으로 실패를 감추지 않는다. 출처가 요청을 거부했으면
 * {@link ItemSourceRejectedException}을 던진다(재시도하지 않는다).</p>
 */
@FunctionalInterface
public interface DayFetcher<T> {

    DayPage<T> fetchDay(LocalDate ymd, int page, int pageSize);
}
