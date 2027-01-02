package com.julnow.booking.mapper.booking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.julnow.booking.model.booking.Booking;
import com.julnow.booking.model.booking.BookingStatus;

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

    // Newest first. A null status means every status
    List<Booking> findByTenant(@Param("tenantId") Long tenantId,
                               @Param("status") BookingStatus status,
                               @Param("limit") int limit,
                               @Param("offset") long offset);

    long countByTenant(@Param("tenantId") Long tenantId, @Param("status") BookingStatus status);

    // Empty when the booking is missing or belongs to someone else
    Optional<Booking> findByIdAndTenant(@Param("id") Long id, @Param("tenantId") Long tenantId);

    // Not over or cancelled, and the end date is today or later
    long countOpenByOwner(@Param("ownerId") Long ownerId, @Param("today") LocalDate today);

    // Owners whose first booking ever was created at or after this time
    long countOwnersWithFirstBooking(Instant since);
}
