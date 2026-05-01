package com.lostfound.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

/** Sends transactional email via Resend's HTTP API (https://resend.com/docs). */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final String RESEND_ENDPOINT = "https://api.resend.com/emails";

    private final RestClient http = RestClient.create();
    private final String apiKey;
    private final String from;

    public MailService(
        @Value("${app.mail.resend-api-key:}") String apiKey,
        @Value("${app.mail.from:onboarding@resend.dev}") String from
    ) {
        this.apiKey = apiKey;
        this.from = from;
    }

    public void send(String toEmail, String subject, String html, String text) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("[mail] RESEND_API_KEY not configured — skipping send to {} (subject: {}). " +
                "In dev, the code can be read from server logs instead.", toEmail, subject);
            return;
        }
        Map<String, Object> body = Map.of(
            "from", from,
            "to", toEmail,
            "subject", subject,
            "html", html,
            "text", text
        );
        try {
            http.post()
                .uri(RESEND_ENDPOINT)
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientResponseException e) {
            // Don't expose mail-provider details to callers; log and swallow so the
            // forgot-password endpoint stays generic (no enumeration via timing).
            log.error("[mail] Resend rejected message to {} ({}): {}", toEmail,
                HttpStatus.valueOf(e.getStatusCode().value()), e.getResponseBodyAsString());
        } catch (Exception e) {
            log.error("[mail] Mail send failed to {}: {}", toEmail, e.getMessage());
        }
    }
}
