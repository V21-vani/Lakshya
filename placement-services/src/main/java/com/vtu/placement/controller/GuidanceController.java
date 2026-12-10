package com.vtu.placement.controller;

import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingRequest;
import com.vtu.placement.dto.GuidanceDtos.GuidanceResponse;
import com.vtu.placement.dto.GuidanceDtos.PrepRequest;
import com.vtu.placement.dto.GuidanceDtos.ReadinessGuidanceResponse;
import com.vtu.placement.service.GuidanceService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** AI-assisted guidance. Both endpoints always answer 200: if the AI fails, "source" is FALLBACK. */
@RestController
@RequestMapping("/api/guidance")
public class GuidanceController {

    private final GuidanceService guidanceService;

    public GuidanceController(GuidanceService guidanceService) {
        this.guidanceService = guidanceService;
    }

    /** Company readiness and skill-gap advice (same request body as /api/eligibility/check-drives). */
    @PostMapping("/readiness")
    public ReadinessGuidanceResponse readiness(@Valid @RequestBody DriveMatchingRequest request) {
        return guidanceService.readiness(request.student(), request.drives(), request.nearMissThresholdPercent());
    }

    /** Coding (easy / medium) or HR-interview preparation tips. */
    @PostMapping("/prep")
    public GuidanceResponse prep(@Valid @RequestBody PrepRequest request) {
        return guidanceService.prep(request);
    }
}
