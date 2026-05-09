package com.lostfound.barter;

import com.lostfound.auth.AppUserDetails;
import com.lostfound.barter.dto.BarterListingDetailResponse;
import com.lostfound.barter.dto.BarterListingRequest;
import com.lostfound.barter.dto.BarterListingResponse;
import com.lostfound.barter.dto.BarterOfferResponse;
import com.lostfound.barter.dto.BarterOfferSubmitRequest;
import com.lostfound.barter.dto.BarterOfferSummary;
import com.lostfound.barter.dto.BarterRejectRequest;
import com.lostfound.lostfound.ItemCategory;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
public class BarterController {

    private final BarterService service;

    public BarterController(BarterService service) {
        this.service = service;
    }

    // ---------- Listings ----------

    @GetMapping("/api/barter")
    public ResponseEntity<Page<BarterListingResponse>> browse(
        @RequestParam(required = false) ItemCategory category,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String condition,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.browse(category, q, condition, page, size,
            principal == null ? null : principal.getUser()));
    }

    @GetMapping("/api/barter/me")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<List<BarterListingResponse>> mine(@AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.ok(service.mine(principal.getUser()));
    }

    @GetMapping("/api/barter/{id}")
    public ResponseEntity<BarterListingDetailResponse> get(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.getDetail(id, principal == null ? null : principal.getUser()));
    }

    @PostMapping("/api/barter")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterListingResponse> create(
        @Valid @RequestBody BarterListingRequest req,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.create(req, principal.getUser()));
    }

    @PutMapping("/api/barter/{id}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterListingResponse> update(
        @PathVariable Long id,
        @Valid @RequestBody BarterListingRequest req,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.update(id, req, principal.getUser()));
    }

    @PostMapping("/api/barter/{id}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> cancel(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        service.cancel(id, principal.getUser());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/barter/{id}/photos")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterListingResponse> uploadListingPhotos(
        @PathVariable Long id,
        @RequestParam("files") List<MultipartFile> files,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.uploadListingPhotos(id, files, principal.getUser()));
    }

    @DeleteMapping("/api/barter/{id}/photos/{filename}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterListingResponse> deleteListingPhoto(
        @PathVariable Long id,
        @PathVariable String filename,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.removeListingPhoto(id, filename, principal.getUser()));
    }

    // ---------- Offers ----------

    @PostMapping("/api/barter/{id}/offers")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterOfferResponse> submitOffer(
        @PathVariable Long id,
        @Valid @RequestBody BarterOfferSubmitRequest req,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.submit(id, req, principal.getUser()));
    }

    @PostMapping("/api/barter-offers/{offerId}/photos")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterOfferResponse> uploadOfferPhotos(
        @PathVariable Long offerId,
        @RequestParam("files") List<MultipartFile> files,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.uploadOfferPhotos(offerId, files, principal.getUser()));
    }

    @GetMapping("/api/barter-offers/incoming")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<List<BarterOfferSummary>> incoming(@AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.ok(service.incoming(principal.getUser()));
    }

    @GetMapping("/api/barter-offers/outgoing")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<List<BarterOfferSummary>> outgoing(@AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.ok(service.outgoing(principal.getUser()));
    }

    @GetMapping("/api/barter-offers/{offerId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterOfferResponse> getOffer(
        @PathVariable Long offerId,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.get(offerId, principal.getUser()));
    }

    @PostMapping("/api/barter-offers/{offerId}/accept")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterOfferResponse> accept(
        @PathVariable Long offerId,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.accept(offerId, principal.getUser()));
    }

    @PostMapping("/api/barter-offers/{offerId}/reject")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterOfferResponse> reject(
        @PathVariable Long offerId,
        @Valid @RequestBody BarterRejectRequest req,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.reject(offerId, req.reason(), principal.getUser()));
    }

    @DeleteMapping("/api/barter-offers/{offerId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterOfferResponse> withdraw(
        @PathVariable Long offerId,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.withdraw(offerId, principal.getUser()));
    }

    @PostMapping("/api/barter-offers/{offerId}/confirm")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<BarterOfferResponse> confirm(
        @PathVariable Long offerId,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.confirmCompletion(offerId, principal.getUser()));
    }
}
