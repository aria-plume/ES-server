-- One-command local setup for victory testing.
-- Run in the equestria_star database:
-- source D:/ES/src/main/resources/db/dev_victory_setup.sql;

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
source D:/ES/src/main/resources/db/victory_test_reset.sql;

SELECT 'dev_victory_setup done' AS message;

SELECT
    id,
    status,
    current_round,
    current_turn_user_id,
    state_version,
    winner_user_id,
    ended_at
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
    id,
    map_id,
    cell_id,
    point_code,
    point_name,
    enabled
FROM quest_point_config
ORDER BY id;
