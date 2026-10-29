CREATE TABLE IF NOT EXISTS `game_boss` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'runtime boss id',
    `game_id` BIGINT NOT NULL COMMENT 'game session id',
    `boss_id` BIGINT NOT NULL COMMENT 'boss_config id',
    `released_by_player_id` BIGINT NULL COMMENT 'player who released this boss',
    `source_investigation_card_id` BIGINT NULL COMMENT 'game_investigation_card id that released this boss',
    `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, DEFEATED, CONVERTED',
    `progress_count` INT NOT NULL DEFAULT 0 COMMENT 'main quest progress count',
    `required_progress` INT NOT NULL DEFAULT 1 COMMENT 'main quest progress required to defeat boss',
    `converted_partner_id` BIGINT NULL COMMENT 'partner id after boss becomes normal partner',
    `released_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `resolved_at` DATETIME NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_game_boss_once` (`game_id`, `boss_id`),
    INDEX `idx_game_boss_game_status` (`game_id`, `status`),
    INDEX `idx_game_boss_released_by` (`game_id`, `released_by_player_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss state';

CREATE TABLE IF NOT EXISTS `game_boss_progress_marker` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'runtime boss progress marker id',
    `game_boss_id` BIGINT NOT NULL COMMENT 'game_boss id',
    `player_id` BIGINT NULL COMMENT 'player who completed this marker',
    `marker_type` VARCHAR(64) NOT NULL COMMENT 'marker type, such as ATTRIBUTE',
    `marker_value` VARCHAR(64) NOT NULL COMMENT 'marker value, such as STRENGTH',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_game_boss_progress_marker` (`game_boss_id`, `marker_type`, `marker_value`),
    INDEX `idx_game_boss_progress_marker_boss` (`game_boss_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss distinct progress markers';

CREATE TABLE IF NOT EXISTS `game_boss_pending_effect` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'runtime boss pending effect id',
    `game_id` BIGINT NOT NULL COMMENT 'game session id',
    `player_id` BIGINT NOT NULL COMMENT 'player who must resolve this effect',
    `game_boss_id` BIGINT NOT NULL COMMENT 'game_boss id',
    `effect_id` VARCHAR(128) NOT NULL COMMENT 'boss effect id',
    `effect_value` INT NULL COMMENT 'small numeric payload, such as dice threshold',
    `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, RESOLVED, CANCELLED',
    `result_message` VARCHAR(255) NULL COMMENT 'resolution message',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_game_boss_pending_effect` (`game_id`, `player_id`, `game_boss_id`, `effect_id`, `status`),
    INDEX `idx_game_boss_pending_active` (`game_id`, `player_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss pending effects';

CREATE TABLE IF NOT EXISTS `game_boss_runtime_counter` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'runtime boss counter id',
    `game_id` BIGINT NOT NULL COMMENT 'game session id',
    `game_boss_id` BIGINT NOT NULL COMMENT 'game_boss id',
    `player_id` BIGINT NOT NULL COMMENT 'counter owner player id',
    `counter_type` VARCHAR(64) NOT NULL COMMENT 'counter type',
    `turn_seq` BIGINT NOT NULL COMMENT 'turn sequence scope',
    `amount` INT NOT NULL DEFAULT 0 COMMENT 'counter amount',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_game_boss_counter_scope` (`game_boss_id`, `player_id`, `counter_type`, `turn_seq`),
    INDEX `idx_game_boss_counter_game` (`game_id`, `counter_type`, `turn_seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss turn counters';

CREATE TABLE IF NOT EXISTS `game_boss_runtime_marker` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'runtime boss marker id',
    `game_id` BIGINT NOT NULL COMMENT 'game session id',
    `game_boss_id` BIGINT NOT NULL COMMENT 'game_boss id',
    `source_player_id` BIGINT NOT NULL COMMENT 'player who owns this marker',
    `marker_type` VARCHAR(64) NOT NULL COMMENT 'marker type',
    `marker_value` VARCHAR(128) NOT NULL COMMENT 'marker payload, such as partner id',
    `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, RESOLVED, CANCELLED',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_game_boss_runtime_marker_lookup` (`game_id`, `marker_type`, `marker_value`, `status`),
    INDEX `idx_game_boss_runtime_marker_owner` (`game_boss_id`, `source_player_id`, `marker_type`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss state markers';

DROP PROCEDURE IF EXISTS `ensure_game_boss_progress_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_game_boss_progress_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'game_boss'
        AND COLUMN_NAME = 'progress_count'
    ) THEN
        ALTER TABLE `game_boss`
            ADD COLUMN `progress_count` INT NOT NULL DEFAULT 0 AFTER `status`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'game_boss'
        AND COLUMN_NAME = 'required_progress'
    ) THEN
        ALTER TABLE `game_boss`
            ADD COLUMN `required_progress` INT NOT NULL DEFAULT 1 AFTER `progress_count`;
    END IF;
END//
DELIMITER ;
CALL `ensure_game_boss_progress_columns`();
DROP PROCEDURE IF EXISTS `ensure_game_boss_progress_columns`;

DROP PROCEDURE IF EXISTS `ensure_game_boss_runtime_extension_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_game_boss_runtime_extension_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'game_boss_progress_marker'
        AND COLUMN_NAME = 'player_id'
    ) THEN
        ALTER TABLE `game_boss_progress_marker`
            ADD COLUMN `player_id` BIGINT NULL AFTER `game_boss_id`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'game_boss_pending_effect'
        AND COLUMN_NAME = 'effect_value'
    ) THEN
        ALTER TABLE `game_boss_pending_effect`
            ADD COLUMN `effect_value` INT NULL AFTER `effect_id`;
    END IF;
END//
DELIMITER ;
CALL `ensure_game_boss_runtime_extension_columns`();
DROP PROCEDURE IF EXISTS `ensure_game_boss_runtime_extension_columns`;
