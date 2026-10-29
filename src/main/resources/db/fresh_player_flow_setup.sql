-- Fresh local setup for testing as ordinary players.
-- Run this after clean_test_all_data.sql if you want to keep the current
-- temporary quest reward setting where prestige quests grant 20 prestige.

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
source D:/ES/src/main/resources/db/quest_prestige_20_test.sql;

SELECT 'fresh_player_flow_setup done' AS message;
