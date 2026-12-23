package com.julnow.booking.service.serviceImpl;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.booking.mapper.booking.BookingMapper;
import com.julnow.booking.model.dto.response.booking.stats.BookingStatsResponse;
import com.julnow.booking.service.service.AdminBookingService;

@Service
public class AdminBookingServiceImpl implements AdminBookingService {

    private final BookingMapper bookingMapper;

    public AdminBookingServiceImpl(BookingMapper bookingMapper) {
        this.bookingMapper = bookingMapper;
    }

    // Only 30 days for now
    @Override
    @Transactional(readOnly = true)
    public BookingStatsResponse stats() {
        Instant since = Instant.now().minus(30, ChronoUnit.DAYS);
        return new BookingStatsResponse("30d", bookingMapper.countOwnersWithFirstBooking(since));
    }
}
