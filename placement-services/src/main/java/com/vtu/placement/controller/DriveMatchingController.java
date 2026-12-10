package com.vtu.placement.controller;

import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingRequest;
import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingResponse;
import com.vtu.placement.service.DriveMatchingService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * One student vs many drives. Shares the /api/eligibility prefix with EligibilityController;
 * Spring allows that because the full paths (/check vs /check-drives) are different.
 */
@RestController
@RequestMapping("/api/eligibility")
public class DriveMatchingController {

    private final DriveMatchingService driveMatchingService;

    public DriveMatchingController(DriveMatchingService driveMatchingService) {
        this.driveMatchingService = driveMatchingService;
    }

    @PostMapping("/check-drives")
    public DriveMatchingResponse checkDrives(@Valid @RequestBody DriveMatchingRequest request) {
        return driveMatchingService.match(request.student(), request.drives(), request.nearMissThresholdPercent());
    }
}
