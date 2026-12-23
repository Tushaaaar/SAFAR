-- Repeatable Flyway seed migration for SAFAR demo accounts and baseline Tourist ID.
-- Guards against partial schemas during out-of-order migration execution.

DO $$
BEGIN
    IF to_regclass('public.users') IS NOT NULL THEN
        INSERT INTO users (id, username, password_hash, role, sub_role, active)
        VALUES
            ('11111111-1111-1111-1111-111111111101', 'booth1',   '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'SAFETY',   'BOOTH',  TRUE),
            ('11111111-1111-1111-1111-111111111102', 'police1',  '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'SAFETY',   'POLICE', TRUE),
            ('11111111-1111-1111-1111-111111111103', 'hotel1',   '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'OPERATOR', 'HOTEL',  TRUE),
            ('11111111-1111-1111-1111-111111111104', 'cab1',     '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'OPERATOR', 'CAB',    TRUE),
            ('11111111-1111-1111-1111-111111111105', 'tourist1', '$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.', 'TOURIST',  NULL,     TRUE)
        ON CONFLICT (username) DO NOTHING;
    END IF;

    IF to_regclass('public.tourist_profiles') IS NOT NULL AND to_regclass('public.users') IS NOT NULL THEN
        INSERT INTO tourist_profiles (
            id,
            user_id,
            tourist_code,
            full_name,
            nationality,
            is_foreign,
            doc_type,
            doc_number_encrypted,
            doc_blind_index,
            photo_url,
            phone,
            emergency_contact,
            safe_pin_hash,
            distress_pin_hash,
            tracking_consent,
            consent_at,
            status,
            expires_at,
            record_hash,
            chain_sync_status,
            blockchain_tx_hash
        )
        SELECT
            '22222222-2222-2222-2222-222222222201'::uuid,
            u.id,
            'SAFAR-2026-0001',
            'Emily Watson',
            'GB',
            TRUE,
            'PASSPORT',
            'encrypted-seed-passport',
            repeat('c', 64),
            NULL,
            '+447700900123',
            '+447700900999',
            '$2a$10$z3ChtWUT49qQUYaPuxQqnuUAn4MbczEXKaOQQLUt/jBnPJ3tAcgKO',
            '$2a$10$6BKYvDDoSczLYRe.kVIRCe8b4bF9kBFUX7MIfxg4sGgGKTglPkIlO',
            TRUE,
            now(),
            'ACTIVE',
            TIMESTAMPTZ '2027-12-31 23:59:59+00',
            repeat('d', 64),
            'PENDING',
            NULL
        FROM users u
        WHERE u.username = 'tourist1'
        ON CONFLICT (tourist_code) DO NOTHING;
    END IF;
END $$;
