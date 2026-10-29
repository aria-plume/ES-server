-- Runtime item deck/discard schema.
-- item_config is only card configuration. game_item_card is the real per-game deck.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `game_item_card` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `item_id` BIGINT NOT NULL,
    `card_status` VARCHAR(32) NOT NULL,
    `owner_player_id` BIGINT NULL,
    `shop_shelf_id` BIGINT NULL,
    `player_item_id` BIGINT NULL,
    `discard_reason` VARCHAR(32) NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_game_item_card_game_status` (`game_id`, `card_status`),
    INDEX `idx_game_item_card_item` (`item_id`),
    INDEX `idx_game_item_card_owner` (`game_id`, `owner_player_id`),
    UNIQUE KEY `uk_game_item_card_shelf` (`shop_shelf_id`),
    UNIQUE KEY `uk_game_item_card_player_item` (`player_item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='per-game real item cards';

CREATE TABLE IF NOT EXISTS `player_item_discard_turn` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `round_no` INT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_player_item_discard_turn` (`game_id`, `player_id`, `round_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='one voluntary item discard per player turn';

CREATE TABLE IF NOT EXISTS `game_player_turn_bonus` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `attribute_type` VARCHAR(32) NOT NULL,
    `modifier` INT NOT NULL,
    `expires_round` INT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_game_player_turn_bonus` (`game_id`, `player_id`, `attribute_type`, `expires_round`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='temporary item attribute bonuses';

CREATE TABLE IF NOT EXISTS `player_shop_refresh_credit` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `credits` INT NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_player_shop_refresh_credit` (`game_id`, `player_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='free shop refresh credits from items';

CREATE TABLE IF NOT EXISTS `player_reserved_shop_item` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `item_id` BIGINT NOT NULL,
    `item_card_id` BIGINT NULL,
    `source_shelf_slot_id` BIGINT NULL,
    `buy_price` INT NOT NULL DEFAULT 0,
    `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_player_reserved_shop_item_active` (`game_id`, `player_id`, `status`),
    INDEX `idx_player_reserved_shop_item_card` (`item_card_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='private shop items reserved by effects';

CREATE TABLE IF NOT EXISTS `pending_turn_start_effect` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `turn_seq` BIGINT NOT NULL,
    `source_player_item_id` BIGINT NOT NULL,
    `item_id` BIGINT NOT NULL,
    `item_name` VARCHAR(64) NOT NULL,
    `effect_id` VARCHAR(64) NOT NULL,
    `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    `result_message` VARCHAR(255) NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_pending_turn_start_source` (`game_id`, `player_id`, `turn_seq`, `source_player_item_id`, `effect_id`),
    INDEX `idx_pending_turn_start_active` (`game_id`, `player_id`, `turn_seq`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='optional turn start item effects waiting for player decision';

DROP TABLE IF EXISTS `item_effect_config`;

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

CREATE TABLE IF NOT EXISTS `game_map_effect_state` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `map_id` BIGINT NOT NULL,
    `source_player_id` BIGINT NULL,
    `source_item_id` BIGINT NULL,
    `target_cell_id` BIGINT NOT NULL,
    `special_effect_id` VARCHAR(64) NOT NULL,
    `range_distance` INT NOT NULL DEFAULT 0,
    `difficulty_modifier` INT NOT NULL DEFAULT 0,
    `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    `start_round` INT NOT NULL,
    `start_turn_seq` BIGINT NOT NULL,
    `expire_round` INT NULL,
    `expire_turn_seq` BIGINT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_game_map_effect_status` (`game_id`, `special_effect_id`, `status`),
    INDEX `idx_game_map_effect_cell` (`game_id`, `target_cell_id`, `status`),
    INDEX `idx_game_map_effect_expire_round` (`game_id`, `expire_round`, `status`),
    INDEX `idx_game_map_effect_expire_turn` (`game_id`, `expire_turn_seq`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime map markers and area effects';

CREATE TABLE IF NOT EXISTS `steal_attempt_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `target_type` VARCHAR(32) NOT NULL,
    `target_id` BIGINT NOT NULL,
    `target_player_id` BIGINT NULL,
    `reward_type` VARCHAR(32) NULL,
    `result_type` VARCHAR(32) NOT NULL,
    `round_no` INT NOT NULL,
    `turn_seq` BIGINT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_steal_attempt_target` (`game_id`, `player_id`, `target_type`, `target_id`, `turn_seq`),
    INDEX `idx_steal_attempt_partner` (`game_id`, `player_id`, `reward_type`, `result_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='steal attempts for cooldown and once-per-game rewards';

DROP PROCEDURE IF EXISTS `ensure_item_runtime_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_item_runtime_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'shop_shelf'
        AND COLUMN_NAME = 'item_card_id'
    ) THEN
        ALTER TABLE `shop_shelf`
            ADD COLUMN `item_card_id` BIGINT NULL AFTER `item_id`,
            ADD INDEX `idx_shop_shelf_item_card` (`item_card_id`);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'player_item'
        AND COLUMN_NAME = 'item_card_id'
    ) THEN
        ALTER TABLE `player_item`
            ADD COLUMN `item_card_id` BIGINT NULL AFTER `item_id`,
            ADD INDEX `idx_player_item_card` (`item_card_id`);
    END IF;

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
CALL `ensure_item_runtime_columns`();
DROP PROCEDURE IF EXISTS `ensure_item_runtime_columns`;

SELECT 'item_runtime_schema done' AS message;
