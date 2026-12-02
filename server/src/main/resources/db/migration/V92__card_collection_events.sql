-- Themed card collection events (issue #173). One scheduled event may be visible at a time.
CREATE TABLE card_events (
    id UUID PRIMARY KEY,
    version BIGINT NOT NULL CHECK (version > 0),
    state VARCHAR(16) NOT NULL CHECK (state IN ('DRAFT', 'SCHEDULED', 'CANCELLED')),
    definition JSONB NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    claim_ends_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMPTZ,
    CHECK (starts_at < ends_at AND ends_at <= claim_ends_at),
    CONSTRAINT card_events_one_scheduled_window EXCLUDE USING gist (
        tstzrange(starts_at, claim_ends_at, '[)') WITH &&
    ) WHERE (state = 'SCHEDULED')
);

CREATE INDEX card_events_scheduled_window_idx ON card_events (starts_at, claim_ends_at) WHERE state = 'SCHEDULED';

-- Card artwork and banner per event; keyed by card code or 'banner'.
CREATE TABLE card_event_images (
    event_id UUID NOT NULL REFERENCES card_events(id) ON DELETE CASCADE,
    image_key VARCHAR(40) NOT NULL CHECK (image_key ~ '^[a-z0-9]+(_[a-z0-9]+)*$'),
    version INTEGER NOT NULL CHECK (version > 0),
    png BYTEA NOT NULL CHECK (octet_length(png) BETWEEN 1 AND 262144),
    PRIMARY KEY (event_id, image_key)
);

CREATE TABLE card_event_player_cards (
    event_id UUID NOT NULL REFERENCES card_events(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    card_code VARCHAR(40) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity >= 0),
    PRIMARY KEY (event_id, user_id, card_code)
);

-- Every card change is recorded once per source; the unique key makes retries idempotent.
CREATE TABLE card_event_grants (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL REFERENCES card_events(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source_type VARCHAR(16) NOT NULL CHECK (source_type IN ('MATCH', 'CHECK_IN', 'EXCHANGE')),
    source_id VARCHAR(160) NOT NULL,
    slot SMALLINT NOT NULL DEFAULT 1 CHECK (slot > 0),
    card_code VARCHAR(40) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    consumed JSONB,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (event_id, user_id, source_type, source_id, slot)
);

CREATE INDEX card_event_grants_recent_idx ON card_event_grants (event_id, user_id, created_at DESC);

CREATE TABLE card_event_milestone_claims (
    event_id UUID NOT NULL REFERENCES card_events(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    distinct_cards INTEGER NOT NULL CHECK (distinct_cards > 0),
    request_id VARCHAR(128) NOT NULL,
    claimed_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (event_id, user_id, distinct_cards),
    UNIQUE (event_id, user_id, request_id)
);

-- Event milestone rewards count as earned income, like missions.
CREATE OR REPLACE FUNCTION update_lifetime_earned_assets()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.source_type IN (
        'MATCH', 'DAILY_CHECK_IN', 'MISSION', 'ACHIEVEMENT',
        'SEASON_REWARD', 'CLAN_QUEST', 'TOURNAMENT_PRIZE', 'CARD_EVENT'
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
