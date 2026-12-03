-- ============================================================================
-- Non-Destructive Migration: PostgreSQL OTP Storage & JWT Session Versioning
-- Safe to run on Neon PostgreSQL (preserves all existing users & financial data)
-- ============================================================================

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS token_version INTEGER DEFAULT 0;

CREATE TABLE IF NOT EXISTS otp_verifications (
    id                      BIGSERIAL PRIMARY KEY,
    email                   VARCHAR(255) NOT NULL,
    purpose                 VARCHAR(32) NOT NULL,
    otp_hash                VARCHAR(128) NOT NULL,
    expires_at              TIMESTAMPTZ NOT NULL,
    attempts                INTEGER NOT NULL DEFAULT 0,
    used                    BOOLEAN NOT NULL DEFAULT FALSE,
    invalidated             BOOLEAN NOT NULL DEFAULT FALSE,
    reset_token_hash        VARCHAR(128),
    reset_token_expires_at  TIMESTAMPTZ,
    reset_token_used        BOOLEAN NOT NULL DEFAULT FALSE,
    delivery_status         VARCHAR(20) DEFAULT 'PENDING',
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE otp_verifications
    ADD COLUMN IF NOT EXISTS delivery_status VARCHAR(20) DEFAULT 'PENDING';

CREATE INDEX IF NOT EXISTS idx_otp_email_purpose_created
    ON otp_verifications(email, purpose, created_at DESC);
