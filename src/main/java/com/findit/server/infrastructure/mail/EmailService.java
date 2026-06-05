package com.findit.server.infrastructure.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * SMTP 이메일 발송. 발송 실패는 로깅만 하고 호출 흐름을 막지 않는다
 * (비밀번호 재설정에서 사용자 존재 여부 노출 방지 및 흐름 안정성 목적).
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String from;

    public EmailService(JavaMailSender mailSender,
                        @Value("${app.mail.from:no-reply@findit.app}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    public void sendPasswordResetEmail(String to, String resetLink) {
        String body = "안녕하세요, 찾아줘(find-it)입니다.\n\n"
            + "아래 링크를 눌러 비밀번호를 재설정하세요. 이 링크는 30분 후 만료됩니다.\n\n"
            + resetLink + "\n\n"
            + "본인이 요청하지 않았다면 이 메일을 무시하세요.";
        send(to, "[찾아줘] 비밀번호 재설정 안내", body);
    }

    private void send(String to, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            log.info("Password reset email sent to {}", to);
        } catch (Exception ex) {
            log.error("Failed to send email to {}: {}", to, ex.getMessage());
        }
    }
}
