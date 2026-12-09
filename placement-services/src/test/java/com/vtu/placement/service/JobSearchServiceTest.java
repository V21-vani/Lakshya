package com.vtu.placement.service;

import com.vtu.placement.config.JobSearchProperties;
import com.vtu.placement.dto.JobDtos.JobPosting;
import com.vtu.placement.dto.JobDtos.JobQuery;
import com.vtu.placement.exception.JobFeedUnavailableException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Uses a FAKE job feed: no internet, no API key, no quota used. */
class JobSearchServiceTest {

    static class FakeJobClient implements JobFeedClient {
        boolean configured = true;
        boolean fail = false;
        int calls = 0;
        JobQuery lastQuery;
        final List<JobPosting> jobs = List.of(new JobPosting("Java Developer", "Acme", "Bengaluru, Karnataka",
                "2026-12-08T10:00:00Z", "https://example.com/1", "Java and SQL required"));

        @Override public boolean isConfigured() { return configured; }

        @Override public List<JobPosting> search(JobQuery q) {
            calls++;
            lastQuery = q;
            if (fail) throw new JobFeedUnavailableException("Job API returned HTTP 429");
            return jobs;
        }
    }

    private JobSearchProperties props(int cacheMinutes, int dailyLimit) {
        return new JobSearchProperties("key", "http://x", "/s", "x-api-key", null, "in", cacheMinutes, dailyLimit, 20, 10);
    }

    @Test
    void secondIdenticalSearchComesFromCacheAndUsesNoQuota() {
        FakeJobClient client = new FakeJobClient();
        JobSearchService service = new JobSearchService(client, props(360, 100));

        assertEquals("LIVE", service.search("java developer", null, null, false).source());
        assertEquals("CACHE", service.search("Java  Developer", null, null, false).source());   // same after normalising
        assertEquals(1, client.calls);
    }

    @Test
    void notConfiguredMakesNoCallAndExplainsWhy() {
        FakeJobClient client = new FakeJobClient();
        client.configured = false;
        var r = new JobSearchService(client, props(360, 100)).search("java", null, null, false);

        assertEquals("UNAVAILABLE", r.source());
        assertTrue(r.jobs().isEmpty());                       // never invented
        assertTrue(r.note().contains("JOBS_API_KEY"));
        assertEquals(0, client.calls);
    }

    @Test
    void dailyBudgetStopsLiveCalls() {
        FakeJobClient client = new FakeJobClient();
        JobSearchService service = new JobSearchService(client, props(360, 2));

        service.search("java", null, null, false);
        service.search("python", null, null, false);
        var third = service.search("react", null, null, false);

        assertEquals("UNAVAILABLE", third.source());
        assertTrue(third.note().contains("Daily limit of 2"));
        assertEquals(2, client.calls);
    }

    @Test
    void oldSavedResultsAreShownWhenTheLiveCallFails() {
        FakeJobClient client = new FakeJobClient();
        JobSearchService service = new JobSearchService(client, props(360, 100));
        service.search("java", null, null, false);                                  // fills the cache

        service.clock = Clock.offset(Clock.systemDefaultZone(), Duration.ofHours(7)); // cache is now older than 6 h
        client.fail = true;
        var r = service.search("java", null, null, false);

        assertEquals("STALE_CACHE", r.source());
        assertEquals(1, r.jobs().size());
        assertTrue(r.note().contains("HTTP 429"));
    }

    @Test
    void failureWithNothingSavedGivesAnEmptyListNotAnException() {
        FakeJobClient client = new FakeJobClient();
        client.fail = true;
        var r = new JobSearchService(client, props(360, 100)).search("java", null, null, false);

        assertEquals("UNAVAILABLE", r.source());
        assertTrue(r.jobs().isEmpty());
    }

    @Test
    void locationBecomesPartOfTheQuery() {
        FakeJobClient client = new FakeJobClient();
        new JobSearchService(client, props(360, 100)).search("java developer", "Pune", "week", true);

        assertEquals("java developer in Pune", client.lastQuery.text());
        assertEquals("in", client.lastQuery.country());
        assertEquals("week", client.lastQuery.datePosted());
        assertTrue(client.lastQuery.remoteOnly());
    }

    @Test
    void blankQueryAndUnknownDateFilterAreRejected() {
        JobSearchService service = new JobSearchService(new FakeJobClient(), props(360, 100));

        assertThrows(IllegalArgumentException.class, () -> service.search("  ", null, null, false));
        assertThrows(IllegalArgumentException.class, () -> service.search("java", null, "yesterday", false));
    }
}
