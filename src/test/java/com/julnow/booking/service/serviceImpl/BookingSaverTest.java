package com.julnow.booking.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.julnow.booking.mapper.booking.BookingMapper;
import com.julnow.booking.model.booking.Booking;

class BookingSaverTest {

    private final BookingMapper bookingMapper = mock(BookingMapper.class);
    private final Booking booking = mock(Booking.class);
    private final BookingSaver bookingSaver = new BookingSaver(bookingMapper);

    // insert returns 0 when the code is already used
    @Test
    void usedCodeIsTriedAgain() {
        when(bookingMapper.insert(any())).thenReturn(0, 0, 1);

        bookingSaver.save(booking);

        verify(bookingMapper, times(3)).insert(booking);
        verify(booking, times(3)).setBookingCode(matches("KH-\\d{6}"));
    }

    @Test
    void stopsWhenNoCodeIsFree() {
        when(bookingMapper.insert(any())).thenReturn(0);

        assertThrows(IllegalStateException.class, () -> bookingSaver.save(booking));
        verify(bookingMapper, times(10)).insert(booking);
    }
}
