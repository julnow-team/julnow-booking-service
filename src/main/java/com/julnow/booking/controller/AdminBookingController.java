package com.julnow.booking.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.booking.model.dto.response.booking.stats.BookingStatsResponse;
import com.julnow.booking.service.service.AdminBookingService;

// SecurityConfig already asks for the ADMIN role here, each endpoint checks the permission
@RestController
@RequestMapping("/api/admin/bookings")
public class AdminBookingController {

    private final AdminBookingService adminBookingService;

    public AdminBookingController(AdminBookingService adminBookingService) {
        this.adminBookingService = adminBookingService;
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('OVERVIEW_VIEW')")
    public BookingStatsResponse stats() {
        return adminBookingService.stats();
    }
}
