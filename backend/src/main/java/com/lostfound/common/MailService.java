package com.lostfound.common;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/** Sends transactional email via SMTP (Gmail by default). */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender sender;
    private final String from;

    public MailService(
        JavaMailSender sender,
        @Value("${app.mail.from:}") String from
    ) {
        this.sender = sender;
        this.from = from;
    }

    public void send(String toEmail, String subject, String html, String text) {
        if (from == null || from.isBlank()) {
            log.warn("[mail] MAIL_FROM not configured — skipping send to {} (subject: {}). " +
                "In dev, the code can be read from server logs instead.", toEmail, subject);
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, StandardCharsets.UTF_8.name()
            );
            helper.setFrom(from);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            // text first → fallback for clients that prefer plain text
            helper.setText(text, html);
            sender.send(message);
        } catch (MessagingException | MailException e) {
            // Don't expose mail-provider errors to callers — the forgot-password
            // endpoint must remain generic to avoid email-enumeration / timing leaks.
            log.error("[mail] Send to {} failed: {}", toEmail, e.getMessage());
        }
    }
}
