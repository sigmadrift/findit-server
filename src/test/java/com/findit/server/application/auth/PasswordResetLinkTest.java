package com.findit.server.application.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.findit.server.application.auth.dto.PasswordResetRequest;
import com.findit.server.config.FrontendOrigins;
import com.findit.server.domain.auth.PasswordResetTokenRepository;
import com.findit.server.domain.user.User;
import com.findit.server.domain.user.UserRepository;
import com.findit.server.infrastructure.mail.EmailService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordResetLinkTest {

    private static final String EMAIL = "someone@example.com";

    @Test
    void 프론트_주소가_여러_개여도_메일_링크는_첫_주소로_만든다() {
        String link = resetLinkFor("https://findit.example.com/, https://old.example.com");

        assertThat(link).startsWith("https://findit.example.com/reset-password?token=");
        assertThat(link).doesNotContain(",").doesNotContain("old.example.com");
    }

    @Test
    void 프론트_주소가_하나면_그_주소로_만든다() {
        assertThat(resetLinkFor("https://findit.example.com"))
            .startsWith("https://findit.example.com/reset-password?token=");
    }

    private String resetLinkFor(String configuredOrigins) {
        UserRepository users = mock(UserRepository.class);
        EmailService mail = mock(EmailService.class);
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(User.create(EMAIL, "hash")));
        PasswordResetService service = new PasswordResetService(
            users, mock(PasswordResetTokenRepository.class), mock(PasswordEncoder.class), mail,
            new FrontendOrigins(configuredOrigins));

        service.requestReset(new PasswordResetRequest(EMAIL));

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mail).sendPasswordResetEmail(eq(EMAIL), link.capture());
        return link.getValue();
    }
}
