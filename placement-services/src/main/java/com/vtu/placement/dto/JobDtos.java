package com.vtu.placement.dto;

import com.vtu.placement.dto.EligibilityDtos.StudentProfile;
import com.vtu.placement.dto.GuidanceDtos.GuidanceResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Contracts for real job listings (JSearch) and matching them to a student's skills. */
public final class JobDtos {
    private JobDtos() {}

    /** A posting exactly as the job API gave it (internal; includes the full description for skill matching). */
    public record JobPosting(String title,
                             String company,
                             String location,
                             String postedAt,        // ISO-8601 UTC text, e.g. 2026-12-08T10:00:00Z
                             String applyLink,
                             String description) {}

    /** What the API returns to the UI: same facts, but only a short snippet of the description. */
    public record JobListing(String title,
                             String company,
                             String location,
                             String postedAt,
                             String applyLink,
                             String snippet) {

        public static JobListing from(JobPosting p) {
            return new JobListing(p.title(), p.company(), p.location(), p.postedAt(), p.applyLink(), snippet(p.description()));
        }

        /** First 300 characters, single line. */
        static String snippet(String description) {
            if (description == null) return null;
            String t = description.replaceAll("\\s+", " ").trim();
            return t.length() > 300 ? t.substring(0, 300) + "..." : t;
        }
    }

    /** One search sent to the job API. */
    public record JobQuery(String text, String country, String datePosted, boolean remoteOnly) {}

    /**
     * source tells the UI where the list came from:
     *   LIVE         - fetched from the job API just now
     *   CACHE        - saved result from a recent search (saves the free-plan quota)
     *   STALE_CACHE  - an older saved result, shown because the live call was not possible (see note)
     *   UNAVAILABLE  - nothing to show (not configured / budget used / API down); see note
     * The API NEVER invents listings: when there is no real data the list is empty.
     */
    public record JobSearchResponse(String source, String note, int count, List<JobListing> jobs) {}

    /** A listing plus which of the student's skills it mentions (whole-word, case-insensitive). */
    public record RankedJob(JobListing job, List<String> matchedSkills, double skillOverlapPercent) {}

    /**
     * query and location are optional: with no query, one is built from the student's first skills.
     * datePosted is optional: today | 3days | week | month. explain=true adds a short written explanation.
     */
    public record JobMatchRequest(@Valid @NotNull StudentProfile student,
                                  String query,
                                  String location,
                                  String datePosted,
                                  boolean remoteOnly,
                                  boolean explain) {}

    public record JobMatchResponse(String searchSource,
                                   String searchNote,
                                   String query,
                                   int count,
                                   List<RankedJob> matches,
                                   GuidanceResponse explanation) {}
}
