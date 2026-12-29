package com.tms.vehicle.client;

import com.tms.vehicle.config.CorrelationIdFilter;
import com.tms.vehicle.exception.InvalidRequestException;
import com.tms.vehicle.exception.ResourceNotFoundException;
import com.tms.vehicle.exception.ServiceUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;

@Slf4j
@Component
public class OwnerServiceClient {

    private final RestClient restClient;

    public OwnerServiceClient(
            RestClient.Builder builder,
            @Value("${clients.owner-service.base-url}") String baseUrl,
            @Value("${clients.owner-service.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${clients.owner-service.read-timeout-ms:3000}") long readTimeoutMs
    ) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        this.restClient = builder
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public void validateActiveOwner(Long ownerId) {
        String correlationId = MDC.get(CorrelationIdFilter.MDC_CORRELATION_ID_KEY);
        try {
            OwnerSummary owner = restClient.get()
                    .uri("/api/v1/owners/{id}", ownerId)
                    .headers(h -> {
                        if (correlationId != null) {
                            h.set(CorrelationIdFilter.CORRELATION_ID_HEADER, correlationId);
                        }
                    })
                    .retrieve()
                    .body(OwnerSummary.class);

            if (owner == null || !"ACTIVE".equalsIgnoreCase(owner.status())) {
                throw new InvalidRequestException("Owner with id " + ownerId + " is not ACTIVE");
            }
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Owner not found with id: " + ownerId);
        } catch (RestClientException ex) {
            log.error("Failed to reach owner-service while validating ownerId={}", ownerId, ex);
            throw new ServiceUnavailableException("Owner service is currently unavailable. Please try again later");
        }
    }

    private record OwnerSummary(Long id, String status) {}
}
