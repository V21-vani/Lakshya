package com.vtu.placement.service;

import com.vtu.placement.config.JobSearchProperties;
import com.vtu.placement.dto.JobDtos.JobListing;
import com.vtu.placement.dto.JobDtos.JobPosting;
import com.vtu.placement.dto.JobDtos.JobQuery;
import com.vtu.placement.dto.JobDtos.JobSearchResponse;
import com.vtu.placement.exception.JobFeedUnavailableException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Real job search with the two protections the free plan needs:
 *   1. CACHE: the same search is answered from memory for cacheMinutes (default 6 hours), so repeated
 *      clicks and demos do not use up the monthly quota.
 *   2. DAILY BUDGET: at most dailyRequestLimit live calls per day (default 6, about 180 a month).
 *
 * Decision order for every search:  cache hit -> budget check -> live call.
 * If the live call or the budget fails, an older cached result is shown (STALE_CACHE) when one exists.
 * If there is nothing real to show, the list is EMPTY with an explanation. Listings are never invented.
 *
 * Limitation: cache and budget live in memory, so they reset when the app restarts.
 */
@Service
public class JobSearchService {

    public static final String LIVE = "LIVE";
    public static final String CACHE = "CACHE";
    public static final String STALE_CACHE = "STALE_CACHE";
    public static final String UNAVAILABLE = "UNAVAILABLE";

    /** Values the provider documents for its date filter. */
    private static final Set<String> DATE_FILTERS = Set.of("today", "3days", "week", "month");

    /** Internal result: postings plus where they came from. */
    public record SearchResult(List<JobPosting> jobs, String source, String note) {}

    private record CacheEntry(List<JobPosting> jobs, Instant fetchedAt) {}

    private final JobFeedClient client;
    private final JobSearchProperties props;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    /** Package-private (not final) so unit tests can move time forward to expire the cache. */
    Clock clock = Clock.systemDefaultZone();

    private LocalDate budgetDay;
    private int usedToday;

    public JobSearchService(JobFeedClient client, JobSearchProperties props) {
        this.client = client;
        this.props = props;
    }

    /** What the GET /api/jobs/search endpoint returns. */
    public JobSearchResponse searchListings(String query, String location, String datePosted, boolean remoteOnly) {
        SearchResult r = search(query, location, datePosted, remoteOnly);
        List<JobListing> listings = r.jobs().stream().map(JobListing::from).toList();
        return new JobSearchResponse(r.source(), r.note(), listings.size(), listings);
    }

    public SearchResult search(String queryText, String location, String datePosted, boolean remoteOnly) {
        String text = normalise(queryText);
        if (text.isEmpty()) {
            throw new IllegalArgumentException("query is required, for example query=java developer");
        }
        String filter = normaliseDateFilter(datePosted);

        if (!client.isConfigured()) {
            return new SearchResult(List.of(), UNAVAILABLE,
                    "Job search is not configured. Set the JOBS_API_KEY environment variable.");
        }

        String loc = normalise(location);
        String fullText = loc.isEmpty() ? text : text + " in " + loc;
        JobQuery query = new JobQuery(fullText, props.defaultCountry(), filter, remoteOnly);
        String key = (fullText + "|" + props.defaultCountry() + "|" + filter + "|" + remoteOnly).toLowerCase(Locale.ROOT);

        Instant now = clock.instant();
        CacheEntry cached = cache.get(key);

        // 1. Fresh cache hit: no live call, no quota used.
        if (cached != null && Duration.between(cached.fetchedAt(), now).toMinutes() < props.cacheMinutes()) {
            return new SearchResult(cached.jobs(), CACHE, null);
        }

        // 2. Budget: protects the monthly free quota.
        if (!tryUseBudget()) {
            String note = "Daily limit of " + props.dailyRequestLimit()
                    + " live job searches reached (protects the free plan quota). Try again tomorrow.";
            return cached != null
                    ? new SearchResult(cached.jobs(), STALE_CACHE, note + " Showing saved results.")
                    : new SearchResult(List.of(), UNAVAILABLE, note);
        }

        // 3. Live call.
        try {
            List<JobPosting> jobs = client.search(query);
            if (cache.size() > 200) cache.clear();          // keep memory bounded
            cache.put(key, new CacheEntry(jobs, now));       // empty results are cached too (they cost a request as well)
            return new SearchResult(jobs, LIVE, null);
        } catch (JobFeedUnavailableException e) {
            return cached != null
                    ? new SearchResult(cached.jobs(), STALE_CACHE,
                            "Live job service is unavailable (" + e.getMessage() + "). Showing saved results.")
                    : new SearchResult(List.of(), UNAVAILABLE,
                            "Live job service is unavailable (" + e.getMessage() + ").");
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Counts one live call against today's budget. Returns false when the day's budget is used up. */
    private synchronized boolean tryUseBudget() {
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(budgetDay)) {                      // new day: reset the counter
            budgetDay = today;
            usedToday = 0;
        }
        if (usedToday >= props.dailyRequestLimit()) {
            return false;
        }
        usedToday++;
        return true;
    }

    /** Single line, no control characters, at most 100 characters. Null becomes "". */
    private String normalise(String s) {
        if (s == null) return "";
        String t = s.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
        return t.length() > 100 ? t.substring(0, 100).trim() : t;
    }

    private String normaliseDateFilter(String s) {
        if (s == null || s.isBlank()) return null;
        String f = s.trim().toLowerCase(Locale.ROOT);
        if (!DATE_FILTERS.contains(f)) {
            throw new IllegalArgumentException("datePosted must be one of: today, 3days, week, month");
        }
        return f;
    }
}
