-- Internal test accounts (owner request 2026-12-01): an Owner flags a production account so it can
-- test freely without distorting real numbers. Read paths exclude flagged accounts from admin
-- metrics, analytics and public leaderboards; matchmaking pairs them only with each other.
ALTER TABLE users ADD COLUMN is_test_account BOOLEAN NOT NULL DEFAULT FALSE;

-- Flagged accounts are few; a partial index keeps every exclusion lookup cheap.
CREATE INDEX users_test_account_idx ON users (id) WHERE is_test_account;
