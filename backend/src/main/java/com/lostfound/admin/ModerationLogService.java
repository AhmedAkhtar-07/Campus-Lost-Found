package com.lostfound.admin;

import com.lostfound.auth.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ModerationLogService {

    private static final Logger log = LoggerFactory.getLogger(ModerationLogService.class);

    private final ModerationLogRepository repo;

    public ModerationLogService(ModerationLogRepository repo) {
        this.repo = repo;
    }

    /** Best-effort write — never let a logging failure abort the moderation action. */
    @Transactional
    public void log(ModerationActionKind kind, Long targetId, String targetLabel, User admin, String reason) {
        try {
            ModerationLog entry = new ModerationLog();
            entry.setKind(kind);
            entry.setTargetId(targetId);
            entry.setTargetLabel(targetLabel);
            entry.setAdminId(admin == null ? -1L : admin.getId());
            entry.setAdminName(admin == null ? "system" : admin.getName());
            entry.setReason(reason);
            repo.save(entry);
        } catch (Exception e) {
            log.error("[mod-log] failed to record {} on {} #{}: {}", kind, targetLabel, targetId, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public ModerationLog latestFor(ModerationActionKind kind, Long targetId) {
        return repo.findFirstByKindAndTargetIdOrderByCreatedAtDesc(kind, targetId).orElse(null);
    }
}
