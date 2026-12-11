-- 11/12/2026: ranked matches are unlimited, so banked play credits have no use any more (owner decision).
-- Every remaining credit is refunded at the price of the current packs, 2 Gems per play, and the balance is
-- cleared. The wallet row records the refund once per player (source_id is fixed, and the unique
-- (user_id, source_type, source_id) constraint stops a second refund).
INSERT INTO wallet_transactions (id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta, play_credit_delta, created_at)
SELECT gen_random_uuid(), user_id, 'PLAY_CREDIT_REFUND', 'ranked-unlimited-2026-12',
       0, LEAST(play_credits * 2, 1000000000)::INTEGER, 0, -LEAST(play_credits, 1000000000)::INTEGER, CURRENT_TIMESTAMP
FROM player_stats
WHERE play_credits > 0;

UPDATE player_stats
SET gems = gems + LEAST(play_credits * 2, 1000000000)::INTEGER,
    play_credits = 0
WHERE play_credits > 0;
