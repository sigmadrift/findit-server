package com.findit.server.infrastructure.police.dto;

import com.findit.server.infrastructure.datagokr.DataGoKrResponse;

/** 경찰청 목록 API 정상 응답({@code <response>})의 공통 머리. */
public interface PoliceApiResponse extends DataGoKrResponse {

    int getTotalCount();
}
