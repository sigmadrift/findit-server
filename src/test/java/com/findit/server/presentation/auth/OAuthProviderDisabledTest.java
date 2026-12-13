package com.findit.server.presentation.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 구글은 시크릿이 없어 꺼지고, 카카오는 REST API 키만으로 켜진다. */
@SpringBootTest(properties = {
    "oauth.clients.google.client-id=google-client",
    "oauth.clients.kakao.client-id=kakao-rest-key"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OAuthProviderDisabledTest {

    @Autowired
    MockMvc mvc;

    @Test
    void 꺼진_제공자는_목록에_없고_start_와_login_이_404() throws Exception {
        mvc.perform(get("/api/auth/oauth/providers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.providers.length()").value(1))
            .andExpect(jsonPath("$.data.providers[0]").value("kakao"));

        for (String provider : new String[] {"google", "naver"}) {
            mvc.perform(post("/api/auth/oauth/" + provider + "/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"redirectUri\":\"http://localhost:5173/auth/callback/" + provider + "\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
            mvc.perform(post("/api/auth/oauth/" + provider + "/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\":\"c\",\"state\":\"s\",\"redirectUri\":\"http://localhost:5173/auth/callback/"
                        + provider + "\"}"))
                .andExpect(status().isNotFound());
        }
    }
}
