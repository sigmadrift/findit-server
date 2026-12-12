package com.findit.server.application.collection;

import java.util.List;

/**
 * 출처가 돌려준 하루치 목록의 한 페이지.
 *
 * @param items      정규화된 물품. 필수 값이 빠져 정규화하지 못한 원본은 들어 있지 않다.
 * @param received   이 페이지에서 받은 원본 건수. sync_day.fetched 는 이 값의 합이다.
 * @param totalCount 출처가 알려준 그날의 전체 건수
 * @param goneIds    출처가 더는 보관하지 않는다고 알려 온 물품 ID(주인 인도, 폐기 등). 이 출처로 저장된 행이면 지운다.
 */
public record DayPage<T>(List<T> items, int received, int totalCount, List<String> goneIds) {
}
