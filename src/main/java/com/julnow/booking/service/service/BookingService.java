package com.julnow.booking.service.service;

import com.julnow.booking.model.booking.BookingStatus;
import com.julnow.booking.model.dto.request.booking.create.CreateBookingRequest;
import com.julnow.booking.model.dto.response.PageResponse;
import com.julnow.booking.model.dto.response.booking.create.BookingResponse;

public interface BookingService {

    // POST /api/bookings
    BookingResponse create(Long userId, CreateBookingRequest request);

    // GET /api/bookings/me
    PageResponse<BookingResponse> findMine(Long userId, BookingStatus status, int page, int size);

    // GET /api/bookings/{id}
    BookingResponse findMineById(Long userId, Long id);
}
