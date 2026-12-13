package com.findit.server.infrastructure.gyeonggi;

import java.util.List;
import java.util.Map;

/**
 * 경기데이터드림 응답 한 페이지.
 *
 * @param totalCount 요청 조건에 맞는 전체 행 수(list_total_count)
 * @param rows       {@code <row>}마다 필드 이름과 값. 서비스마다 필드가 다르다.
 */
public record GyeonggiPage(int totalCount, List<Map<String, String>> rows) {
}
