-- Clean all local test runtime data, including registered users.
-- Use this when you want to test from register -> login -> room -> game again.
-- Keeps config tables such as character_config, map_cell, map_edge, quest_config,
-- partner_config, item_config, work_config, shop_shelf, quest_point_config,
-- and investigation card config.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `game_quest_discard` (
    `id` BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `game_id` BIGINT NOT NULL,
    `quest_id` BIGINT NOT NULL,
    `reason` VARCHAR(32) NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_game_quest_discard` (`game_id`, `quest_id`),
    INDEX `idx_game_quest_discard_game` (`game_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='quest cards removed from game deck';

DROP PROCEDURE IF EXISTS `ensure_game_player_disconnected_at`;
DELIMITER //
CREATE PROCEDURE `ensure_game_player_disconnected_at`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'game_player'
        AND COLUMN_NAME = 'disconnected_at'
    ) THEN
        ALTER TABLE `game_player`
            ADD COLUMN `disconnected_at` DATETIME NULL AFTER `is_connected`;
    END IF;
END//
DELIMITER ;
CALL `ensure_game_player_disconnected_at`();
DROP PROCEDURE IF EXISTS `ensure_game_player_disconnected_at`;

DROP PROCEDURE IF EXISTS `ensure_game_session_turn_seq`;
DELIMITER //
CREATE PROCEDURE `ensure_game_session_turn_seq`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'game_session'
        AND COLUMN_NAME = 'current_turn_seq'
    ) THEN
        ALTER TABLE `game_session`
            ADD COLUMN `current_turn_seq` BIGINT NOT NULL DEFAULT 1 AFTER `current_turn_user_id`;
    END IF;
END//
DELIMITER ;
CALL `ensure_game_session_turn_seq`();
DROP PROCEDURE IF EXISTS `ensure_game_session_turn_seq`;

DROP PROCEDURE IF EXISTS `ensure_player_item_source_tag`;
DELIMITER //
CREATE PROCEDURE `ensure_player_item_source_tag`()
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'player_item'
    ) THEN
        IF NOT EXISTS (
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'player_item'
            AND COLUMN_NAME = 'source_tag'
        ) THEN
            ALTER TABLE `player_item`
                ADD COLUMN `source_tag` VARCHAR(64) NULL AFTER `location`,
                ADD INDEX `idx_player_item_source_tag` (`game_id`, `player_id`, `source_tag`);
        END IF;
    END IF;
END//
DELIMITER ;
CALL `ensure_player_item_source_tag`();
DROP PROCEDURE IF EXISTS `ensure_player_item_source_tag`;

DROP PROCEDURE IF EXISTS `ensure_tag_based_map_business_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_tag_based_map_business_columns`()
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'work_config'
    ) THEN
        IF NOT EXISTS (
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'work_config'
            AND COLUMN_NAME = 'required_cell_tag'
        ) THEN
            ALTER TABLE `work_config`
                ADD COLUMN `required_cell_tag` VARCHAR(64) NULL AFTER `cell_id`;
        END IF;
        ALTER TABLE `work_config`
            MODIFY COLUMN `cell_id` BIGINT NULL;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_point_config'
    ) THEN
        IF NOT EXISTS (
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'quest_point_config'
            AND COLUMN_NAME = 'required_cell_tag'
        ) THEN
            ALTER TABLE `quest_point_config`
                ADD COLUMN `required_cell_tag` VARCHAR(64) NULL AFTER `cell_id`;
        END IF;
        ALTER TABLE `quest_point_config`
            MODIFY COLUMN `cell_id` BIGINT NULL;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'investigation_config'
    ) THEN
        IF NOT EXISTS (
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'investigation_config'
            AND COLUMN_NAME = 'required_cell_tag'
        ) THEN
            ALTER TABLE `investigation_config`
                ADD COLUMN `required_cell_tag` VARCHAR(64) NULL AFTER `cell_id`;
        END IF;
        ALTER TABLE `investigation_config`
            MODIFY COLUMN `cell_id` BIGINT NULL;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_recruit_condition'
    ) THEN
        IF NOT EXISTS (
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'partner_recruit_condition'
            AND COLUMN_NAME = 'target_cell_tag'
        ) THEN
            ALTER TABLE `partner_recruit_condition`
                ADD COLUMN `target_cell_tag` VARCHAR(64) NULL AFTER `target_cell_name_contains`;
        END IF;
    END IF;
END//
DELIMITER ;
CALL `ensure_tag_based_map_business_columns`();
DROP PROCEDURE IF EXISTS `ensure_tag_based_map_business_columns`;

CREATE TABLE IF NOT EXISTS `player_effect_state` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `source_player_id` BIGINT NULL,
    `target_player_id` BIGINT NOT NULL,
    `source_item_id` BIGINT NULL,
    `special_effect_id` VARCHAR(64) NOT NULL,
    `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    `start_round` INT NOT NULL,
    `start_turn_seq` BIGINT NOT NULL,
    `expire_round` INT NULL,
    `expire_turn_seq` BIGINT NULL,
    `remaining_trigger_count` INT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_player_effect_target_status` (`game_id`, `target_player_id`, `status`),
    INDEX `idx_player_effect_expire_round` (`game_id`, `expire_round`, `status`),
    INDEX `idx_player_effect_expire_turn` (`game_id`, `expire_turn_seq`, `status`),
    INDEX `idx_player_effect_special` (`special_effect_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime player effects with turn/round expiration';

DROP PROCEDURE IF EXISTS `ensure_quest_config_condition_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_quest_config_condition_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'quest_pool_type'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `quest_pool_type` VARCHAR(32) NOT NULL DEFAULT 'PUBLIC' AFTER `trigger_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_item_count'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_item_count` INT NOT NULL DEFAULT 0 AFTER `reward_prestige`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_margin_base'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_margin_base` INT NULL AFTER `reward_item_count`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_special_effect_id'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_special_effect_id` VARCHAR(64) NULL AFTER `reward_item_count`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_coin_per_margin'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_coin_per_margin` INT NOT NULL DEFAULT 0 AFTER `reward_margin_base`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_prestige_per_margin'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_prestige_per_margin` INT NOT NULL DEFAULT 0 AFTER `reward_coin_per_margin`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_margin_cap'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_margin_cap` INT NULL AFTER `reward_prestige_per_margin`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_success_attributes'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_success_attributes` VARCHAR(255) NULL AFTER `reward_margin_cap`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_coin_per_successful_check'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_coin_per_successful_check` INT NOT NULL DEFAULT 0 AFTER `reward_margin_cap`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_prestige_per_successful_check'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_prestige_per_successful_check` INT NOT NULL DEFAULT 0 AFTER `reward_coin_per_successful_check`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_failure_coins'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_failure_coins` INT NOT NULL DEFAULT 0 AFTER `reward_prestige_per_successful_check`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_failure_prestige'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_failure_prestige` INT NOT NULL DEFAULT 0 AFTER `reward_failure_coins`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'reward_failure_item_count'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `reward_failure_item_count` INT NOT NULL DEFAULT 0 AFTER `reward_failure_prestige`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_attribute_type'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_attribute_type` VARCHAR(32) NULL AFTER `required_success_attributes`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_check_final_value'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_check_final_value` INT NULL AFTER `required_success_attributes`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_attribute_value'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_attribute_value` INT NULL AFTER `required_attribute_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'progress_mode'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `progress_mode` VARCHAR(32) NOT NULL DEFAULT 'SUCCESS_COUNT' AFTER `target_count`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_cell_id'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_cell_id` BIGINT NULL AFTER `reward_prestige`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_cell_tag'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_cell_tag` VARCHAR(64) NULL AFTER `required_cell_id`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_quest_point_code'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_quest_point_code` VARCHAR(64) NULL AFTER `required_cell_tag`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_history_cell_tag'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_history_cell_tag` VARCHAR(64) NULL AFTER `required_cell_tag`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_item_id'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_item_id` BIGINT NULL AFTER `required_quest_point_code`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_item_category'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_item_category` VARCHAR(32) NULL AFTER `required_item_id`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_coin_cost'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_coin_cost` INT NOT NULL DEFAULT 0 AFTER `required_item_category`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_social_cost'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_social_cost` INT NOT NULL DEFAULT 0 AFTER `required_coin_cost`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_prestige_cost'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_prestige_cost` INT NOT NULL DEFAULT 0 AFTER `required_social_cost`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_partner_mode'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_partner_mode` VARCHAR(32) NULL AFTER `required_prestige_cost`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_player_relation'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_player_relation` VARCHAR(64) NULL AFTER `required_partner_mode`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'require_full_social'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `require_full_social` TINYINT NOT NULL DEFAULT 0 AFTER `required_player_relation`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'on_accept_special_effect_id'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `on_accept_special_effect_id` VARCHAR(64) NULL AFTER `require_full_social`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_min_turns_after_accept'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_min_turns_after_accept` INT NOT NULL DEFAULT 0 AFTER `require_full_social`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'required_max_turns_after_accept'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `required_max_turns_after_accept` INT NOT NULL DEFAULT 0 AFTER `required_min_turns_after_accept`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'failure_skip_turns'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `failure_skip_turns` INT NOT NULL DEFAULT 0 AFTER `required_max_turns_after_accept`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'target_count_discount_attribute_type'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `target_count_discount_attribute_type` VARCHAR(32) NULL AFTER `failure_skip_turns`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'target_count_discount_below_value'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `target_count_discount_below_value` INT NULL AFTER `target_count_discount_attribute_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'quest_config'
        AND COLUMN_NAME = 'target_count_discount_value'
    ) THEN
        ALTER TABLE `quest_config`
            ADD COLUMN `target_count_discount_value` INT NULL AFTER `target_count_discount_below_value`;
    END IF;
END//
DELIMITER ;
CALL `ensure_quest_config_condition_columns`();
DROP PROCEDURE IF EXISTS `ensure_quest_config_condition_columns`;

DROP PROCEDURE IF EXISTS `ensure_player_quest_turn_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_player_quest_turn_columns`()
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'player_quest'
    ) THEN
        IF NOT EXISTS (
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'player_quest'
            AND COLUMN_NAME = 'accepted_round'
        ) THEN
            ALTER TABLE `player_quest`
                ADD COLUMN `accepted_round` INT NULL AFTER `status`;
        END IF;

        IF NOT EXISTS (
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'player_quest'
            AND COLUMN_NAME = 'accepted_turn_seq'
        ) THEN
            ALTER TABLE `player_quest`
                ADD COLUMN `accepted_turn_seq` BIGINT NULL AFTER `accepted_round`;
        END IF;
    END IF;
END//
DELIMITER ;
CALL `ensure_player_quest_turn_columns`();
DROP PROCEDURE IF EXISTS `ensure_player_quest_turn_columns`;

CREATE TABLE IF NOT EXISTS `player_quest_check_progress` (
    `id` BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    `game_id` BIGINT NOT NULL,
    `player_quest_id` BIGINT NOT NULL,
    `attribute_type` VARCHAR(32) NOT NULL,
    `success` TINYINT NOT NULL DEFAULT 1,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_player_quest_attribute` (`player_quest_id`, `attribute_type`),
    INDEX `idx_player_quest_check_game` (`game_id`),
    CONSTRAINT `fk_player_quest_check_progress_player_quest`
        FOREIGN KEY (`player_quest_id`)
        REFERENCES `player_quest`(`id`)
        ON DELETE CASCADE
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime successful quest check attributes';

DROP PROCEDURE IF EXISTS `ensure_player_quest_check_progress_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_player_quest_check_progress_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'player_quest_check_progress'
        AND COLUMN_NAME = 'success'
    ) THEN
        ALTER TABLE `player_quest_check_progress`
            ADD COLUMN `success` TINYINT NOT NULL DEFAULT 1 AFTER `attribute_type`;
    END IF;
END//
DELIMITER ;
CALL `ensure_player_quest_check_progress_columns`();
DROP PROCEDURE IF EXISTS `ensure_player_quest_check_progress_columns`;

DROP PROCEDURE IF EXISTS `ensure_map_edge_condition_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_map_edge_condition_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'map_edge'
        AND COLUMN_NAME = 'required_item_id'
    ) THEN
        ALTER TABLE `map_edge`
            ADD COLUMN `required_item_id` BIGINT NULL AFTER `required_ability`;
    END IF;
END//
DELIMITER ;
CALL `ensure_map_edge_condition_columns`();
DROP PROCEDURE IF EXISTS `ensure_map_edge_condition_columns`;

DROP PROCEDURE IF EXISTS `ensure_shop_shelf_auto_increment`;
DELIMITER //
CREATE PROCEDURE `ensure_shop_shelf_auto_increment`()
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'shop_shelf'
        AND COLUMN_NAME = 'id'
        AND EXTRA NOT LIKE '%auto_increment%'
    ) THEN
        ALTER TABLE `shop_shelf`
            MODIFY COLUMN `id` BIGINT NOT NULL AUTO_INCREMENT;
    END IF;
END//
DELIMITER ;
CALL `ensure_shop_shelf_auto_increment`();
DROP PROCEDURE IF EXISTS `ensure_shop_shelf_auto_increment`;

SOURCE D:/ES/src/main/resources/db/official_item_deck_seed.sql;
SOURCE D:/ES/src/main/resources/db/character_test_seed.sql;
SOURCE D:/ES/src/main/resources/db/item_runtime_schema.sql;
SOURCE D:/ES/src/main/resources/db/history_event_schema.sql;
SOURCE D:/ES/src/main/resources/db/quest_test_seed.sql;
SOURCE D:/ES/src/main/resources/db/partner_test_seed.sql;
SOURCE D:/ES/src/main/resources/db/partner_runtime_schema.sql;
SOURCE D:/ES/src/main/resources/db/boss_test_seed.sql;
SOURCE D:/ES/src/main/resources/db/boss_reward_schema.sql;
SOURCE D:/ES/src/main/resources/db/boss_runtime_schema.sql;
SOURCE D:/ES/src/main/resources/db/investigation_schema.sql;
SOURCE D:/ES/src/main/resources/db/pending_game_check_schema.sql;
SOURCE D:/ES/src/main/resources/db/formal_map_seed.sql;

SET FOREIGN_KEY_CHECKS = 0;

DELETE FROM `game_action_log`;
DELETE FROM `game_check_log`;
DELETE FROM `pending_game_check`;
DELETE FROM `game_event_log`;
DELETE FROM `game_investigation_card`;
DELETE FROM `game_boss_pending_effect`;
DELETE FROM `game_boss_runtime_counter`;
DELETE FROM `game_boss_runtime_marker`;
DELETE FROM `game_boss_progress_marker`;
DELETE FROM `game_boss`;
DELETE FROM `steal_attempt_record`;
DELETE FROM `game_map_effect_state`;
DELETE FROM `player_effect_state`;
DELETE FROM `player_shop_refresh_credit`;
DELETE FROM `player_reserved_shop_item`;
DELETE FROM `game_player_turn_bonus`;
DELETE FROM `player_item_discard_turn`;
DELETE FROM `player_item`;
DELETE FROM `game_item_card`;
DELETE FROM `player_partner_offer`;
DELETE FROM `partner_bond_trigger_log`;
DELETE FROM `game_partner_card`;
DELETE FROM `player_partner`;
DELETE FROM `partner_config`
WHERE `partner_code` IN ('LIGHT_FEATHER', 'IRON_HOOF', 'SHADOW_LOCK', 'NIGHTMARE_MOON', 'QUEEN_CHRYSALIS');
DELETE FROM `player_quest_check_progress`;
DELETE FROM `player_quest`;
DELETE FROM `player_quest_offer`;
DELETE FROM `game_quest_discard`;
DELETE FROM `shop_shelf`;
DELETE FROM `game_player`;
DELETE FROM `game_session`;
DELETE FROM `room_member`;
DELETE FROM `room`;
DELETE FROM `app_user`;

ALTER TABLE `game_action_log` AUTO_INCREMENT = 1;
ALTER TABLE `game_check_log` AUTO_INCREMENT = 1;
ALTER TABLE `pending_game_check` AUTO_INCREMENT = 1;
ALTER TABLE `game_event_log` AUTO_INCREMENT = 1;
ALTER TABLE `game_investigation_card` AUTO_INCREMENT = 1;
ALTER TABLE `game_boss_pending_effect` AUTO_INCREMENT = 1;
ALTER TABLE `game_boss_runtime_counter` AUTO_INCREMENT = 1;
ALTER TABLE `game_boss_runtime_marker` AUTO_INCREMENT = 1;
ALTER TABLE `game_boss_progress_marker` AUTO_INCREMENT = 1;
ALTER TABLE `game_boss` AUTO_INCREMENT = 1;
ALTER TABLE `steal_attempt_record` AUTO_INCREMENT = 1;
ALTER TABLE `game_map_effect_state` AUTO_INCREMENT = 1;
ALTER TABLE `player_effect_state` AUTO_INCREMENT = 1;
ALTER TABLE `player_shop_refresh_credit` AUTO_INCREMENT = 1;
ALTER TABLE `player_reserved_shop_item` AUTO_INCREMENT = 1;
ALTER TABLE `game_player_turn_bonus` AUTO_INCREMENT = 1;
ALTER TABLE `player_item_discard_turn` AUTO_INCREMENT = 1;
ALTER TABLE `player_item` AUTO_INCREMENT = 1;
ALTER TABLE `game_item_card` AUTO_INCREMENT = 1;
ALTER TABLE `player_partner_offer` AUTO_INCREMENT = 1;
ALTER TABLE `partner_bond_trigger_log` AUTO_INCREMENT = 1;
ALTER TABLE `game_partner_card` AUTO_INCREMENT = 1;
ALTER TABLE `player_partner` AUTO_INCREMENT = 1;
ALTER TABLE `player_quest_check_progress` AUTO_INCREMENT = 1;
ALTER TABLE `player_quest` AUTO_INCREMENT = 1;
ALTER TABLE `player_quest_offer` AUTO_INCREMENT = 1;
ALTER TABLE `game_quest_discard` AUTO_INCREMENT = 1;
ALTER TABLE `shop_shelf` AUTO_INCREMENT = 1;
ALTER TABLE `game_player` AUTO_INCREMENT = 1;
ALTER TABLE `game_session` AUTO_INCREMENT = 1;
ALTER TABLE `room_member` AUTO_INCREMENT = 1;
ALTER TABLE `room` AUTO_INCREMENT = 1;
ALTER TABLE `app_user` AUTO_INCREMENT = 1;

SET FOREIGN_KEY_CHECKS = 1;

SELECT 'clean_test_all_data done' AS message;
