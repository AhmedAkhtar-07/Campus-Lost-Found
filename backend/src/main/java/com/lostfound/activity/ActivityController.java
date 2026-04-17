package com.lostfound.activity;

import com.lostfound.activity.dto.ActivityItem;
import com.lostfound.auth.AppUserDetails;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/me/activity")
@PreAuthorize("isAuthenticated()")
public class ActivityController {

    private final ActivityService service;

    public ActivityController(ActivityService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<ActivityItem>> feed(@AuthenticationPrincipal AppUserDetails principal) {
        return ResponseEntity.ok(service.feed(principal.getUser()));
    }
}
