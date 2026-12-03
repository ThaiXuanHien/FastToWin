-- #173: admin-created avatar frames (avatar_frames, V87) used to be unlocked for every player.
-- From now on they are unlocked only by a FRAME receipt in player_cosmetics. Keep the frame for
-- anyone who is wearing one right now so nobody is silently unequipped by this release.
-- Built-in frames (progress/season based) are excluded: a receipt would change their unlock rules.
-- Keep this list in sync with builtInAvatarFrames (AvatarFrameCatalog.kt); a test checks it.
INSERT INTO player_cosmetics (user_id, cosmetic_id, cosmetic_type, acquired_at)
SELECT ps.user_id, ps.equipped_frame_id, 'FRAME', CURRENT_TIMESTAMP
FROM player_stats ps
JOIN avatar_frames af ON af.id = ps.equipped_frame_id
WHERE ps.equipped_frame_id NOT IN (
    'frame_default', 'frame_bronze', 'frame_silver', 'frame_gold', 'frame_perfect', 'frame_persistent',
    'frame_platinum', 'frame_master',
    'frame_challenger', 'frame_champion', 'frame_diamond', 'frame_dragon_might', 'frame_emperor',
    'frame_glory', 'frame_immortal', 'frame_legend', 'frame_lightning', 'frame_peerless',
    'frame_speed_shadow', 'frame_supreme', 'frame_unyielding', 'frame_veteran', 'frame_warrior',
    'frame_wildfire'
)
ON CONFLICT (user_id, cosmetic_id) DO NOTHING;
