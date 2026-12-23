package com.julnow.booking.model.dto.response.booking.create;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.julnow.booking.model.PriceUnit;
import com.julnow.booking.model.booking.Booking;
import com.julnow.booking.model.booking.BookingStatus;
import com.julnow.booking.model.booking.PaymentMethod;
import com.julnow.booking.model.booking.PaymentStatus;

// POST /api/bookings, GET /api/bookings/me and GET /api/bookings/{id}, see docs/api-contract.md "Bookings"
public record BookingResponse(
        Long id,
        String bookingCode,
        Long listingId,
        String listingTitle,
        String category,
        LocalDate startDate,
        LocalDate endDate,
        int adults,
        int children,
        String guestName,
        String guestEmail,
        String guestPhone,
        BigDecimal unitPrice,
        PriceUnit priceUnit,
        int quantity,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxesFees,
        BigDecimal total,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        BookingStatus status,
        Instant createdAt) {

    public static BookingResponse from(Booking b) {
        return new BookingResponse(b.getId(), b.getBookingCode(), b.getListingId(), b.getListingTitle(),
                b.getCategoryCode(), b.getStartDate(), b.getEndDate(), b.getAdults(), b.getChildren(),
                b.getGuestName(), b.getGuestEmail(), b.getGuestPhone(), b.getUnitPrice(), b.getPriceUnit(),
                b.getQuantity(), b.getSubtotal(), b.getDiscountAmount(), b.getTaxesFees(), b.getTotal(),
                b.getPaymentMethod(), b.getPaymentStatus(), b.getStatus(), b.getCreatedAt());
    }
}
