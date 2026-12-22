package com.julnow.booking.service.service;

import com.julnow.booking.model.dto.request.booking.create.CreateBookingRequest;
import com.julnow.booking.model.dto.response.booking.create.BookingResponse;

public interface BookingService {

    // POST /api/bookings
    BookingResponse create(Long userId, CreateBookingRequest request);
}
