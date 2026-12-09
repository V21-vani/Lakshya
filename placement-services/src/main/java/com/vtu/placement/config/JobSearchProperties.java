package com.vtu.placement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for the job-listings API ("jobs.*"). The default values target JSearch hosted by
 * OpenWeb Ninja: GET https://api.openwebninja.com/jsearch/search-v2 with header x-api-key.
 *
 * The key is NEVER written in a file: set the environment variable JOBS_API_KEY.
 *
 * Using the RapidAPI version of JSearch instead? Set these environment variables:
 *   JOBS_BASE_URL=https://jsearch.p.rapidapi.com   JOBS_SEARCH_PATH=/search
 *   JOBS_API_KEY_HEADER=X-RapidAPI-Key             JOBS_RAPID_API_HOST=jsearch.p.rapidapi.com
 *
 * The free plan is small (200 requests per month at the time of writing; check the provider's
 * pricing page). That is why there is a cache and a daily request budget:
 *   cacheMinutes       how long a result is reused before a new live call is allowed
 *   dailyRequestLimit  maximum live calls per day made by this app (resets at midnight and on restart)
 */
@ConfigurationProperties(prefix = "jobs")
public record JobSearchProperties(
        String apiKey,
        @DefaultValue("https://api.openwebninja.com/jsearch") String baseUrl,
        @DefaultValue("/search-v2") String searchPath,
        @DefaultValue("x-api-key") String apiKeyHeader,
        String rapidApiHost,
        @DefaultValue("in") String defaultCountry,
        @DefaultValue("360") int cacheMinutes,
        @DefaultValue("6") int dailyRequestLimit,
        @DefaultValue("20") int timeoutSeconds,
        @DefaultValue("10") int maxResults) {
}
