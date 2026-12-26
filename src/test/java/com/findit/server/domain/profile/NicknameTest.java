package com.findit.server.domain.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.findit.server.exception.InvalidRequestException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class NicknameTest {

    @ParameterizedTest
    @ValueSource(strings = {"길동", "sunny_day", "분실물-찾는중", "user1234", "가나다라마바사아자차카타파하가나"})
    void 규칙에_맞는_닉네임은_쓸_수_있다(String raw) {
        assertThat(Nickname.rejection(raw)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", " ", "가", "가나다라마바사아자차카타파하가나다", "길 동", "길동!", "ㅋㅋㅋ", "<b>굵게</b>", "ａｄｍｉｎ", "__", "-_-"})
    void 길이나_글자가_규칙에_어긋나면_쓸_수_없다(String raw) {
        assertThat(Nickname.rejection(raw)).isPresent();
        assertThatThrownBy(() -> Nickname.parse(raw)).isInstanceOf(InvalidRequestException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "운영자", "찾아줘운영자", "운_영_자", "관리자1", "공식계정", "강남경찰서", "역삼지구대",
        "admin", "Admin", "ADMIN_01", "a-d-m-i-n", "FindIt", "official_kr", "탈퇴한_사용자"})
    void 운영진이나_기관으로_보이는_닉네임은_쓸_수_없다(String raw) {
        assertThat(Nickname.rejection(raw)).isPresent();
    }

    @ParameterizedTest
    @CsvSource({"Sunny_Day,sunnyday", "sunny-day,sunnyday", "SUNNYDAY,sunnyday", "길동_1,길동1"})
    void 대소문자와_밑줄_붙임표만_다른_닉네임은_같은_키를_갖는다(String raw, String key) {
        assertThat(Nickname.parse(raw).key()).isEqualTo(key);
    }

    @ParameterizedTest
    @CsvSource({"'  길동  ',길동"})
    void 앞뒤_공백은_버린다(String raw, String value) {
        assertThat(Nickname.parse(raw).value()).isEqualTo(value);
    }
}
