package com.julnow.booking.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.julnow.booking.common.ApiException;
import com.julnow.booking.model.PriceUnit;
import com.sun.net.httpserver.HttpServer;

// A small local HTTP server plays listing-service
class ListingClientTest {

    private static final String SECRET = "test-only-internal-secret-0123456789";

    private static final String LISTING = """
            { "id": 31, "title": "Room", "category": "STAY", "price": 50.5, "priceUnit": "NIGHT",
              "discountType": "PERCENT", "discountValue": 10, "feeType": "NONE", "feeValue": 0,
              "maxGuests": null, "availability": "AVAILABLE", "province": "Kampot",
              "status": "ACTIVE", "ownerId": 12 }""";

    private HttpServer server;
    private volatile String sentSecret;
    private ListingClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
        client = new ListingClient("http://localhost:" + server.getAddress().getPort(), SECRET);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void readsTheListingAndIgnoresOtherFields() {
        answer(200, LISTING);

        ListingInfo listing = client.getListing(31L);

        assertEquals(SECRET, sentSecret);
        assertEquals(12L, listing.ownerId());
        assertEquals(new BigDecimal("50.5"), listing.price());
        assertEquals(PriceUnit.NIGHT, listing.priceUnit());
    }

    @Test
    void unknownListingIsNotFound() {
        answer(404, "{ \"code\": \"LISTING_NOT_FOUND\", \"detail\": \"Listing not found\" }");

        assertFails(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND");
    }

    @Test
    void listingThatIsNotActiveIsNotAvailable() {
        answer(409, "{ \"code\": \"LISTING_NOT_AVAILABLE\", \"detail\": \"Not active\" }");

        assertFails(HttpStatus.CONFLICT, "LISTING_NOT_AVAILABLE");
    }

    @Test
    void refusedSecretIsBadGateway() {
        answer(401, "{ \"code\": \"UNAUTHORIZED\", \"detail\": \"Login is required\" }");

        assertFails(HttpStatus.BAD_GATEWAY, "LISTING_SERVICE_UNAVAILABLE");
    }

    @Test
    void shortSecretStopsTheStart() {
        assertThrows(IllegalStateException.class, () -> new ListingClient("http://localhost", ""));
        assertThrows(IllegalStateException.class, () -> new ListingClient("http://localhost", "a".repeat(31)));
    }

    @Test
    void brokenAnswersAreBadGateway() {
        answer(500, "{}");
        assertFails(HttpStatus.BAD_GATEWAY, "LISTING_SERVICE_UNAVAILABLE");

        server.removeContext("/internal/listings/31");
        answer(200, "{ \"id\": 31, \"title\": \"No price\" }");
        assertFails(HttpStatus.BAD_GATEWAY, "LISTING_SERVICE_UNAVAILABLE");
    }

    @Test
    void wrongPriceIsBadGateway() {
        answer(200, LISTING.replace("50.5", "-1"));
        assertFails(HttpStatus.BAD_GATEWAY, "LISTING_SERVICE_UNAVAILABLE");

        server.removeContext("/internal/listings/31");
        answer(200, LISTING.replace("50.5", "50.555"));
        assertFails(HttpStatus.BAD_GATEWAY, "LISTING_SERVICE_UNAVAILABLE");
    }

    @Test
    void stoppedServiceIsBadGateway() {
        server.stop(0);

        assertFails(HttpStatus.BAD_GATEWAY, "LISTING_SERVICE_UNAVAILABLE");
    }

    private void assertFails(HttpStatus status, String code) {
        ApiException e = assertThrows(ApiException.class, () -> client.getListing(31L));
        assertEquals(status, e.getStatus());
        assertEquals(code, e.getCode());
    }

    private void answer(int status, String json) {
        server.createContext("/internal/listings/31", exchange -> {
            sentSecret = exchange.getRequestHeaders().getFirst("X-Internal-Secret");
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }
}
