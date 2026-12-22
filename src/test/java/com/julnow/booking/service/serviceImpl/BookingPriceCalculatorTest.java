package com.julnow.booking.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.julnow.booking.client.ListingInfo;
import com.julnow.booking.client.ListingInfo.AmountType;
import com.julnow.booking.client.ListingInfo.Availability;
import com.julnow.booking.common.ApiException;
import com.julnow.booking.model.PriceUnit;
import com.julnow.booking.model.booking.BookingPrice;

class BookingPriceCalculatorTest {

    @Test
    void nightsWithNoDiscountAndNoFees() {
        assertPrice(calculate(listing("50", PriceUnit.NIGHT), "2027-01-10", "2027-01-12"),
                2, "100.00", "0.00", "0.00", "100.00");
    }

    // 10% of 100 = 10, then 5% of 90 = 4.50
    @Test
    void percentFeeIsAfterTheDiscount() {
        ListingInfo listing = listing("50", PriceUnit.NIGHT, AmountType.PERCENT, "10", AmountType.PERCENT, "5");

        assertPrice(calculate(listing, "2027-01-10", "2027-01-12"), 2, "100.00", "10.00", "4.50", "94.50");
    }

    @Test
    void amountsAreOncePerBooking() {
        ListingInfo listing = listing("50", PriceUnit.NIGHT, AmountType.AMOUNT, "15", AmountType.AMOUNT, "3.50");

        assertPrice(calculate(listing, "2027-01-10", "2027-01-13"), 3, "150.00", "15.00", "3.50", "138.50");
    }

    @Test
    void discountIsNeverMoreThanTheSubtotal() {
        ListingInfo listing = listing("10", PriceUnit.NIGHT, AmountType.AMOUNT, "99", AmountType.NONE, "0");

        assertPrice(calculate(listing, "2027-01-10", "2027-01-11"), 1, "10.00", "10.00", "0.00", "0.00");
    }

    // 15% of 33.30 = 4.995
    @Test
    void roundsHalfUp() {
        ListingInfo listing = listing("33.30", PriceUnit.NIGHT, AmountType.PERCENT, "15", AmountType.NONE, "0");

        assertPrice(calculate(listing, "2027-01-10", "2027-01-11"), 1, "33.30", "5.00", "0.00", "28.30");
    }

    @Test
    void sameDayIsOneDayButNotOneNight() {
        assertEquals(1, calculate(listing("8", PriceUnit.DAY), "2027-01-10", "2027-01-10").quantity());
        assertEquals(2, calculate(listing("8", PriceUnit.DAY), "2027-01-10", "2027-01-12").quantity());
        assertFails("VALIDATION_FAILED", PriceUnit.NIGHT, "2027-01-10", "2027-01-10");
    }

    @Test
    void wholeMonthsOnly() {
        ListingInfo listing = listing("250", PriceUnit.MONTH);

        assertEquals(3, calculate(listing, "2027-01-10", "2027-04-10").quantity());
        assertEquals(12, calculate(listing, "2027-01-10", "2028-01-10").quantity());
        assertEquals(1, calculate(listing, "2027-01-31", "2027-02-28").quantity());
        assertFails("VALIDATION_FAILED", PriceUnit.MONTH, "2027-01-10", "2027-02-15");
        assertFails("VALIDATION_FAILED", PriceUnit.MONTH, "2027-01-10", "2027-01-10");
    }

    @Test
    void totalMustFitInTheTable() {
        ListingInfo listing = listing("9999999999.99", PriceUnit.NIGHT);

        assertEquals(new BigDecimal("9999999999.99"), calculate(listing, "2027-01-10", "2027-01-11").total());
        ApiException e = assertThrows(ApiException.class, () -> calculate(listing, "2027-01-10", "2027-01-12"));
        assertEquals("VALIDATION_FAILED", e.getCode());
    }

    @Test
    void hourIsNotSupported() {
        assertFails("PRICE_UNIT_NOT_SUPPORTED", PriceUnit.HOUR, "2027-01-10", "2027-01-10");
    }

    private static void assertFails(String code, PriceUnit unit, String start, String end) {
        ApiException e = assertThrows(ApiException.class, () -> calculate(listing("10", unit), start, end));
        assertEquals(code, e.getCode());
    }

    private static void assertPrice(BookingPrice price, int quantity, String subtotal, String discount, String fees,
                                    String total) {
        assertEquals(new BookingPrice(quantity, new BigDecimal(subtotal), new BigDecimal(discount),
                new BigDecimal(fees), new BigDecimal(total)), price);
    }

    private static BookingPrice calculate(ListingInfo listing, String start, String end) {
        return BookingPriceCalculator.calculate(listing, LocalDate.parse(start), LocalDate.parse(end));
    }

    private static ListingInfo listing(String price, PriceUnit unit) {
        return listing(price, unit, AmountType.NONE, "0", AmountType.NONE, "0");
    }

    private static ListingInfo listing(String price, PriceUnit unit, AmountType discountType, String discount,
                                       AmountType feeType, String fee) {
        return new ListingInfo(31L, "Room", "STAY", new BigDecimal(price), unit, discountType,
                new BigDecimal(discount), feeType, new BigDecimal(fee), null, Availability.AVAILABLE,
                new ListingInfo.Owner(12L));
    }
}
