package com.julnow.booking.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// The open bookings of an owner against the local Postgres. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InternalBookingControllerTest {

    private static final long OWNER = 900000011L;
    private static final String PATH = "/internal/owners/" + OWNER + "/bookings/open";
    private static final String SECRET_HEADER = "X-Internal-Secret";

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Phnom_Penh"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${julnow.internal.secret}")
    private String secret;

    @Test
    void countsOnlyTheOpenBookingsOfTheOwner() throws Exception {
        insert(OWNER, "PENDING", today.plusDays(5));
        insert(OWNER, "CONFIRMED", today.plusDays(5));
        insert(OWNER, "CHECKED_IN", today.plusDays(5));
        insert(OWNER, "COMPLETED", today.plusDays(5));
        insert(OWNER, "CANCELLED", today.plusDays(5));
        insert(OWNER + 1, "CONFIRMED", today.plusDays(5));

        open(3);
    }

    // The last day still counts, an old one that nobody completed does not
    @Test
    void endDateOfTodayIsOpenAndYesterdayIsNot() throws Exception {
        insert(OWNER, "CONFIRMED", today);
        insert(OWNER, "CONFIRMED", today.minusDays(1));
        insert(OWNER, "CHECKED_IN", today.minusDays(1));

        open(1);
    }

    @Test
    void ownerWithoutBookingsIsZero() throws Exception {
        open(0);
    }

    @Test
    void onlyTheSecretOpensIt() throws Exception {
        mockMvc.perform(get(PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        for (String wrong : List.of("", "wrong", secret + "x", secret.toUpperCase())) {
            mockMvc.perform(get(PATH).header(SECRET_HEADER, wrong)).andExpect(status().isForbidden());
        }
        for (String role : List.of("ADMIN", "OWNER")) {
            mockMvc.perform(get(PATH).header("X-User-Id", OWNER).header("X-User-Role", role))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void unknownInternalPathNeedsTheSecretToo() throws Exception {
        mockMvc.perform(get("/internal/anything")).andExpect(status().isForbidden());
        mockMvc.perform(get("/internal/anything").header(SECRET_HEADER, secret)).andExpect(status().isNotFound());
    }

    @Test
    void secretDoesNotOpenOtherPaths() throws Exception {
        mockMvc.perform(get("/api/bookings/me").header(SECRET_HEADER, secret)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/bookings/stats").header(SECRET_HEADER, secret))
                .andExpect(status().isUnauthorized());
    }

    private void open(int expected) throws Exception {
        mockMvc.perform(get(PATH).header(SECRET_HEADER, secret))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"ownerId\": " + OWNER + ", \"open\": " + expected + "}"));
    }

    private void insert(long ownerId, String status, LocalDate end) {
        int rows = jdbcTemplate.update("""
                INSERT INTO bookings (booking_code, listing_id, tenant_id, owner_id, listing_title, category_code,
                                      start_date, end_date, guest_name, unit_price, price_unit, quantity, subtotal,
                                      total, status)
                VALUES (left(md5(random()::text), 20), 900000001, 900000002, ?, 'Room', 'STAY', ?, ?, 'Test Guest',
                        50, 'NIGHT', 1, 50, 50, ?)""", ownerId, end.minusDays(1), end, status);
        assertEquals(1, rows);
    }
}
