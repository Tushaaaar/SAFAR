CREATE TABLE IF NOT EXISTS operator_orgs (
    id UUID PRIMARY KEY,
    owner_user_id UUID UNIQUE NOT NULL,
    org_name VARCHAR(120) NOT NULL,
    category VARCHAR(20) NOT NULL CHECK (category IN ('HOTEL', 'CAB', 'BIKE', 'TOUR')),
    city VARCHAR(64) NOT NULL DEFAULT 'Shillong',
    gstin VARCHAR(20),
    razorpay_linked_account_id VARCHAR(40),
    verified_badge BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS listings (
    id UUID PRIMARY KEY,
    org_id UUID NOT NULL REFERENCES operator_orgs(id),
    title VARCHAR(140) NOT NULL,
    category VARCHAR(20) NOT NULL CHECK (category IN ('HOTEL', 'CAB', 'BIKE', 'TOUR')),
    description TEXT,
    price_paise BIGINT NOT NULL CHECK (price_paise > 0),
    default_route_json TEXT,
    location GEOMETRY(Point, 4326),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_listings_location_gist
    ON listings USING GIST (location);

CREATE INDEX IF NOT EXISTS idx_listings_category_active
    ON listings (category, active);

CREATE TABLE IF NOT EXISTS bookings (
    id UUID PRIMARY KEY,
    booking_code VARCHAR(28) UNIQUE NOT NULL,
    tourist_id UUID NOT NULL,
    org_id UUID NOT NULL REFERENCES operator_orgs(id),
    listing_id UUID NOT NULL REFERENCES listings(id),
    trip_id UUID,
    verification_log_id UUID,
    units INT NOT NULL DEFAULT 1 CHECK (units >= 1),
    gross_paise BIGINT NOT NULL,
    commission_bps INT NOT NULL,
    commission_paise BIGINT NOT NULL,
    gst_paise BIGINT NOT NULL,
    tcs_paise BIGINT NOT NULL,
    operator_net_paise BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING_PAYMENT' CHECK (
        status IN (
            'PENDING_PAYMENT',
            'CONFIRMED',
            'CHECKED_IN',
            'IN_TRANSIT',
            'COMPLETED',
            'CANCELLED',
            'DISPUTED'
        )
    ),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_bookings_tourist_status
    ON bookings (tourist_id, status);

CREATE INDEX IF NOT EXISTS idx_bookings_org_status
    ON bookings (org_id, status);
