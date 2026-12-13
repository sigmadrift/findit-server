package com.findit.server.infrastructure.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class OAuthProviderTest {

    private final ObjectMapper json = new ObjectMapper();

    private ProviderAccount google(String userInfo) throws Exception {
        return OAuthProvider.GOOGLE.readAccount(json.readTree(userInfo));
    }

    private ProviderAccount kakao(String userInfo) throws Exception {
        return OAuthProvider.KAKAO.readAccount(json.readTree(userInfo));
    }

    @Test
    void 구글은_email_verified_가_참일_때만_이메일을_준다() throws Exception {
        assertThat(google("{\"sub\":\"1\",\"email\":\"a@gmail.com\",\"email_verified\":true}"))
            .isEqualTo(new ProviderAccount("1", "a@gmail.com"));
        assertThat(google("{\"sub\":\"1\",\"email\":\"a@gmail.com\",\"email_verified\":\"true\"}"))
            .isEqualTo(new ProviderAccount("1", "a@gmail.com"));
        assertThat(google("{\"sub\":\"1\",\"email\":\"a@gmail.com\",\"email_verified\":false}"))
            .isEqualTo(new ProviderAccount("1", null));
        assertThat(google("{\"sub\":\"1\",\"email\":\"a@gmail.com\"}"))
            .isEqualTo(new ProviderAccount("1", null));
        assertThat(google("{\"email\":\"a@gmail.com\",\"email_verified\":true}").providerUserId()).isNull();
    }

    @Test
    void 카카오는_유효하고_인증된_이메일만_준다() throws Exception {
        String valid = "{\"id\":4242424242,\"kakao_account\":{\"email\":\"k@kakao.com\","
            + "\"is_email_valid\":true,\"is_email_verified\":true}}";
        assertThat(kakao(valid)).isEqualTo(new ProviderAccount("4242424242", "k@kakao.com"));
        assertThat(kakao("{\"id\":1,\"kakao_account\":{\"email\":\"k@kakao.com\","
            + "\"is_email_valid\":false,\"is_email_verified\":true}}")).isEqualTo(new ProviderAccount("1", null));
        assertThat(kakao("{\"id\":1,\"kakao_account\":{\"email\":\"k@kakao.com\","
            + "\"is_email_valid\":true,\"is_email_verified\":false}}")).isEqualTo(new ProviderAccount("1", null));
        assertThat(kakao("{\"id\":1,\"kakao_account\":{\"email_needs_agreement\":true}}"))
            .isEqualTo(new ProviderAccount("1", null));
        assertThat(kakao("{\"id\":1}")).isEqualTo(new ProviderAccount("1", null));
        assertThat(kakao("{\"kakao_account\":{}}").providerUserId()).isNull();
    }
}
