package com.julnow.booking.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import com.julnow.booking.client.ListingClient;
import com.julnow.booking.client.ListingInfo;
import com.julnow.booking.client.ListingInfo.AmountType;
import com.julnow.booking.client.ListingInfo.Availability;
import com.julnow.booking.model.PriceUnit;

// The booking endpoints against the local Postgres, listing-service is a mock.
// The bookings are really saved (waitsForTheOtherBookingOfTheListing needs two transactions), so they are deleted by the test listing id
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class BookingControllerTest {

    private static final long LISTING_ID = 900000003L;
    private static final long OWNER_ID = 12L;
    // Tenants with no other rows in the local database
    private static final long TENANT_A = 900000011L;
    private static final long TENANT_B = 900000012L;
    private static final LocalDate START = LocalDate.now(ZoneId.of("Asia/Phnom_Penh")).plusDays(30);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private ListingClient listingClient;

    @BeforeEach
    void setUp() {
        deleteTestBookings();
        listingIs(PriceUnit.NIGHT, Availability.AVAILABLE);
    }

    @AfterEach
    void deleteTestBookings() {
        jdbcTemplate.update("DELETE FROM bookings WHERE listing_id = ?", LISTING_ID);
    }

    @Test
    void createsAConfirmedBooking() throws Exception {
        create("TENANT", 7, body(START, START.plusDays(2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookingCode").value(matchesPattern("KH-\\d{6}")))
                .andExpect(jsonPath("$.listingTitle").value("Room near the river"))
                .andExpect(jsonPath("$.category").value("STAY"))
                .andExpect(jsonPath("$.startDate").value(START.toString()))
                .andExpect(jsonPath("$.children").value(0))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.subtotal").value(100.0))
                .andExpect(jsonPath("$.discountAmount").value(10.0))
                .andExpect(jsonPath("$.taxesFees").value(4.5))
                .andExpect(jsonPath("$.total").value(94.5))
                .andExpect(jsonPath("$.paymentMethod").value("PAY_AT_PROPERTY"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        assertEquals(7L, jdbcTemplate.queryForObject(
                "SELECT tenant_id FROM bookings WHERE listing_id = ?", Long.class, LISTING_ID));
    }

    // A client can not choose the price, the owner or the tenant
    @Test
    void extraFieldsInTheBodyAreIgnored() throws Exception {
        String body = body(START, START.plusDays(2)).replaceFirst("\\{", "{ \"total\": 1, \"unitPrice\": 1, \"tenantId\": 99, "
                + "\"ownerId\": 99, \"status\": \"COMPLETED\", \"paymentStatus\": \"PAID\",");

        create("TENANT", 7, body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(94.5))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"));

        assertEquals("7 " + OWNER_ID, jdbcTemplate.queryForObject(
                "SELECT tenant_id || ' ' || owner_id FROM bookings WHERE listing_id = ?", String.class, LISTING_ID));
    }

    @Test
    void bookingCanStartToday() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Phnom_Penh"));

        create("TENANT", 7, body(today, today.plusDays(1))).andExpect(status().isCreated());
    }

    @Test
    void longestBookingIs366Days() throws Exception {
        create("TENANT", 7, body(START, START.plusDays(366)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity").value(366));
    }

    @Test
    void allAmountsAreSavedInTheBooking() throws Exception {
        create("TENANT", 7, body(START, START.plusDays(2))).andExpect(status().isCreated());

        assertEquals("50.00 100.00 10.00 4.50 94.50", jdbcTemplate.queryForObject("""
                SELECT concat_ws(' ', unit_price, subtotal, discount_amount, taxes_fees, total)
                FROM bookings WHERE listing_id = ?""", String.class, LISTING_ID));
    }

    @Test
    void blankContactIsSavedAsNull() throws Exception {
        String body = body(START, START.plusDays(2))
                .replace("\"+855 12 345 678\"", "\" \", \"guestEmail\": \"\"");

        create("TENANT", 7, body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.guestEmail").value(nullValue()))
                .andExpect(jsonPath("$.guestPhone").value(nullValue()));
    }

    @Test
    void bookedDatesAreRefused() throws Exception {
        create("TENANT", 7, body(START, START.plusDays(2))).andExpect(status().isCreated());

        assertError(create("TENANT", 8, body(START.plusDays(1), START.plusDays(3))), 409, "DATES_NOT_AVAILABLE");
        create("TENANT", 8, body(START.plusDays(2), START.plusDays(3))).andExpect(status().isCreated());
    }

    @Test
    void adminCanNotBook() throws Exception {
        assertError(create("ADMIN", 1, body(START, START.plusDays(2))), 403, "FORBIDDEN");
        verifyNoInteractions(listingClient);
    }

    @Test
    void ownerCanBookOnlyOtherListings() throws Exception {
        assertError(create("OWNER", OWNER_ID, body(START, START.plusDays(2))), 403, "CANNOT_BOOK_OWN_LISTING");
        create("OWNER", 13, body(START, START.plusDays(2))).andExpect(status().isCreated());
    }

    @Test
    void khqrIsNotSupportedYet() throws Exception {
        String body = body(START, START.plusDays(2)).replace("PAY_AT_PROPERTY", "KHQR");

        assertError(create("TENANT", 7, body), 400, "PAYMENT_METHOD_NOT_SUPPORTED");
    }

    @Test
    void badRequests() throws Exception {
        String good = body(START, START.plusDays(2));
        LocalDate yesterday = LocalDate.now(ZoneId.of("Asia/Phnom_Penh")).minusDays(1);
        List<String> bodies = List.of(
                "{}",
                good.replace("\"adults\": 2", "\"adults\": 0"),
                good.replace("Test Guest", " "),
                good.replace("Test Guest", "Test\\u0000Guest"),
                good.replace("PAY_AT_PROPERTY", "CASH"),
                good.replace(START.toString(), "10-01-2027"),
                body(yesterday, START),
                body(START, START.minusDays(1)),
                body(START, START),
                body(START.plusYears(1), START.plusYears(1).plusDays(2)),
                good.replace(START.toString(), "+999999999-12-31")
                        .replace(START.plusDays(2).toString(), "+999999999-12-31"),
                body(START, START.plusDays(367)));

        for (String body : bodies) {
            assertError(create("TENANT", 7, body), 400, "VALIDATION_FAILED");
        }
    }

    @Test
    void listingRules() throws Exception {
        assertError(create("TENANT", 7, body(START, START.plusDays(2)).replace("\"adults\": 2", "\"adults\": 5")),
                400, "TOO_MANY_GUESTS");

        listingIs(PriceUnit.NIGHT, Availability.OCCUPIED);
        assertError(create("TENANT", 7, body(START, START.plusDays(2))), 409, "LISTING_OCCUPIED");

        listingIs(PriceUnit.HOUR, Availability.AVAILABLE);
        assertError(create("TENANT", 7, body(START, START.plusDays(2))), 400, "PRICE_UNIT_NOT_SUPPORTED");
    }

    // Many requests for the same dates at the same time: only one wins
    @Test
    void sameDatesAtTheSameTime() throws Exception {
        Callable<Integer> request = () -> create("TENANT", 7, body(START, START.plusDays(2)))
                .andReturn().getResponse().getStatus();
        List<Integer> statuses;
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<Integer>> futures = pool.invokeAll(Collections.nCopies(8, request));
            statuses = futures.stream().map(Future::resultNow).sorted().toList();
        }

        assertEquals(List.of(201, 409, 409, 409, 409, 409, 409, 409), statuses);
    }

    @Test
    void waitsForTheOtherBookingOfTheListing() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<Integer> request = transactionTemplate.execute(tx -> {
                jdbcTemplate.queryForList("SELECT pg_advisory_xact_lock(?)::text", LISTING_ID);
                Future<Integer> waiting = pool.submit(() -> create("TENANT", 7, body(START, START.plusDays(2)))
                        .andReturn().getResponse().getStatus());
                assertThrows(TimeoutException.class, () -> waiting.get(1, TimeUnit.SECONDS));
                return waiting;
            });

            assertEquals(201, request.get(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void myBookingsAreNewestFirstAndOnlyMine() throws Exception {
        long first = bookingOf(TENANT_A, START);
        long second = bookingOf(TENANT_A, START.plusDays(5));
        bookingOf(TENANT_B, START.plusDays(10));

        read("TENANT", TENANT_A, "/api/bookings/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains((int) second, (int) first)))
                .andExpect(jsonPath("$.items[0].listingTitle").value("Room near the river"))
                .andExpect(jsonPath("$.items[0].category").value("STAY"))
                .andExpect(jsonPath("$.items[0].total").value(94.5))
                .andExpect(jsonPath("$.items[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    // An owner sees the bookings they made on other listings
    @Test
    void ownerSeesTheirOwnBookings() throws Exception {
        create("OWNER", TENANT_A, body(START, START.plusDays(2))).andExpect(status().isCreated());

        read("OWNER", TENANT_A, "/api/bookings/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void myBookingsArePaged() throws Exception {
        long first = bookingOf(TENANT_A, START);
        bookingOf(TENANT_A, START.plusDays(5));

        read("TENANT", TENANT_A, "/api/bookings/me?page=1&size=1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains((int) first)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
        read("TENANT", TENANT_A, "/api/bookings/me?page=2147483647&size=50")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").value(empty()));
    }

    @Test
    void myBookingsCanBeFilteredByStatus() throws Exception {
        long cancelled = bookingOf(TENANT_A, START);
        bookingOf(TENANT_A, START.plusDays(5));
        jdbcTemplate.update("UPDATE bookings SET status = 'CANCELLED' WHERE id = ?", cancelled);

        read("TENANT", TENANT_A, "/api/bookings/me?status=CANCELLED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains((int) cancelled)))
                .andExpect(jsonPath("$.totalItems").value(1));
        read("TENANT", TENANT_A, "/api/bookings/me?status=COMPLETED")
                .andExpect(jsonPath("$.items").value(empty()))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void badParameters() throws Exception {
        List<String> paths = List.of("/api/bookings/me?page=-1", "/api/bookings/me?page=a",
                "/api/bookings/me?size=0", "/api/bookings/me?size=51", "/api/bookings/me?status=DONE",
                "/api/bookings/99999999999999999999");

        for (String path : paths) {
            assertError(read("TENANT", TENANT_A, path), 400, "VALIDATION_FAILED");
        }
    }

    @Test
    void myBookingDetail() throws Exception {
        long id = bookingOf(TENANT_A, START);

        read("TENANT", TENANT_A, "/api/bookings/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) id))
                .andExpect(jsonPath("$.bookingCode").value(matchesPattern("KH-\\d{6}")))
                .andExpect(jsonPath("$.listingId").value((int) LISTING_ID))
                .andExpect(jsonPath("$.startDate").value(START.toString()))
                .andExpect(jsonPath("$.guestName").value("Test Guest"))
                .andExpect(jsonPath("$.total").value(94.5))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    // The owner of the listing did not make the booking, so it is not theirs either
    @Test
    void otherBookingsLookMissing() throws Exception {
        long id = bookingOf(TENANT_A, START);

        assertError(read("TENANT", TENANT_B, "/api/bookings/" + id), 404, "BOOKING_NOT_FOUND");
        assertError(read("OWNER", OWNER_ID, "/api/bookings/" + id), 404, "BOOKING_NOT_FOUND");
        assertError(read("TENANT", TENANT_A, "/api/bookings/0"), 404, "BOOKING_NOT_FOUND");
        assertError(read("TENANT", TENANT_A, "/api/bookings/abc"), 404, "NOT_FOUND");
    }

    @Test
    void readingNeedsATenantOrOwner() throws Exception {
        for (String path : List.of("/api/bookings/me", "/api/bookings/1")) {
            assertError(mockMvc.perform(get(path)), 401, "UNAUTHORIZED");
            assertError(read("ADMIN", 1, path), 403, "FORBIDDEN");
        }
    }

    // Books two nights and gives the new id
    private long bookingOf(long tenantId, LocalDate start) throws Exception {
        create("TENANT", tenantId, body(start, start.plusDays(2))).andExpect(status().isCreated());
        return jdbcTemplate.queryForObject("SELECT max(id) FROM bookings WHERE listing_id = ?", Long.class,
                LISTING_ID);
    }

    private ResultActions read(String role, long userId, String path) throws Exception {
        return mockMvc.perform(get(path)
                .header("X-User-Id", userId)
                .header("X-User-Role", role));
    }

    private void listingIs(PriceUnit unit, Availability availability) {
        when(listingClient.getListing(anyLong())).thenReturn(new ListingInfo(LISTING_ID, "Room near the river",
                "STAY", OWNER_ID, new BigDecimal("50"), unit, AmountType.PERCENT, BigDecimal.TEN, AmountType.PERCENT,
                new BigDecimal("5"), 4, availability));
    }

    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }

    private ResultActions create(String role, long userId, String body) throws Exception {
        return mockMvc.perform(post("/api/bookings")
                .header("X-User-Id", userId)
                .header("X-User-Role", role)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String body(LocalDate start, LocalDate end) {
        return """
                { "listingId": %d, "startDate": "%s", "endDate": "%s", "adults": 2,
                  "guestName": "Test Guest", "guestPhone": "+855 12 345 678", "paymentMethod": "PAY_AT_PROPERTY" }"""
                .formatted(LISTING_ID, start, end);
    }
}
