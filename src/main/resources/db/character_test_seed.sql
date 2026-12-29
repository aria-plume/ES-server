-- Official initial character seed from 桌游二代扩展与补丁1.53.xlsx.
-- Character special skills are stored as text/effect ids first; unimplemented
-- effects stay as TODO markers so formal admission can track them.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `character_config` (
    `id` BIGINT NOT NULL,
    `code` VARCHAR(64) NOT NULL,
    `name` VARCHAR(64) NOT NULL,
    `character_type` VARCHAR(32) NOT NULL,
    `title` VARCHAR(64) NULL,
    `attr_strength` INT NOT NULL,
    `attr_speed` INT NOT NULL,
    `attr_social` INT NOT NULL,
    `attr_charm` INT NOT NULL,
    `attr_magic` INT NOT NULL,
    `attr_mind` INT NOT NULL,
    `description` VARCHAR(255) NULL,
    `background` TEXT NULL,
    `skill_name` VARCHAR(64) NULL,
    `skill_text` TEXT NULL,
    `skill_effect_id` VARCHAR(96) NULL,
    `implementation_status` VARCHAR(32) NOT NULL DEFAULT 'TODO',
    `source_row` INT NULL,
    `enabled` TINYINT NOT NULL DEFAULT 1,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_character_config_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='initial character config';

DROP PROCEDURE IF EXISTS `ensure_character_config_official_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_character_config_official_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'character_config'
        AND COLUMN_NAME = 'title'
    ) THEN
        ALTER TABLE `character_config`
            ADD COLUMN `title` VARCHAR(64) NULL AFTER `character_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'character_config'
        AND COLUMN_NAME = 'background'
    ) THEN
        ALTER TABLE `character_config`
            ADD COLUMN `background` TEXT NULL AFTER `description`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'character_config'
        AND COLUMN_NAME = 'skill_name'
    ) THEN
        ALTER TABLE `character_config`
            ADD COLUMN `skill_name` VARCHAR(64) NULL AFTER `background`,
            ADD COLUMN `skill_text` TEXT NULL AFTER `skill_name`,
            ADD COLUMN `skill_effect_id` VARCHAR(96) NULL AFTER `skill_text`,
            ADD COLUMN `implementation_status` VARCHAR(32) NOT NULL DEFAULT 'TODO' AFTER `skill_effect_id`,
            ADD COLUMN `source_row` INT NULL AFTER `implementation_status`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'character_config'
        AND INDEX_NAME = 'uk_character_config_code'
    ) THEN
        ALTER TABLE `character_config`
            ADD UNIQUE KEY `uk_character_config_code` (`code`);
    END IF;
END//
DELIMITER ;
CALL `ensure_character_config_official_columns`();
DROP PROCEDURE IF EXISTS `ensure_character_config_official_columns`;

INSERT INTO `character_config` (
    `id`,
    `code`,
    `name`,
    `character_type`,
    `title`,
    `attr_strength`,
    `attr_speed`,
    `attr_social`,
    `attr_charm`,
    `attr_magic`,
    `attr_mind`,
    `description`,
    `background`,
    `skill_name`,
    `skill_text`,
    `skill_effect_id`,
    `implementation_status`,
    `source_row`,
    `enabled`
)
VALUES
    (101, 'INITIAL_CHANCE_DICE', '机遇骰子', 'INITIAL', '吉祥物', 2, 2, 3, 2, 2, 3, '吉祥物', '“他们说这个游戏差一个人，我就来了”', '特权', '本局两次，已出点待确认时本次最终数值+4；重投清除本轮加成', 'CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3', 'IMPLEMENTED', 6, 1),
    (102, 'INITIAL_BIG_BRIAN', '大布莱恩', 'INITIAL', '？？？', 2, 2, 1, 3, 2, 1, '？？？', '没马知道他的名字、来自哪，更没马知道他是来干什么的', '变形魔法', '每回合开始前，选择自己角色的一个面板使其+1持续一回合', 'CHARACTER_BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1', 'IMPLEMENTED', 11, 1),
    (103, 'INITIAL_ORANGE_FEATHER', '橙羽', 'INITIAL', '实习生', 2, 3, 2, 3, 2, 2, '实习生', '刚入社会，清澈而愚蠢', '实习任务', '你可在任意地点领取一个任务（一局一次）', 'CHARACTER_ORANGE_FEATHER_ACCEPT_QUEST_ANYWHERE', 'IMPLEMENTED', 5, 1),
    (104, 'INITIAL_XUN_YU', '循雨', 'INITIAL', '（前）天气工厂员工', 3, 3, 2, 2, 2, 2, '（前）天气工厂员工', '“中心城昨日的暴雨系外包人员失误所为，现已开除”', '讨薪成功', '当你首次到达天气工厂时，获得4金币', 'CHARACTER_XUN_YU_WEATHER_FACTORY_COINS', 'IMPLEMENTED', 4, 1),
    (105, 'INITIAL_HONG_FANG', '红方', 'INITIAL', '赌徒', 3, 2, 2, 3, 2, 2, '赌徒', '不是每个赌徒都有独门秘诀，要不他怎么会沦落至此', '神之一手', '将骰子点数变为6（一局一次）', 'CHARACTER_HONG_FANG_SET_DICE_6', 'IMPLEMENTED', 7, 1),
    (106, 'INITIAL_EGG_WHITE', '蛋黄', 'INITIAL', '旅行者', 2, 2, 3, 2, 2, 3, '旅行者', '为追随美食与美景而出发', '启动资金', '前两次成功使用铁路免金币，每相邻站仍消耗1行动值', 'CHARACTER_EGG_WHITE_FREE_RAILWAY_2', 'IMPLEMENTED', 3, 1),
    (107, 'INITIAL_TURBID_STAR', '浊星', 'INITIAL', '落榜生', 3, 2, 2, 2, 3, 2, '落榜生', '离皇家魔法学院普招线差个一百多分吧', '魔法把戏', '将一个道具的种类改变为任意种类（一局一次）', 'CHARACTER_TURBID_STAR_CHANGE_ITEM_CATEGORY', 'IMPLEMENTED', 2, 1),
    (108, 'INITIAL_EQUATIONS', '正负等式', 'INITIAL', '穿越者', 4, 2, 2, 2, 2, 2, '穿越者', '我重生了，这一世我变成了一只马', '吴先生的馈赠', '开局抽取三张随机道具，选择获得其中一个，将其余的洗回道具牌堆', 'CHARACTER_EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1', 'IMPLEMENTED', 8, 1),
    (109, 'INITIAL_YE_LING', '夜灵', 'INITIAL', '夜骐', 2, 3, 2, 2, 3, 2, '夜骐', '到中心城求学，但是作为被歧视已久的夜骐，诸事不顺', '通宵', '获得一个额外回合（一局一次）', 'CHARACTER_YE_LING_EXTRA_TURN_PENDING', 'IMPLEMENTED', 9, 1),
    (110, 'INITIAL_DAN_QING', '丹青', 'INITIAL', '东方小马', 1, 2, 4, 2, 2, 3, '东方小马', '夜灵的朋友，作为弯角的东方小马，在被歧视这一块与夜灵很有共同语言', '（被）种族歧视', '你需获得22声望才获胜？', 'CHARACTER_DAN_QING_WIN_TARGET_22_PRESTIGE', 'IMPLEMENTED', 10, 1)
ON DUPLICATE KEY UPDATE
    `code` = VALUES(`code`),
    `name` = VALUES(`name`),
    `character_type` = VALUES(`character_type`),
    `title` = VALUES(`title`),
    `attr_strength` = VALUES(`attr_strength`),
    `attr_speed` = VALUES(`attr_speed`),
    `attr_social` = VALUES(`attr_social`),
    `attr_charm` = VALUES(`attr_charm`),
    `attr_magic` = VALUES(`attr_magic`),
    `attr_mind` = VALUES(`attr_mind`),
    `description` = VALUES(`description`),
    `background` = VALUES(`background`),
    `skill_name` = VALUES(`skill_name`),
    `skill_text` = VALUES(`skill_text`),
    `skill_effect_id` = VALUES(`skill_effect_id`),
    `implementation_status` = VALUES(`implementation_status`),
    `source_row` = VALUES(`source_row`),
    `enabled` = VALUES(`enabled`);

SELECT 'character_test_seed done' AS message;
