-- One-command local setup for normal gameplay flow testing.
-- Run in the equestria_star database:
-- source D:/ES/src/main/resources/db/dev_flow_setup.sql;

source D:/ES/src/main/resources/db/quest_test_seed.sql;
source D:/ES/src/main/resources/db/partner_test_seed.sql;
source D:/ES/src/main/resources/db/partner_runtime_schema.sql;
source D:/ES/src/main/resources/db/history_event_schema.sql;
source D:/ES/src/main/resources/db/boss_test_seed.sql;
source D:/ES/src/main/resources/db/boss_reward_schema.sql;
source D:/ES/src/main/resources/db/boss_runtime_schema.sql;
source D:/ES/src/main/resources/db/quest_point_test_seed.sql;
source D:/ES/src/main/resources/db/formal_map_seed.sql;
source D:/ES/src/main/resources/db/quest_full_social_check_seed.sql;
source D:/ES/src/main/resources/db/game_flow_test_reset.sql;

SELECT 'dev_flow_setup done' AS message;

SELECT
    id,
    status,
    current_round,
    current_turn_user_id,
    state_version,
    winner_user_id
FROM game_session
WHERE id = 1;

SELECT
    gp.id,
    gp.user_id,
    gp.turn_order,
    gp.current_cell_id,
    gp.coins,
    gp.prestige,
    gp.current_speed_points,
    gp.current_social_points
FROM game_player gp
WHERE gp.game_id = 1
ORDER BY gp.turn_order;

SELECT
    quest_code,
    trigger_type,
    reward_coins,
    reward_prestige,
    enabled
FROM quest_config
WHERE trigger_type IN (
    'WORK',
    'RECRUIT_PARTNER',
    'ARRIVE_QUEST_POINT',
    'ARRIVE_QUEST_POINT_WITH_PARTNER',
    'FULL_SOCIAL_CHECK'
)
ORDER BY trigger_type, quest_code;
