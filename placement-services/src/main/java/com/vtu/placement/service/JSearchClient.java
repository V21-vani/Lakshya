package com.vtu.placement.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.vtu.placement.config.JobSearchProperties;
import com.vtu.placement.dto.JobDtos.JobPosting;
import com.vtu.placement.dto.JobDtos.JobQuery;
import com.vtu.placement.exception.JobFeedUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Calls JSearch (OpenWeb Ninja): GET {baseUrl}{searchPath}?query=..&country=..[&date_posted=..][&work_from_home=true]
 * Authentication: an API-key header (x-api-key by default).
 * One call = one request from the free quota, so only the first page of results is fetched.
 *
 * Reading the answer: the JSON is read as a tree (JsonNode) and the array of jobs is FOUND by looking for
 * objects that have a "job_title" field. This tolerates small changes in the response wrapper
 * (for example "data": [...] versus "data": {"jobs": [...]}).
 * Fields used: job_title, employer_name, job_apply_link, job_posted_at_datetime_utc, job_description,
 * job_location (or job_city + job_state + job_country).
 *
 * Failure policy: any problem becomes JobFeedUnavailableException (status code only; the key is never logged).
 */
@Service
public class JSearchClient implements JobFeedClient {

    private static final Logger log = LoggerFactory.getLogger(JSearchClient.class);

    private final JobSearchProperties props;
    private final WebClient client;

    public JSearchClient(JobSearchProperties props) {
        this.props = props;
        this.client = WebClient.builder().baseUrl(props.baseUrl()).build();
    }

    @Override
    public boolean isConfigured() {
        return props.apiKey() != null && !props.apiKey().isBlank();
    }

    @Override
    public List<JobPosting> search(JobQuery q) {
        if (!isConfigured()) {
            throw new JobFeedUnavailableException("JOBS_API_KEY is not set");
        }

        // Values go in as URI VARIABLES ({query} ...), so Spring encodes them strictly.
        // Without that, a search like "C++ & Java" would be sent with a raw '+' and '&' and break the query string.
        Map<String, Object> vars = new HashMap<>();
        vars.put("query", q.text());
        vars.put("country", q.country());
        if (q.datePosted() != null) vars.put("datePosted", q.datePosted());

        try {
            JsonNode root = client.get()
                    .uri(uriBuilder -> {
                        uriBuilder.path(props.searchPath())
                                .queryParam("query", "{query}")
                                .queryParam("country", "{country}");
                        if (q.datePosted() != null) uriBuilder.queryParam("date_posted", "{datePosted}");
                        if (q.remoteOnly()) uriBuilder.queryParam("work_from_home", "true");
                        return uriBuilder.build(vars);
                    })
                    .headers(h -> {
                        h.set(props.apiKeyHeader(), props.apiKey());
                        if (props.rapidApiHost() != null && !props.rapidApiHost().isBlank()) {
                            h.set("X-RapidAPI-Host", props.rapidApiHost());
                        }
                    })
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofSeconds(props.timeoutSeconds()));

            return parseJobs(root);
        } catch (WebClientResponseException e) {
            // 401/403 = wrong key, 429 = quota or rate limit reached, 5xx = provider problem.
            log.warn("Job API returned HTTP {}", e.getStatusCode().value());
            throw new JobFeedUnavailableException("Job API returned HTTP " + e.getStatusCode().value(), e);
        } catch (JobFeedUnavailableException e) {
            throw e;
        } catch (Exception e) {
            throw new JobFeedUnavailableException("Job API unreachable or timed out", e);
        }
    }

    // ------------------------------------------------------------------ response parsing

    private List<JobPosting> parseJobs(JsonNode root) {
        if (root == null) {
            throw new JobFeedUnavailableException("Job API returned an empty response");
        }
        String status = root.path("status").asText(null);
        if (status != null && !status.equalsIgnoreCase("OK")) {
            throw new JobFeedUnavailableException("Job API reported status " + status);
        }
        JsonNode array = findJobArray(root);
        List<JobPosting> jobs = new ArrayList<>();
        if (array == null) {
            return jobs;                                   // a valid answer with no results
        }
        for (JsonNode n : array) {
            String title = text(n, "job_title");
            if (title == null) continue;                   // skip anything that is not a job
            jobs.add(new JobPosting(title,
                    text(n, "employer_name"),
                    location(n),
                    text(n, "job_posted_at_datetime_utc"),
                    text(n, "job_apply_link"),
                    text(n, "job_description")));
        }
        return jobs;
    }

    /** Depth-first search for the first non-empty array whose first element has a "job_title". */
    private JsonNode findJobArray(JsonNode node) {
        if (node.isArray()) {
            if (node.size() > 0 && node.get(0).has("job_title")) return node;
            for (JsonNode child : node) {
                JsonNode found = findJobArray(child);
                if (found != null) return found;
            }
        } else if (node.isObject()) {
            for (JsonNode child : node) {
                JsonNode found = findJobArray(child);
                if (found != null) return found;
            }
        }
        return null;
    }

    private String location(JsonNode n) {
        String direct = text(n, "job_location");
        if (direct != null) return direct;
        String joined = Stream.of(text(n, "job_city"), text(n, "job_state"), text(n, "job_country"))
                .filter(s -> s != null)
                .collect(Collectors.joining(", "));
        return joined.isEmpty() ? null : joined;
    }

    private static String text(JsonNode n, String field) {
        String v = n.path(field).asText(null);
        return v == null || v.isBlank() ? null : v.trim();
    }
}
