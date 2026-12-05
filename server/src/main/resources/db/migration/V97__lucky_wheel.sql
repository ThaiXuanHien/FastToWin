-- Vòng quay may mắn (issue #189). V96 is taken by the referral branch (#187).

-- Published wheel configurations. Rows are immutable: an admin publishes a new version that takes
-- effect at effective_from; the live configuration is the latest version whose effective_from has passed.
CREATE TABLE lucky_wheel_configs (
    version INTEGER PRIMARY KEY CHECK (version > 0),
    definition JSONB NOT NULL,
    effective_from TIMESTAMPTZ NOT NULL,
    published_by VARCHAR(64) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX lucky_wheel_configs_effective_idx ON lucky_wheel_configs (effective_from DESC, version DESC);

-- One row per spin. The unique request id makes retries return the first result;
-- the partial index allows exactly one free spin per player per Vietnam day.
CREATE TABLE lucky_wheel_spins (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    request_id VARCHAR(128) NOT NULL,
    spin_day DATE NOT NULL,
    source VARCHAR(8) NOT NULL CHECK (source IN ('FREE', 'AD')),
    config_version INTEGER NOT NULL REFERENCES lucky_wheel_configs(version),
    slot_index SMALLINT NOT NULL CHECK (slot_index >= 0),
    reward JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (user_id, request_id)
);

CREATE UNIQUE INDEX lucky_wheel_spins_one_free_per_day ON lucky_wheel_spins (user_id, spin_day) WHERE source = 'FREE';
CREATE INDEX lucky_wheel_spins_recent_idx ON lucky_wheel_spins (user_id, created_at DESC);
CREATE INDEX lucky_wheel_spins_day_idx ON lucky_wheel_spins (spin_day);

-- Rewarded ads now say what they pay for: online play quota (existing) or one lucky wheel spin.
ALTER TABLE admob_rewarded_sessions
    ADD COLUMN purpose VARCHAR(16) NOT NULL DEFAULT 'PLAY_QUOTA';
ALTER TABLE admob_rewarded_sessions
    ADD CONSTRAINT admob_rewarded_sessions_purpose_check CHECK (purpose IN ('PLAY_QUOTA', 'LUCKY_WHEEL'));

-- A verified LUCKY_WHEEL ad grants one spin credit, usable only on the Vietnam day it was earned.
CREATE TABLE lucky_wheel_ad_credits (
    session_id VARCHAR(64) PRIMARY KEY REFERENCES admob_rewarded_sessions(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    credit_day DATE NOT NULL,
    granted_at TIMESTAMPTZ NOT NULL,
    spin_id UUID UNIQUE REFERENCES lucky_wheel_spins(id) ON DELETE CASCADE
);

CREATE INDEX lucky_wheel_ad_credits_day_idx ON lucky_wheel_ad_credits (user_id, credit_day);

-- Wheel rewards count as earned income, like missions and card events.
CREATE OR REPLACE FUNCTION update_lifetime_earned_assets()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.source_type IN (
        'MATCH', 'DAILY_CHECK_IN', 'MISSION', 'ACHIEVEMENT',
        'SEASON_REWARD', 'CLAN_QUEST', 'TOURNAMENT_PRIZE', 'CARD_EVENT', 'LUCKY_WHEEL'
    ) THEN
        UPDATE player_stats
        SET lifetime_earned_gold = lifetime_earned_gold + GREATEST(NEW.gold_delta, 0),
            lifetime_earned_gems = lifetime_earned_gems + GREATEST(NEW.gems_delta, 0),
            lifetime_earned_gold_reached_at = CASE
                WHEN NEW.gold_delta > 0 THEN NEW.created_at
                ELSE lifetime_earned_gold_reached_at
            END,
            lifetime_earned_gems_reached_at = CASE
                WHEN NEW.gems_delta > 0 THEN NEW.created_at
                ELSE lifetime_earned_gems_reached_at
            END
        WHERE user_id = NEW.user_id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
