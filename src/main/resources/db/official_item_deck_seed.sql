-- Official item deck seed from 桌游二代扩展与补丁1.53.xlsx.
-- 趣闻列不入库；“探索卡道具”是分组标题，不作为道具卡入库。

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `item_config` (
    `id` BIGINT NOT NULL,
    `item_name` VARCHAR(64) NOT NULL,
    `item_type` VARCHAR(32) NOT NULL,
    `item_category` VARCHAR(32) NULL,
    `buy_price` INT NULL,
    `sell_price` INT NULL,
    `description` VARCHAR(1000) NULL,
    `item_tag` VARCHAR(64) NULL,
    `purchasable` TINYINT NOT NULL DEFAULT 1,
    `deck_type` VARCHAR(32) NOT NULL DEFAULT 'SHOP',
    `deck_copy_count` INT NOT NULL DEFAULT 2,
    `attr_strength_delta` INT NOT NULL DEFAULT 0,
    `attr_speed_delta` INT NOT NULL DEFAULT 0,
    `attr_social_delta` INT NOT NULL DEFAULT 0,
    `attr_charm_delta` INT NOT NULL DEFAULT 0,
    `attr_magic_delta` INT NOT NULL DEFAULT 0,
    `attr_mind_delta` INT NOT NULL DEFAULT 0,
    `attribute_duration_type` VARCHAR(32) NULL,
    `attribute_duration_value` INT NULL,
    `special_effect_id` VARCHAR(64) NULL,
    `effect_type` VARCHAR(64) NULL,
    `effect_attribute` VARCHAR(32) NULL,
    `effect_value` INT NULL,
    `effect_config` TEXT NULL,
    `source_row` INT NULL,
    `enabled` TINYINT NOT NULL DEFAULT 1,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_item_config_deck` (`enabled`, `purchasable`, `deck_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='item card config';

DROP PROCEDURE IF EXISTS `ensure_item_config_official_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_item_config_official_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'item_category'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `item_category` VARCHAR(32) NULL AFTER `item_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'item_tag'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `item_tag` VARCHAR(64) NULL AFTER `description`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'purchasable'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `purchasable` TINYINT NOT NULL DEFAULT 1 AFTER `item_tag`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'deck_type'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `deck_type` VARCHAR(32) NOT NULL DEFAULT 'SHOP' AFTER `purchasable`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'deck_copy_count'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `deck_copy_count` INT NOT NULL DEFAULT 2 AFTER `deck_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'attr_strength_delta'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `attr_strength_delta` INT NOT NULL DEFAULT 0 AFTER `deck_type`,
            ADD COLUMN `attr_speed_delta` INT NOT NULL DEFAULT 0 AFTER `attr_strength_delta`,
            ADD COLUMN `attr_social_delta` INT NOT NULL DEFAULT 0 AFTER `attr_speed_delta`,
            ADD COLUMN `attr_charm_delta` INT NOT NULL DEFAULT 0 AFTER `attr_social_delta`,
            ADD COLUMN `attr_magic_delta` INT NOT NULL DEFAULT 0 AFTER `attr_charm_delta`,
            ADD COLUMN `attr_mind_delta` INT NOT NULL DEFAULT 0 AFTER `attr_magic_delta`,
            ADD COLUMN `attribute_duration_type` VARCHAR(32) NULL AFTER `attr_mind_delta`,
            ADD COLUMN `attribute_duration_value` INT NULL AFTER `attribute_duration_type`,
            ADD COLUMN `special_effect_id` VARCHAR(64) NULL AFTER `attribute_duration_value`,
            ADD INDEX `idx_item_config_special_effect` (`special_effect_id`);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'effect_type'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `effect_type` VARCHAR(64) NULL AFTER `deck_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'effect_attribute'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `effect_attribute` VARCHAR(32) NULL AFTER `effect_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'effect_value'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `effect_value` INT NULL AFTER `effect_attribute`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'effect_config'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `effect_config` TEXT NULL AFTER `effect_value`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'item_config'
        AND COLUMN_NAME = 'source_row'
    ) THEN
        ALTER TABLE `item_config`
            ADD COLUMN `source_row` INT NULL AFTER `effect_config`;
    END IF;

    ALTER TABLE `item_config`
        MODIFY COLUMN `buy_price` INT NULL,
        MODIFY COLUMN `sell_price` INT NULL,
        MODIFY COLUMN `description` VARCHAR(1000) NULL;
END//
DELIMITER ;
CALL `ensure_item_config_official_columns`();
DROP PROCEDURE IF EXISTS `ensure_item_config_official_columns`;

SET FOREIGN_KEY_CHECKS = 0;
DELETE FROM `shop_shelf`;
DELETE FROM `player_item`;
DELETE FROM `item_config`
WHERE `id` BETWEEN 201 AND 206
   OR `id` BETWEEN 1001 AND 1040;
SET FOREIGN_KEY_CHECKS = 1;

INSERT INTO `item_config` (
    `id`,
    `item_name`,
    `item_type`,
    `item_category`,
    `buy_price`,
    `sell_price`,
    `description`,
    `item_tag`,
    `purchasable`,
    `deck_type`,
    `effect_type`,
    `effect_attribute`,
    `effect_value`,
    `effect_config`,
    `source_row`,
    `enabled`
)
VALUES
    (1001, '天角兽护身符', 'EQUIPMENT', '法器', 3, 2, '装备后心灵-1，当你偷窃时，你判定的点数+2', '干扰', 1, 'SHOP', 'CHECK_MODIFIER', 'MIND', -1, 'STEAL_CHECK_MODIFIER:+2', 2, 1),
    (1002, '黑色玄石王座碎片', 'EQUIPMENT', '法器', 3, 2, '装备后心灵-1，当你偷窃时，可选择对手的一个伙伴或装备，使其暂时失效', '干扰', 1, 'SHOP', 'CHECK_MODIFIER', 'MIND', -1, 'STEAL_DISABLE_TARGET', 3, 1),
    (1003, '苹果', 'CONSUMABLE', '食品', 1, 0, '使用后此回合团队速度+2', NULL, 1, 'SHOP', NULL, NULL, NULL, 'TURN_TEAM_ATTRIBUTE:SPEED:+2', 4, 1),
    (1004, '纸杯蛋糕', 'CONSUMABLE', '食品', 1, 0, '使用后此回合团队社交+2', NULL, 1, 'SHOP', NULL, NULL, NULL, 'TURN_TEAM_ATTRIBUTE:SOCIAL:+2', 5, 1),
    (1005, '花束', 'CONSUMABLE', '杂物', 1, 0, '使用后此回合团队心灵和魅力+2', NULL, 1, 'SHOP', NULL, NULL, NULL, 'TURN_TEAM_ATTRIBUTE:MIND:+2;CHARM:+2', 6, 1),
    (1006, '机器', 'EQUIPMENT', '工具', 3, 2, '如果你没有伙伴，则你手牌中的装备也生效', '无伙伴', 1, 'SHOP', NULL, NULL, NULL, 'NO_PARTNER_HAND_EQUIPMENT_ACTIVE', 7, 1),
    (1007, '宠物', 'EQUIPMENT', '杂物', 3, 1, '如果你没有伙伴，则装备后你的团队全部数值+1，但伙伴栏-1', '无伙伴', 1, 'SHOP', NULL, NULL, NULL, 'NO_PARTNER_ALL_ATTRIBUTES:+1;PARTNER_SLOT:-1', 8, 1),
    (1008, '提琴', 'EQUIPMENT', '乐器', 2, 1, '装备后团队心灵+2', NULL, 1, 'SHOP', 'CHECK_MODIFIER', 'MIND', 2, NULL, 9, 1),
    (1009, '派对大炮', 'EQUIPMENT', '工具', 2, 1, '装备后团队社交+1', NULL, 1, 'SHOP', 'CHECK_MODIFIER', 'SOCIAL', 1, NULL, 10, 1),
    (1010, '故事书', 'EQUIPMENT', '书籍', 3, 2, '当你完成一个任务后，可进行一次魔法判定，≥7则可翻开一个任务，选择是否接受', '任务', 1, 'SHOP', NULL, NULL, NULL, 'AFTER_QUEST_COMPLETE_MAGIC_CHECK:7:REVEAL_QUEST', 11, 1),
    (1011, '法杖', 'EQUIPMENT', '法器', 3, 2, '回合开始前，你可将团队魔法视为此回合的行动点。若你这么做，你可以花费4行动点传送穿过地块的缝隙到对面格子', NULL, 1, 'SHOP', NULL, NULL, NULL, 'TURN_START_MAGIC_AS_ACTION;ACTION_TELEPORT_GAP:4', 12, 1),
    (1012, '话筒', 'CONSUMABLE', '乐器', 1, 0, '使用后本回合可免费刷新商店两次', NULL, 1, 'SHOP', NULL, NULL, NULL, 'FREE_SHOP_REFRESH:2', 13, 1),
    (1013, '魔法书', 'EQUIPMENT', '书籍', 2, 1, '装备后团队魔法+2', NULL, 1, 'SHOP', 'CHECK_MODIFIER', 'MAGIC', 2, NULL, 14, 1),
    (1014, '滑板', 'EQUIPMENT', '载具', 2, 1, '装备后团队速度+1', NULL, 1, 'SHOP', 'CHECK_MODIFIER', 'SPEED', 1, NULL, 15, 1),
    (1015, '拖车', 'EQUIPMENT', '载具', 3, 2, '装备后负重+2，如果你没有伙伴，每回合开始前，可选择将任意移动点和负重相互转换', '无伙伴', 1, 'SHOP', NULL, NULL, NULL, 'LOAD:+2;NO_PARTNER_TURN_START_SWAP_SPEED_LOAD', 16, 1),
    (1016, '蛋糕', 'CONSUMABLE', '食品', 2, 0, '使用后此回合团队所有面板数值+2', NULL, 1, 'SHOP', NULL, NULL, NULL, 'TURN_TEAM_ALL_ATTRIBUTES:+2', 17, 1),
    (1017, '药剂', 'CONSUMABLE', '法器', 2, 1, '使用后你的团队所有面板数值+1持续两回合', NULL, 1, 'SHOP', NULL, NULL, NULL, 'TEAM_ALL_ATTRIBUTES:+1:DURATION_2_ROUNDS', 18, 1),
    (1018, '马蹄铁', 'EQUIPMENT', '工具', 2, 1, '装备后团队力量+2', NULL, 1, 'SHOP', 'CHECK_MODIFIER', 'STRENGTH', 2, NULL, 19, 1),
    (1019, '苹果派', 'CONSUMABLE', '食品', 2, 0, '使用后此回合团队力量、速度、社交+2，可对两格范围内对手扔出，使对手跳过下回合', NULL, 1, 'SHOP', NULL, NULL, NULL, 'TURN_TEAM_ATTRIBUTE:STRENGTH:+2;SPEED:+2;SOCIAL:+2;RANGE_SKIP_NEXT_TURN:2', 20, 1),
    (1020, '衣服', 'EQUIPMENT', '服装', 2, 1, '装备后团队魅力+2', NULL, 1, 'SHOP', 'CHECK_MODIFIER', 'CHARM', 2, NULL, 21, 1),
    (1021, '面具', 'CONSUMABLE', '服装', 1, 0, '偷窃失败后可弃此牌免除惩罚', '干扰', 1, 'SHOP', NULL, NULL, NULL, 'STEAL_FAIL_CANCEL_PENALTY', 22, 1),
    (1022, '纸笔', 'CONSUMABLE', '书籍', 2, 1, '对同格对手使用，获取其一个正在进行的普通任务', NULL, 1, 'SHOP', NULL, NULL, NULL, 'SAME_CELL_STEAL_NORMAL_QUEST', 23, 1),
    (1023, '奖杯', 'CONSUMABLE', '杂物', 3, 0, '出售给商店后获得2声望', NULL, 1, 'SHOP', NULL, NULL, NULL, 'SELL_GAIN_PRESTIGE:2', 24, 1),
    (1024, '雷雨云', 'CONSUMABLE', '杂物', 2, 1, '使用后，将一个标记放在地图上，标记范围一格内的对手判定难度+2，持续到范围内有对手投到1或6', NULL, 1, 'SHOP', NULL, NULL, NULL, 'PLACE_MARKER_RANGE_CHECK_DIFFICULTY:+2:RANGE_1:UNTIL_ROLL_1_OR_6', 25, 1),
    (1025, '眼镜', 'EQUIPMENT', '服装', 3, 2, '装备后团队魅力+1，如果你的团队魅力≥5，则所有判定难度-1', NULL, 1, 'SHOP', 'CHECK_MODIFIER', 'CHARM', 1, 'IF_TEAM_CHARM_GTE_5_CHECK_DIFFICULTY:-1', 26, 1),
    (1026, '绳索', 'CONSUMABLE', '工具', 1, 0, '可对两格范围内对手使用，使用后禁用对手的伙伴一回合', NULL, 0, 'DISABLED', NULL, NULL, NULL, 'RANGE_DISABLE_PARTNER:2:DURATION_1_ROUND', 27, 0),
    (1027, '耳机', 'EQUIPMENT', '乐器', 3, 2, '所有装备为面板增加的数字翻倍（减少的数字不会被翻倍）', '无伙伴', 1, 'SHOP', NULL, NULL, NULL, 'DOUBLE_EQUIPMENT_POSITIVE_ATTRIBUTE_BONUS', 28, 1),
    (1028, '蝴蝶结', 'EQUIPMENT', '服装', 3, 2, '装备后团队心灵+1，若你的团队心灵≥5，则你的团队无法被对手选中（包括偷窃、道具、技能，对拥有反派伙伴的玩家无效）', NULL, 1, 'SHOP', 'CHECK_MODIFIER', 'MIND', 1, 'IF_TEAM_MIND_GTE_5_UNTARGETABLE_EXCEPT_VILLAIN_PARTNER', 29, 1),
    (1029, '信物', 'CONSUMABLE', '杂物', 2, 1, '当有人招募伙伴时，可选择一个其不要的伙伴，将其移出游戏。当你下次招募伙伴时，ta会作为额外选项出现。', NULL, 1, 'SHOP', NULL, NULL, NULL, 'ON_RECRUIT_PARTNER_HOLD_REJECTED_PARTNER_AS_EXTRA_OPTION', 30, 1),
    (1030, '宝石', 'CONSUMABLE', '杂物', 3, 0, '出售后随机获得两件道具', NULL, 1, 'SHOP', NULL, NULL, NULL, 'SELL_RANDOM_ITEMS:2', 31, 1),
    (1031, '望远镜', 'CONSUMABLE', '工具', 1, 0, '随时可以使用。使用后移除商店中的一张道具，只有你能购买该道具。', NULL, 1, 'SHOP', NULL, NULL, NULL, 'PRIVATE_BUY_REMOVED_SHOP_ITEM', 32, 1),
    (1032, '无锁不开钥匙', 'CONSUMABLE', '法器', 3, 2, '若场上存在折合声望＞10的玩家，且你的折合声望全场最低，则在地狱提交该卡，可招募一次反派', NULL, 1, 'SHOP', NULL, NULL, NULL, 'HELL_SUBMIT_IF_LOWEST_PRESTIGE_AND_ANY_GT_10_RECRUIT_VILLAIN', 33, 1),
    (1033, '教委会圣徽', 'EQUIPMENT', '法器', NULL, 5, '在你回合开始前，你可花费所有行动点，移动到任意位置', '任务', 0, 'SPECIAL', NULL, NULL, NULL, 'TURN_START_SPEND_ALL_ACTION_MOVE_ANYWHERE', 35, 1),
    (1034, '暮光权杖', 'EQUIPMENT', '杂物', NULL, 5, '你的团队全部数值+1，若你没有伙伴，则判定难度-1', '独狼', 0, 'SPECIAL', NULL, NULL, NULL, 'TEAM_ALL_ATTRIBUTES:+1;NO_PARTNER_CHECK_DIFFICULTY:-1', 36, 1),
    (1035, '碟机与音响系统', 'CONSUMABLE', '乐器', NULL, 5, '到伙伴招募处提交该道具可直接获得DJ和奥塔维亚（若她们不在场）', '拉琴', 0, 'SPECIAL', NULL, NULL, NULL, 'PARTNER_POINT_SUBMIT_GAIN_DJ_AND_OCTAVIA', 37, 1),
    (1036, '谐律之源', 'CONSUMABLE', '法器', NULL, 5, '对一格范围内有反派伙伴的对手使用，立即击败反派，你获得10声望', 'boss', 0, 'SPECIAL', NULL, NULL, NULL, 'RANGE_DEFEAT_VILLAIN_PARTNER_GAIN_PRESTIGE:10', 38, 1),
    (1037, '心想事成之书', 'EQUIPMENT', '书籍', NULL, 5, '团队心灵-2，本局你能额外执行心灵-1的偷窃一次。', '偷窃', 0, 'SPECIAL', 'CHECK_MODIFIER', 'MIND', -2, 'EXTRA_STEAL_MIND_MINUS_1_ONCE_PER_GAME', 39, 1),
    (1038, '苹果榨汁机6000型', 'EQUIPMENT', '载具', NULL, NULL, '在你的回合开始时，获得2金币', '赚钱', 0, 'SPECIAL', NULL, NULL, NULL, 'TURN_START_GAIN_COINS:2', 40, 1),
    (1039, '文物', 'CONSUMABLE', '杂物', NULL, NULL, '出售该道具，获得5声望或15金币', NULL, 0, 'SPECIAL', NULL, NULL, NULL, 'SELL_CHOOSE_PRESTIGE_OR_COINS:5:15', 41, 1)
ON DUPLICATE KEY UPDATE
    `item_name` = VALUES(`item_name`),
    `item_type` = VALUES(`item_type`),
    `item_category` = VALUES(`item_category`),
    `buy_price` = VALUES(`buy_price`),
    `sell_price` = VALUES(`sell_price`),
    `description` = VALUES(`description`),
    `item_tag` = VALUES(`item_tag`),
    `purchasable` = VALUES(`purchasable`),
    `deck_type` = VALUES(`deck_type`),
    `effect_type` = VALUES(`effect_type`),
    `effect_attribute` = VALUES(`effect_attribute`),
    `effect_value` = VALUES(`effect_value`),
    `effect_config` = VALUES(`effect_config`),
    `source_row` = VALUES(`source_row`),
    `enabled` = VALUES(`enabled`);

UPDATE `item_config`
SET `attr_strength_delta` = 0,
    `attr_speed_delta` = 0,
    `attr_social_delta` = 0,
    `attr_charm_delta` = 0,
    `attr_magic_delta` = 0,
    `attr_mind_delta` = 0,
    `attribute_duration_type` = NULL,
    `attribute_duration_value` = NULL,
    `special_effect_id` = NULL,
    `effect_type` = NULL,
    `effect_attribute` = NULL,
    `effect_value` = NULL,
    `effect_config` = NULL
WHERE `id` BETWEEN 1001 AND 1040;

UPDATE `item_config` SET `attr_mind_delta` = -1, `special_effect_id` = 'TALISMAN_STEAL_CHECK_PLUS_2' WHERE `id` = 1001;
UPDATE `item_config` SET `attr_mind_delta` = -1, `special_effect_id` = 'BLACK_STONE_STEAL_DISABLE_TARGET' WHERE `id` = 1002;
UPDATE `item_config` SET `attr_speed_delta` = 2, `attribute_duration_type` = 'TURN', `attribute_duration_value` = 1 WHERE `id` = 1003;
UPDATE `item_config` SET `attr_social_delta` = 2, `attribute_duration_type` = 'TURN', `attribute_duration_value` = 1 WHERE `id` = 1004;
UPDATE `item_config` SET `attr_charm_delta` = 2, `attr_mind_delta` = 2, `attribute_duration_type` = 'TURN', `attribute_duration_value` = 1 WHERE `id` = 1005;
UPDATE `item_config` SET `special_effect_id` = 'MACHINE_NO_PARTNER_HAND_EQUIPMENT_ACTIVE' WHERE `id` = 1006;
UPDATE `item_config` SET `special_effect_id` = 'PET_NO_PARTNER_ALL_ATTR_PLUS_1_PARTNER_SLOT_MINUS_1' WHERE `id` = 1007;
UPDATE `item_config` SET `attr_mind_delta` = 2 WHERE `id` = 1008;
UPDATE `item_config` SET `attr_social_delta` = 1 WHERE `id` = 1009;
UPDATE `item_config` SET `special_effect_id` = 'STORYBOOK_AFTER_QUEST_MAGIC_REVEAL' WHERE `id` = 1010;
UPDATE `item_config` SET `special_effect_id` = 'STAFF_MAGIC_AS_ACTION_AND_GAP_TELEPORT' WHERE `id` = 1011;
UPDATE `item_config` SET `special_effect_id` = 'MIC_FREE_SHOP_REFRESH_2' WHERE `id` = 1012;
UPDATE `item_config` SET `attr_magic_delta` = 2 WHERE `id` = 1013;
UPDATE `item_config` SET `attr_speed_delta` = 1 WHERE `id` = 1014;
UPDATE `item_config` SET `special_effect_id` = 'TRAILER_LOAD_PLUS_1_NO_PARTNER_SWAP' WHERE `id` = 1015;
UPDATE `item_config` SET `attr_strength_delta` = 2, `attr_speed_delta` = 2, `attr_social_delta` = 2, `attr_charm_delta` = 2, `attr_magic_delta` = 2, `attr_mind_delta` = 2, `attribute_duration_type` = 'TURN', `attribute_duration_value` = 1 WHERE `id` = 1016;
UPDATE `item_config` SET `attr_strength_delta` = 1, `attr_speed_delta` = 1, `attr_social_delta` = 1, `attr_charm_delta` = 1, `attr_magic_delta` = 1, `attr_mind_delta` = 1, `attribute_duration_type` = 'ROUND', `attribute_duration_value` = 2 WHERE `id` = 1017;
UPDATE `item_config` SET `attr_strength_delta` = 2 WHERE `id` = 1018;
UPDATE `item_config` SET `attr_strength_delta` = 2, `attr_speed_delta` = 2, `attr_social_delta` = 2, `attribute_duration_type` = 'TURN', `attribute_duration_value` = 1, `special_effect_id` = 'APPLE_PIE_RANGE_SKIP_NEXT_TURN' WHERE `id` = 1019;
UPDATE `item_config` SET `attr_charm_delta` = 2 WHERE `id` = 1020;
UPDATE `item_config` SET `special_effect_id` = 'MASK_STEAL_FAIL_CANCEL_PENALTY' WHERE `id` = 1021;
UPDATE `item_config` SET `special_effect_id` = 'PAPER_PEN_SAME_CELL_STEAL_NORMAL_QUEST' WHERE `id` = 1022;
UPDATE `item_config` SET `special_effect_id` = 'TROPHY_SELL_GAIN_PRESTIGE_2' WHERE `id` = 1023;
UPDATE `item_config` SET `special_effect_id` = 'THUNDERCLOUD_PLACE_CHECK_DIFFICULTY_MARKER' WHERE `id` = 1024;
UPDATE `item_config` SET `attr_charm_delta` = 1, `special_effect_id` = 'GLASSES_CHARM_GTE_5_CHECK_DIFFICULTY_MINUS_1' WHERE `id` = 1025;
UPDATE `item_config` SET `special_effect_id` = 'ROPE_RANGE_DISABLE_PARTNER_1_ROUND' WHERE `id` = 1026;
UPDATE `item_config` SET `special_effect_id` = 'HEADPHONES_DOUBLE_EQUIPMENT_POSITIVE_ATTR' WHERE `id` = 1027;
UPDATE `item_config` SET `attr_mind_delta` = 1, `special_effect_id` = 'BOW_MIND_GTE_5_UNTARGETABLE' WHERE `id` = 1028;
UPDATE `item_config` SET `special_effect_id` = 'TOKEN_HOLD_REJECTED_PARTNER' WHERE `id` = 1029;
UPDATE `item_config` SET `special_effect_id` = 'GEM_SELL_DRAW_ITEMS_2' WHERE `id` = 1030;
UPDATE `item_config` SET `special_effect_id` = 'TELESCOPE_PRIVATE_BUY_REMOVED_SHOP_ITEM' WHERE `id` = 1031;
UPDATE `item_config` SET `special_effect_id` = 'KEY_HELL_LOWEST_PRESTIGE_RECRUIT_VILLAIN' WHERE `id` = 1032;
UPDATE `item_config`
SET `deck_copy_count` = CASE
    WHEN `id` = 1032 THEN 1
    WHEN `deck_type` = 'SHOP' THEN 2
    ELSE 1
END
WHERE `id` BETWEEN 1001 AND 1039;
UPDATE `item_config` SET `special_effect_id` = 'BADGE_TURN_START_SPEND_ALL_ACTION_MOVE_ANYWHERE' WHERE `id` = 1033;
UPDATE `item_config` SET `attr_strength_delta` = 1, `attr_speed_delta` = 1, `attr_social_delta` = 1, `attr_charm_delta` = 1, `attr_magic_delta` = 1, `attr_mind_delta` = 1, `special_effect_id` = 'TWILIGHT_SCEPTER_NO_PARTNER_CHECK_DIFFICULTY_MINUS_1' WHERE `id` = 1034;
UPDATE `item_config` SET `special_effect_id` = 'SOUND_SYSTEM_PARTNER_POINT_GAIN_DJ_OCTAVIA' WHERE `id` = 1035;
UPDATE `item_config` SET `special_effect_id` = 'HARMONY_SOURCE_DEFEAT_VILLAIN_GAIN_PRESTIGE_10' WHERE `id` = 1036;
UPDATE `item_config` SET `attr_mind_delta` = -2, `special_effect_id` = 'WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE' WHERE `id` = 1037;
UPDATE `item_config` SET `special_effect_id` = 'JUICER_TURN_START_GAIN_COINS_2' WHERE `id` = 1038;
UPDATE `item_config` SET `special_effect_id` = 'RELIC_SELL_CHOOSE_PRESTIGE_5_OR_COINS_15' WHERE `id` = 1039;

INSERT INTO `item_config` (
    `id`,
    `item_name`,
    `item_type`,
    `item_category`,
    `buy_price`,
    `sell_price`,
    `description`,
    `item_tag`,
    `purchasable`,
    `deck_type`,
    `effect_type`,
    `effect_attribute`,
    `effect_value`,
    `effect_config`,
    `source_row`,
    `enabled`
)
VALUES (
    1041,
    '水晶爱心',
    'CONSUMABLE',
    '法器',
    NULL,
    NULL,
    '在黑晶王两格范围内使用，击败黑晶王',
    'boss',
    0,
    'BOSS',
    NULL,
    NULL,
    NULL,
    'SOMBRA_CRYSTAL_HEART',
    0,
    1
)
ON DUPLICATE KEY UPDATE
    `item_name` = VALUES(`item_name`),
    `item_type` = VALUES(`item_type`),
    `item_category` = VALUES(`item_category`),
    `buy_price` = VALUES(`buy_price`),
    `sell_price` = VALUES(`sell_price`),
    `description` = VALUES(`description`),
    `item_tag` = VALUES(`item_tag`),
    `purchasable` = VALUES(`purchasable`),
    `deck_type` = VALUES(`deck_type`),
    `special_effect_id` = 'SOMBRA_CRYSTAL_HEART',
    `effect_config` = VALUES(`effect_config`),
    `enabled` = VALUES(`enabled`);

UPDATE `item_config`
SET `special_effect_id` = 'SOMBRA_CRYSTAL_HEART'
WHERE `id` = 1041;

UPDATE `item_config`
SET `deck_copy_count` = 1
WHERE `id` = 1041;

SELECT 'official_item_deck_seed done' AS message;
