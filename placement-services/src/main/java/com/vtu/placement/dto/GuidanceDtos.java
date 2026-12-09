package com.vtu.placement.dto;

import com.vtu.placement.dto.DriveMatchingDtos.DriveMatchingResponse;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Contracts for the AI guidance endpoints. */
public final class GuidanceDtos {
    private GuidanceDtos() {}

    /** What the student wants to prepare for. */
    public enum PrepFocus { CODING_EASY, CODING_MEDIUM, HR_INTERVIEW }

    /** targetCompany, skills and level are optional context for the advice. */
    public record PrepRequest(@NotNull PrepFocus focus,
                              String targetCompany,
                              List<String> skills,
                              String level) {}

    /**
     * source = "AI"       -> text written by the AI model from the rule engine's facts
     * source = "FALLBACK" -> rule-based text (AI not configured, rate limited, or down); "note" says why.
     * The endpoint always answers 200, so the UI never breaks because of the AI provider.
     */
    public record GuidanceResponse(String source, String guidance, String note) {}

    /** The deterministic drive matching result plus guidance written about it. */
    public record ReadinessGuidanceResponse(DriveMatchingResponse matching, GuidanceResponse guidance) {}
}
