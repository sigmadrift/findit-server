package com.findit.server.domain.founditem;

/**
 * 출처의 상세 API 가 주는 습득물 정보. 출처가 주지 않은 값은 null 이다.
 *
 * @param tel          보관 기관 전화번호
 * @param orgNm        보관 기관 이름
 * @param fdPlace      습득 장소
 * @param fdHor        습득 시각(시, 0~23)
 * @param csteSteNm    보관 상태. 예: 보관중
 * @param keepOrgnSeNm 보관 구분. 예: 경리계보관
 * @param uniq         기관이 적은 안내와 특이사항
 */
public record FoundItemDetail(String tel, String orgNm, String fdPlace, String fdHor,
                              String csteSteNm, String keepOrgnSeNm, String uniq) {

    public static final FoundItemDetail NONE = new FoundItemDetail(null, null, null, null, null, null, null);
}
