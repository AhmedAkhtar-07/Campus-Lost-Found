package com.lostfound.lostfound;

import com.lostfound.auth.AppUserDetails;
import com.lostfound.lostfound.dto.PagedReports;
import com.lostfound.lostfound.dto.ReportDetailResponse;
import com.lostfound.lostfound.dto.ReportRequest;
import com.lostfound.lostfound.dto.ReportResponse;
import com.lostfound.lostfound.dto.StatusUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class LostFoundController {

    private final LostFoundService service;

    public LostFoundController(LostFoundService service) {
        this.service = service;
    }

    // UC-03 / UC-04: Create lost or found report (students only).
    // Multipart: 'request' JSON part + optional 'files'. FOUND requires >= 1 file.
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReportResponse> create(
        @Valid @RequestPart("request") ReportRequest request,
        @RequestPart(value = "files", required = false) List<MultipartFile> files,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.create(request, files, principal.getUser()));
    }

    // UC-02: Browse / search / filter feed
    @GetMapping
    public ResponseEntity<PagedReports> list(
        @RequestParam(required = false) ReportType type,
        @RequestParam(required = false) ItemCategory category,
        @RequestParam(required = false) ReportStatus status,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(service.list(type, category, status, q, page, size));
    }

    // UC-08-ish (subset): list current user's reports (students only)
    @GetMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<PagedReports> mine(
        @AuthenticationPrincipal AppUserDetails principal,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(service.listMine(principal.getUser(), page, size));
    }

    // UC-02: Detail view (with matches if owner)
    @GetMapping("/{id}")
    public ResponseEntity<ReportDetailResponse> get(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.getById(id, principal == null ? null : principal.getUser()));
    }

    // UC-07: Edit report (students only, owner-checked in service)
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReportResponse> update(
        @PathVariable Long id,
        @Valid @RequestBody ReportRequest request,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.update(id, request, principal.getUser()));
    }

    // UC-07: Mark Returned / Cancelled (students only, owner-checked)
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReportResponse> updateStatus(
        @PathVariable Long id,
        @Valid @RequestBody StatusUpdateRequest request,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.updateStatus(id, request.status(), principal.getUser()));
    }

    // Claimant-side: confirm receipt of a FOUND item.
    // Parallel two-sided handover — order doesn't matter; whoever clicks last completes it.
    @PostMapping("/{id}/confirm-receipt")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReportResponse> confirmReceipt(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.confirmHandover(id, principal.getUser(), false));
    }

    // Finder-side: confirm they handed the item over.
    @PostMapping("/{id}/confirm-handover")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReportResponse> confirmHandover(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.confirmHandover(id, principal.getUser(), true));
    }

    // UC-07 alt: owner manually marks their LOST report as expired.
    @PostMapping("/{id}/expire")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReportResponse> expire(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.markExpired(id, principal.getUser()));
    }

    // UC-19: Admin moderation — hard delete (Phase 1 explicitly uses "Delete")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> moderateDelete(@PathVariable Long id) {
        service.adminDelete(id);
        return ResponseEntity.noContent().build();
    }

    // UC-03 / UC-04 — optional photos: upload (owner only)
    @PostMapping(value = "/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReportResponse> uploadPhotos(
        @PathVariable Long id,
        @RequestPart("files") List<MultipartFile> files,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.addPhotos(id, files, principal.getUser()));
    }

    // Remove a single photo (owner only)
    @DeleteMapping("/{id}/photos/{filename}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<ReportResponse> removePhoto(
        @PathVariable Long id,
        @PathVariable String filename,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.removePhoto(id, filename, principal.getUser()));
    }
}
