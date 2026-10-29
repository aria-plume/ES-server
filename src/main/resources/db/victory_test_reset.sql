-- Reset game 1 to test victory by prestige.
-- Player 1 starts at 9 prestige on a quest point with full social points.
-- Running QUEST_FULL_SOCIAL_CHECK with a low difficulty should finish the game.

SOURCE D:/ES/src/main/resources/db/partner_runtime_schema.sql;
SOURCE D:/ES/src/main/resources/db/history_event_schema.sql;
SOURCE D:/ES/src/main/resources/db/boss_runtime_schema.sql;

DELETE pq
FROM `player_quest` pq
INNER JOIN `quest_config` qc ON pq.`quest_id` = qc.`id`
WHERE pq.`game_id` = 1
AND qc.`trigger_type` = 'FULL_SOCIAL_CHECK';

DELETE FROM `game_action_log`
WHERE `game_id` = 1;

DELETE FROM `game_check_log`
WHERE `game_id` = 1;

DELETE FROM `game_event_log`
WHERE `game_id` = 1;

DELETE FROM `game_boss`
WHERE `game_id` = 1;

DELETE FROM `player_partner`
WHERE `game_id` = 1;

DELETE FROM `player_partner_offer`
WHERE `game_id` = 1;

DELETE FROM `game_partner_card`
WHERE `game_id` = 1;

UPDATE `game_session`
SET
    `status` = 'RUNNING',
    `current_round` = 1,
    `current_turn_user_id` = 3,
    `state_version` = 1,
    `winner_user_id` = NULL,
    `ended_at` = NULL
WHERE `id` = 1;

UPDATE `game_player` gp
INNER JOIN `character_config` cc ON gp.`initial_character_id` = cc.`id`
SET
    gp.`current_cell_id` = CASE WHEN gp.`id` = 1 THEN 3 ELSE 1 END,
    gp.`coins` = 0,
    gp.`prestige` = CASE WHEN gp.`id` = 1 THEN 9 ELSE 0 END,
    gp.`current_speed_points` = cc.`attr_speed`,
    gp.`current_social_points` = cc.`attr_social`,
    gp.`is_connected` = 1,
    gp.`disconnected_at` = NULL
WHERE gp.`game_id` = 1;

INSERT INTO `game_partner_card` (`game_id`, `partner_id`, `card_status`)
SELECT
    1,
    pc.`id`,
    'DECK'
FROM `partner_config` pc
WHERE pc.`enabled` = 1
  AND pc.`partner_type` = 'NORMAL';
