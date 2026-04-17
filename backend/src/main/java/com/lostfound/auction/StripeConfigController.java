package com.lostfound.auction;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class StripeConfigController {

    private final StripeService stripe;

    public StripeConfigController(StripeService stripe) {
        this.stripe = stripe;
    }

    /** Frontend fetches the publishable key on app load to initialize Stripe.js. */
    @GetMapping("/config")
    public ResponseEntity<Map<String, String>> config() {
        return ResponseEntity.ok(Map.of("publishableKey", stripe.getPublishableKey()));
    }
}
