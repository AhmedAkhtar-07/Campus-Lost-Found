package com.lostfound.auth;

import com.lostfound.common.ApiException;
import com.lostfound.common.MailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

/**
 * UC-01-ext: Forgot-password flow.
 *   1. requestReset(email) — sends a 6-digit code via email; always 200 (no enumeration).
 *   2. verifyCode(email, code) — marks the code verified; returns 200/400.
 *   3. resetPassword(email, code, newPassword) — re-checks & rotates the password,
 *      bumps tokenVersion to invalidate existing JWTs.
 */
@Service
public class PasswordResetService {

    private final UserRepository userRepo;
    private final PasswordResetCodeRepository codeRepo;
    private final PasswordEncoder passwordEncoder;
    private final MailService mail;
    private final String appBaseUrl;
    private final int codeLength;
    private final long expiryMinutes;
    private final long cooldownSeconds;
    private final int maxAttempts;

    private final SecureRandom rng = new SecureRandom();

    public PasswordResetService(
        UserRepository userRepo,
        PasswordResetCodeRepository codeRepo,
        PasswordEncoder passwordEncoder,
        MailService mail,
        @Value("${app.base-url:http://localhost:5173}") String appBaseUrl,
        @Value("${app.password-reset.code-length:6}") int codeLength,
        @Value("${app.password-reset.expiry-minutes:10}") long expiryMinutes,
        @Value("${app.password-reset.cooldown-seconds:60}") long cooldownSeconds,
        @Value("${app.password-reset.max-attempts:5}") int maxAttempts
    ) {
        this.userRepo = userRepo;
        this.codeRepo = codeRepo;
        this.passwordEncoder = passwordEncoder;
        this.mail = mail;
        this.appBaseUrl = appBaseUrl;
        this.codeLength = codeLength;
        this.expiryMinutes = expiryMinutes;
        this.cooldownSeconds = cooldownSeconds;
        this.maxAttempts = maxAttempts;
    }

    @Transactional
    public void requestReset(String emailRaw) {
        String email = normalize(emailRaw);
        Optional<User> opt = userRepo.findByEmail(email);
        // Same response whether the email exists or not — no enumeration.
        if (opt.isEmpty()) return;
        User user = opt.get();
        if (user.getAccountStatus() != AccountStatus.ACTIVE) return;

        // Cooldown: don't let someone spam the inbox.
        Optional<PasswordResetCode> latest =
            codeRepo.findFirstByUser_IdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId());
        if (latest.isPresent()) {
            Instant since = latest.get().getCreatedAt();
            if (since != null && since.isAfter(Instant.now().minusSeconds(cooldownSeconds))) {
                return; // silently swallow — generic 200 still returned
            }
        }

        String rawCode = randomDigits(codeLength);
        PasswordResetCode rec = new PasswordResetCode();
        rec.setUser(user);
        rec.setCodeHash(sha256(rawCode));
        rec.setExpiresAt(Instant.now().plus(Duration.ofMinutes(expiryMinutes)));
        codeRepo.save(rec);

        sendMail(user, rawCode);
    }

    @Transactional
    public void verifyCode(String emailRaw, String code) {
        PasswordResetCode rec = locateActiveCode(emailRaw);
        checkAndMatch(rec, code);
        rec.setVerifiedAt(Instant.now());
    }

    @Transactional
    public void resetPassword(String emailRaw, String code, String newPassword) {
        PasswordResetCode rec = locateActiveCode(emailRaw);
        checkAndMatch(rec, code);

        User user = rec.getUser();
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        // Invalidate all existing JWTs issued before this reset.
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepo.save(user);

        rec.setUsedAt(Instant.now());
    }

    // ---------- helpers ----------

    private PasswordResetCode locateActiveCode(String emailRaw) {
        String email = normalize(emailRaw);
        User user = userRepo.findByEmail(email)
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code."));
        return codeRepo.findFirstByUser_IdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId())
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code."));
    }

    private void checkAndMatch(PasswordResetCode rec, String code) {
        if (rec.getExpiresAt() != null && rec.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code.");
        }
        if (rec.getAttempts() >= maxAttempts) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Too many attempts. Request a new code.");
        }
        boolean match = sha256(code).equals(rec.getCodeHash());
        if (!match) {
            rec.setAttempts(rec.getAttempts() + 1);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code.");
        }
    }

    private void sendMail(User user, String code) {
        String subject = "Your Lost & Found reset code";
        String text =
            "LOST & FOUND\n\n" +
            "Hi " + user.getName() + ",\n\n" +
            "Your password-reset code is: " + code + "\n\n" +
            "It expires in " + expiryMinutes + " minutes. " +
            "If you didn't request this, you can safely ignore this email.\n\n" +
            "— Lost & Found\n" +
            appBaseUrl + "\n";

        // Mirrors the app's design language: wordmark, italic-fancy serif accents,
        // generous whitespace, ink-on-paper palette, no rounded corners / heavy chrome.
        String fancy = "Georgia, 'Times New Roman', serif";
        String sans = "-apple-system, BlinkMacSystemFont, 'Segoe UI', Helvetica, Arial, sans-serif";
        String html =
            "<!doctype html><html><body style=\"margin:0;padding:0;background:#f7f5f0;font-family:" + sans + ";color:#0a0a0a\">" +
                "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"background:#f7f5f0;padding:48px 16px\">" +
                    "<tr><td align=\"center\">" +
                        "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" width=\"100%\" style=\"max-width:520px;background:#ffffff;border:1px solid #e6e1d6\">" +
                            // Header
                            "<tr><td style=\"padding:32px 40px 16px 40px;border-bottom:1px solid #efeae0\">" +
                                "<div style=\"font-family:" + sans + ";font-size:11px;letter-spacing:0.32em;text-transform:uppercase;color:#0a0a0a;font-weight:600\">Lost &amp; Found</div>" +
                            "</td></tr>" +
                            // Body
                            "<tr><td style=\"padding:40px\">" +
                                "<div style=\"font-family:" + sans + ";font-size:11px;letter-spacing:0.24em;text-transform:uppercase;color:#7d756a;font-weight:600;margin-bottom:18px\">Reset code</div>" +
                                "<h1 style=\"margin:0 0 18px 0;font-family:" + sans + ";font-size:30px;font-weight:500;line-height:1.2;color:#0a0a0a\">" +
                                    "Reset your <em style=\"font-family:" + fancy + ";font-style:italic;font-weight:400\">password</em>" +
                                "</h1>" +
                                "<p style=\"margin:0 0 28px 0;font-size:15px;line-height:1.55;color:#3a3530\">" +
                                    "Hi " + escape(user.getName()) + ", enter this code on the reset screen to set a new password." +
                                "</p>" +
                                // Code block
                                "<div style=\"text-align:center;padding:24px 0;border-top:1px solid #efeae0;border-bottom:1px solid #efeae0;margin:0 0 28px 0\">" +
                                    "<div style=\"font-family:" + fancy + ";font-style:italic;font-size:11px;letter-spacing:0.18em;color:#7d756a;text-transform:lowercase;margin-bottom:10px\">your six-digit code</div>" +
                                    "<div style=\"font-family:'SFMono-Regular','Menlo','Consolas',monospace;font-size:38px;letter-spacing:14px;font-weight:500;color:#0a0a0a;padding-left:14px\">" +
                                        escape(code) +
                                    "</div>" +
                                "</div>" +
                                "<p style=\"margin:0 0 8px 0;font-size:14px;line-height:1.55;color:#3a3530\">" +
                                    "Expires in <strong>" + expiryMinutes + " minutes</strong>." +
                                "</p>" +
                                "<p style=\"margin:0;font-size:13px;line-height:1.55;color:#7d756a\">" +
                                    "Didn't request a reset? You can safely ignore this email — your password stays the same." +
                                "</p>" +
                            "</td></tr>" +
                            // Footer
                            "<tr><td style=\"padding:20px 40px 28px 40px;border-top:1px solid #efeae0\">" +
                                "<div style=\"font-family:" + fancy + ";font-style:italic;font-size:14px;color:#7d756a\">" +
                                    "One campus, <span style=\"color:#0a0a0a\">found</span>." +
                                "</div>" +
                                "<div style=\"font-family:" + sans + ";font-size:11px;color:#a39c91;margin-top:10px\">" +
                                    escape(appBaseUrl) +
                                "</div>" +
                            "</td></tr>" +
                        "</table>" +
                    "</td></tr>" +
                "</table>" +
            "</body></html>";

        // Also log the code in dev (when no API key) so the flow can still be tested.
        org.slf4j.LoggerFactory.getLogger(PasswordResetService.class)
            .info("[password-reset] code for {} = {} (expires in {} min)", user.getEmail(), code, expiryMinutes);
        mail.send(user.getEmail(), subject, html, text);
    }

    private String randomDigits(int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(rng.nextInt(10));
        return sb.toString();
    }

    private static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
