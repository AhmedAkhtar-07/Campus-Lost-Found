package com.lostfound.auction;

import com.lostfound.auction.dto.AuctionDetailResponse;
import com.lostfound.auction.dto.AuctionSummary;
import com.lostfound.auction.dto.PaymentIntentResponse;
import com.lostfound.auction.dto.PlaceBidRequest;
import com.lostfound.auction.dto.StartAuctionRequest;
import com.lostfound.auth.AppUserDetails;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AuctionController {

    private final AuctionService service;

    public AuctionController(AuctionService service) {
        this.service = service;
    }

    @PostMapping("/api/reports/{reportId}/start-auction")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<AuctionDetailResponse> start(
        @PathVariable Long reportId,
        @Valid @RequestBody StartAuctionRequest req,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.startAuction(reportId, req, principal.getUser()));
    }

    @GetMapping("/api/auctions")
    public ResponseEntity<Page<AuctionSummary>> browse(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(service.browse(page, size));
    }

    @GetMapping("/api/auctions/me")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<List<AuctionSummary>> mine(@AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.ok(service.mine(principal.getUser()));
    }

    @GetMapping("/api/auctions/{id}")
    public ResponseEntity<AuctionDetailResponse> get(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.get(id, principal == null ? null : principal.getUser()));
    }

    @PostMapping("/api/auctions/{id}/bids")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<AuctionDetailResponse> bid(
        @PathVariable Long id,
        @Valid @RequestBody PlaceBidRequest req,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.placeBid(id, req, principal.getUser()));
    }

    @PostMapping("/api/auctions/{id}/payment-intent")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<PaymentIntentResponse> createPaymentIntent(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.createPaymentIntent(id, principal.getUser()));
    }

    @PostMapping("/api/auctions/{id}/payment/confirm")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<AuctionDetailResponse> confirmPayment(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.confirmPayment(id, principal.getUser()));
    }

    @PostMapping("/api/auctions/{id}/confirm")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<AuctionDetailResponse> confirmCompletion(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        return ResponseEntity.ok(service.confirmCompletion(id, principal.getUser()));
    }

    @PostMapping("/api/auctions/{id}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> cancel(
        @PathVariable Long id,
        @AuthenticationPrincipal AppUserDetails principal
    ) {
        service.cancel(id, principal.getUser());
        return ResponseEntity.noContent().build();
    }
}
