package com.educhain.communication.service;

import com.educhain.communication.config.CommunicationProperties;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Renders Thymeleaf HTML email notifications and dispatches them via Spring Mail (MailHog in dev).
 */
@Slf4j
@Service
public class NotificationEmailSender {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final CommunicationProperties properties;

    public NotificationEmailSender(
            @Autowired(required = false) JavaMailSender mailSender,
            TemplateEngine templateEngine,
            CommunicationProperties properties
    ) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.properties = properties;
    }

    /**
     * Renders {@code templates/email/{templateName}.html} and sends an HTML email when enabled.
     */
    public boolean sendTemplatedEmail(
            String toEmail,
            String subject,
            String templateName,
            Map<String, Object> model
    ) {
        if (!properties.isEmailEnabled() || mailSender == null || toEmail == null || toEmail.isBlank()) {
            return false;
        }
        try {
            Context context = new Context();
            model.forEach(context::setVariable);
            if (!model.containsKey("actionUrl")) {
                context.setVariable("actionUrl", properties.getFrontendBaseUrl());
            }
            String html = templateEngine.process("email/" + templateName, context);

            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.getMailFrom());
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(mimeMessage);
            return true;
        } catch (Exception ex) {
            log.warn("Email delivery skipped/failed for '{}' -> {}: {}", subject, toEmail, ex.getMessage());
            return false;
        }
    }
}
