package com.vtu.placement.service;

import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingResponse;
import com.vtu.placement.dto.EligibilityDtos.DriveCriteria;
import com.vtu.placement.dto.EligibilityDtos.StudentProfile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plain JUnit: DriveMatchingService only needs the (dependency-free) EligibilityService. */
class DriveMatchingServiceTest {

    private final DriveMatchingService service = new DriveMatchingService(new EligibilityService());

    private final StudentProfile student = new StudentProfile(1L, "Asha", "asha@x.com",
            75.0, 70.0, 15, 8.2, 0, List.of("Java", "SQL"));

    // Student meets every rule -> eligible, readiness 100.
    private final DriveCriteria infosys = new DriveCriteria(1L, "Infosys",
            60.0, 50.0, 10, 7.0, 0, List.of("Java", "SQL"), 100.0);
    // Only the skills rule fails (2 of 4 skills) -> 5 of 6 rules pass = 83.3 (near miss).
    private final DriveCriteria tcs = new DriveCriteria(2L, "TCS",
            60.0, 50.0, 10, 7.0, 0, List.of("Java", "SQL", "React", "Docker"), 100.0);
    // Only backlogs passes -> 1 of 6 rules = 16.7 (far away).
    private final DriveCriteria google = new DriveCriteria(3L, "Google",
            90.0, 90.0, 50, 9.0, 0, List.of("Java", "Docker"), 100.0);

    @Test
    void sortsDrivesIntoThreeBuckets() {
        DriveMatchingResponse r = service.match(student, List.of(google, tcs, infosys), null);

        assertEquals(3, r.totalDrives());
        assertEquals(1, r.eligibleCount());
        assertEquals("Infosys", r.eligibleDrives().get(0).companyName());
        assertEquals("TCS", r.nearMissDrives().get(0).companyName());
        assertEquals("Google", r.otherDrives().get(0).companyName());
    }

    @Test
    void nearMissShowsReadinessAndWhatIsMissing() {
        DriveMatchingResponse r = service.match(student, List.of(infosys, tcs, google), null);

        var tcsResult = r.nearMissDrives().get(0);
        assertEquals(83.3, tcsResult.readinessPercent());
        assertEquals(List.of("React", "Docker"), tcsResult.missingSkills());
        assertTrue(tcsResult.checks().stream()
                .anyMatch(c -> c.criterion().equals("Skill match (%)") && !c.passed()));
    }

    @Test
    void customThresholdMovesNearMissToOthers() {
        DriveMatchingResponse r = service.match(student, List.of(infosys, tcs, google), 90.0);

        assertTrue(r.nearMissDrives().isEmpty());
        assertEquals(2, r.otherDrives().size());
        assertEquals("TCS", r.otherDrives().get(0).companyName());   // 83.3 sorts before 16.7
    }

    @Test
    void skillGapsAreCountedAcrossDrivesAndRanked() {
        DriveMatchingResponse r = service.match(student, List.of(infosys, tcs, google), null);

        assertEquals("Docker", r.skillGaps().get(0).skill());
        assertEquals(2, r.skillGaps().get(0).drivesRequiring());   // asked by TCS and Google
        assertEquals("React", r.skillGaps().get(1).skill());
        assertEquals(1, r.skillGaps().get(1).drivesRequiring());
    }
}
