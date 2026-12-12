package com.findit.server.infrastructure.police.dto;

/** 경찰청 목록 API 정상 응답({@code <response>})의 공통 머리. */
public interface PoliceApiResponse {

    String getResultCode();

    String getResultMsg();

    int getTotalCount();
}
