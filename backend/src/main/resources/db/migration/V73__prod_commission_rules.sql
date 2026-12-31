INSERT INTO commission_rules (category, rate_bps, gst_on_comm_bps, ecom_tcs_bps)
VALUES
    ('HOTEL', 1000, 1800, 50),
    ('CAB',   1200, 1800, 50),
    ('BIKE',  1500, 1800, 50),
    ('TOUR',  1500, 1800, 50)
ON CONFLICT (category) DO NOTHING;
