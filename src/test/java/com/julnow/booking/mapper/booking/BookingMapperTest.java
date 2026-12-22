package com.julnow.booking.mapper.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.julnow.booking.client.ListingInfo;
import com.julnow.booking.client.ListingInfo.AmountType;
import com.julnow.booking.client.ListingInfo.Availability;
import com.julnow.booking.model.PriceUnit;
import com.julnow.booking.model.booking.Booking;
import com.julnow.booking.model.booking.BookingPrice;
import com.julnow.booking.model.booking.PaymentMethod;
import com.julnow.booking.model.dto.request.booking.create.CreateBookingRequest;

// Runs against the local Postgres, every test is rolled back
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BookingMapperTest {

    private static final Long LISTING_ID = 900000001L;

    @Autowired
    private BookingMapper bookingMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SqlSession sqlSession;

    @Test
    void insertSavesEveryField() {
        Booking booking = booking("TEST-1", "2027-01-10", "2027-01-12");

        assertEquals(1, bookingMapper.insert(booking));

        assertNotNull(booking.getId());
        assertNotNull(booking.getCreatedAt());
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM bookings WHERE id = ?", booking.getId());
        assertEquals("TEST-1", row.get("booking_code"));
        assertEquals(7L, row.get("tenant_id"));
        assertEquals(12L, row.get("owner_id"));
        assertEquals("STAY", row.get("category_code"));
        assertEquals("NIGHT", row.get("price_unit"));
        assertEquals(new BigDecimal("10.00"), row.get("discount_amount"));
        assertEquals(new BigDecimal("4.50"), row.get("taxes_fees"));
        assertEquals(new BigDecimal("94.50"), row.get("total"));
        assertEquals("CONFIRMED", row.get("status"));
        assertEquals("PAY_AT_PROPERTY", row.get("payment_method"));
        assertEquals("UNPAID", row.get("payment_status"));
    }

    @Test
    void usedCodeInsertsNothing() {
        bookingMapper.insert(booking("TEST-1", "2027-01-10", "2027-01-12"));

        assertEquals(0, bookingMapper.insert(booking("TEST-1", "2027-02-10", "2027-02-12")));
    }

    @Test
    void overlapOnSharedNights() {
        bookingMapper.insert(booking("TEST-1", "2027-01-10", "2027-01-12"));

        assertTrue(overlap("2027-01-11", "2027-01-15"));
        assertTrue(overlap("2027-01-08", "2027-01-11"));
        assertTrue(overlap("2027-01-01", "2027-01-31"));
        assertTrue(overlap("2027-01-11", "2027-01-11"));
        // Check-out day of one guest is the check-in day of the next
        assertFalse(overlap("2027-01-12", "2027-01-14"));
        assertFalse(overlap("2027-01-08", "2027-01-10"));
    }

    @Test
    void sameDayBookingBlocksThatDay() {
        bookingMapper.insert(booking("TEST-1", "2027-01-10", "2027-01-10"));

        assertTrue(overlap("2027-01-10", "2027-01-10"));
        assertTrue(overlap("2027-01-09", "2027-01-11"));
        assertFalse(overlap("2027-01-11", "2027-01-11"));
    }

    @Test
    void onlyOpenBookingsBlock() {
        bookingMapper.insert(booking("TEST-1", "2027-01-10", "2027-01-12"));
        Map<String, Boolean> blocks = Map.of("PENDING", true, "CONFIRMED", true, "CHECKED_IN", true,
                "COMPLETED", false, "CANCELLED", false);

        blocks.forEach((status, expected) -> {
            jdbcTemplate.update("UPDATE bookings SET status = ? WHERE booking_code = 'TEST-1'", status);
            assertEquals(expected, overlapNoCache("2027-01-10", "2027-01-12"), status);
        });
    }

    @Test
    void cancelledBookingAndOtherListingDoNotBlock() {
        bookingMapper.insert(booking("TEST-1", "2027-01-10", "2027-01-12"));
        jdbcTemplate.update("UPDATE bookings SET status = 'CANCELLED' WHERE booking_code = 'TEST-1'");

        assertFalse(overlap("2027-01-10", "2027-01-12"));

        bookingMapper.insert(booking("TEST-2", "2027-01-10", "2027-01-12"));

        assertFalse(bookingMapper.existsOverlap(900000002L, LocalDate.parse("2027-01-10"),
                LocalDate.parse("2027-01-12")));
    }

    // MyBatis caches the same query inside one test
    private boolean overlapNoCache(String start, String end) {
        sqlSession.clearCache();
        return overlap(start, end);
    }

    private boolean overlap(String start, String end) {
        return bookingMapper.existsOverlap(LISTING_ID, LocalDate.parse(start), LocalDate.parse(end));
    }

    private static Booking booking(String code, String start, String end) {
        CreateBookingRequest request = new CreateBookingRequest(LISTING_ID, LocalDate.parse(start),
                LocalDate.parse(end), 2, null, "Test Guest", null, null, PaymentMethod.PAY_AT_PROPERTY);
        ListingInfo listing = new ListingInfo(LISTING_ID, "Room", "STAY", new BigDecimal("50"), PriceUnit.NIGHT,
                AmountType.PERCENT, BigDecimal.TEN, AmountType.PERCENT, new BigDecimal("5"), null,
                Availability.AVAILABLE, new ListingInfo.Owner(12L));
        BookingPrice price = new BookingPrice(2, new BigDecimal("100.00"), new BigDecimal("10.00"),
                new BigDecimal("4.50"), new BigDecimal("94.50"));
        Booking booking = Booking.newPayAtProperty(7L, request, listing, price);
        booking.setBookingCode(code);
        return booking;
    }
}
