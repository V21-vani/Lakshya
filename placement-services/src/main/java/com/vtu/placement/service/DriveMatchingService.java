package com.vtu.placement.service;

import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingResponse;
import com.vtu.placement.dto.DriveMatchingDtos.SkillGap;
import com.vtu.placement.dto.EligibilityDtos.DriveCriteria;
import com.vtu.placement.dto.EligibilityDtos.EligibilityResponse;
import com.vtu.placement.dto.EligibilityDtos.StudentProfile;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Evaluates ONE student against MANY drives.
 *
 * Design decision (good viva answer): this class contains NO eligibility rules of its own.
 * It calls EligibilityService.check() for every drive, so the deterministic rule engine stays
 * the single source of truth. This class only organises the results:
 *   1. buckets the drives (eligible / near miss / other),
 *   2. sorts each bucket by readiness,
 *   3. ranks the skills the student is missing across all drives.
 * Because it adds a layer on top instead of modifying the old one, the single-drive API keeps
 * working exactly as before.
 */
@Service
public class DriveMatchingService {

    /** Readiness (%) from which a not-eligible drive counts as a "near miss". */
    public static final double DEFAULT_NEAR_MISS_PERCENT = 70.0;

    private final EligibilityService eligibilityService;

    public DriveMatchingService(EligibilityService eligibilityService) {
        this.eligibilityService = eligibilityService;
    }

    public DriveMatchingResponse match(StudentProfile student, List<DriveCriteria> drives, Double nearMissThreshold) {
        double threshold = nearMissThreshold == null ? DEFAULT_NEAR_MISS_PERCENT : nearMissThreshold;

        // 1. Run the existing rule engine once per drive.
        List<EligibilityResponse> all = drives.stream()
                .map(drive -> eligibilityService.check(student, drive))
                .toList();

        // 2. Bucket the results. sorted() is stable, so equal readiness keeps the input order.
        Comparator<EligibilityResponse> byReadiness =
                Comparator.comparingDouble(EligibilityResponse::readinessPercent).reversed();

        List<EligibilityResponse> eligible = all.stream()
                .filter(EligibilityResponse::eligible)
                .sorted(byReadiness).toList();
        List<EligibilityResponse> nearMiss = all.stream()
                .filter(r -> !r.eligible() && r.readinessPercent() >= threshold)
                .sorted(byReadiness).toList();
        List<EligibilityResponse> others = all.stream()
                .filter(r -> !r.eligible() && r.readinessPercent() < threshold)
                .sorted(byReadiness).toList();

        // 3. Count how many drives ask for each skill the student lacks.
        //    CASE_INSENSITIVE_ORDER makes "docker" and "Docker" the same key.
        Map<String, Integer> counts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (EligibilityResponse r : all) {
            for (String skill : r.missingSkills()) {
                counts.merge(skill.trim(), 1, Integer::sum);
            }
        }
        List<SkillGap> gaps = counts.entrySet().stream()
                .map(e -> new SkillGap(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(SkillGap::drivesRequiring).reversed()
                        .thenComparing(SkillGap::skill, String.CASE_INSENSITIVE_ORDER))
                .toList();

        return new DriveMatchingResponse(student.studentId(), student.name(), all.size(), eligible.size(),
                eligible, nearMiss, others, gaps, buildSummary(eligible.size(), all.size(), nearMiss.size(), gaps));
    }

    private String buildSummary(int eligible, int total, int nearMiss, List<SkillGap> gaps) {
        String base = "Eligible for " + eligible + " of " + total + " drives; " + nearMiss + " near miss.";
        if (gaps.isEmpty()) {
            return base;
        }
        SkillGap top = gaps.get(0);
        return base + " Most common skill gap: " + top.skill() + " (" + top.drivesRequiring() + " drives).";
    }
}
