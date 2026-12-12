package com.findit.server.infrastructure.datagokr;

/** 공공데이터포털 정상 응답({@code <response><header>})의 결과 코드. 00 이 정상이다. */
public interface DataGoKrResponse {

    String getResultCode();

    String getResultMsg();
}
