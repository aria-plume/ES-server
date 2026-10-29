-- Run quest_test_seed.sql before this file if quest_config/player_quest do not exist yet.

CREATE TABLE IF NOT EXISTS `quest_point_config` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'quest point id',
    `map_id` BIGINT NOT NULL COMMENT 'map id, same as map_cell.map_id',
    `cell_id` BIGINT NULL COMMENT 'legacy map cell id',
    `required_cell_tag` VARCHAR(64) NULL COMMENT 'formal map cell tag',
    `point_code` VARCHAR(64) NOT NULL COMMENT 'unique quest point code',
    `point_name` VARCHAR(64) NOT NULL COMMENT 'quest point display name',
    `enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '1 enabled, 0 disabled',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_quest_point_code` (`point_code`),
    UNIQUE KEY `uk_quest_point_cell` (`map_id`, `cell_id`),
    KEY `idx_quest_point_tag_enabled` (`map_id`, `required_cell_tag`, `enabled`),
    KEY `idx_quest_point_cell_enabled` (`map_id`, `cell_id`, `enabled`),
    CONSTRAINT `fk_quest_point_cell`
        FOREIGN KEY (`cell_id`) REFERENCES `map_cell` (`id`)
        ON DELETE CASCADE
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='quest point config';

INSERT INTO `quest_config` (
    `quest_code`,
    `quest_name`,
    `description`,
    `trigger_type`,
    `target_count`,
    `reward_coins`,
    `reward_prestige`,
    `enabled`
)
VALUES
(
    'ARRIVE_TEST_QUEST_POINT',
    'Arrive At Test Quest Point',
    'Complete after arriving at any enabled quest point. Reward: 1 coin and 20 prestige.',
    'ARRIVE_QUEST_POINT',
    1,
    1,
    20,
    1
),
(
    'ARRIVE_POINT_WITH_PARTNER',
    'Arrive At Quest Point With Partner',
    'Complete after arriving at any enabled quest point while owning at least one active partner. Reward: 20 prestige.',
    'ARRIVE_QUEST_POINT_WITH_PARTNER',
    1,
    0,
    20,
    1
)
ON DUPLICATE KEY UPDATE
    `quest_name` = VALUES(`quest_name`),
    `description` = VALUES(`description`),
    `trigger_type` = VALUES(`trigger_type`),
    `target_count` = VALUES(`target_count`),
    `reward_coins` = VALUES(`reward_coins`),
    `reward_prestige` = VALUES(`reward_prestige`),
    `enabled` = VALUES(`enabled`);

INSERT INTO `quest_point_config` (
    `map_id`,
    `cell_id`,
    `required_cell_tag`,
    `point_code`,
    `point_name`,
    `enabled`
)
SELECT
    c.`map_id`,
    NULL,
    c.`interaction_tags`,
    'TEST_QUEST_POINT',
    CONCAT('Test Quest Point ', c.`id`),
    1
FROM `map_cell` c
ORDER BY c.`id` DESC
LIMIT 1
ON DUPLICATE KEY UPDATE
    `point_name` = VALUES(`point_name`),
    `required_cell_tag` = VALUES(`required_cell_tag`),
    `enabled` = VALUES(`enabled`);
