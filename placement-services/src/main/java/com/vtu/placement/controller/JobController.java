package com.vtu.placement.controller;

import com.vtu.placement.dto.JobDtos.JobMatchRequest;
import com.vtu.placement.dto.JobDtos.JobMatchResponse;
import com.vtu.placement.dto.JobDtos.JobSearchResponse;
import com.vtu.placement.service.JobMatchService;
import com.vtu.placement.service.JobSearchService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Real job listings. Both endpoints answer 200 even when the job API is unavailable:
 * "source" and "note" in the body say what happened, and the list is empty rather than invented.
 * A missing "query" or an invalid "datePosted" is a 400 (IllegalArgumentException -> GlobalExceptionHandler).
 */
@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobSearchService searchService;
    private final JobMatchService matchService;

    public JobController(JobSearchService searchService, JobMatchService matchService) {
        this.searchService = searchService;
        this.matchService = matchService;
    }

    /** Example: GET /api/jobs/search?query=java developer&location=Bengaluru&datePosted=week */
    @GetMapping("/search")
    public JobSearchResponse search(@RequestParam(required = false) String query,
                                    @RequestParam(required = false) String location,
                                    @RequestParam(required = false) String datePosted,
                                    @RequestParam(defaultValue = "false") boolean remoteOnly) {
        return searchService.searchListings(query, location, datePosted, remoteOnly);
    }

    /** Real postings ranked by how many of the student's skills they mention (+ optional explanation). */
    @PostMapping("/match")
    public JobMatchResponse match(@Valid @RequestBody JobMatchRequest request) {
        return matchService.match(request.student(), request.query(), request.location(),
                request.datePosted(), request.remoteOnly(), request.explain());
    }
}
