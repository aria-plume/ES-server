-- Reset game 1 to a predictable two-player flow test state.
-- This is intended for local Postman/API testing only.

SOURCE D:/ES/src/main/resources/db/item_runtime_schema.sql;
SOURCE D:/ES/src/main/resources/db/partner_runtime_schema.sql;
SOURCE D:/ES/src/main/resources/db/history_event_schema.sql;
SOURCE D:/ES/src/main/resources/db/boss_runtime_schema.sql;

DELETE FROM `game_action_log`
WHERE `game_id` = 1;

DELETE FROM `game_check_log`
WHERE `game_id` = 1;

DELETE FROM `game_event_log`
WHERE `game_id` = 1;

DELETE FROM `game_boss`
WHERE `game_id` = 1;

DELETE FROM `player_quest`
WHERE `game_id` = 1;

DELETE FROM `player_partner`
WHERE `game_id` = 1;

DELETE FROM `player_partner_offer`
WHERE `game_id` = 1;

DELETE FROM `game_partner_card`
WHERE `game_id` = 1;

DELETE FROM `shop_shelf`
WHERE `game_id` = 1;

DELETE FROM `player_item_discard_turn`
WHERE `game_id` = 1;

DELETE FROM `player_item`
WHERE `game_id` = 1;

DELETE FROM `game_item_card`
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
    gp.`current_cell_id` = 1,
    gp.`coins` = 0,
    gp.`prestige` = 0,
    gp.`current_speed_points` = cc.`attr_speed`,
    gp.`current_social_points` = cc.`attr_social`,
    gp.`is_connected` = 1,
    gp.`disconnected_at` = NULL
WHERE gp.`game_id` = 1;

INSERT INTO `game_item_card` (`game_id`, `item_id`, `card_status`)
SELECT
    1,
    ic.`id`,
    'DECK'
FROM `item_config` ic
INNER JOIN (
    SELECT 1 AS `copy_no`
    UNION ALL
    SELECT 2 AS `copy_no`
) copies ON 1 = 1
WHERE ic.`enabled` = 1
  AND ic.`purchasable` = 1
  AND ic.`deck_type` = 'SHOP'
  AND ic.`buy_price` IS NOT NULL;

CREATE TEMPORARY TABLE `tmp_shop_draw` AS
SELECT
    picked.`id` AS `item_card_id`,
    picked.`item_id`,
    ROW_NUMBER() OVER (ORDER BY picked.`random_order`) AS `slot_no`
FROM (
    SELECT
        `id`,
        `item_id`,
        RAND() AS `random_order`
    FROM `game_item_card`
    WHERE `game_id` = 1
      AND `card_status` = 'DECK'
    ORDER BY `random_order`
    LIMIT 3
) picked;

INSERT INTO `shop_shelf` (`game_id`, `cell_id`, `slot_no`, `item_id`, `item_card_id`)
SELECT
    1,
    3,
    `slot_no`,
    `item_id`,
    `item_card_id`
FROM `tmp_shop_draw`;

UPDATE `game_item_card` gic
INNER JOIN `shop_shelf` ss ON gic.`id` = ss.`item_card_id`
SET
    gic.`card_status` = 'SHELF',
    gic.`shop_shelf_id` = ss.`id`
WHERE ss.`game_id` = 1;

DROP TEMPORARY TABLE `tmp_shop_draw`;

INSERT INTO `game_partner_card` (`game_id`, `partner_id`, `card_status`)
SELECT
    1,
    pc.`id`,
    'DECK'
FROM `partner_config` pc
WHERE pc.`enabled` = 1
  AND pc.`partner_type` = 'NORMAL';
