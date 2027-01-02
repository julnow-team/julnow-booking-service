package com.julnow.booking.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.booking.model.dto.response.booking.open.OpenBookingsResponse;
import com.julnow.booking.service.service.BookingService;

// Only for other services, with the X-Internal-Secret header. The gateway has no route to /internal
@RestController
public class InternalBookingController {

    private final BookingService bookingService;

    public InternalBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/internal/owners/{ownerId:\\d+}/bookings/open")
    public OpenBookingsResponse open(@PathVariable Long ownerId) {
        return bookingService.countOpenByOwner(ownerId);
    }
}
