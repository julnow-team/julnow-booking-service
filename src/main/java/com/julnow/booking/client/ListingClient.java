package com.julnow.booking.client;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.julnow.booking.common.ApiException;

@Component
public class ListingClient {

    private static final Logger log = LoggerFactory.getLogger(ListingClient.class);

    private static final String SECRET_HEADER = "X-Internal-Secret";
    // listing-service has the same rule
    private static final int MIN_SECRET_BYTES = 32;

    private final RestClient restClient;

    public ListingClient(@Value("${julnow.listing-service.url}") String url,
                         @Value("${julnow.listing-service.secret}") String secret) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("INTERNAL_API_SECRET must be at least " + MIN_SECRET_BYTES + " bytes long");
        }
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(url)
                .defaultHeader(SECRET_HEADER, secret)
                .requestFactory(requestFactory)
                .build();
    }

    // Not routed by the gateway, because the answer has the owner id
    public ListingInfo getListing(Long id) {
        ListingInfo listing;
        try {
            listing = restClient.get().uri("/internal/listings/{id}", id).retrieve().body(ListingInfo.class);
        } catch (HttpClientErrorException.NotFound e) {
            log.warn("listing-service has no listing {}", id);
            throw new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found");
        } catch (HttpClientErrorException.Conflict e) {
            // The listing is not ACTIVE
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_NOT_AVAILABLE", "This listing can not be booked now");
        } catch (RestClientException e) {
            log.error("Could not get listing {}", id, e);
            throw unavailable();
        }
        if (listing == null || !listing.isValid()) {
            log.error("Listing {} came back with missing or wrong fields", id);
            throw unavailable();
        }
        return listing;
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "LISTING_SERVICE_UNAVAILABLE",
                "Listing service did not answer, try again");
    }
}
