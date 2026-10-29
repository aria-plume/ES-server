CREATE TABLE IF NOT EXISTS `game_event_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NULL,
    `event_type` VARCHAR(64) NOT NULL,
    `source_type` VARCHAR(64) NULL,
    `target_type` VARCHAR(64) NULL,
    `target_id` BIGINT NULL,
    `target_code` VARCHAR(128) NULL,
    `target_name` VARCHAR(255) NULL,
    `state_version` BIGINT NULL,
    `round_no` INT NULL,
    `turn_seq` BIGINT NULL,
    `metadata` TEXT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_game_event_player_type` (`game_id`, `player_id`, `event_type`),
    INDEX `idx_game_event_target` (`game_id`, `player_id`, `event_type`, `target_type`, `target_id`),
    INDEX `idx_game_event_name` (`game_id`, `player_id`, `event_type`, `target_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime game history events';

SELECT 'history_event_schema done' AS message;
