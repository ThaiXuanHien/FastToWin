-- Lucky wheel spins bought with Gems (5 Gems each, no daily limit). Bought spins never expire and are
-- used after the free spin and ad spins of the day.
CREATE TABLE lucky_wheel_spin_balances (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    bought_spins INTEGER NOT NULL DEFAULT 0 CHECK (bought_spins >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE lucky_wheel_spins DROP CONSTRAINT IF EXISTS lucky_wheel_spins_source_check;
ALTER TABLE lucky_wheel_spins ADD CONSTRAINT lucky_wheel_spins_source_check CHECK (source IN ('FREE', 'AD', 'BOUGHT'));

-- Counting today's rewarded casual matches reads MATCH wallet rows of one player by time.
CREATE INDEX IF NOT EXISTS wallet_transactions_match_user_time_idx
    ON wallet_transactions (user_id, created_at) WHERE source_type = 'MATCH';
