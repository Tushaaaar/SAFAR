ALTER TABLE verification_logs
    ADD CONSTRAINT fk_verif_tourist FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id),
    ADD CONSTRAINT fk_verif_operator FOREIGN KEY (operator_user_id) REFERENCES users(id);

ALTER TABLE otp_challenges
    ADD CONSTRAINT fk_otp_tourist FOREIGN KEY (tourist_id) REFERENCES tourist_profiles(id),
    ADD CONSTRAINT fk_otp_operator FOREIGN KEY (operator_user_id) REFERENCES users(id);
