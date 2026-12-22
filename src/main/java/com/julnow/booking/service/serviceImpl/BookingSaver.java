package com.julnow.booking.service.serviceImpl;

import java.security.SecureRandom;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.booking.common.ApiException;
import com.julnow.booking.mapper.booking.BookingMapper;
import com.julnow.booking.model.booking.Booking;

// Own class so the transaction starts after the call to listing-service
@Component
public class BookingSaver {

    private static final int CODE_TRIES = 10;

    private final BookingMapper bookingMapper;
    private final SecureRandom random = new SecureRandom();

    public BookingSaver(BookingMapper bookingMapper) {
        this.bookingMapper = bookingMapper;
    }

    // READ_COMMITTED: after the wait, the check must see the booking the other request saved
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void save(Booking booking) {
        // Lock first, then check: two requests can not take the same dates
        bookingMapper.lockListing(booking.getListingId());
        if (bookingMapper.existsOverlap(booking.getListingId(), booking.getStartDate(), booking.getEndDate())) {
            throw new ApiException(HttpStatus.CONFLICT, "DATES_NOT_AVAILABLE", "These dates are already booked");
        }
        for (int i = 0; i < CODE_TRIES; i++) {
            booking.setBookingCode("KH-%06d".formatted(random.nextInt(1_000_000)));
            if (bookingMapper.insert(booking) == 1) {
                return;
            }
        }
        throw new IllegalStateException("No free booking code after " + CODE_TRIES + " tries");
    }
}
