package com.vtu.placement.dto;

import com.vtu.placement.dto.EligibilityDtos.DriveCriteria;
import com.vtu.placement.dto.EligibilityDtos.EligibilityResponse;
import com.vtu.placement.dto.EligibilityDtos.StudentProfile;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Contracts for "one student vs MANY drives" (the student's "Which companies can I apply to?" screen).
 * It reuses the DTOs of the single-drive engine, so the UI team already knows their shape.
 */
public final class DriveMatchingDtos {
    private DriveMatchingDtos() {}

    /**
     * nearMissThresholdPercent is optional (default 70). A drive the student is NOT eligible for,
     * but whose readiness is at or above this value, is reported as a "near miss".
     */
    public record DriveMatchingRequest(@Valid @NotNull StudentProfile student,
                                       @NotEmpty List<@Valid DriveCriteria> drives,
                                       @DecimalMin("0.0") @DecimalMax("100.0") Double nearMissThresholdPercent) {}

    /** A skill the student lacks and how many of the submitted drives ask for it. */
    public record SkillGap(String skill, int drivesRequiring) {}

    /**
     * Result buckets (each list is sorted by readiness, highest first):
     *   eligibleDrives  - every enforced rule passed
     *   nearMissDrives  - not eligible, but readiness >= threshold ("almost there")
     *   otherDrives     - not eligible and far from the criteria
     * Each entry is the normal EligibilityResponse, so its "checks" list already shows
     * exactly which criteria failed and "missingSkills" shows which skills are lacking.
     * skillGaps ranks the missing skills across ALL drives: learn the top one first.
     */
    public record DriveMatchingResponse(Long studentId,
                                        String studentName,
                                        int totalDrives,
                                        int eligibleCount,
                                        List<EligibilityResponse> eligibleDrives,
                                        List<EligibilityResponse> nearMissDrives,
                                        List<EligibilityResponse> otherDrives,
                                        List<SkillGap> skillGaps,
                                        String summary) {}
}
