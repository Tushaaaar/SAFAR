-- Gate G1 Cross-Block Referential Integrity Constraints (Idempotent across V10..V70)

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_verification_logs_tourist') THEN
        ALTER TABLE verification_logs
            ADD CONSTRAINT fk_verification_logs_tourist
            FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_verification_logs_operator') THEN
        ALTER TABLE verification_logs
            ADD CONSTRAINT fk_verification_logs_operator
            FOREIGN KEY (operator_user_id) REFERENCES users(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_otp_challenges_tourist') THEN
        ALTER TABLE otp_challenges
            ADD CONSTRAINT fk_otp_challenges_tourist
            FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_otp_challenges_operator') THEN
        ALTER TABLE otp_challenges
            ADD CONSTRAINT fk_otp_challenges_operator
            FOREIGN KEY (operator_user_id) REFERENCES users(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_operator_orgs_owner') THEN
        ALTER TABLE operator_orgs
            ADD CONSTRAINT fk_operator_orgs_owner
            FOREIGN KEY (owner_user_id) REFERENCES users(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_trips_tourist') THEN
        ALTER TABLE trips
            ADD CONSTRAINT fk_trips_tourist
            FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_trips_operator') THEN
        ALTER TABLE trips
            ADD CONSTRAINT fk_trips_operator
            FOREIGN KEY (operator_user_id) REFERENCES users(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_trips_booking') THEN
        ALTER TABLE trips
            ADD CONSTRAINT fk_trips_booking
            FOREIGN KEY (booking_id) REFERENCES bookings(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_location_pings_tourist') THEN
        ALTER TABLE location_pings
            ADD CONSTRAINT fk_location_pings_tourist
            FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_incidents_tourist') THEN
        ALTER TABLE incidents
            ADD CONSTRAINT fk_incidents_tourist
            FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_incidents_trip') THEN
        ALTER TABLE incidents
            ADD CONSTRAINT fk_incidents_trip
            FOREIGN KEY (trip_id) REFERENCES trips(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_incident_events_actor') THEN
        ALTER TABLE incident_events
            ADD CONSTRAINT fk_incident_events_actor
            FOREIGN KEY (actor_user_id) REFERENCES users(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_anomaly_scores_tourist') THEN
        ALTER TABLE anomaly_scores
            ADD CONSTRAINT fk_anomaly_scores_tourist
            FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_anomaly_scores_trip') THEN
        ALTER TABLE anomaly_scores
            ADD CONSTRAINT fk_anomaly_scores_trip
            FOREIGN KEY (trip_id) REFERENCES trips(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_bookings_tourist') THEN
        ALTER TABLE bookings
            ADD CONSTRAINT fk_bookings_tourist
            FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_bookings_trip') THEN
        ALTER TABLE bookings
            ADD CONSTRAINT fk_bookings_trip
            FOREIGN KEY (trip_id) REFERENCES trips(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_bookings_verification_log') THEN
        ALTER TABLE bookings
            ADD CONSTRAINT fk_bookings_verification_log
            FOREIGN KEY (verification_log_id) REFERENCES verification_logs(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_payment_tx_booking') THEN
        ALTER TABLE payment_transactions
            ADD CONSTRAINT fk_payment_tx_booking
            FOREIGN KEY (booking_id) REFERENCES bookings(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_payment_tx_tourist') THEN
        ALTER TABLE payment_transactions
            ADD CONSTRAINT fk_payment_tx_tourist
            FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_ledger_entries_booking') THEN
        ALTER TABLE ledger_entries
            ADD CONSTRAINT fk_ledger_entries_booking
            FOREIGN KEY (booking_id) REFERENCES bookings(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_settlements_booking') THEN
        ALTER TABLE settlements
            ADD CONSTRAINT fk_settlements_booking
            FOREIGN KEY (booking_id) REFERENCES bookings(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_settlements_org') THEN
        ALTER TABLE settlements
            ADD CONSTRAINT fk_settlements_org
            FOREIGN KEY (org_id) REFERENCES operator_orgs(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_settlements_hold_incident') THEN
        ALTER TABLE settlements
            ADD CONSTRAINT fk_settlements_hold_incident
            FOREIGN KEY (hold_incident_id) REFERENCES incidents(id);
    END IF;
END
$$;
