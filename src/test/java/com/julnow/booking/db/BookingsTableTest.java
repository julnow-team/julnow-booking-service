package com.julnow.booking.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

// Checks the V2 table on the local Postgres, every test is rolled back
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BookingsTableTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void defaultsArePayAtProperty() {
        insert("TEST-1", "2027-01-10", "2027-01-12", "100.00");

        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM bookings WHERE booking_code = 'TEST-1'");

        assertEquals("CONFIRMED", row.get("status"));
        assertEquals("PAY_AT_PROPERTY", row.get("payment_method"));
        assertEquals("UNPAID", row.get("payment_status"));
        assertEquals(1, row.get("adults"));
        assertEquals(0, row.get("children"));
        assertEquals(new BigDecimal("0.00"), row.get("discount_amount"));
        assertEquals(new BigDecimal("0.00"), row.get("taxes_fees"));
        assertNotNull(row.get("created_at"));
    }

    @Test
    void sameCodeTwiceIsRejected() {
        insert("TEST-1", "2027-01-10", "2027-01-12", "100.00");

        assertThrows(DuplicateKeyException.class, () -> insert("TEST-1", "2027-02-10", "2027-02-12", "100.00"));
    }

    @Test
    void endBeforeStartIsRejected() {
        assertCheckFails("chk_bookings_dates", () -> insert("TEST-1", "2027-01-12", "2027-01-10", "100.00"));
    }

    // subtotal is 100, no discount and no fees
    @Test
    void wrongTotalIsRejected() {
        assertCheckFails("chk_bookings_total_sum", () -> insert("TEST-1", "2027-01-10", "2027-01-12", "90.00"));
    }

    @Test
    void unknownStatusIsRejected() {
        insert("TEST-1", "2027-01-10", "2027-01-12", "100.00");

        assertCheckFails("chk_bookings_status",
                () -> jdbcTemplate.update("UPDATE bookings SET status = 'DONE' WHERE booking_code = 'TEST-1'"));
    }

    private static void assertCheckFails(String constraint, Runnable sql) {
        DataIntegrityViolationException e = assertThrows(DataIntegrityViolationException.class, sql::run);
        assertTrue(e.getMessage().contains(constraint), e.getMessage());
    }

    private void insert(String code, String start, String end, String total) {
        jdbcTemplate.update("""
                INSERT INTO bookings (booking_code, listing_id, tenant_id, owner_id, listing_title, category_code,
                                      start_date, end_date, guest_name, unit_price, price_unit, quantity,
                                      subtotal, total)
                VALUES (?, 31, 7, 12, 'Room near the river', 'STAY', ?::date, ?::date, 'Test Guest', 50, 'NIGHT', 2,
                        100, ?::numeric)""", code, start, end, total);
    }
}
