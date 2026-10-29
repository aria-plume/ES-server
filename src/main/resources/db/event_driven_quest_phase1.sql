-- 事件驱动任务框架第一阶段：只做增量迁移，不删除现有运行数据。

DROP PROCEDURE IF EXISTS `ensure_event_driven_phase1_columns`;
DELIMITER $$
CREATE PROCEDURE `ensure_event_driven_phase1_columns`()
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='operation_id') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `operation_id` VARCHAR(64) NULL AFTER `player_id`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='actor_user_id') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `actor_user_id` BIGINT NULL AFTER `operation_id`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='action_type') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `action_type` VARCHAR(64) NULL AFTER `actor_user_id`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='object_type') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `object_type` VARCHAR(64) NULL AFTER `target_name`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='object_id') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `object_id` BIGINT NULL AFTER `object_type`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='object_code') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `object_code` VARCHAR(128) NULL AFTER `object_id`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='result_type') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `result_type` VARCHAR(64) NULL AFTER `object_code`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='change_type') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `change_type` VARCHAR(64) NULL AFTER `result_type`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='change_amount') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `change_amount` INT NULL AFTER `change_type`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='event_sequence') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `event_sequence` INT NOT NULL DEFAULT 1 AFTER `turn_seq`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND COLUMN_NAME='origin') THEN
        ALTER TABLE `game_event_log` ADD COLUMN `origin` VARCHAR(16) NOT NULL DEFAULT 'SYSTEM' AFTER `event_sequence`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_event_log' AND INDEX_NAME='idx_game_event_operation') THEN
        ALTER TABLE `game_event_log` ADD INDEX `idx_game_event_operation` (`game_id`, `operation_id`, `event_sequence`);
    END IF;
END$$
DELIMITER ;
CALL `ensure_event_driven_phase1_columns`();
DROP PROCEDURE `ensure_event_driven_phase1_columns`;

CREATE TABLE IF NOT EXISTS `game_request_dedup` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `player_id` BIGINT NOT NULL,
    `request_id` VARCHAR(64) NOT NULL,
    `request_kind` VARCHAR(16) NOT NULL,
    `request_hash` CHAR(64) NOT NULL,
    `status` VARCHAR(16) NOT NULL DEFAULT 'PROCESSING',
    `response_json` MEDIUMTEXT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `completed_at` DATETIME NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_game_request_dedup` (`game_id`, `player_id`, `request_id`),
    KEY `idx_game_request_dedup_status` (`status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='局内请求幂等账本';

CREATE TABLE IF NOT EXISTS `quest_event_objective_config` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `quest_id` BIGINT NOT NULL,
    `objective_no` INT NOT NULL,
    `event_type` VARCHAR(64) NOT NULL,
    `required_result_type` VARCHAR(64) NULL,
    `required_cell_tag` VARCHAR(128) NULL,
    `required_object_type` VARCHAR(64) NULL,
    `required_object_code` VARCHAR(128) NULL,
    `target_count` INT NOT NULL DEFAULT 1,
    `enabled` TINYINT NOT NULL DEFAULT 1,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_quest_event_objective` (`quest_id`, `objective_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='事件驱动任务目标配置';

CREATE TABLE IF NOT EXISTS `player_quest_objective_progress` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `player_quest_id` BIGINT NOT NULL,
    `objective_id` BIGINT NOT NULL,
    `completed_count` INT NOT NULL DEFAULT 0,
    `internal_count` INT NOT NULL DEFAULT 0,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_player_quest_objective` (`player_quest_id`, `objective_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='玩家任务目标进度';

CREATE TABLE IF NOT EXISTS `quest_event_consumption` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `event_id` BIGINT NOT NULL,
    `player_quest_id` BIGINT NOT NULL,
    `objective_id` BIGINT NOT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_quest_event_consumption` (`event_id`, `player_quest_id`, `objective_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='任务目标事件消费去重';

INSERT INTO `quest_event_objective_config`
(`quest_id`, `objective_no`, `event_type`, `required_result_type`, `required_cell_tag`, `required_object_type`, `required_object_code`, `target_count`, `enabled`)
SELECT `id`, 1, 'WORK_RESOLVED', 'SUCCESS', 'WEATHER_FACTORY', NULL, NULL, 1, 1
FROM `quest_config` WHERE `quest_code` = 'OFFICIAL_QUEST_050'
ON DUPLICATE KEY UPDATE `event_type`=VALUES(`event_type`), `required_result_type`=VALUES(`required_result_type`),
`required_cell_tag`=VALUES(`required_cell_tag`), `target_count`=VALUES(`target_count`), `enabled`=1;

INSERT INTO `quest_event_objective_config`
(`quest_id`, `objective_no`, `event_type`, `required_result_type`, `required_cell_tag`, `required_object_type`, `required_object_code`, `target_count`, `enabled`)
SELECT `id`, 1, 'QUEST_ITEM_SUBMITTED', 'SUCCESS', 'STATION', 'ITEM_CATEGORY', 'FOOD', 1, 1
FROM `quest_config` WHERE `quest_code` = 'OFFICIAL_QUEST_023'
ON DUPLICATE KEY UPDATE `event_type`=VALUES(`event_type`), `required_result_type`=VALUES(`required_result_type`),
`required_cell_tag`=VALUES(`required_cell_tag`), `required_object_type`=VALUES(`required_object_type`),
`required_object_code`=VALUES(`required_object_code`), `target_count`=VALUES(`target_count`), `enabled`=1;

INSERT INTO `quest_event_objective_config`
(`quest_id`, `objective_no`, `event_type`, `required_result_type`, `required_cell_tag`, `required_object_type`, `required_object_code`, `target_count`, `enabled`)
SELECT `id`, 1, 'COINS_SPENT', 'SUCCESS', 'CRYSTAL_MARKET', 'SHOP_ITEM', NULL, 5, 1
FROM `quest_config` WHERE `quest_code` = 'OFFICIAL_QUEST_052'
ON DUPLICATE KEY UPDATE `event_type`=VALUES(`event_type`), `required_result_type`=VALUES(`required_result_type`),
`required_cell_tag`=VALUES(`required_cell_tag`), `required_object_type`=VALUES(`required_object_type`),
`required_object_code`=VALUES(`required_object_code`), `target_count`=VALUES(`target_count`), `enabled`=1;

SELECT 'event_driven_quest_phase1 ready' AS message;
