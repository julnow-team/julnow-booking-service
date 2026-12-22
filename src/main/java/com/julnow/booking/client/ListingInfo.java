package com.julnow.booking.client;

import java.math.BigDecimal;

import com.julnow.booking.model.PriceUnit;

// GET /internal/listings/{id}, see docs/api-contract.md "Bookings"
public record ListingInfo(
        Long id,
        String title,
        String category,
        BigDecimal price,
        PriceUnit priceUnit,
        AmountType discountType,
        BigDecimal discountValue,
        AmountType feeType,
        BigDecimal feeValue,
        Integer maxGuests,
        Availability availability,
        Owner owner) {

    public enum AmountType { NONE, PERCENT, AMOUNT }

    public enum Availability { AVAILABLE, OCCUPIED }

    public record Owner(Long id) {
    }

    // maxGuests is the only field an owner can leave empty
    boolean isValid() {
        return id != null && title != null && category != null && price != null && priceUnit != null
                && discountType != null && discountValue != null && feeType != null && feeValue != null
                && availability != null && owner != null && owner.id() != null
                && isMoney(price) && isMoney(discountValue) && isMoney(feeValue);
    }

    // Same as NUMERIC(12,2) with CHECK >= 0 in the listings table
    private static boolean isMoney(BigDecimal value) {
        return value.signum() >= 0 && value.stripTrailingZeros().scale() <= 2;
    }
}
