package com.vtu.placement.service;

import com.vtu.placement.dto.JobDtos.JobPosting;
import com.vtu.placement.dto.JobDtos.JobQuery;

import java.util.List;

/**
 * Source of real job postings (Strategy pattern, same idea as AiTextClient).
 * JSearchClient is the implementation today; Adzuna or another provider could replace it without
 * touching the cache, the budget or the matching code. Tests use a fake, so they never call the internet.
 */
public interface JobFeedClient {

    /** true if an API key is present. When false, search() must not be called. */
    boolean isConfigured();

    /**
     * @return the postings found (possibly empty)
     * @throws com.vtu.placement.exception.JobFeedUnavailableException on any failure
     */
    List<JobPosting> search(JobQuery query);
}
