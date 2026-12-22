package com.julnow.booking.mapper.booking;

import java.time.LocalDate;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.julnow.booking.model.booking.Booking;

// SQL is in resources/mybatis/booking/BookingMapper.xml
@Mapper
public interface BookingMapper {

    // Other bookings of the same listing wait here until this transaction ends
    String lockListing(Long listingId);

    // True when a booking that is not over or cancelled uses one of these dates
    boolean existsOverlap(@Param("listingId") Long listingId,
                          @Param("startDate") LocalDate startDate,
                          @Param("endDate") LocalDate endDate);

    // Fills id and createdAt. Returns 0 when the booking code is already used
    int insert(Booking booking);
}
