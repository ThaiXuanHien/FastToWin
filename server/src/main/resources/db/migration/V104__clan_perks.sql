-- ADR 0004: clan perks. Clan experience earned from members' rewarded matches (capped per member per day)
-- and the daily clan chest.

-- One row per member, clan and Vietnam day; amount never passes ClanPerks.MATCH_EXPERIENCE_DAILY_CAP.
-- A row (even with amount 0 once the cap is reached) also means "played a rewarded match for this clan today" (chest condition).
CREATE TABLE clan_match_experience (
    clan_id UUID NOT NULL REFERENCES clans(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    day DATE NOT NULL,
    amount INTEGER NOT NULL CHECK (amount >= 0),
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (clan_id, day, user_id)
);

CREATE INDEX clan_match_experience_user_idx ON clan_match_experience (user_id, day);

-- One chest per player and day (whatever the clan); the wallet row uses source_id = day.
CREATE TABLE clan_chest_claims (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    day DATE NOT NULL,
    clan_id UUID NOT NULL REFERENCES clans(id) ON DELETE CASCADE,
    clan_level INTEGER NOT NULL,
    gold INTEGER NOT NULL CHECK (gold >= 0),
    gems INTEGER NOT NULL CHECK (gems >= 0),
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, day)
);

CREATE INDEX clan_chest_claims_clan_idx ON clan_chest_claims (clan_id, day);

-- Chest rewards count as earned income, like missions, card events and the lucky wheel.
CREATE OR REPLACE FUNCTION update_lifetime_earned_assets()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.source_type IN (
        'MATCH', 'DAILY_CHECK_IN', 'MISSION', 'ACHIEVEMENT',
        'SEASON_REWARD', 'CLAN_QUEST', 'TOURNAMENT_PRIZE', 'CARD_EVENT', 'LUCKY_WHEEL', 'CLAN_CHEST'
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

-- Clans give up to 3 free wheel spins a day; the per-player advisory lock in JdbcLuckyWheelStore.spin already
-- serialises the count check, so the "one FREE spin a day" index goes.
DROP INDEX IF EXISTS lucky_wheel_spins_one_free_per_day;
CREATE INDEX IF NOT EXISTS lucky_wheel_spins_free_day_idx ON lucky_wheel_spins (user_id, spin_day) WHERE source = 'FREE';
