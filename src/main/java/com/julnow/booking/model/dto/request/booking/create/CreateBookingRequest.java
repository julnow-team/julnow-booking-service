package com.julnow.booking.model.dto.request.booking.create;

import java.time.LocalDate;

import com.julnow.booking.model.booking.PaymentMethod;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

// No price here: it always comes from the listing
public record CreateBookingRequest(
        @NotNull @Positive Long listingId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull @Min(1) @Max(100) Integer adults,
        @Min(0) @Max(100) Integer children,
        @NotBlank @Size(max = 100) @Pattern(regexp = NO_CONTROL, message = NO_CONTROL_MESSAGE) String guestName,
        @Email @Size(max = 150) String guestEmail,
        @Size(max = 25) @Pattern(regexp = NO_CONTROL, message = NO_CONTROL_MESSAGE) String guestPhone,
        @NotNull PaymentMethod paymentMethod) {

    // Postgres can not save a text with \0
    private static final String NO_CONTROL = "\\P{Cntrl}*";
    private static final String NO_CONTROL_MESSAGE = "has a wrong character";

    // An empty text field in the app means no value
    public CreateBookingRequest {
        guestEmail = blankToNull(guestEmail);
        guestPhone = blankToNull(guestPhone);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public int childrenCount() {
        return children == null ? 0 : children;
    }
}
