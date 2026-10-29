-- Runtime partner deck and recruit offer schema.
-- partner_config is only card configuration. game_partner_card is the real per-game public partner pool.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `player_partner_offer` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `status` VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    `check_log_id` BIGINT NULL,
    `check_result` INT NULL,
    `offered_count` INT NOT NULL DEFAULT 0,
    `created_round` INT NOT NULL,
    `created_turn_seq` BIGINT NOT NULL,
    `resolved_at` DATETIME NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_partner_offer_player_status` (`game_id`, `player_id`, `status`),
    INDEX `idx_partner_offer_turn` (`game_id`, `created_turn_seq`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='temporary partner recruit offers';

CREATE TABLE IF NOT EXISTS `game_partner_card` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `partner_id` BIGINT NOT NULL,
    `card_status` VARCHAR(32) NOT NULL DEFAULT 'DECK',
    `owner_player_id` BIGINT NULL,
    `player_partner_id` BIGINT NULL,
    `offer_id` BIGINT NULL,
    `offer_slot_no` INT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_game_partner_card_once` (`game_id`, `partner_id`),
    UNIQUE KEY `uk_game_partner_card_player_partner` (`player_partner_id`),
    INDEX `idx_game_partner_card_game_status` (`game_id`, `card_status`),
    INDEX `idx_game_partner_card_owner` (`game_id`, `owner_player_id`),
    INDEX `idx_game_partner_card_offer` (`offer_id`, `offer_slot_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='per-game real partner cards';

CREATE TABLE IF NOT EXISTS `partner_bond_trigger_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `effect_id` VARCHAR(64) NOT NULL,
    `triggered_turn_seq` BIGINT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_partner_bond_once` (`game_id`, `player_id`, `effect_id`),
    INDEX `idx_partner_bond_player` (`game_id`, `player_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='one-shot partner bond trigger log';

DROP PROCEDURE IF EXISTS `ensure_partner_runtime_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_partner_runtime_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'player_partner'
        AND COLUMN_NAME = 'effective_turn_seq'
    ) THEN
        ALTER TABLE `player_partner`
            ADD COLUMN `effective_turn_seq` BIGINT NULL AFTER `status`,
            ADD INDEX `idx_player_partner_effective_turn` (`game_id`, `player_id`, `status`, `effective_turn_seq`);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'player_partner'
        AND COLUMN_NAME = 'partner_card_id'
    ) THEN
        ALTER TABLE `player_partner`
            ADD COLUMN `partner_card_id` BIGINT NULL AFTER `partner_id`,
            ADD INDEX `idx_player_partner_card` (`partner_card_id`);
    END IF;
END//
DELIMITER ;
CALL `ensure_partner_runtime_columns`();
DROP PROCEDURE IF EXISTS `ensure_partner_runtime_columns`;

SELECT 'partner_runtime_schema done' AS message;
