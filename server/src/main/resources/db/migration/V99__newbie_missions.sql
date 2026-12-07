-- #195: one-time "Tân thủ" missions. The list is fixed in code; this table only holds the rewards
-- admins can tune (applied to later claims). Progress rows are written the first time the server
-- sees a mission completed, so a later unfriend or avatar reset never takes a reward back.
CREATE TABLE newbie_mission_rewards (
    code VARCHAR(32) PRIMARY KEY,
    sort_order SMALLINT NOT NULL,
    reward_gold INTEGER NOT NULL DEFAULT 0 CHECK (reward_gold BETWEEN 0 AND 1000000),
    reward_gems INTEGER NOT NULL DEFAULT 0 CHECK (reward_gems BETWEEN 0 AND 1000000),
    reward_xp INTEGER NOT NULL DEFAULT 0 CHECK (reward_xp BETWEEN 0 AND 1000000),
    version BIGINT NOT NULL DEFAULT 1 CHECK (version > 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO newbie_mission_rewards (code, sort_order, reward_gold, reward_gems, reward_xp) VALUES
    ('NEWBIE_AVATAR', 1, 100, 0, 20),
    ('NEWBIE_FRIEND', 2, 100, 0, 20),
    ('NEWBIE_INVITE', 3, 100, 2, 0),
    ('NEWBIE_CHALLENGE', 4, 100, 0, 20),
    ('NEWBIE_RANKED', 5, 100, 0, 20),
    ('NEWBIE_CLAN', 6, 100, 0, 20),
    ('NEWBIE_WHEEL', 7, 100, 0, 20),
    ('NEWBIE_WHEEL_50', 8, 300, 3, 50),
    ('NEWBIE_DONATE', 9, 100, 0, 20),
    ('NEWBIE_PURCHASE', 10, 500, 0, 50);

CREATE TABLE newbie_mission_progress (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code VARCHAR(32) NOT NULL REFERENCES newbie_mission_rewards(code),
    completed_at TIMESTAMPTZ NOT NULL,
    claimed_at TIMESTAMPTZ,
    PRIMARY KEY (user_id, code)
);

CREATE INDEX newbie_mission_progress_claimed_idx ON newbie_mission_progress (code) WHERE claimed_at IS NOT NULL;
