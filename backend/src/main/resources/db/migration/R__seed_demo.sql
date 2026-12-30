-- seed-revision: 3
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

    IF to_regclass('public.bookings') IS NOT NULL
        AND to_regclass('public.tourist_profiles') IS NOT NULL
        AND to_regclass('public.listings') IS NOT NULL THEN
        INSERT INTO bookings (
            id, booking_code, tourist_id, org_id, listing_id, units,
            gross_paise, commission_bps, commission_paise, gst_paise, tcs_paise, operator_net_paise, status
        )
        VALUES (
            '66666666-6666-6666-6666-666666666601',
            'BK-2026-000001',
            '22222222-2222-2222-2222-222222222201',
            '33333333-3333-3333-3333-333333333302',
            '44444444-4444-4444-4444-444444444402',
            1,
            200000,
            1200,
            24000,
            4320,
            1000,
            170680,
            'CONFIRMED'
        )
        ON CONFLICT (id) DO NOTHING;
    END IF;

    IF to_regclass('public.payment_transactions') IS NOT NULL
        AND to_regclass('public.bookings') IS NOT NULL THEN
        INSERT INTO payment_transactions (
            id, booking_id, tourist_id, gateway_mode, gateway_order_id, gateway_payment_id,
            gateway_signature, amount_paise, currency, status, captured_at
        )
        VALUES (
            '77777777-7777-7777-7777-777777777701',
            '66666666-6666-6666-6666-666666666601',
            '22222222-2222-2222-2222-222222222201',
            'SANDBOX',
            'order_sandbox_seed00000001',
            'pay_sandbox_seed00000001',
            'sandbox_sig_order_sandbox_seed00000001_pay_sandbox_seed00000001',
            200000,
            'INR',
            'CAPTURED',
            TIMESTAMPTZ '2026-12-27T01:00:00Z'
        )
        ON CONFLICT (id) DO NOTHING;
    END IF;

    IF to_regclass('public.ledger_entries') IS NOT NULL
        AND to_regclass('public.bookings') IS NOT NULL THEN
        IF NOT EXISTS (
            SELECT 1 FROM ledger_entries WHERE entry_group_id = '88888888-8888-8888-8888-888888888801'
        ) THEN
            INSERT INTO ledger_entries (entry_group_id, booking_id, account_code, debit_paise, credit_paise, note)
            VALUES
                ('88888888-8888-8888-8888-888888888801', '66666666-6666-6666-6666-666666666601', '1000_ESCROW_CASH',          200000, 0,      'Seed Cab capture BK-2026-000001'),
                ('88888888-8888-8888-8888-888888888801', '66666666-6666-6666-6666-666666666601', '4000_SAFAR_COMMISSION_REV', 0,      24000,  'SAFAR 12% cab commission'),
                ('88888888-8888-8888-8888-888888888801', '66666666-6666-6666-6666-666666666601', '2100_GST_PAYABLE',          0,      4320,   '18% GST on platform commission'),
                ('88888888-8888-8888-8888-888888888801', '66666666-6666-6666-6666-666666666601', '2200_TCS_PAYABLE',          0,      1000,   '0.5% e-commerce TCS'),
                ('88888888-8888-8888-8888-888888888801', '66666666-6666-6666-6666-666666666601', '2000_OPERATOR_PAYABLE',     0,      170680, 'Operator net escrow payable');
        END IF;
    END IF;

    IF to_regclass('public.settlements') IS NOT NULL
        AND to_regclass('public.bookings') IS NOT NULL THEN
        INSERT INTO settlements (
            id, booking_id, org_id, gross_paise, safar_commission_paise,
            gst_paise, tcs_paise, operator_net_paise, status, invoice_no
        )
        VALUES (
            '99999999-9999-9999-9999-999999999901',
            '66666666-6666-6666-6666-666666666601',
            '33333333-3333-3333-3333-333333333302',
            200000,
            24000,
            4320,
            1000,
            170680,
            'ESCROW_HELD',
            'INV-2026-000001'
        )
        ON CONFLICT (booking_id) DO NOTHING;
    END IF;
END
$$;
