package com.educhain.auth.service;

import com.educhain.auth.config.AuthProperties;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.nio.charset.StandardCharsets;

/**
 * Renders and dispatches transactional OTP verification emails via Spring Mail (Mailhog in dev).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OtpMailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final AuthProperties properties;

    /**
     * Sends a 6-digit verification email using the Thymeleaf {@code email/otp-verify} template.
     */
    public void sendOtpEmail(String toEmail, String fullName, String portal, String otpCode) {
        Context context = new Context();
        context.setVariable("fullName", fullName);
        context.setVariable("portal", portal);
        context.setVariable("otpCode", otpCode);

        String html = templateEngine.process("email/otp-verify", context);
        sendHtml(toEmail, "EduChain – Verify your campus email", html);
    }

    /**
     * Sends a 15-minute password reset link and token using {@code email/password-reset}.
     */
    public void sendPasswordResetEmail(String toEmail, String fullName, String resetToken) {
        Context context = new Context();
        context.setVariable("fullName", fullName);
        context.setVariable("resetToken", resetToken);
        context.setVariable("resetUrl", properties.getFrontendResetUrl() + "?token=" + resetToken);

        String html = templateEngine.process("email/password-reset", context);
        sendHtml(toEmail, "EduChain – Password Reset Request", html);
    }

    private void sendHtml(String toEmail, String subject, String html) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.getMailFrom());
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(mimeMessage);
        } catch (Exception ex) {
            log.warn("Failed to deliver email '{}' to {}: {}", subject, toEmail, ex.getMessage());
        }
    }
}
