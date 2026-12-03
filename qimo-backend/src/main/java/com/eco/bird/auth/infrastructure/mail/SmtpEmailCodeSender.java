package com.eco.bird.auth.infrastructure.mail;

import com.eco.bird.auth.application.AuthException;
import com.eco.bird.auth.application.EmailCodeSender;
import com.eco.bird.auth.config.AuthProperties;
import com.eco.bird.auth.domain.EmailPurpose;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Slf4j
@Service
@RequiredArgsConstructor
public class SmtpEmailCodeSender implements EmailCodeSender {
    private final JavaMailSender mailSender;
    private final AuthProperties properties;

    @Value("${spring.mail.host:}")
    private String host;

    @Value("${spring.mail.username:}")
    private String username;

    @Value("${spring.mail.password:}")
    private String password;

    @Override
    public void send(String email, EmailPurpose purpose, String code) {
        String from = properties.emailCode() == null ? null : properties.emailCode().from();
        if (host == null || host.isBlank()
                || username == null || username.isBlank()
                || password == null || password.isBlank()
                || from == null || from.isBlank()) {
            throw new AuthException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SMTP_NOT_CONFIGURED",
                    "SMTP 尚未配置，请填写 APP_SMTP_HOST、APP_SMTP_USERNAME 和 APP_SMTP_PASSWORD");
        }
        var message = mailSender.createMimeMessage();
        try {
            var helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(email);
            helper.setSubject("【羽翼守望者】" + action(purpose) + "验证码");
            helper.setText(body(action(purpose), code), false);
            mailSender.send(message);
        } catch (org.springframework.mail.MailException exception) {
            log.warn("SMTP delivery failed for purpose {}", purpose);
            throw new AuthException(
                    HttpStatus.BAD_GATEWAY,
                    "EMAIL_SEND_FAILED",
                    "邮件发送失败，请检查 SMTP 配置后重试");
        } catch (Exception exception) {
            log.warn("Unable to build SMTP message for purpose {}", purpose);
            throw new AuthException(
                    HttpStatus.BAD_GATEWAY,
                    "EMAIL_SEND_FAILED",
                    "邮件发送失败，请稍后重试");
        }
    }

    private String action(EmailPurpose purpose) {
        return purpose == EmailPurpose.REGISTER ? "注册" : "登录";
    }

    private String body(String action, String code) {
        return """
                您好：

                您正在%s羽翼守望者账号，验证码为：%s

                验证码 5 分钟内有效，仅限本人使用，请勿向任何人泄露。
                如非本人操作，请忽略此邮件。

                羽翼守望者
                """.formatted(action, code);
    }
}
