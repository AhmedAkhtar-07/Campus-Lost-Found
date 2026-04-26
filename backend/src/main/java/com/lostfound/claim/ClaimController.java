package com.lostfound.claim;

import com.lostfound.auth.AppUserDetails;
import com.lostfound.claim.dto.ClaimDetailResponse;
import com.lostfound.claim.dto.ClaimRejectRequest;
import com.lostfound.claim.dto.ClaimSubmitRequest;
import com.lostfound.claim.dto.ClaimSummary;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@PreAuthorize("hasRole('STUDENT')")
public class ClaimController {

    private final ClaimService service;

    public ClaimController(ClaimService service) {
        this.service = service;
    }

    // UC-05: fetch verification questions for the claim form
    @GetMapping("/api/reports/{reportId}/claim-form")
    public ResponseEntity<List<String>> questions(
        @PathVariable Long reportId,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.questionsFor(reportId, principal.getUser()));
    }

    // UC-05: submit a claim with answers
    @PostMapping("/api/reports/{reportId}/claims")
    public ResponseEntity<ClaimDetailResponse> submit(
        @PathVariable Long reportId,
        @Valid @RequestBody ClaimSubmitRequest request,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.submit(reportId, request.answers(), principal.getUser()));
    }

    // UC-06: claims received on this user's FOUND reports
    @GetMapping("/api/claims/incoming")
    public ResponseEntity<List<ClaimSummary>> incoming(@AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.ok(service.incoming(principal.getUser()));
    }

    // Claims this user has submitted
    @GetMapping("/api/claims/outgoing")
    public ResponseEntity<List<ClaimSummary>> outgoing(@AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.ok(service.outgoing(principal.getUser()));
    }

    @GetMapping("/api/claims/{id}")
    public ResponseEntity<ClaimDetailResponse> get(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.get(id, principal.getUser()));
    }

    // UC-06: finder accepts → contact details revealed to both
    @PostMapping("/api/claims/{id}/accept")
    public ResponseEntity<ClaimDetailResponse> accept(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.accept(id, principal.getUser()));
    }

    // UC-06: finder rejects with a reason
    @PostMapping("/api/claims/{id}/reject")
    public ResponseEntity<ClaimDetailResponse> reject(
        @PathVariable Long id,
        @Valid @RequestBody ClaimRejectRequest request,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.reject(id, request.reason(), principal.getUser()));
    }

    // Claimant withdraws a PENDING claim. Re-claim allowed afterwards.
    @PostMapping("/api/claims/{id}/withdraw")
    public ResponseEntity<ClaimDetailResponse> withdraw(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.withdraw(id, principal.getUser()));
    }

    // Claimant signals item was not received after acceptance — cancels the report.
    @PostMapping("/api/claims/{id}/not-received")
    public ResponseEntity<ClaimDetailResponse> markNotReceived(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.markNotReceived(id, principal.getUser()));
    }
}
