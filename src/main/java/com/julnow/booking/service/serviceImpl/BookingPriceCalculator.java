package com.julnow.booking.service.serviceImpl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.springframework.http.HttpStatus;

import com.julnow.booking.client.ListingInfo;
import com.julnow.booking.client.ListingInfo.AmountType;
import com.julnow.booking.common.ApiException;
import com.julnow.booking.model.PriceUnit;
import com.julnow.booking.model.booking.BookingPrice;

final class BookingPriceCalculator {

    // NUMERIC(12,2) in the bookings table
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");

    private BookingPriceCalculator() {
    }

    static BookingPrice calculate(ListingInfo listing, LocalDate start, LocalDate end) {
        int quantity = quantity(listing.priceUnit(), start, end);
        BigDecimal subtotal = money(listing.price().multiply(BigDecimal.valueOf(quantity)));
        // The discount can not make the price negative
        BigDecimal discount = amount(listing.discountType(), listing.discountValue(), subtotal).min(subtotal);
        BigDecimal afterDiscount = subtotal.subtract(discount);
        BigDecimal fees = amount(listing.feeType(), listing.feeValue(), afterDiscount);
        BigDecimal total = afterDiscount.add(fees);
        if (subtotal.max(total).compareTo(MAX_AMOUNT) > 0) {
            throw invalidDates("endDate: the total price is too large, choose a shorter stay");
        }
        return new BookingPrice(quantity, subtotal, discount, fees, total);
    }

    private static int quantity(PriceUnit unit, LocalDate start, LocalDate end) {
        return switch (unit) {
            // Same-day return is one day
            case DAY -> Math.max(1, (int) ChronoUnit.DAYS.between(start, end));
            case NIGHT -> {
                if (!end.isAfter(start)) {
                    throw invalidDates("endDate: must be after startDate");
                }
                yield (int) ChronoUnit.DAYS.between(start, end);
            }
            case MONTH -> months(start, end);
            case HOUR -> throw new ApiException(HttpStatus.BAD_REQUEST, "PRICE_UNIT_NOT_SUPPORTED",
                    "Listings with a price per hour can not be booked yet");
        };
    }

    // plusMonths moves 31 Jan to the last day of Feb, so 31 Jan to 28 Feb is one month
    private static int months(LocalDate start, LocalDate end) {
        int months = (int) ChronoUnit.MONTHS.between(start, end);
        if (!start.plusMonths(months).equals(end)) {
            months++;
        }
        if (months < 1 || !start.plusMonths(months).equals(end)) {
            throw invalidDates("endDate: must be a whole number of months after startDate");
        }
        return months;
    }

    private static BigDecimal amount(AmountType type, BigDecimal value, BigDecimal base) {
        return switch (type) {
            case NONE -> money(BigDecimal.ZERO);
            case PERCENT -> money(base.multiply(value).movePointLeft(2));
            case AMOUNT -> money(value);
        };
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static ApiException invalidDates(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", detail);
    }
}
