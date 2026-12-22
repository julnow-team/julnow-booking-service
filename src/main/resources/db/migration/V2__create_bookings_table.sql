-- One row per booking. listing_id, tenant_id and owner_id are ids from other services, so no FK.
-- Title, category and prices are copied from the listing, later listing edits do not change a booking.

CREATE TABLE bookings (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_code     VARCHAR(20)    NOT NULL UNIQUE,
    listing_id       BIGINT         NOT NULL,
    tenant_id        BIGINT         NOT NULL,
    owner_id         BIGINT         NOT NULL,
    listing_title    VARCHAR(150)   NOT NULL,
    category_code    VARCHAR(20)    NOT NULL,
    unit_label       VARCHAR(50),
    start_date       DATE           NOT NULL,
    end_date         DATE           NOT NULL,
    adults           SMALLINT       NOT NULL DEFAULT 1,
    children         SMALLINT       NOT NULL DEFAULT 0,
    guest_name       VARCHAR(100)   NOT NULL,
    guest_email      VARCHAR(150),
    guest_phone      VARCHAR(25),
    unit_price       NUMERIC(12,2)  NOT NULL,
    price_unit       VARCHAR(10)    NOT NULL,
    quantity         SMALLINT       NOT NULL,
    subtotal         NUMERIC(12,2)  NOT NULL,
    discount_amount  NUMERIC(12,2)  NOT NULL DEFAULT 0,
    taxes_fees       NUMERIC(12,2)  NOT NULL DEFAULT 0,
    total            NUMERIC(12,2)  NOT NULL,
    payment_method   VARCHAR(20)    NOT NULL DEFAULT 'PAY_AT_PROPERTY',
    payment_status   VARCHAR(10)    NOT NULL DEFAULT 'UNPAID',
    policy_snapshot  TEXT,
    status           VARCHAR(20)    NOT NULL DEFAULT 'CONFIRMED',
    checked_in_at    TIMESTAMPTZ,
    cancelled_at     TIMESTAMPTZ,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_bookings_category_code CHECK (category_code IN ('RENTAL', 'STAY', 'TRAVEL')),
    CONSTRAINT chk_bookings_dates CHECK (end_date >= start_date),
    CONSTRAINT chk_bookings_adults_value CHECK (adults >= 1),
    CONSTRAINT chk_bookings_children_value CHECK (children >= 0),
    CONSTRAINT chk_bookings_unit_price_value CHECK (unit_price >= 0),
    CONSTRAINT chk_bookings_price_unit CHECK (price_unit IN ('HOUR', 'DAY', 'NIGHT', 'MONTH')),
    CONSTRAINT chk_bookings_quantity_value CHECK (quantity > 0),
    CONSTRAINT chk_bookings_subtotal_value CHECK (subtotal >= 0),
    CONSTRAINT chk_bookings_discount_amount_value CHECK (discount_amount >= 0),
    CONSTRAINT chk_bookings_taxes_fees_value CHECK (taxes_fees >= 0),
    CONSTRAINT chk_bookings_total_value CHECK (total >= 0),
    CONSTRAINT chk_bookings_total_sum CHECK (total = subtotal - discount_amount + taxes_fees),
    CONSTRAINT chk_bookings_payment_method CHECK (payment_method IN ('PAY_AT_PROPERTY', 'KHQR')),
    CONSTRAINT chk_bookings_payment_status CHECK (payment_status IN ('UNPAID', 'PAID', 'REFUNDED')),
    CONSTRAINT chk_bookings_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX idx_bookings_tenant_id ON bookings (tenant_id);
CREATE INDEX idx_bookings_owner_id_created_at ON bookings (owner_id, created_at);
CREATE INDEX idx_bookings_listing_id_start_date_end_date ON bookings (listing_id, start_date, end_date);
