-- Provision a real SAFETY (BOOTH/POLICE) or OPERATOR (HOTEL/CAB/BIKE) staff account in production.
-- Usage:
-- docker compose -f docker-compose.prod.yml --env-file .env.prod exec -T postgres psql -U safar -d safar \
--   -v username=police.shillong -v password='ChangeMeStrongPass!' -v role=SAFETY -v sub_role=POLICE \
--   -v org_name='' -v org_category='' -v org_city='' -v org_gstin='' < scripts/create-staff-user.sql
-- For OPERATOR accounts, set role=OPERATOR, sub_role=HOTEL|CAB|BIKE and fill org_name, org_category (=sub_role), org_city, org_gstin.

\set ON_ERROR_STOP on
CREATE EXTENSION IF NOT EXISTS pgcrypto;

BEGIN;
WITH new_user AS (
    INSERT INTO users (id, username, password_hash, role, sub_role, active)
    VALUES (
        gen_random_uuid(),
        :'username',
        crypt(:'password', gen_salt('bf', 10)),
        :'role',
        NULLIF(:'sub_role', ''),
        TRUE
    )
    RETURNING id
)
INSERT INTO operator_orgs (id, owner_user_id, org_name, category, city, gstin, razorpay_linked_account_id, verified_badge)
SELECT
    gen_random_uuid(),
    new_user.id,
    :'org_name',
    :'org_category',
    :'org_city',
    NULLIF(:'org_gstin', ''),
    NULL,
    TRUE
FROM new_user
WHERE :'role' = 'OPERATOR';
COMMIT;

SELECT id, username, role, sub_role, active FROM users WHERE username = :'username';
