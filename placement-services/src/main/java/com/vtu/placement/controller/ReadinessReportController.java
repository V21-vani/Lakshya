package com.vtu.placement.controller;

import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingRequest;
import com.vtu.placement.service.ReadinessReportService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Placement Readiness Report as a PDF download. Shares the /api/reports prefix with ReportController. */
@RestController
@RequestMapping("/api/reports")
public class ReadinessReportController {

    private final ReadinessReportService reportService;

    public ReadinessReportController(ReadinessReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/readiness")
    public ResponseEntity<byte[]> readiness(@Valid @RequestBody DriveMatchingRequest request) {
        byte[] pdf = reportService.generate(request.student(), request.drives(), request.nearMissThresholdPercent());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("readiness-" + request.student().studentId() + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
