-- #193: "Thần Tài" achievement. Earning 100,000 Gold in total (player_stats.lifetime_earned_gold,
-- the same eligible income the Gold leaderboard uses) unlocks the "Thần Tài" title and avatar frame.
INSERT INTO achievements (
    code, title, description, sort_order, difficulty, target,
    reward_xp, reward_gold, reward_gems, frame_id, title_id, is_active
) VALUES (
    'GOLD_EARNED_100000', 'Thần Tài', 'Kiếm tổng cộng 100.000 Vàng trong game.', 300, 'ELITE', 100000,
    200, 1000, 3, 'frame_god_of_wealth', 'title_god_of_wealth', TRUE
)
ON CONFLICT (code) DO UPDATE SET
    title = EXCLUDED.title,
    description = EXCLUDED.description,
    sort_order = EXCLUDED.sort_order,
    difficulty = EXCLUDED.difficulty,
    target = EXCLUDED.target,
    reward_xp = EXCLUDED.reward_xp,
    reward_gold = EXCLUDED.reward_gold,
    reward_gems = EXCLUDED.reward_gems,
    frame_id = EXCLUDED.frame_id,
    title_id = EXCLUDED.title_id,
    is_active = EXCLUDED.is_active;

-- Players who already passed the threshold get it now, with the same receipts the live grant writes
-- (ACHIEVEMENT wallet row keyed by code, so the live path can never grant it a second time).
CREATE TEMP TABLE god_of_wealth_backfill (user_id UUID PRIMARY KEY) ON COMMIT DROP;

WITH unlocked AS (
    INSERT INTO user_achievements (user_id, achievement_code, unlocked_at, match_id)
    SELECT ps.user_id, 'GOLD_EARNED_100000', CURRENT_TIMESTAMP, NULL
    FROM player_stats ps
    WHERE ps.lifetime_earned_gold >= 100000
    ON CONFLICT (user_id, achievement_code) DO NOTHING
    RETURNING user_id
)
INSERT INTO god_of_wealth_backfill (user_id)
SELECT user_id FROM unlocked;

WITH receipts AS (
    INSERT INTO wallet_transactions (
        id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta, created_at
    )
    SELECT gen_random_uuid(), b.user_id, 'ACHIEVEMENT', 'GOLD_EARNED_100000', 1000, 3, 200, CURRENT_TIMESTAMP
    FROM god_of_wealth_backfill b
    ON CONFLICT (user_id, source_type, source_id) DO NOTHING
    RETURNING user_id
)
UPDATE player_stats ps
SET gold = ps.gold + 1000,
    gems = ps.gems + 3,
    experience_points = ps.experience_points + 200,
    updated_at = CURRENT_TIMESTAMP
FROM receipts
WHERE ps.user_id = receipts.user_id;

INSERT INTO player_cosmetics (user_id, cosmetic_id, cosmetic_type, acquired_at)
SELECT b.user_id, cosmetic.id, cosmetic.type, CURRENT_TIMESTAMP
FROM god_of_wealth_backfill b
CROSS JOIN (VALUES ('frame_god_of_wealth', 'FRAME'), ('title_god_of_wealth', 'TITLE')) AS cosmetic(id, type)
ON CONFLICT (user_id, cosmetic_id) DO NOTHING;
