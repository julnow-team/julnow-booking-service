package com.julnow.booking.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

// Against the local Postgres, every test is rolled back.
// The table can have other rows, so the number is checked by difference
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class AdminBookingControllerTest {

    // Owners with no other rows in the local database
    private static final long OWNER_A = 900000021L;
    private static final long OWNER_B = 900000022L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private int codes;

    @Test
    void sendsTheRangeAndTheNumber() throws Exception {
        stats("ADMIN", "OVERVIEW_VIEW")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.range").value("30d"))
                .andExpect(jsonPath("$.ownersWithFirstBooking").isNumber());

        // The range parameter is ignored
        mockMvc.perform(get("/api/admin/bookings/stats?range=7d")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Permissions", "OVERVIEW_VIEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.range").value("30d"));
    }

    @Test
    void ownerWithANewBookingCountsOnce() throws Exception {
        long before = ownersWithFirstBooking();

        booking(OWNER_A, daysAgo(2), "CONFIRMED");
        booking(OWNER_A, daysAgo(1), "CONFIRMED");

        assertEquals(before + 1, ownersWithFirstBooking());
    }

    @Test
    void ownerWithAnOlderBookingDoesNotCount() throws Exception {
        long before = ownersWithFirstBooking();

        booking(OWNER_A, daysAgo(60), "COMPLETED");
        booking(OWNER_A, daysAgo(1), "CONFIRMED");

        assertEquals(before, ownersWithFirstBooking());
    }

    @Test
    void cancelledBookingCounts() throws Exception {
        long before = ownersWithFirstBooking();

        booking(OWNER_A, daysAgo(1), "CANCELLED");

        assertEquals(before + 1, ownersWithFirstBooking());
    }

    @Test
    void countsTheLast30Days() throws Exception {
        long before = ownersWithFirstBooking();

        booking(OWNER_A, daysAgo(30).plusMinutes(1), "CONFIRMED");
        booking(OWNER_B, daysAgo(30).minusMinutes(1), "CONFIRMED");

        assertEquals(before + 1, ownersWithFirstBooking());
    }

    @Test
    void noTokenIs401() throws Exception {
        mockMvc.perform(get("/api/admin/bookings/stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    // The permission alone is not enough without the ADMIN role
    @Test
    void otherRoleIs403() throws Exception {
        for (String role : new String[] {"TENANT", "OWNER"}) {
            stats(role, "OVERVIEW_VIEW")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    @Test
    void adminWithoutThePermissionIs403() throws Exception {
        stats("ADMIN", "USERS_VIEW,LISTINGS_VIEW")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private ResultActions stats(String role, String permissions) throws Exception {
        return mockMvc.perform(get("/api/admin/bookings/stats")
                .header("X-User-Id", "1")
                .header("X-User-Role", role)
                .header("X-User-Permissions", permissions));
    }

    private long ownersWithFirstBooking() throws Exception {
        String body = stats("ADMIN", "OVERVIEW_VIEW")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.ownersWithFirstBooking").longValue();
    }

    private static OffsetDateTime daysAgo(int days) {
        return OffsetDateTime.now(ZoneOffset.UTC).minusDays(days);
    }

    private void booking(long ownerId, OffsetDateTime createdAt, String status) {
        jdbcTemplate.update("""
                INSERT INTO bookings (booking_code, listing_id, tenant_id, owner_id, listing_title, category_code,
                                      start_date, end_date, guest_name, unit_price, price_unit, quantity,
                                      subtotal, total, status, created_at)
                VALUES (?, 900000004, 900000021, ?, 'Room', 'STAY', CURRENT_DATE + 30, CURRENT_DATE + 32,
                        'Test Guest', 50, 'NIGHT', 2, 100, 100, ?, ?)""",
                "STATS-" + (++codes), ownerId, status, createdAt);
    }
}
