CREATE TABLE IF NOT EXISTS `investigation_config` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `cell_id` BIGINT NULL,
    `required_cell_tag` VARCHAR(64) NULL,
    `point_code` VARCHAR(64) NOT NULL,
    `point_name` VARCHAR(64) NOT NULL,
    `difficulty` INT NOT NULL DEFAULT 12,
    `social_cost_mode` VARCHAR(32) NOT NULL DEFAULT 'FULL',
    `enabled` TINYINT NOT NULL DEFAULT 1,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_investigation_point_code` (`point_code`),
    UNIQUE KEY `uk_investigation_cell` (`cell_id`),
    INDEX `idx_investigation_tag_enabled` (`required_cell_tag`, `enabled`),
    INDEX `idx_investigation_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='investigation point configuration';

DROP PROCEDURE IF EXISTS `ensure_investigation_source_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_investigation_source_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'source_deck'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `source_deck` VARCHAR(32) NOT NULL DEFAULT 'NORMAL' AFTER `partner_type`;
    END IF;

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
END//
DELIMITER ;
CALL `ensure_investigation_source_columns`();
DROP PROCEDURE IF EXISTS `ensure_investigation_source_columns`;

CREATE TABLE IF NOT EXISTS `investigation_card_config` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `card_code` VARCHAR(64) NOT NULL,
    `card_name` VARCHAR(64) NOT NULL,
    `card_type` VARCHAR(32) NOT NULL,
    `target_type` VARCHAR(32) NOT NULL,
    `target_id` BIGINT NOT NULL,
    `card_text` TEXT NULL,
    `sort_order` INT NOT NULL DEFAULT 0,
    `enabled` TINYINT NOT NULL DEFAULT 1,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_investigation_card_code` (`card_code`),
    INDEX `idx_investigation_card_target` (`target_type`, `target_id`),
    INDEX `idx_investigation_card_enabled` (`enabled`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='investigation deck card configuration';

CREATE TABLE IF NOT EXISTS `game_investigation_card` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `game_id` BIGINT NOT NULL,
    `investigation_card_id` BIGINT NOT NULL,
    `card_status` VARCHAR(32) NOT NULL DEFAULT 'DECK',
    `owner_player_id` BIGINT NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_game_investigation_card_once` (`game_id`, `investigation_card_id`),
    INDEX `idx_game_investigation_card_status` (`game_id`, `card_status`),
    INDEX `idx_game_investigation_card_owner` (`game_id`, `owner_player_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime investigation deck';

UPDATE `partner_config`
SET `source_deck` = 'NORMAL'
WHERE `source_deck` IS NULL OR `source_deck` = '';

UPDATE `partner_config`
SET `source_deck` = 'INVESTIGATION'
WHERE `partner_name` IN ('索拉克斯', '星璇', '风雪之心', '秋烨', '石蹄');

UPDATE `quest_config`
SET `quest_pool_type` = 'PUBLIC'
WHERE `quest_pool_type` IS NULL OR `quest_pool_type` = '';

UPDATE `quest_config`
SET `quest_pool_type` = 'TREASURE'
WHERE `quest_code` IN (
    'OFFICIAL_QUEST_067',
    'OFFICIAL_QUEST_068',
    'OFFICIAL_QUEST_069',
    'OFFICIAL_QUEST_070',
    'OFFICIAL_QUEST_071',
    'OFFICIAL_QUEST_072',
    'OFFICIAL_QUEST_073',
    'OFFICIAL_QUEST_074'
);

UPDATE `item_config`
SET `deck_type` = 'INVESTIGATION',
    `purchasable` = 0
WHERE `id` BETWEEN 1033 AND 1039;

DELETE FROM `investigation_card_config`
WHERE `card_code` IN (
    'INV_PARTNER_THORAX',
    'INV_PARTNER_STARSWIRL',
    'INV_PARTNER_FLURRY_HEART',
    'INV_PARTNER_AUTUMN_BLAZE',
    'INV_PARTNER_ROCKHOOF',
    'INV_BOSS_SHADOW_LOCK',
    'INV_ITEM_BADGE',
    'INV_ITEM_TWILIGHT_SCEPTER',
    'INV_ITEM_SOUND_SYSTEM',
    'INV_ITEM_HARMONY_SOURCE',
    'INV_ITEM_WISH_BOOK',
    'INV_ITEM_JUICER',
    'INV_ITEM_RELIC',
    'INV_QUEST_ALICORN_SUPREMACY',
    'INV_QUEST_UNFINISHED_MAGIC',
    'INV_QUEST_FRIENDSHIP_AMBASSADOR',
    'INV_QUEST_FEIGNED_RETREAT',
    'INV_QUEST_CANT_STOP',
    'INV_QUEST_MYSTERY_RESCUER',
    'INV_QUEST_DESTINY_SPELL',
    'INV_QUEST_BABY_ALICORN_CARE'
);

INSERT INTO `investigation_card_config` (
    `card_code`,
    `card_name`,
    `card_type`,
    `target_type`,
    `target_id`,
    `card_text`,
    `sort_order`,
    `enabled`
)
VALUES
    ('INV_PARTNER_THORAX', (SELECT pc.partner_name FROM `partner_config` pc WHERE pc.partner_name = '索拉克斯' LIMIT 1), 'PARTNER', 'PARTNER', (SELECT pc.id FROM `partner_config` pc WHERE pc.partner_name = '索拉克斯' LIMIT 1), (SELECT pc.description FROM `partner_config` pc WHERE pc.partner_name = '索拉克斯' LIMIT 1), 10, 1),
    ('INV_PARTNER_STARSWIRL', (SELECT pc.partner_name FROM `partner_config` pc WHERE pc.partner_name = '星璇' LIMIT 1), 'PARTNER', 'PARTNER', (SELECT pc.id FROM `partner_config` pc WHERE pc.partner_name = '星璇' LIMIT 1), (SELECT pc.description FROM `partner_config` pc WHERE pc.partner_name = '星璇' LIMIT 1), 11, 1),
    ('INV_PARTNER_FLURRY_HEART', (SELECT pc.partner_name FROM `partner_config` pc WHERE pc.partner_name = '风雪之心' LIMIT 1), 'PARTNER', 'PARTNER', (SELECT pc.id FROM `partner_config` pc WHERE pc.partner_name = '风雪之心' LIMIT 1), (SELECT pc.description FROM `partner_config` pc WHERE pc.partner_name = '风雪之心' LIMIT 1), 12, 1),
    ('INV_PARTNER_AUTUMN_BLAZE', (SELECT pc.partner_name FROM `partner_config` pc WHERE pc.partner_name = '秋烨' LIMIT 1), 'PARTNER', 'PARTNER', (SELECT pc.id FROM `partner_config` pc WHERE pc.partner_name = '秋烨' LIMIT 1), (SELECT pc.description FROM `partner_config` pc WHERE pc.partner_name = '秋烨' LIMIT 1), 13, 1),
    ('INV_PARTNER_ROCKHOOF', (SELECT pc.partner_name FROM `partner_config` pc WHERE pc.partner_name = '石蹄' LIMIT 1), 'PARTNER', 'PARTNER', (SELECT pc.id FROM `partner_config` pc WHERE pc.partner_name = '石蹄' LIMIT 1), (SELECT pc.description FROM `partner_config` pc WHERE pc.partner_name = '石蹄' LIMIT 1), 14, 1),
    ('INV_BOSS_SHADOW_LOCK', (SELECT bc.boss_name FROM `boss_config` bc WHERE bc.boss_name = '冥影' LIMIT 1), 'BOSS', 'BOSS', (SELECT bc.id FROM `boss_config` bc WHERE bc.boss_name = '冥影' LIMIT 1), (SELECT CONCAT_WS('；', bc.main_quest_description, bc.reward_description) FROM `boss_config` bc WHERE bc.boss_name = '冥影' LIMIT 1), 15, 1),
    ('INV_ITEM_BADGE', (SELECT ic.item_name FROM `item_config` ic WHERE ic.item_name = '教委会圣徽' LIMIT 1), 'ITEM', 'ITEM', (SELECT ic.id FROM `item_config` ic WHERE ic.item_name = '教委会圣徽' LIMIT 1), (SELECT ic.description FROM `item_config` ic WHERE ic.item_name = '教委会圣徽' LIMIT 1), 30, 1),
    ('INV_ITEM_TWILIGHT_SCEPTER', (SELECT ic.item_name FROM `item_config` ic WHERE ic.item_name = '暮光权杖' LIMIT 1), 'ITEM', 'ITEM', (SELECT ic.id FROM `item_config` ic WHERE ic.item_name = '暮光权杖' LIMIT 1), (SELECT ic.description FROM `item_config` ic WHERE ic.item_name = '暮光权杖' LIMIT 1), 31, 1),
    ('INV_ITEM_SOUND_SYSTEM', (SELECT ic.item_name FROM `item_config` ic WHERE ic.item_name = '碟机与音响系统' LIMIT 1), 'ITEM', 'ITEM', (SELECT ic.id FROM `item_config` ic WHERE ic.item_name = '碟机与音响系统' LIMIT 1), (SELECT ic.description FROM `item_config` ic WHERE ic.item_name = '碟机与音响系统' LIMIT 1), 32, 1),
    ('INV_ITEM_HARMONY_SOURCE', (SELECT ic.item_name FROM `item_config` ic WHERE ic.item_name = '谐律之源' LIMIT 1), 'ITEM', 'ITEM', (SELECT ic.id FROM `item_config` ic WHERE ic.item_name = '谐律之源' LIMIT 1), (SELECT ic.description FROM `item_config` ic WHERE ic.item_name = '谐律之源' LIMIT 1), 33, 1),
    ('INV_ITEM_WISH_BOOK', (SELECT ic.item_name FROM `item_config` ic WHERE ic.item_name = '心想事成之书' LIMIT 1), 'ITEM', 'ITEM', (SELECT ic.id FROM `item_config` ic WHERE ic.item_name = '心想事成之书' LIMIT 1), (SELECT ic.description FROM `item_config` ic WHERE ic.item_name = '心想事成之书' LIMIT 1), 34, 1),
    ('INV_ITEM_JUICER', (SELECT ic.item_name FROM `item_config` ic WHERE ic.item_name = '苹果榨汁机6000型' LIMIT 1), 'ITEM', 'ITEM', (SELECT ic.id FROM `item_config` ic WHERE ic.item_name = '苹果榨汁机6000型' LIMIT 1), (SELECT ic.description FROM `item_config` ic WHERE ic.item_name = '苹果榨汁机6000型' LIMIT 1), 35, 1),
    ('INV_ITEM_RELIC', (SELECT ic.item_name FROM `item_config` ic WHERE ic.item_name = '文物' LIMIT 1), 'ITEM', 'ITEM', (SELECT ic.id FROM `item_config` ic WHERE ic.item_name = '文物' LIMIT 1), (SELECT ic.description FROM `item_config` ic WHERE ic.item_name = '文物' LIMIT 1), 36, 1),
    ('INV_QUEST_ALICORN_SUPREMACY', (SELECT qc.quest_name FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_067' LIMIT 1), 'TREASURE_QUEST', 'QUEST', (SELECT qc.id FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_067' LIMIT 1), (SELECT qc.description FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_067' LIMIT 1), 50, 1),
    ('INV_QUEST_UNFINISHED_MAGIC', (SELECT qc.quest_name FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_068' LIMIT 1), 'TREASURE_QUEST', 'QUEST', (SELECT qc.id FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_068' LIMIT 1), (SELECT qc.description FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_068' LIMIT 1), 51, 1),
    ('INV_QUEST_FRIENDSHIP_AMBASSADOR', (SELECT qc.quest_name FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_069' LIMIT 1), 'TREASURE_QUEST', 'QUEST', (SELECT qc.id FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_069' LIMIT 1), (SELECT qc.description FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_069' LIMIT 1), 52, 1),
    ('INV_QUEST_FEIGNED_RETREAT', (SELECT qc.quest_name FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_070' LIMIT 1), 'TREASURE_QUEST', 'QUEST', (SELECT qc.id FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_070' LIMIT 1), (SELECT qc.description FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_070' LIMIT 1), 53, 1),
    ('INV_QUEST_CANT_STOP', (SELECT qc.quest_name FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_071' LIMIT 1), 'TREASURE_QUEST', 'QUEST', (SELECT qc.id FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_071' LIMIT 1), (SELECT qc.description FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_071' LIMIT 1), 54, 1),
    ('INV_QUEST_MYSTERY_RESCUER', (SELECT qc.quest_name FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_072' LIMIT 1), 'TREASURE_QUEST', 'QUEST', (SELECT qc.id FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_072' LIMIT 1), (SELECT qc.description FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_072' LIMIT 1), 55, 1),
    ('INV_QUEST_DESTINY_SPELL', (SELECT qc.quest_name FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_073' LIMIT 1), 'TREASURE_QUEST', 'QUEST', (SELECT qc.id FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_073' LIMIT 1), (SELECT qc.description FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_073' LIMIT 1), 56, 1),
    ('INV_QUEST_BABY_ALICORN_CARE', (SELECT qc.quest_name FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_074' LIMIT 1), 'TREASURE_QUEST', 'QUEST', (SELECT qc.id FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_074' LIMIT 1), (SELECT qc.description FROM `quest_config` qc WHERE qc.quest_code = 'OFFICIAL_QUEST_074' LIMIT 1), 57, 1);

SELECT 'investigation_schema done' AS message;
