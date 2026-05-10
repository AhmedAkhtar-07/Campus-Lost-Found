package com.lostfound.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * NFR-11: write one row per login attempt.
 *
 * <p>The write runs in a fresh transaction so a write here can't roll back a
 * surrounding "the login itself failed" rollback (we still want the failure
 * recorded). Errors are swallowed — auditing must never break login.
 */
@Service
public class LoginAuditService {

    private static final Logger log = LoggerFactory.getLogger(LoginAuditService.class);

    private final LoginAuditLogRepository repo;

    public LoginAuditService(LoginAuditLogRepository repo) {
        this.repo = repo;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String email, boolean success, String reason) {
        try {
            LoginAuditLog row = new LoginAuditLog();
            row.setEmail(email == null ? "" : email);
            row.setSuccess(success);
            row.setReason(reason);
            row.setIpAddress(currentRequestIp());
            repo.save(row);
        } catch (Exception e) {
            log.error("[login-audit] failed to record {} for {}: {}", reason, email, e.getMessage());
        }
    }

    private static String currentRequestIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return null;
            HttpServletRequest req = attrs.getRequest();
            // Honour reverse-proxy headers first; fall back to the direct connection.
            String fwd = req.getHeader("X-Forwarded-For");
            if (fwd != null && !fwd.isBlank()) return fwd.split(",")[0].trim();
            return req.getRemoteAddr();
        } catch (Exception e) {
            return null;
        }
    }
}
