package com.lostfound.admin;

import com.lostfound.admin.dto.AdminUserDetail;
import com.lostfound.admin.dto.AdminUserResponse;
import com.lostfound.admin.dto.AnalyticsResponse;
import com.lostfound.admin.dto.ModerationLogEntry;
import org.springframework.data.domain.PageRequest;
import com.lostfound.auction.Auction;
import com.lostfound.auction.AuctionStatus;
import com.lostfound.auction.dto.AuctionSummary;
import com.lostfound.auth.AccountStatus;
import com.lostfound.auth.AppUserDetails;
import com.lostfound.barter.BarterListing;
import com.lostfound.barter.BarterListingStatus;
import com.lostfound.barter.dto.BarterListingResponse;
import com.lostfound.lostfound.ItemCategory;
import com.lostfound.lostfound.ReportStatus;
import com.lostfound.lostfound.ReportType;
import com.lostfound.lostfound.dto.PagedReports;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService service;
    private final ModerationLogRepository moderationLogRepo;

    public AdminController(AdminService service, ModerationLogRepository moderationLogRepo) {
        this.service = service;
        this.moderationLogRepo = moderationLogRepo;
    }

    /** UC-19 step 10 / UC-20 step 10: full chronological audit trail of admin actions. */
    @GetMapping("/audit")
    public ResponseEntity<Map<String, Object>> auditLog(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        Page<ModerationLog> p = moderationLogRepo.findAllByOrderByCreatedAtDesc(
            PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)));
        return ResponseEntity.ok(paged(
            p.getContent().stream().map(ModerationLogEntry::from).toList(),
            p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages()
        ));
    }

    public record ReasonRequest(String reason) {}

    @GetMapping("/users")
    public ResponseEntity<Map<String, Object>> listUsers(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) AccountStatus status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Page<AdminUserResponse> p = service.listUsers(q, status, page, size);
        return ResponseEntity.ok(paged(p.getContent(), p.getNumber(), p.getSize(),
            p.getTotalElements(), p.getTotalPages()));
    }

    // UC-20 step 5-6: open a specific user profile.
    @GetMapping("/users/{id}")
    public ResponseEntity<AdminUserDetail> userDetail(@PathVariable Long id) {
        return ResponseEntity.ok(service.userDetail(id));
    }

    // UC-19 step 6 / alt 7-8: surface active related activity to the admin moderation panel.
    @GetMapping("/{kind}/{id}/activity")
    public ResponseEntity<Map<String, Object>> contentActivity(
        @PathVariable String kind, @PathVariable Long id
    ) {
        return ResponseEntity.ok(service.contentActivity(kind, id));
    }

    @PostMapping("/users/{id}/block")
    public ResponseEntity<AdminUserResponse> block(
        @PathVariable Long id,
        @RequestBody(required = false) ReasonRequest body,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        String reason = body == null ? null : body.reason();
        return ResponseEntity.ok(service.setAccountStatus(id, AccountStatus.BLOCKED, reason, principal.getUser()));
    }

    @PostMapping("/users/{id}/unblock")
    public ResponseEntity<AdminUserResponse> unblock(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.setAccountStatus(id, AccountStatus.ACTIVE, null, principal.getUser()));
    }

    @GetMapping("/analytics")
    public ResponseEntity<AnalyticsResponse> analytics(
        @RequestParam(required = false) Instant from,
        @RequestParam(required = false) Instant to,
        @RequestParam(required = false) String location,
        @RequestParam(required = false) AccountStatus userStatus
    ) {
        return ResponseEntity.ok(service.analytics(from, to, location, userStatus));
    }

    @GetMapping("/reports")
    public ResponseEntity<PagedReports> listReports(
        @RequestParam(required = false) ReportType type,
        @RequestParam(required = false) ItemCategory category,
        @RequestParam(required = false) ReportStatus status,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(service.listAllReports(type, category, status, q, page, size));
    }

    @DeleteMapping("/reports/{id}")
    public ResponseEntity<Void> deleteReport(
        @PathVariable Long id,
        @RequestBody(required = false) ReasonRequest body,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        service.deleteReport(id, body == null ? null : body.reason(), principal.getUser());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/barters")
    public ResponseEntity<Map<String, Object>> listBarters(
        @RequestParam(required = false) BarterListingStatus status,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Page<BarterListing> p = service.listAllBarters(status, q, page, size);
        return ResponseEntity.ok(paged(
            p.getContent().stream()
                .map(l -> BarterListingResponse.from(l, false, null)).toList(),
            p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages()
        ));
    }

    @DeleteMapping("/barters/{id}")
    public ResponseEntity<Void> deleteBarter(
        @PathVariable Long id,
        @RequestBody(required = false) ReasonRequest body,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        service.deleteBarter(id, body == null ? null : body.reason(), principal.getUser());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/auctions")
    public ResponseEntity<Map<String, Object>> listAuctions(
        @RequestParam(required = false) AuctionStatus status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Page<Auction> p = service.listAllAuctions(status, page, size);
        return ResponseEntity.ok(paged(
            p.getContent().stream().map(AuctionSummary::from).toList(),
            p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages()
        ));
    }

    @DeleteMapping("/auctions/{id}")
    public ResponseEntity<Void> deleteAuction(
        @PathVariable Long id,
        @RequestBody(required = false) ReasonRequest body,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        service.deleteAuction(id, body == null ? null : body.reason(), principal.getUser());
        return ResponseEntity.noContent().build();
    }

    // UC-20 alt step 6: block info (who blocked, when, reason) for the user-detail page.
    @GetMapping("/users/{id}/block-info")
    public ResponseEntity<Map<String, Object>> blockInfo(@PathVariable Long id) {
        return ResponseEntity.ok(service.latestBlockInfo(id));
    }

    private static Map<String, Object> paged(Object content, int page, int size, long totalElements, int totalPages) {
        Map<String, Object> m = new HashMap<>();
        m.put("content", content);
        m.put("page", page);
        m.put("size", size);
        m.put("totalElements", totalElements);
        m.put("totalPages", totalPages);
        return m;
    }
}
