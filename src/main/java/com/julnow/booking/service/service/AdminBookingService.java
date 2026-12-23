package com.julnow.booking.service.service;

import com.julnow.booking.model.dto.response.booking.stats.BookingStatsResponse;

public interface AdminBookingService {

    // GET /api/admin/bookings/stats
    BookingStatsResponse stats();
}
