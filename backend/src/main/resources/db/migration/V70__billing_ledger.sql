CREATE TABLE IF NOT EXISTS commission_rules (
    category VARCHAR(20) PRIMARY KEY,
    rate_bps INT NOT NULL CHECK (rate_bps >= 0 AND rate_bps <= 10000),
    gst_on_comm_bps INT NOT NULL DEFAULT 1800,
    ecom_tcs_bps INT NOT NULL DEFAULT 50,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS payment_transactions (
    id UUID PRIMARY KEY,
    booking_id UUID NOT NULL,
    tourist_id UUID NOT NULL,
    gateway_mode VARCHAR(16) NOT NULL CHECK (gateway_mode IN ('RAZORPAY', 'SANDBOX')),
    gateway_order_id VARCHAR(64) UNIQUE NOT NULL,
    gateway_payment_id VARCHAR(64),
    gateway_signature VARCHAR(160),
    amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
    currency CHAR(3) NOT NULL DEFAULT 'INR',
    status VARCHAR(16) NOT NULL DEFAULT 'CREATED' CHECK (status IN ('CREATED', 'CAPTURED', 'FAILED', 'REFUNDED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    captured_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_payment_tx_booking ON payment_transactions (booking_id);

CREATE TABLE IF NOT EXISTS ledger_entries (
    id BIGSERIAL PRIMARY KEY,
    entry_group_id UUID NOT NULL,
    booking_id UUID NOT NULL,
    account_code VARCHAR(32) NOT NULL CHECK (
        account_code IN (
            '1000_ESCROW_CASH',
            '4000_SAFAR_COMMISSION_REV',
            '2100_GST_PAYABLE',
            '2200_TCS_PAYABLE',
            '2000_OPERATOR_PAYABLE'
        )
    ),
    debit_paise BIGINT NOT NULL DEFAULT 0 CHECK (debit_paise >= 0),
    credit_paise BIGINT NOT NULL DEFAULT 0 CHECK (credit_paise >= 0),
    note TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_ledger_entries_booking ON ledger_entries (booking_id);
CREATE INDEX IF NOT EXISTS idx_ledger_entries_group ON ledger_entries (entry_group_id);

CREATE OR REPLACE FUNCTION prevent_ledger_entries_mutation()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'ledger_entries is append-only';
END;
$$;

DROP TRIGGER IF EXISTS trg_ledger_entries_immutable ON ledger_entries;
CREATE TRIGGER trg_ledger_entries_immutable
BEFORE UPDATE OR DELETE ON ledger_entries
FOR EACH ROW
EXECUTE FUNCTION prevent_ledger_entries_mutation();

CREATE TABLE IF NOT EXISTS settlements (
    id UUID PRIMARY KEY,
    booking_id UUID UNIQUE NOT NULL,
    org_id UUID NOT NULL,
    gross_paise BIGINT NOT NULL,
    safar_commission_paise BIGINT NOT NULL,
    gst_paise BIGINT NOT NULL,
    tcs_paise BIGINT NOT NULL,
    operator_net_paise BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ESCROW_HELD' CHECK (
        status IN ('ESCROW_HELD', 'RELEASED', 'ON_HOLD_SAFETY', 'REFUNDED')
    ),
    hold_incident_id UUID,
    hold_reason TEXT,
    invoice_no VARCHAR(32) UNIQUE NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    released_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_settlements_org_status ON settlements (org_id, status);
