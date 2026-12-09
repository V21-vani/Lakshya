package com.vtu.placement.dto;

import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingResponse;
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
 * Contracts for "check eligibility AND e-mail the result automatically".
 * "sendEmail" is opt-in: it defaults to false when the field is missing, so a plain check never sends mail.
 * (It is not called "notify" because a record component named notify would clash with Object.notify().)
 * emailStatus is one of NOT_REQUESTED, QUEUED, SKIPPED_NO_EMAIL.
 */
public final class NotifyDtos {
    private NotifyDtos() {}

    public record CheckAndNotifyRequest(@Valid @NotNull StudentProfile student,
                                        @Valid @NotNull DriveCriteria criteria,
                                        boolean sendEmail) {}

    public record CheckAndNotifyResponse(EligibilityResponse eligibility, String emailStatus) {}

    public record DrivesAndNotifyRequest(@Valid @NotNull StudentProfile student,
                                         @NotEmpty List<@Valid DriveCriteria> drives,
                                         @DecimalMin("0.0") @DecimalMax("100.0") Double nearMissThresholdPercent,
                                         boolean sendEmail) {}

    public record DrivesAndNotifyResponse(DriveMatchingResponse matching, String emailStatus) {}
}
