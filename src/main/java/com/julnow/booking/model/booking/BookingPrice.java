package com.julnow.booking.model.booking;

import java.math.BigDecimal;

// All amounts in USD, total = subtotal - discountAmount + taxesFees
public record BookingPrice(
        int quantity,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxesFees,
        BigDecimal total) {
}
