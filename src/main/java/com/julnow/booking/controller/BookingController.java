package com.julnow.booking.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.booking.model.booking.BookingStatus;
import com.julnow.booking.model.dto.request.booking.create.CreateBookingRequest;
import com.julnow.booking.model.dto.response.PageResponse;
import com.julnow.booking.model.dto.response.booking.create.BookingResponse;
import com.julnow.booking.service.service.BookingService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    // An owner can also book, but not their own listing
    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT', 'OWNER')")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(@AuthenticationPrincipal Long userId,
                                  @Valid @RequestBody CreateBookingRequest request) {
        return bookingService.create(userId, request);
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('TENANT', 'OWNER')")
    public PageResponse<BookingResponse> mine(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return bookingService.findMine(userId, status, page, size);
    }

    // Numeric id only, so /me never ends up here
    @GetMapping("/{id:\\d+}")
    @PreAuthorize("hasAnyRole('TENANT', 'OWNER')")
    public BookingResponse detail(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return bookingService.findMineById(userId, id);
    }
}
