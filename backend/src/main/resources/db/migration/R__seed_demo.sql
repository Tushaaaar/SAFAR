-- seed-revision: 2
-- SAFAR v3.3 Repeatable Deterministic Demo Seed (Guarded per table for out-of-order Flyway merges)

DO $$
BEGIN
    IF to_regclass('public.users') IS NOT NULL THEN
        INSERT INTO users (id, username, password_hash, role, sub_role, active)
        VALUES
            ('11111111-1111-1111-1111-111111111101', 'booth1',   '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'SAFETY',   'BOOTH',  TRUE),
            ('11111111-1111-1111-1111-111111111102', 'police1',  '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'SAFETY',   'POLICE', TRUE),
            ('11111111-1111-1111-1111-111111111103', 'hotel1',   '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'OPERATOR', 'HOTEL',  TRUE),
            ('11111111-1111-1111-1111-111111111104', 'cab1',     '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'OPERATOR', 'CAB',    TRUE),
            ('11111111-1111-1111-1111-111111111105', 'tourist1', '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'TOURIST',  NULL,     TRUE),
            ('11111111-1111-1111-1111-111111111106', 'bike1',    '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'OPERATOR', 'BIKE',   TRUE)
        ON CONFLICT (username) DO NOTHING;
    END IF;

    IF to_regclass('public.tourist_profiles') IS NOT NULL THEN
        INSERT INTO tourist_profiles (
            id, user_id, tourist_code, full_name, nationality, is_foreign,
            doc_type, doc_number_encrypted, doc_blind_index, photo_url,
            phone, emergency_contact, safe_pin_hash, distress_pin_hash,
            tracking_consent, consent_at, status, expires_at,
            record_hash, chain_sync_status, blockchain_tx_hash
        )
        VALUES (
            '22222222-2222-2222-2222-222222222201',
            '11111111-1111-1111-1111-111111111105',
            'SAFAR-2026-0001',
            'Emily Watson',
            'GB',
            TRUE,
            'PASSPORT',
            'AQIDBAUGBwgJCgsMndXXui2qvuVPA92CWy9RhIiG1dEePC0UJCuHzD8=',
            '48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878',
            NULL,
            '+44-7700-900123',
            '+44-7700-900999',
            '$2a$10$z3ChtWUT49qQUYaPuxQqnuUAn4MbczEXKaOQQLUt/jBnPJ3tAcgKO',
            '$2a$10$6BKYvDDoSczLYRe.kVIRCe8b4bF9kBFUX7MIfxg4sGgGKTglPkIlO',
            TRUE,
            TIMESTAMPTZ '2026-12-27T00:00:00Z',
            'ACTIVE',
            TIMESTAMPTZ '2027-12-31T23:59:59Z',
            '8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169',
            'ANCHORED',
            '0xseed000000000000000000000000000000000000000000000000000000000001'
        )
        ON CONFLICT (tourist_code) DO NOTHING;
    END IF;

    IF to_regclass('public.commission_rules') IS NOT NULL THEN
        INSERT INTO commission_rules (category, rate_bps, gst_on_comm_bps, ecom_tcs_bps)
        VALUES
            ('HOTEL', 1000, 1800, 50),
            ('CAB',   1200, 1800, 50),
            ('BIKE',  1500, 1800, 50),
            ('TOUR',  1500, 1800, 50)
        ON CONFLICT (category) DO NOTHING;
    END IF;

    IF to_regclass('public.operator_orgs') IS NOT NULL THEN
        INSERT INTO operator_orgs (id, owner_user_id, org_name, category, city, gstin, razorpay_linked_account_id, verified_badge)
        VALUES
            ('33333333-3333-3333-3333-333333333301', '11111111-1111-1111-1111-111111111103', 'Pinewood Heritage Homestay',       'HOTEL', 'Shillong', '17AABCP1234H1Z5', 'acc_test_hotel_01', TRUE),
            ('33333333-3333-3333-3333-333333333302', '11111111-1111-1111-1111-111111111104', 'Khasi Hills Safe Cabs',            'CAB',   'Shillong', '17AABCK5678C1Z2', 'acc_test_cab_02',   TRUE),
            ('33333333-3333-3333-3333-333333333303', '11111111-1111-1111-1111-111111111106', 'Shillong Himalayan Bike Rentals',  'BIKE',  'Shillong', '17AABCS9012B1Z9', 'acc_test_bike_03',  TRUE)
        ON CONFLICT (id) DO NOTHING;
    END IF;

    IF to_regclass('public.listings') IS NOT NULL THEN
        INSERT INTO listings (id, org_id, title, category, description, price_paise, default_route_json, location, active)
        VALUES
            (
                '44444444-4444-4444-4444-444444444401',
                '33333333-3333-3333-3333-333333333301',
                'Pinewood Heritage Homestay (Deluxe Suite)',
                'HOTEL',
                'SAFAR-Verified heritage stay near Ward''s Lake, Shillong with Zero-PII QR check-in.',
                400000,
                NULL,
                ST_SetSRID(ST_MakePoint(91.8868, 25.5754), 4326),
                TRUE
            ),
            (
                '44444444-4444-4444-4444-444444444402',
                '33333333-3333-3333-3333-333333333302',
                'Guwahati Airport -> Shillong Safe Cab',
                'CAB',
                'Live PostGIS route-monitored hill corridor cab with dead-zone signal-loss watch.',
                200000,
                '[[26.1061,91.5859],[25.9060,91.8780],[25.7360,91.8930],[25.5788,91.8933]]',
                ST_SetSRID(ST_MakePoint(91.8933, 25.5788), 4326),
                TRUE
            ),
            (
                '44444444-4444-4444-4444-444444444403',
                '33333333-3333-3333-3333-333333333303',
                'Royal Enfield Himalayan (1 Day)',
                'BIKE',
                '6-digit Dual-Factor OTP protected adventure rental in Shillong.',
                100000,
                NULL,
                ST_SetSRID(ST_MakePoint(91.8991, 25.5712), 4326),
                TRUE
            ),
            (
                '44444444-4444-4444-4444-444444444404',
                '33333333-3333-3333-3333-333333333301',
                'Cherrapunji Living Root Bridge Guided Tour',
                'TOUR',
                'Full-day guided Sohra eco-trail with verified local safety escort.',
                150000,
                NULL,
                ST_SetSRID(ST_MakePoint(91.7320, 25.2702), 4326),
                TRUE
            )
        ON CONFLICT (id) DO NOTHING;
    END IF;

    IF to_regclass('public.risk_zones') IS NOT NULL THEN
        INSERT INTO risk_zones (id, name, severity, boundary, active)
        VALUES (
            '55555555-5555-5555-5555-555555555501',
            'Mawkdok Gorge Landslide Zone',
            'HIGH',
            ST_GeomFromText(
                'POLYGON((91.7800 25.4200, 91.8200 25.4200, 91.8200 25.4550, 91.7800 25.4550, 91.7800 25.4200))',
                4326
            ),
            TRUE
        )
        ON CONFLICT (id) DO NOTHING;
    END IF;
END
$$;
