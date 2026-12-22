package com.julnow.booking.model.booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.julnow.booking.client.ListingInfo;
import com.julnow.booking.model.PriceUnit;
import com.julnow.booking.model.dto.request.booking.create.CreateBookingRequest;

public class Booking {

    private Long id;

    private String bookingCode;

    private Long listingId;

    private Long tenantId;

    private Long ownerId;

    // Title, category and prices are a copy from the listing at booking time
    private String listingTitle;

    private String categoryCode;

    private LocalDate startDate;

    private LocalDate endDate;

    private int adults;

    private int children;

    private String guestName;

    private String guestEmail;

    private String guestPhone;

    private BigDecimal unitPrice;

    private PriceUnit priceUnit;

    private int quantity;

    private BigDecimal subtotal;

    private BigDecimal discountAmount;

    private BigDecimal taxesFees;

    private BigDecimal total;

    private PaymentMethod paymentMethod;

    private PaymentStatus paymentStatus;

    private BookingStatus status;

    private Instant createdAt;

    protected Booking() {
    }

    // Pay at property needs no owner approval, so the booking is confirmed at once
    public static Booking newPayAtProperty(Long tenantId, CreateBookingRequest request, ListingInfo listing,
                                           BookingPrice price) {
        Booking booking = new Booking();
        booking.listingId = listing.id();
        booking.tenantId = tenantId;
        booking.ownerId = listing.owner().id();
        booking.listingTitle = listing.title();
        booking.categoryCode = listing.category();
        booking.startDate = request.startDate();
        booking.endDate = request.endDate();
        booking.adults = request.adults();
        booking.children = request.childrenCount();
        booking.guestName = request.guestName();
        booking.guestEmail = request.guestEmail();
        booking.guestPhone = request.guestPhone();
        booking.unitPrice = listing.price();
        booking.priceUnit = listing.priceUnit();
        booking.quantity = price.quantity();
        booking.subtotal = price.subtotal();
        booking.discountAmount = price.discountAmount();
        booking.taxesFees = price.taxesFees();
        booking.total = price.total();
        booking.paymentMethod = PaymentMethod.PAY_AT_PROPERTY;
        booking.paymentStatus = PaymentStatus.UNPAID;
        booking.status = BookingStatus.CONFIRMED;
        return booking;
    }

    public void setBookingCode(String bookingCode) {
        this.bookingCode = bookingCode;
    }

    public Long getId() {
        return id;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public Long getListingId() {
        return listingId;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public String getListingTitle() {
        return listingTitle;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public int getAdults() {
        return adults;
    }

    public int getChildren() {
        return children;
    }

    public String getGuestName() {
        return guestName;
    }

    public String getGuestEmail() {
        return guestEmail;
    }

    public String getGuestPhone() {
        return guestPhone;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public PriceUnit getPriceUnit() {
        return priceUnit;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public BigDecimal getTaxesFees() {
        return taxesFees;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
