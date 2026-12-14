package com.example.coviddashboard.service;

import com.example.coviddashboard.model.WorldSummary;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.zip.GZIPInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class OwidDataService {
    private static final Duration CACHE_DURATION = Duration.ofMinutes(30);

    private final HttpClient httpClient;
    private final OwidMapper mapper;
    private final String dataUrl;
    private volatile CachedSummary cachedSummary;

    public OwidDataService(
            OwidMapper mapper,
            @Value("${covid.data.owid-url}") String dataUrl
    ) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.mapper = mapper;
        this.dataUrl = dataUrl;
    }

    public WorldSummary getWorldSummary() {
        CachedSummary cache = cachedSummary;
        if (cache != null && cache.expiresAt().isAfter(Instant.now())) {
            return cache.summary();
        }
        synchronized (this) {
            cache = cachedSummary;
            if (cache != null && cache.expiresAt().isAfter(Instant.now())) {
                return cache.summary();
            }
            WorldSummary summary = fetchWorldSummary();
            cachedSummary = new CachedSummary(summary, Instant.now().plus(CACHE_DURATION));
            return summary;
        }
    }

    private WorldSummary fetchWorldSummary() {
        HttpRequest request = HttpRequest.newBuilder(URI.create(dataUrl))
                .timeout(Duration.ofMinutes(3))
                .header("Accept", "application/json")
                .header("Accept-Encoding", "gzip")
                .GET()
                .build();

        try {
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream responseBody = response.body()) {
                if (response.statusCode() != 200) {
                    throw new DataSourceUnavailableException(
                            "Our World in Data returned HTTP " + response.statusCode() + "."
                    );
                }
                InputStream jsonBody = "gzip".equalsIgnoreCase(response.headers().firstValue("Content-Encoding").orElse(""))
                        ? new GZIPInputStream(responseBody)
                        : responseBody;
                return mapper.readWorldSummary(jsonBody);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new DataSourceUnavailableException("The request to Our World in Data was interrupted.", exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DataSourceUnavailableException(
                    "Unable to retrieve the Our World in Data feed. Check the source URL and try again.",
                    exception
            );
        }
    }

    private record CachedSummary(WorldSummary summary, Instant expiresAt) {
    }
}
