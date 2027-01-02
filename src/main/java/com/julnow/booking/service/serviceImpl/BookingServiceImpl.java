package com.julnow.booking.service.serviceImpl;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.booking.client.ListingClient;
import com.julnow.booking.client.ListingInfo;
import com.julnow.booking.client.ListingInfo.Availability;
import com.julnow.booking.common.ApiException;
import com.julnow.booking.mapper.booking.BookingMapper;
import com.julnow.booking.model.booking.Booking;
import com.julnow.booking.model.booking.BookingPrice;
import com.julnow.booking.model.booking.BookingStatus;
import com.julnow.booking.model.booking.PaymentMethod;
import com.julnow.booking.model.dto.request.booking.create.CreateBookingRequest;
import com.julnow.booking.model.dto.response.PageResponse;
import com.julnow.booking.model.dto.response.booking.create.BookingResponse;
import com.julnow.booking.model.dto.response.booking.open.OpenBookingsResponse;
import com.julnow.booking.service.service.BookingService;

@Service
public class BookingServiceImpl implements BookingService {

    private static final ZoneId CAMBODIA = ZoneId.of("Asia/Phnom_Penh");

    // 12 months with 29 Feb inside are 366 days
    private static final int MAX_DAYS = 366;

    private final ListingClient listingClient;
    private final BookingSaver bookingSaver;
    private final BookingMapper bookingMapper;

    public BookingServiceImpl(ListingClient listingClient, BookingSaver bookingSaver, BookingMapper bookingMapper) {
        this.listingClient = listingClient;
        this.bookingSaver = bookingSaver;
        this.bookingMapper = bookingMapper;
    }

    @Override
    public BookingResponse create(Long userId, CreateBookingRequest request) {
        if (request.paymentMethod() != PaymentMethod.PAY_AT_PROPERTY) {
            throw badRequest("PAYMENT_METHOD_NOT_SUPPORTED", "Only Pay at property is supported");
        }
        checkDates(request.startDate(), request.endDate());

        ListingInfo listing = listingClient.getListing(request.listingId());
        checkListing(userId, request, listing);

        BookingPrice price = BookingPriceCalculator.calculate(listing, request.startDate(), request.endDate());
        Booking booking = Booking.newPayAtProperty(userId, request, listing, price);
        bookingSaver.save(booking);
        return BookingResponse.from(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> findMine(Long userId, BookingStatus status, int page, int size) {
        List<BookingResponse> items = bookingMapper.findByTenant(userId, status, size, (long) page * size)
                .stream()
                .map(BookingResponse::from)
                .toList();
        return PageResponse.of(items, page, size, bookingMapper.countByTenant(userId, status));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse findMineById(Long userId, Long id) {
        // Someone else's booking looks the same as a missing one, so ids do not leak
        return bookingMapper.findByIdAndTenant(id, userId)
                .map(BookingResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND",
                        "Booking not found"));
    }

    // An old booking that nobody completed is not open any more, so the end date counts too
    @Override
    @Transactional(readOnly = true)
    public OpenBookingsResponse countOpenByOwner(Long ownerId) {
        return new OpenBookingsResponse(ownerId, bookingMapper.countOpenByOwner(ownerId, LocalDate.now(CAMBODIA)));
    }

    private void checkDates(LocalDate start, LocalDate end) {
        LocalDate today = LocalDate.now(CAMBODIA);
        if (start.isBefore(today) || start.isAfter(today.plusYears(1))) {
            throw badRequest("VALIDATION_FAILED", "startDate: must be from today to 1 year from now");
        }
        if (!end.isAfter(start)) {
            throw badRequest("VALIDATION_FAILED", "endDate: must be after startDate");
        }
        if (end.isAfter(start.plusDays(MAX_DAYS))) {
            throw badRequest("VALIDATION_FAILED", "endDate: must be at most " + MAX_DAYS + " days after startDate");
        }
    }

    private void checkListing(Long userId, CreateBookingRequest request, ListingInfo listing) {
        if (listing.ownerId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CANNOT_BOOK_OWN_LISTING",
                    "You can not book your own listing");
        }
        if (listing.availability() == Availability.OCCUPIED) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_OCCUPIED", "This listing is not available now");
        }
        int guests = request.adults() + request.childrenCount();
        if (listing.maxGuests() != null && guests > listing.maxGuests()) {
            throw badRequest("TOO_MANY_GUESTS", "This listing allows at most " + listing.maxGuests() + " guests");
        }
    }

    private static ApiException badRequest(String code, String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, detail);
    }
}
