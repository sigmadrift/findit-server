# 유실물 데이터 출처 조사표

조사일은 2026-12-12다. PR 13의 "먼저 할 일"에 해당하는 문서다. 조사는 웹 검색과 공개 페이지 열람으로만 했다. API를 호출하지 않았고, 로그인과 활용 신청도 하지 않았다.

각 사실 뒤에 확인 수준을 붙인다.

- `[직접]`는 해당 페이지를 직접 열어 확인한 사실이다.
- `[검색]`은 검색 결과 요약에서만 본 사실이다.
- `[추정]`은 다른 사실에서 미루어 본 판단이다.

공공데이터포털 상세 페이지는 한국어판과 영문판(`/en/data/...`)의 표시 항목이 다르다. 일일 트래픽, 승인 방식, 오퍼레이션 ID는 영문판에서만 보였다. 표의 해당 값은 영문판에서 읽었다.

## 요약

PR 13의 받는 기준 네 가지를 통과하거나 통과할 가능성이 있는 출처는 다음과 같다. 우선순위 순이다.

1. 경찰청 포털기관 습득물 API(`LosPtfundInfoInqireService`, 15057670). PR 12에서 수집한다. 지하철, 공항, 쇼핑몰, 놀이공원이 경찰민원24(구 LOST112)에 올린 습득물이다. 자동 승인이고 실시간이다 `[직접]`. 개발계정 트래픽은 10,000이다 `[직접]`. PRODUCTION_PLAN의 "일 1,000,000건"과 다르다.
2. 서울시 대중교통 습득물 정보(`lostArticleInfo`, 서울 열린데이터광장 OA-15490). 서울 시내·마을버스와 택시 습득물이다. 서울시는 지하철·철도 습득물만 LOST112에서 찾으라고 안내한다 `[검색]`. 따라서 경찰청 데이터와 겹치는 부분이 작을 것이다 `[추정]`. 오픈 API가 있고 갱신 주기는 일간이다 `[직접]`.
3. 한국산업인력공단 자격시험중 분실물 정보(15088955). 시험장에서 습득한 물건이다. 오픈 API이고 실시간이다 `[직접]`. 건수가 적을 것이다 `[추정]`. 운영계정은 심의 승인이다 `[직접]`.

다음 출처는 보류한다. 오픈 API와 실시간 갱신은 있지만, 같은 물건이 경찰민원24 포털기관 데이터에도 있을 가능성이 높다 `[추정]`. 공통 원본 ID가 없으면 PR 13의 네 번째 기준을 통과하지 못한다.

- 대구교통공사 대구도시철도 실시간 유실물 현황(15038880). 엔드포인트가 상세 페이지에 없다 `[직접]`.
- 대전교통공사 유실물정보 조회 서비스(15158791). 응답 필드가 상세 페이지에 없다 `[직접]`. PRODUCTION_PLAN에 적힌 15158632는 분실증명서 발급 기록 API다 `[직접]`. 유실물 목록 API는 15158791이다.
- 한국체육산업개발 올림픽공원·미사경정공원 유실물 정보(15038496). 2025년 6월 기준 384건이다 `[직접]`. 엔드포인트가 상세 페이지에 없다 `[직접]`.

보류 출처는 PR 12가 끝난 뒤 판단한다. 포털기관 API 하루치에서 해당 기관 건수를 세고, 같은 날 기관 API 건수와 비교한다. 품명, 습득일, 역명이 거의 모두 겹치면 제외한다.

인천국제공항공사, 한국공항공사, 코레일, SR, 서울교통공사, 부산교통공사는 자체 오픈 API를 찾지 못했다. 이 기관들은 습득물을 LOST112(현 경찰민원24)에 등록한다고 안내한다 `[검색]`. 인천공항 유실물 안내 페이지는 습득물 조회를 경찰민원24로 연결한다 `[직접]`. 이 기관들은 포털기관 API로 받는다 `[추정]`.

LOST112는 경찰민원24(`minwon24.police.go.kr`)로 통합됐다. 경찰민원24는 2026-01-26에 정식 서비스를 시작했고 유실물 검색 메뉴가 있다 `[직접]`. 공공데이터포털의 경찰청 API 세 개는 2026-12-06에도 연계데이터 목록에 갱신일이 찍혀 있다 `[직접]`. API 자체가 통합 뒤에도 동작하는지는 호출로 확인하지 않았다.

## 서울 API 실측 (2026-12-12)

인증키로 `lostArticleInfo`를 직접 호출했다. 호출 수는 약 20회다.

- 전체 건수는 284,700건이다. 2020년 등록분부터 있다.
- 호출 한 번의 최대 행 수는 1,000건이다. 1,001건을 요청하면 `ERROR-336`이 온다.
- 필터 없는 목록은 최신순이 아니고 끝도 최신이 아니다. 마지막 행의 등록일이 2026-07-02였다. 등록일 필터(`.../lostArticleInfo/1/1000/%20/2026-12-10`)는 2026-12-10분 27건을 준다. 수집은 날짜 필터로 한다.
- 최근 14일(11-28부터 12-11) 등록은 45건이다. 하루 0건에서 27건이다. 이 가운데 40건이 이미 `수령` 상태이고 `보관`은 5건이다.
- 판정은 수집 권장을 유지하되 기대치를 낮춘다. 검색에는 `보관` 상태만 노출한다. 하루 호출은 날짜당 1회면 된다.

## 경찰청 API 상세

세 API 모두 `https://apis.data.go.kr/1320000/` 아래에 있다. 응답은 XML이고 무료다. 갱신 주기는 실시간, 이용허락범위는 "이용허락범위 제한 없음"이다 `[직접]`.

| 항목 | 습득물(경찰관서) 15058696 | 분실물 15000799 | 포털기관 습득물 15057670 |
|---|---|---|---|
| 서비스 | `LosfundInfoInqireService` | `LostGoodsInfoInqireService` | `LosPtfundInfoInqireService` |
| 오퍼레이션 | `getLosfundInfoAccToClAreaPd`, `getLosfundInfoAccTpNmCstdyPlace`, `getLosfundDetailInfo`, `getLosfundInfoAccToLc` `[직접]` | `getLostGoodsInfoAccToClAreaPd`, `getLostGoodsInfoAccTpNmCstdyPlace`, `getLostGoodsDetailInfo` `[직접]` | `getPtLosfundInfoAccToClAreaPd` `[직접]`. 나머지 세 개는 `getPtLosfundInfoAccTpNmCstdyPlace`, `getPtLosfundDetailInfo`, `getPtLosfundInfoAccToLc`일 것이다 `[추정]` |
| 기능 | 분류·지역·기간별, 명칭·보관장소별, 상세, 위치기반 `[직접]` | 분류·지역·기간별, 명칭·장소별, 상세 `[직접]` | 경찰관서 API와 같은 네 기능 `[직접]` |
| 목록 요청 변수 | `PRDT_CL_CD_01`, `PRDT_CL_CD_02`, `FD_COL_CD`, `START_YMD`, `END_YMD`, `N_FD_LCT_CD`, `pageNo`, `numOfRows` `[직접]` | `PRDT_CL_CD_01`, `PRDT_CL_CD_02`, `LST_LCT_CD`, `START_YMD`, `END_YMD`, `pageNo`, `numOfRows` `[직접]` | `PRDT_CL_CD_01`, `PRDT_CL_CD_02`, `CLR_CD`, `START_YMD`, `END_YMD`, `N_FD_LCT_CD`, `pageNo`, `numOfRows` `[직접]` |
| `START_YMD`·`END_YMD` 기준 | 명세의 항목명은 "습득일자"다 `[직접]` | 명세 설명은 "분실물 등록날짜"다 `[직접]` | 명세의 항목명은 "습득일자"다 `[직접]` |
| 목록 응답 필드 | `atcId`, `fdSn`, `clrNm`, `depPlace`, `fdFilePathImg`, `fdPrdtNm`, `fdSbjt`, `fdYmd`, `prdtClNm`, `rnum` `[직접]` | `atcId`, `lstPlace`, `lstPrdtNm`, `lstSbjt`, `lstYmd`, `prdtClNm`, `rnum` `[직접]` | 경찰관서 API와 같다. `resultMsg`를 쓴다 `[직접]` |
| 상세 요청 변수 | `ATC_ID`, `FD_SN` 필수 `[직접]` | `ATC_ID` 필수 `[직접]` | `ATC_ID`, `FD_SN` `[직접]` |
| 상세 응답 필드 | `fdHor`, `fdPlace`, `csteSteNm`, `fndKeepOrgnSeNm`, `orgId`, `orgNm`, `tel`, `uniq`, `depPlace` 등 `[직접]` | `lstHor`, `lstPlace`, `lstSteNm`, `uniq`, `lstLctNm`, `orgId`, `orgNm`, `tel`, `lstPlaceSeNm`, `lstFilePathImg` 등. 보관장소 필드는 없다 `[직접]` | 경찰관서 API와 같은 필드다 `[직접]` |
| 위치기반 요청 | `PRDT_NM`, `ADDR` `[직접]` | 없음 | `PRDT_NM`, `ADDR` `[직접]` |
| 개발계정 트래픽 | 100,000 `[직접]` | 100,000 `[직접]` | 10,000 `[직접]` |
| 운영계정 트래픽 | 활용사례 등록 시 증액 신청 `[직접]` | 같음 `[직접]` | 같음 `[직접]` |
| 승인 방식 | 개발 심의, 운영 자동 `[직접]` | 개발 심의, 운영 자동 `[직접]` | 개발 자동, 운영 자동 `[직접]` |

트래픽 값은 영문판 페이지가 "Development account: 10,000"처럼 단위 없이 적는다. 오류 코드 표가 "일일 호출 허용량"을 말하므로 일일 한도로 본다 `[추정]`.

`tel`, `fdPlace`, `orgNm`은 상세 오퍼레이션에서만 나온다 `[직접]`. 목록만 수집하면 연락처와 습득 장소가 없다.

포털기관 API에 포함되는 기관의 전체 목록은 상세 페이지에 없다. 페이지는 "지하철, 공항, 쇼핑몰, 놀이공원 등"이라고만 쓴다 `[직접]`. 응답의 `fndKeepOrgnSeNm`, `orgNm`으로 기관을 셀 수 있다 `[추정]`.

경찰청 핸드폰 찾기 정보 조회 서비스(15000442, `SearchMoblphonInfoInqireService`)도 있다 `[직접]`. 응답이 `atcId`, `fdSn`을 쓰므로 습득물 API의 휴대폰 부분집합일 것이다 `[추정]`.

## 조사표

판정은 세 가지다. "수집 권장"은 PR 13의 네 기준을 통과한다. "보류"는 기준 하나 이상이 확인되지 않았다. "제외"는 기준 하나 이상을 확실히 통과하지 못한다.

### 오픈 API

| 기관 | 데이터 이름 | 주소 | 형태 | 갱신 | 인증 | 일일 한도 | 이용 조건 | LOST112 중복 | 판정 |
|---|---|---|---|---|---|---|---|---|---|
| 경찰청 | 포털기관 습득물정보 조회 서비스 | https://www.data.go.kr/data/15057670/openapi.do, `https://apis.data.go.kr/1320000/LosPtfundInfoInqireService` `[직접]` | 오픈 API, XML `[직접]` | 실시간 `[직접]` | 서비스 키, 활용 신청, 자동 승인 `[직접]` | 개발 10,000 `[직접]` | 제한 없음 `[직접]` | 이 출처가 LOST112 포털기관 데이터 자체다. 경찰관서 API와 `atcId` 중복 여부는 미확인 | 수집 권장. PR 12 대상이다 |
| 서울특별시 버스정책과 | 서울시 대중교통 습득물 정보 OA-15490 | https://data.seoul.go.kr/dataList/OA-15490/S/1/datasetView.do, `http://openapi.seoul.go.kr:8088/{KEY}/xml/lostArticleInfo/{START}/{END}/` `[직접]` | 오픈 API. xml, json 지원 `[직접]` | 일간 `[직접]` | 열린데이터광장 인증키 발급 필요 `[직접]`. 승인 방식은 미확인 | 미확인 | 페이지는 "제한 없음"으로 표기 `[직접]`. 검색 요약은 공공누리 1유형(출처표시)으로 전함 `[검색]` | 낮음. 버스·택시 습득물은 서울시 통합분실물센터에 올라가고, 지하철·철도만 LOST112로 안내한다 `[검색]`. 경찰서로 넘어간 뒤 경찰관서 API에 다시 나올 수 있다 `[추정]`. 공통 ID는 없다 `[추정]` | 수집 권장. 요청 변수는 `LOST_MNG_NO`, `REG_YMD`, 응답은 `LOST_MNG_NO`, `LOST_STTS`, `REG_YMD`, `RCV_YMD`, `LGS_DTL_CN`, `CSTD_PLC`, `LOST_NM`, `LOST_KND`, `RCPL` 등이다 `[직접]` |
| 한국산업인력공단 | 자격시험중 분실물 정보 | https://www.data.go.kr/data/15088955/openapi.do, `http://openapi.q-net.or.kr/api/service/rest/InquiryExamLossSVC/getList` `[직접]` | 오픈 API, XML `[직접]` | 실시간 `[직접]` | 서비스 키, 개발 자동, 운영 심의 `[직접]` | 개발 10,000 `[직접]` | 제한 없음 `[직접]` | 낮음 `[추정]` | 수집 권장, 우선순위 낮음. `brchCd` 지사코드가 필수라 지사별로 호출해야 한다 `[직접]` |
| 대구교통공사 | 대구도시철도 실시간 유실물 현황 | https://www.data.go.kr/data/15038880/openapi.do. 제공형태 LINK, 엔드포인트 미표시 `[직접]` | 오픈 API, XML `[직접]` | 실시간 `[직접]` | 개발·운영 자동 승인 `[직접]` | "제공기관 정책에 따름" `[직접]` | 제한 없음 `[직접]` | 높음 `[추정]`. 공통 ID 여부 미확인 | 보류. 엔드포인트와 응답 필드를 확인한 뒤 포털기관 데이터와 비교한다 |
| 대전교통공사 | 유실물정보 조회 서비스 | https://www.data.go.kr/data/15158791/openapi.do, `https://apis.data.go.kr/B554695/LostSVC/getLostList` `[직접]` | 오픈 API, XML `[직접]` | 실시간 `[직접]` | 서비스 키, 개발·운영 자동 승인 `[직접]` | 개발 1,000 `[직접]` | 제한 없음 `[직접]` | 높음 `[추정]` | 보류. 요청은 `sDate`, `eDate` 필수다. 응답 필드가 명세에 없다 `[직접]` |
| 한국체육산업개발 | 올림픽공원 및 미사경정공원 유실물 정보 | https://www.data.go.kr/data/15038496/openapi.do. 제공형태 LINK, 엔드포인트 미표시 `[직접]` | 오픈 API, XML `[직접]` | 실시간 `[직접]` | 개발·운영 자동 승인 `[직접]` | "제공기관 정책에 따름" `[직접]` | 제한 없음 `[직접]` | 미확인 | 보류. 2025년 6월 기준 384건으로 작다 `[직접]` |
| 경찰청 | 핸드폰 찾기 정보 조회 서비스 | https://www.data.go.kr/data/15000442/openapi.do, `https://apis.data.go.kr/1320000/SearchMoblphonInfoInqireService` `[직접]` | 오픈 API, XML `[직접]` | 실시간 `[직접]` | 서비스 키 | 미확인 | 제한 없음 `[직접]` | 경찰관서 습득물 API의 부분집합일 것이다 `[추정]` | 제외. 이미 받는 데이터와 같다 `[추정]` |
| 대전교통공사 | 분실증명서정보 조회 서비스 | https://www.data.go.kr/data/15158632/openapi.do, `https://apis.data.go.kr/B554695/LossCertificateSVC` `[직접]` | 오픈 API | 실시간 `[직접]` | 서비스 키 | 미확인 | 제한 없음 `[직접]` | 해당 없음 | 제외. 물건 목록이 아니라 증명서 발급 기록이다 `[직접]` |
| 국가철도공단 | 역사별 유실물센터 정보 | https://www.data.go.kr/data/15041684/openapi.do `[직접]` | 오픈 API, XML·JSON `[직접]` | 실시간 `[직접]` | 서비스 키 | 미확인 | 제한 없음 `[직접]` | 해당 없음 | 제외. 물건이 아니라 센터 위치와 전화번호다 `[직접]` |
| 서울교통공사 | 역별 주소 및 전화번호 정보 | https://www.data.go.kr/data/15057008/openapi.do `[직접]` 검색 목록만 | 오픈 API | 미확인 | 서비스 키 | 미확인 | 미확인 | 해당 없음 | 제외. 물건 데이터가 아니다 `[추정]` |

### 파일 데이터

PR 13의 두 번째 기준은 하루 한 번 이상 갱신이다. 아래 파일은 모두 이 기준에 미달한다.

| 기관 | 데이터 이름 | 상세 페이지 | 내용 | 갱신 | 이용 조건 | 판정 |
|---|---|---|---|---|---|---|
| 서울특별시 | 서울특별시 대중교통 분실물 정보 | https://www.data.go.kr/data/3045279/fileData.do | 개별 물건 `[직접]` | 수시 `[직접]` | 공공누리 1유형 `[직접]` | 제외. 같은 데이터를 OA-15490 API로 받는다 |
| 광주교통공사 | 유실물 처리현황 | https://www.data.go.kr/data/15046042/fileData.do | 개별 물건, 2013년 11월부터. 습득자성명 열이 있다 `[직접]` | 월간 `[직접]` | 제한 없음 `[직접]` | 제외. 월간 갱신이다 |
| 대구교통공사 | 유실물 처리 현황 | https://www.data.go.kr/data/15002512/fileData.do | 연도별 통계 `[직접]` | 반기 `[직접]` | 제한 없음 `[직접]` | 제외. 통계다 |
| 인천교통공사 | 지하철 유실물 처리현황 | https://www.data.go.kr/data/3073529/fileData.do | 월별 처리 건수 통계 `[직접]` | 연간 `[직접]` | 제한 없음 `[직접]` | 제외. 통계다 |
| 국가철도공단 | 코레일 유실물센터 | https://www.data.go.kr/data/15041307/fileData.do | 센터 위치와 전화번호 `[직접]` | 연간 `[직접]` | 제한 없음 `[직접]` | 제외. 물건 데이터가 아니다 |
| (주)강원랜드 | 리조트 분실물 관리 현황 | https://www.data.go.kr/data/15105389/fileData.do | 개별 물건 `[직접]` | 연간 `[직접]` | 제한 없음 `[직접]` | 제외. 연간 갱신이다 |
| 그랜드코리아레저(주) | 강남코엑스점 습득물 관리 현황 | https://www.data.go.kr/data/15131821/fileData.do | 개별 물건 `[직접]` | 연간 `[직접]` | 제한 없음 `[직접]` | 제외. 연간 갱신이다 |
| 그랜드코리아레저(주) | 부산롯데점 습득물 관리 현황 | https://www.data.go.kr/data/15134486/fileData.do | 강남코엑스점과 같은 형식일 것이다 `[추정]` | 미확인 | 미확인 | 제외. 강남코엑스점과 같은 이유다 `[추정]` |
| 경찰청 | 습득물 처리 현황 | https://www.data.go.kr/data/3072709/fileData.do | 연도별 처리 통계 `[직접]` | 연간 `[직접]` | 제한 없음 `[직접]` | 제외. 통계다 |
| 경찰청 | 가방·의류·스포츠용품·유가증권·귀금속 분실물 신고 합성데이터 | 15162012, 15162048, 15162044, 15162046, 15162040 | 제목상 합성데이터다 `[직접]` 목록만 | 미확인 | 미확인 | 제외. 실제 물건이 아니다 |
| 한국도로교통공단 | 교통정보 분실물통계 | https://www.data.go.kr/data/15087996/fileData.do | 제목상 통계다 `[직접]` 목록만 | 미확인 | 미확인 | 제외. 통계다 `[추정]` |
| 경기도 가평군 | 도서관 분실물정보 | https://www.data.go.kr/data/15129993/fileData.do | 미확인 | 미확인 | 미확인 | 제외. 파일 데이터이고 규모가 작다 `[추정]` |
| 근로복지공단 | 인재개발원 분실물 현황 | https://www.data.go.kr/data/15173456/fileData.do | 미확인 | 미확인 | 미확인 | 제외. 같은 이유다 `[추정]` |
| 광주광역시도시공사 | 빛고을CC 분실물 및 이용객현황 | https://www.data.go.kr/data/15062778/fileData.do | 제목상 통계다 `[직접]` 목록만 | 미확인 | 미확인 | 제외 |
| 서울특별시 | 대중교통 분실물 자치구별 회사정보 OA-15491 | https://data.seoul.go.kr/dataList/OA-15491/S/1/datasetView.do | 습득물을 보관하는 택시·버스 회사 목록 `[직접]` | 수시 `[직접]` | 제한 없음 `[직접]` | 제외. 물건 데이터가 아니다. OA-15490의 `RCPL`을 회사 연락처로 풀 때 쓸 수 있다 `[추정]` |

검색어별 공공데이터포털 결과 수는 다음과 같다 `[직접]`. "유실물" 25건(파일 14, 오픈 API 4, 연계 7), "분실물" 42건(파일 27, 오픈 API 11, 연계 4), "습득물" 13건(파일 7, 오픈 API 3, 연계 3). "분실"로 찾은 오픈 API 10건도 확인했다. 표에 없는 결과는 제목상 유실물 데이터가 아니다. 예를 들면 버스 시간표, 택시업체 현황, 안내방송문안이다.

### 화면만 있는 출처

공식 API가 없다. 수집하지 않는다. 모두 "화면 수집 필요"다.

| 기관 | 화면 | 비고 |
|---|---|---|
| 경찰청 | 경찰민원24 습득물 조회, https://minwon24.police.go.kr | LOST112의 후신이다 `[직접]`. 같은 데이터를 오픈 API로 받는다 |
| 서울특별시 | 대중교통 통합분실물센터, https://news.seoul.go.kr/traffic/find | 같은 데이터를 OA-15490 API로 받는다 `[직접]` |
| 대구교통공사 | 홈페이지 습득물 게시, https://www.dtro.or.kr | 2024년 기사에서 사진과 함께 게시한다고 전함 `[검색]`. 오픈 API 15038880이 있다 |
| 인천국제공항공사 | https://www.airport.kr/ap_ko/1016/subview.do | 자체 목록 없이 경찰민원24로 연결한다 `[직접]` |
| SR | https://etk.srail.kr/cms/archive.do?pageId=TK0404010000 | LOST112 조회를 먼저 안내한다 `[검색]` |
| 항공사 | 제주항공 기내 유실물 조회, https://www.jejuair.net/ko/customerService/cabinLost/cabinLost.do | 최근 1개월 기내 습득물만 보여 준다 `[검색]`. 다른 항공사는 조사하지 않았다 |
| 한국정보통신진흥협회 | 휴대폰찾기콜센터, http://www.handphone.or.kr/ph1_search_mic.php | 서울시 분실물센터가 휴대폰 분실 시 연결한다 `[직접]` |

부산교통공사, 한국공항공사, 코레일, 한국도로공사 휴게소, 우체국, 대학의 자체 유실물 목록 화면은 찾지 못했다. 부산교통공사 습득물 기사는 온라인 조회 수단으로 LOST112만 든다 `[직접]`.

## 인접 영역

| 기관 | 데이터 이름 | 주소 | 형태 | 갱신 | 인증·한도 | 이용 조건 | 판정 |
|---|---|---|---|---|---|---|---|
| 농림축산검역본부 | 국가동물보호정보시스템 구조동물 조회 서비스 | https://www.data.go.kr/data/15098931/openapi.do, `https://apis.data.go.kr/1543061/abandonmentPublicService_v2` `[직접]` | 오픈 API, 오퍼레이션 `abandonmentPublic_v2`, `sido_v2`, `sigungu_v2`, `shelter_v2`, `kind_v2` `[직접]` | 실시간 `[직접]` | 개발·운영 자동 승인, 개발 10,000 `[직접]` | 제한 없음 `[직접]` | 보류. 물건 검색과 별도 기능이다. 제품 범위를 정한 뒤 판단한다 |
| 농림축산검역본부 | 분실동물 조회 서비스 | https://www.data.go.kr/data/15141910/openapi.do, `https://apis.data.go.kr/1543061/lossInfoService` `[직접]` | 오픈 API, 오퍼레이션 `lossInfo`, `lossInfoSido`, `lossInfoSigungu`, `lossInfoKind` `[직접]` | 실시간 `[직접]` | 개발·운영 자동 승인, 개발 10,000 `[직접]` | 제한 없음 `[직접]` | 보류. 구조동물과 짝을 이룬다 |
| 대전광역시 | 유기동물 공고 현황 | https://www.data.go.kr/data/15016646/openapi.do `[직접]` 검색 목록만 | 오픈 API | 미확인 | 미확인 | 미확인 | 제외. 구조동물 API의 지역 부분집합일 것이다 `[추정]` |
| 부산광역시 | 119 구조 반려동물 정보 | https://www.data.go.kr/data/15034086/openapi.do `[직접]` 검색 목록만 | 오픈 API | 미확인 | 미확인 | 미확인 | 보류. 구조동물 API와 겹치는지 미확인 |
| 농림축산검역본부 | 동물보호관리시스템 화면, https://www.animal.go.kr | 화면 | | | | | 화면 수집 필요. 위 API로 받는다 |

## 운영자가 해 줘야 하는 일

1. 공공데이터포털에 로그인한다. https://www.data.go.kr/data/15057670/openapi.do 에서 **활용신청**을 누른다. 자동 승인이다. PR 12의 선행 작업이다.
2. 공공데이터포털 **마이페이지 > 개발계정**에서 기존 두 API와 포털기관 API의 일일 트래픽을 읽어 PRODUCTION_PLAN에 적는다. 영문 상세 페이지는 습득물·분실물 100,000, 포털기관 10,000으로 보인다.
3. 포털기관 API 트래픽이 10,000이면 활용사례를 등록하고 운영계정 증액을 신청한다. 같은 마이페이지에서 한다.
4. 서울 열린데이터광장(https://data.seoul.go.kr)에 가입하고 일반 인증키를 발급받는다. **인증키 신청** 메뉴에서 한다. 키는 OA-15490 `lostArticleInfo`에 쓴다.
5. OA-15490 상세 페이지 하단에서 공공누리 유형을 확인한다. 페이지 표기("제한 없음")와 검색 요약(1유형)이 다르다. 1유형이면 출처 표시 문구를 화면에 넣어야 한다.
6. 공공데이터포털에서 한국산업인력공단 15088955를 활용 신청한다. 운영계정은 심의다. 지사코드(`brchCd`) 목록을 명세 첨부 문서에서 찾는다.
7. 보류 출처를 판정하려면 대구교통공사 15038880, 대전교통공사 15158791, 한국체육산업개발 15038496을 활용 신청한다. LINK 방식인 대구와 올림픽공원은 승인 뒤 마이페이지나 참고문서에서 실제 엔드포인트를 확인한다.
8. 선택 사항이다. 포털기관 API에 들어가는 기관 목록이 필요하면 경찰청 범죄예방정책과(02-3150-1357)에 문의한다. 외부로 나가는 연락이므로 운영자가 한다.

## 확인하지 못한 것

- 포털기관 API의 오퍼레이션 ID는 `getPtLosfundInfoAccToClAreaPd` 하나만 페이지에서 봤다. 나머지 세 개의 이름은 경찰관서 API에서 미루어 본 것이다.
- 포털기관 API에 들어가는 기관 목록과 기관별 건수.
- 포털기관 API와 경찰관서 API가 같은 `atcId`를 공유하는지. 호출로만 확인할 수 있다.
- `START_YMD`, `END_YMD`의 실제 동작. 명세 문구는 습득물 API와 포털기관 API가 "습득일자", 분실물 API가 "분실물 등록날짜"다. 핸드폰 찾기 API 명세도 "등록날짜"로 적는다. 습득물 API가 실제로 습득일로 거르는지 등록일로 거르는지는 호출로 확인해야 한다.
- 영문 페이지 트래픽 값이 일일 한도인지. 오류 코드 표로 미루어 일일 한도로 봤다.
- 경찰민원24 통합 뒤에도 `apis.data.go.kr/1320000` API가 같은 데이터를 주는지.
- 서울 열린데이터광장 인증키의 일일 호출 한도와 한 번 호출의 최대 행 수.
- 서울시 버스·택시 습득물이 경찰서로 넘어간 뒤 경찰관서 API에 다시 나오는지.
- 대구교통공사 15038880과 올림픽공원 15038496의 엔드포인트와 응답 필드.
- 대전교통공사 15158791의 응답 필드와 운영계정 트래픽.
- 대구·대전 도시철도 습득물이 포털기관 API에도 있는지.
- 경기데이터드림(data.gg.go.kr) 검색. 페이지 연결이 두 번 끊겼다. 부산, 인천, 대구, 광주, 대전 등 다른 지자체 데이터 포털은 직접 검색하지 않았다.
- 한국공항공사, 부산교통공사, 한국도로공사, 우체국, 버스·택시 조합, 대학의 유실물 데이터. 공공데이터포털 검색과 웹 검색에서 나오지 않았을 뿐, 없다고 확인하지는 않았다.
- 공공데이터포털 "이용허락범위 제한 없음"이 상업적 재배포까지 허용하는지. 포털 이용정책 페이지(https://www.data.go.kr/ugs/selectPortalPolicyView.do)는 열지 않았다.

## 참고 URL

- 경찰청 포털기관 습득물: https://www.data.go.kr/data/15057670/openapi.do, https://www.data.go.kr/en/data/15057670/openapi.do
- 경찰청 습득물: https://www.data.go.kr/data/15058696/openapi.do, https://www.data.go.kr/en/data/15058696/openapi.do
- 경찰청 분실물: https://www.data.go.kr/data/15000799/openapi.do, https://www.data.go.kr/en/data/15000799/openapi.do
- 경찰청 핸드폰 찾기: https://www.data.go.kr/data/15000442/openapi.do
- 서울시 대중교통 습득물 OA-15490: https://data.seoul.go.kr/dataList/OA-15490/S/1/datasetView.do, https://data.seoul.go.kr/dataList/openApiView.do?infId=OA-15490&srvType=A
- 서울시 대중교통 분실물 회사정보 OA-15491: https://data.seoul.go.kr/dataList/OA-15491/S/1/datasetView.do
- 한국산업인력공단: https://www.data.go.kr/data/15088955/openapi.do
- 대구교통공사: https://www.data.go.kr/data/15038880/openapi.do
- 대전교통공사 유실물: https://www.data.go.kr/data/15158791/openapi.do
- 대전교통공사 분실증명서: https://www.data.go.kr/data/15158632/openapi.do
- 한국체육산업개발: https://www.data.go.kr/data/15038496/openapi.do
- 국가철도공단 유실물센터: https://www.data.go.kr/data/15041684/openapi.do, https://www.data.go.kr/data/15041307/fileData.do
- 파일 데이터: https://www.data.go.kr/data/3045279/fileData.do, https://www.data.go.kr/data/15046042/fileData.do, https://www.data.go.kr/data/15002512/fileData.do, https://www.data.go.kr/data/3073529/fileData.do, https://www.data.go.kr/data/15105389/fileData.do, https://www.data.go.kr/data/15131821/fileData.do, https://www.data.go.kr/data/3072709/fileData.do
- 공공데이터포털 검색: https://www.data.go.kr/tcs/dss/selectDataSetList.do?keyword=유실물 (분실물, 습득물, 분실도 같은 방식)
- 구조동물: https://www.data.go.kr/data/15098931/openapi.do
- 분실동물: https://www.data.go.kr/data/15141910/openapi.do
- 경찰민원24 출범 기사: https://www.korea.kr/news/policyNewsView.do?newsId=148969439
- 인천공항 유실물 안내: https://www.airport.kr/ap_ko/1016/subview.do
- 서울시 대중교통 분실물센터: https://news.seoul.go.kr/traffic/find
- 서울 지하철 습득물의 LOST112 등록 안내: https://mediahub.seoul.go.kr/archives/2013909
- 부산교통공사 습득물 통계 기사: https://view.asiae.co.kr/en/article/2025092208231790128
