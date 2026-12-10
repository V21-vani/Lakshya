package com.vtu.placement.controller;

import com.vtu.placement.dto.NotifyDtos.CheckAndNotifyRequest;
import com.vtu.placement.dto.NotifyDtos.CheckAndNotifyResponse;
import com.vtu.placement.dto.NotifyDtos.DrivesAndNotifyRequest;
import com.vtu.placement.dto.NotifyDtos.DrivesAndNotifyResponse;
import com.vtu.placement.service.EligibilityNotifyService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Check eligibility and (optionally) e-mail the result in the same call. */
@RestController
@RequestMapping("/api/eligibility")
public class EligibilityNotifyController {

    private final EligibilityNotifyService notifyService;

    public EligibilityNotifyController(EligibilityNotifyService notifyService) {
        this.notifyService = notifyService;
    }

    @PostMapping("/check-and-notify")
    public CheckAndNotifyResponse checkAndNotify(@Valid @RequestBody CheckAndNotifyRequest request) {
        return notifyService.checkAndNotify(request.student(), request.criteria(), request.sendEmail());
    }

    @PostMapping("/check-drives-and-notify")
    public DrivesAndNotifyResponse checkDrivesAndNotify(@Valid @RequestBody DrivesAndNotifyRequest request) {
        return notifyService.matchAndNotify(request.student(), request.drives(),
                request.nearMissThresholdPercent(), request.sendEmail());
    }
}
