-- Issue #187: friend invites are rewarded after the new player finishes 3 online matches and
-- verifies their email. Reuses the V85 tables that production already has.
ALTER TABLE player_referrals
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN qualifying_matches INTEGER NOT NULL DEFAULT 0 CHECK (qualifying_matches >= 0),
    ADD COLUMN invitee_rewarded BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE player_referrals
    ADD CONSTRAINT player_referrals_invitee_rewarded_completed
    CHECK (NOT invitee_rewarded OR completed_at IS NOT NULL);

CREATE INDEX player_referrals_inviter_created_idx ON player_referrals (inviter_id, created_at DESC);

-- One row. Admins change the rewards without a deploy; changes apply to later completions.
CREATE TABLE referral_settings (
    id SMALLINT PRIMARY KEY CHECK (id = 1),
    enabled BOOLEAN NOT NULL,
    inviter_gold INTEGER NOT NULL CHECK (inviter_gold BETWEEN 0 AND 100000),
    inviter_gems INTEGER NOT NULL CHECK (inviter_gems BETWEEN 0 AND 10000),
    invitee_gold INTEGER NOT NULL CHECK (invitee_gold BETWEEN 0 AND 100000),
    invitee_gems INTEGER NOT NULL CHECK (invitee_gems BETWEEN 0 AND 10000),
    monthly_limit INTEGER NOT NULL CHECK (monthly_limit BETWEEN 0 AND 100),
    version INTEGER NOT NULL CHECK (version > 0),
    updated_at TIMESTAMPTZ NOT NULL
);

INSERT INTO referral_settings (id, enabled, inviter_gold, inviter_gems, invitee_gold, invitee_gems, monthly_limit, version, updated_at)
VALUES (1, TRUE, 500, 0, 300, 0, 5, 1, CURRENT_TIMESTAMP);
