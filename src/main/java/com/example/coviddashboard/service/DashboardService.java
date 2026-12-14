package com.example.coviddashboard.service;

import com.example.coviddashboard.model.DailyPoint;
import com.example.coviddashboard.model.DashboardResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class DashboardService {
    private static final Set<String> METRICS = Set.of("confirmed", "recovered", "deceased", "tested");

    private final RestClient restClient;
    private final DashboardMapper mapper;
    private final String summaryUrl;
    private final String timeSeriesUrl;

    public DashboardService(
            DashboardMapper mapper,
            @Value("${covid.data.summary-url}") String summaryUrl,
            @Value("${covid.data.timeseries-url}") String timeSeriesUrl
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5000);
        requestFactory.setReadTimeout(120000);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
        this.mapper = mapper;
        this.summaryUrl = summaryUrl;
        this.timeSeriesUrl = timeSeriesUrl;
    }

    public DashboardResponse getDashboard() {
        return mapper.toDashboard(fetch(summaryUrl, "summary"));
    }

    public List<DailyPoint> getTimeSeries(String stateCode, String metric, int days) {
        String normalizedMetric = metric.toLowerCase(Locale.ROOT);
        if (!METRICS.contains(normalizedMetric)) {
            throw new IllegalArgumentException("Unsupported metric. Choose confirmed, recovered, deceased, or tested.");
        }
        try {
            return restClient.get()
                    .uri(timeSeriesUrl)
                    .header(HttpHeaders.ACCEPT_ENCODING, "gzip")
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new DataSourceUnavailableException(
                                    "The COVID time-series feed returned HTTP " + response.getStatusCode().value() + "."
                            );
                        }
                        try (InputStream responseBody = response.getBody()) {
                            InputStream jsonBody = "gzip".equalsIgnoreCase(response.getHeaders().getFirst(HttpHeaders.CONTENT_ENCODING))
                                    ? new GZIPInputStream(responseBody)
                                    : responseBody;
                            return mapper.toTimeSeries(jsonBody, stateCode, normalizedMetric, days);
                        } catch (JsonProcessingException exception) {
                            throw new DataSourceUnavailableException(
                                    "The COVID time-series feed returned incomplete or invalid JSON.",
                                    exception
                            );
                        } catch (IOException exception) {
                            throw new DataSourceUnavailableException("Unable to read the COVID time-series feed.", exception);
                        }
                    });
        } catch (RestClientException exception) {
            throw new DataSourceUnavailableException("Unable to retrieve the COVID time-series feed. Check the data source and try again.", exception);
        }
    }

    private JsonNode fetch(String url, String feedName) {
        try {
            JsonNode response = restClient.get().uri(url).retrieve().body(JsonNode.class);
            if (response == null || !response.isObject()) {
                throw new DataSourceUnavailableException("The COVID " + feedName + " feed returned an empty or invalid response.");
            }
            return response;
        } catch (RestClientException exception) {
            throw new DataSourceUnavailableException("Unable to retrieve the COVID " + feedName + " feed. Check the data source and try again.", exception);
        }
    }
}
