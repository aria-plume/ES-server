CREATE TABLE IF NOT EXISTS `partner_config` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'partner config id',
    `partner_code` VARCHAR(64) NOT NULL COMMENT 'unique partner code',
    `partner_name` VARCHAR(64) NOT NULL COMMENT 'partner display name',
    `partner_type` VARCHAR(32) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL, VILLAIN',
    `description` VARCHAR(255) NULL COMMENT 'partner description',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT 'display and draw order',
    `attr_strength` VARCHAR(16) NULL COMMENT 'strength panel value',
    `attr_speed` VARCHAR(16) NULL COMMENT 'speed panel value',
    `attr_magic` VARCHAR(16) NULL COMMENT 'magic panel value',
    `attr_charm` VARCHAR(16) NULL COMMENT 'charm panel value',
    `attr_mind` VARCHAR(16) NULL COMMENT 'mind panel value',
    `attr_social` VARCHAR(16) NULL COMMENT 'social panel value',
    `recruit_condition` VARCHAR(1000) NULL COMMENT 'recruit condition text',
    `skill_one` TEXT NULL COMMENT 'first skill text',
    `skill_two` TEXT NULL COMMENT 'second skill text',
    `bond_skill` TEXT NULL COMMENT 'bond skill text',
    `enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '1 enabled, 0 disabled',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_partner_config_code` (`partner_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='partner config';

DROP PROCEDURE IF EXISTS `ensure_partner_config_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_partner_config_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'partner_type'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `partner_type` VARCHAR(32) NOT NULL DEFAULT 'NORMAL' AFTER `partner_name`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'sort_order'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `sort_order` INT NOT NULL DEFAULT 0 AFTER `description`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'attr_strength'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `attr_strength` VARCHAR(16) NULL AFTER `sort_order`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'attr_speed'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `attr_speed` VARCHAR(16) NULL AFTER `attr_strength`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'attr_magic'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `attr_magic` VARCHAR(16) NULL AFTER `attr_speed`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'attr_charm'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `attr_charm` VARCHAR(16) NULL AFTER `attr_magic`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'attr_mind'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `attr_mind` VARCHAR(16) NULL AFTER `attr_charm`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'attr_social'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `attr_social` VARCHAR(16) NULL AFTER `attr_mind`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'recruit_condition'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `recruit_condition` VARCHAR(1000) NULL AFTER `attr_social`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'skill_one'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `skill_one` TEXT NULL AFTER `recruit_condition`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'skill_two'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `skill_two` TEXT NULL AFTER `skill_one`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'partner_config'
        AND COLUMN_NAME = 'bond_skill'
    ) THEN
        ALTER TABLE `partner_config`
            ADD COLUMN `bond_skill` TEXT NULL AFTER `skill_two`;
    END IF;
END //
DELIMITER ;
CALL `ensure_partner_config_columns`();
DROP PROCEDURE IF EXISTS `ensure_partner_config_columns`;

CREATE TABLE IF NOT EXISTS `player_partner` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'player partner id',
    `game_id` BIGINT NOT NULL COMMENT 'game session id',
    `player_id` BIGINT NOT NULL COMMENT 'game player id',
    `partner_id` BIGINT NOT NULL COMMENT 'partner config id',
    `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, LOST',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_player_partner_once` (`game_id`, `player_id`, `partner_id`),
    KEY `idx_player_partner_player` (`game_id`, `player_id`),
    CONSTRAINT `fk_player_partner_game`
        FOREIGN KEY (`game_id`) REFERENCES `game_session` (`id`)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT `fk_player_partner_player`
        FOREIGN KEY (`player_id`) REFERENCES `game_player` (`id`)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT `fk_player_partner_config`
        FOREIGN KEY (`partner_id`) REFERENCES `partner_config` (`id`)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='player recruited partners';

DELETE FROM `partner_config`
WHERE `partner_code` IN ('LIGHT_FEATHER', 'IRON_HOOF', 'SHADOW_LOCK', 'NIGHTMARE_MOON', 'QUEEN_CHRYSALIS')
AND NOT EXISTS (
    SELECT 1
    FROM `player_partner`
    WHERE `player_partner`.`partner_id` = `partner_config`.`id`
);

INSERT INTO `partner_config` (
    `sort_order`,
    `partner_code`,
    `partner_name`,
    `partner_type`,
    `description`,
    `attr_strength`,
    `attr_speed`,
    `attr_magic`,
    `attr_charm`,
    `attr_mind`,
    `attr_social`,
    `recruit_condition`,
    `skill_one`,
    `skill_two`,
    `bond_skill`,
    `enabled`
)
VALUES
    (1, 'TWILIGHT_SPARKLE', '暮光闪闪', 'NORMAL', '清单狂魔：你可以同时接受三个任务 | 友谊公主：在完成任务后，额外获得1声望 | 主角团：若m6同时在场，则你立即获得胜利', '-', '-', '6', '-', '4', '3', '花费5点声望或花费两个书籍', '清单狂魔：你可以同时接受三个任务', '友谊公主：在完成任务后，额外获得1声望', '主角团：若m6同时在场，则你立即获得胜利', 1),
    (2, 'PINKIE_PIE', '萍琪派', 'NORMAL', '派对时间：你的伙伴栏位+3，且花费3声望可随机获得一个伙伴（一局一次） | 派对争锋：若你拥有起司三明治，则你招募伙伴时，花费的声望再-1', '-', '3', NULL, '-', '-', '6', '花费5点声望或你没有伙伴的情况下花费一个派对大炮', '派对时间：你的伙伴栏位+3，且花费3声望可随机获得一个伙伴（一局一次）', NULL, '派对争锋：若你拥有起司三明治，则你招募伙伴时，花费的声望再-1', 1),
    (3, 'RAINBOW_DASH', '云宝黛西', 'NORMAL', '彩虹音爆：你可以花费3行动点，进行一次速度判定，≥9可直接飞跃地块间的缝隙，到对面的格子 | 偶像力量：若你拥有飞板璐，则你可将移动点转换为社交点', '4', '6', '-', '4', '-', '-', '花费5点声望或花费2社交点成功进行一次速度≥9的判定', '彩虹音爆：你可以花费3行动点，进行一次速度判定，≥9可直接飞跃地块间的缝隙，到对面的格子', NULL, '偶像力量：若你拥有飞板璐，则你可将移动点转换为社交点', 1),
    (4, 'APPLEJACK', '苹果杰克', 'NORMAL', '农场主：你招募伙伴时可使用2金币代替1声望 | 苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1', '6', '4', '-', '-', '-', '4', '花费5点声望或花费10金币', '农场主：你招募伙伴时可使用2金币代替1声望', NULL, '苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1', 1),
    (5, 'RARITY', '瑞瑞', 'NORMAL', '完美设计：你可在时装店花费3社交点进行一次魅力判定，≥10则从道具牌堆拿一张牌扣放视为“时装”。“时装”被出售后出售者获得2声望或4金币 | 姐妹情：若你拥有甜贝儿，则瑞瑞技能判定难度-2', '-', '-', '-', '6', '4', '4', '花费5点声望或你的魅力≥7', '完美设计：你可在时装店花费3社交点进行一次魅力判定，≥10则从道具牌堆拿一张牌扣放视为“时装”。“时装”被出售后出售者获得2声望或4金币', NULL, '姐妹情：若你拥有甜贝儿，则瑞瑞技能判定难度-2', 1),
    (6, 'FLUTTERSHY', '小蝶', 'NORMAL', '动物伙伴：此牌占用伙伴栏但不视为伙伴，你的其他伙伴也获得此效果 | 序蝶组：若你拥有无序，则无序不视为反派，而是你的伙伴。其效果改为自己本回合1→团队速度+2，2→团队社交+2，3→团队力量+2，4→判定难度-2', '-', '4', '-', '4', '6', '-', '花费5点声望或你没有伙伴的情况下花费3点声望', '动物伙伴：此牌占用伙伴栏但不视为伙伴，你的其他伙伴也获得此效果', NULL, '序蝶组：若你拥有无序，则无序不视为反派，而是你的伙伴。其效果改为自己本回合1→团队速度+2，2→团队社交+2，3→团队力量+2，4→判定难度-2', 1),
    (7, 'PRINCESS_CELESTIA', '大PP', 'NORMAL', '大公主-千年之君-魔法学院校长-太阳操控者：该牌不占用伙伴栏 | 一国之君：大公主始终视为你所有伙伴的一位羁绊对象（不能再次触发已触发的羁绊）', '-', '-', '-', '-', '-', '-', '花费6声望或你的折合声望全场最低时花费3声望', '大公主-千年之君-魔法学院校长-太阳操控者：该牌不占用伙伴栏', NULL, '一国之君：大公主始终视为你所有伙伴的一位羁绊对象（不能再次触发已触发的羁绊）', 1),
    (8, 'PRINCESS_LUNA', '露娜', 'NORMAL', '孩子早点睡，梦里啥都有 | 日月同辉：若你拥有大公主，则你的声望立即变为与全场最高者相同', '5', '5', '5', '5', '5', '5', '花费6声望或你的折合声望全场最低时花费3声望', '孩子早点睡，梦里啥都有', NULL, '日月同辉：若你拥有大公主，则你的声望立即变为与全场最高者相同', 1),
    (9, 'PRINCESS_CADANCE', '音韵', 'NORMAL', '公主宝藏：立即抽三张宝藏卡并选择获取其中一张 | 天角降生：若你拥有银甲和凝心雪儿，则你的声望立即变为与全场做高者相同', NULL, NULL, NULL, '6', '6', NULL, '花费6声望或你的折合声望全场最低时花费3声望', '公主宝藏：立即抽三张宝藏卡并选择获取其中一张', NULL, '天角降生：若你拥有银甲和凝心雪儿，则你的声望立即变为与全场做高者相同', 1),
    (10, 'COZY_GLOW', '和煦光流', 'VILLAIN', '邪恶笔友：若场上存在折合声望＞10的玩家，且你的折合声望全场最低，你到达地狱即可免费招募一个反派（一局一次） | 终末之末：若你拥有提雷克或邪茧，则将你的判定难度-1', NULL, NULL, NULL, NULL, '0', NULL, '花费6声望或你的折合声望全场最低时花费3声望', '邪恶笔友：若场上存在折合声望＞10的玩家，且你的折合声望全场最低，你到达地狱即可免费招募一个反派（一局一次）', NULL, '终末之末：若你拥有提雷克或邪茧，则将你的判定难度-1', 1),
    (11, 'DJ_PON3', 'DJ', 'NORMAL', '维新派音乐：在除车站外任意建筑，花费2社交点成功进行一次≥8的魅力判定，可获得2金币 | 混搭派音乐：若你拥有奥塔维塔，则使自己社交+1', '-', '-', '-', '4', '-', '3', '花费2声望或花费3金币', '维新派音乐：在除车站外任意建筑，花费2社交点成功进行一次≥8的魅力判定，可获得2金币', NULL, '混搭派音乐：若你拥有奥塔维塔，则使自己社交+1', 1),
    (12, 'OCTAVIA', '奥塔维亚', 'NORMAL', '传统派音乐：在除车站外任意建筑，花费2社交点成功进行一次≥10的心灵判定，可获得1声望 | 混搭派音乐：若你拥有DJPON3，则使自己心灵+1', '-', '-', '-', '3', '4', '-', '花费2声望或拥有提琴', '传统派音乐：在除车站外任意建筑，花费2社交点成功进行一次≥10的心灵判定，可获得1声望', NULL, '混搭派音乐：若你拥有DJPON3，则使自己心灵+1', 1),
    (13, 'DOCTOR_HOOVES', '博士', 'NORMAL', '神秘发明家：此牌占用伙伴栏但不视为伙伴。如果你没有其他伙伴，则你手牌里的装备也生效。 | 神秘组合：若你拥有小呆，则将自己的社交变为4', '4', NULL, '-', '-', '-', '-', '花费2声望或拥有机器', '神秘发明家：此牌占用伙伴栏但不视为伙伴。如果你没有其他伙伴，则你手牌里的装备也生效。', NULL, '神秘组合：若你拥有小呆，则将自己的社交变为4', 1),
    (14, 'DERPY', '小呆', 'NORMAL', '神秘邮差：此牌占用伙伴栏但不视为伙伴。如果你没有其他伙伴，则你可以在集市提交一个售价≥3金币的道具，获得1声望 | 神秘组合：若你拥有博士，则提交≥2金币的道具也可以获得声望', '3', '4', '-', '-', NULL, '-', '花费2声望或拥有纸笔', '神秘邮差：此牌占用伙伴栏但不视为伙伴。如果你没有其他伙伴，则你可以在集市提交一个售价≥3金币的道具，获得1声望', NULL, '神秘组合：若你拥有博士，则提交≥2金币的道具也可以获得声望', 1),
    (15, 'LYRA', '天琴', 'NORMAL', '人类学：你在招募伙伴时，始终多翻开一张伙伴 | 马际关系学：若你拥有糖糖，则立即获得2声望', '-', '-', '4', '-', '-', '3', '花费2声望或拥有故事书', '人类学：你在招募伙伴时，始终多翻开一张伙伴', NULL, '马际关系学：若你拥有糖糖，则立即获得2声望', 1),
    (16, 'BON_BON', '糖糖', 'NORMAL', '特务学：你永远可在皇城调查，且你在皇城调查难度-1 | 马际关系学：若你拥有天琴，则立即获得3金币', '4', '3', '-', '-', '2', '-', '花费2声望或拥有望远镜', '特务学：你永远可在皇城调查，且你在皇城调查难度-1', NULL, '马际关系学：若你拥有天琴，则立即获得3金币', 1),
    (17, 'FLASH_SENTRY', '闪卫', 'NORMAL', '护卫：你无法成为偷窃的目标 | 皇家卫队：若你拥有银甲，则你的调查判定改为花费2社交点', NULL, '4', NULL, NULL, NULL, NULL, '花费2声望或拥有马蹄铁', '护卫：你无法成为偷窃的目标', NULL, '皇家卫队：若你拥有银甲，则你的调查判定改为花费2社交点', 1),
    (18, 'MAYOR_MARE', '镇长', 'NORMAL', '职位优化：你遣散伙伴时不消耗社交点，且返还1声望 | 小镇见证者：若你拥有婆婆，则使婆婆社交变为6，且伙伴栏+1', NULL, NULL, NULL, NULL, NULL, '4', '花费2声望或拥有奖杯', '职位优化：你遣散伙伴时不消耗社交点，且返还1声望', NULL, '小镇见证者：若你拥有婆婆，则使婆婆社交变为6，且伙伴栏+1', 1),
    (19, 'DIAMOND_TIARA_SILVER_SPOON', '提亚拉&席尔瓦', 'NORMAL', '横行霸道：你执行心灵为0的偷窃时，可选择偷对手一个任务（宝藏任务除外） | 美式霸凌：若你拥有cmc任意小马，则使团队心灵-1', NULL, NULL, NULL, '4', '1', '3', '花费3声望或拥有宝石', '横行霸道：你执行心灵为0的偷窃时，可选择偷对手一个任务（宝藏任务除外）', NULL, '美式霸凌：若你拥有cmc任意小马，则使团队心灵-1', 1),
    (20, 'COCO_POMMEL', '可可帕梅', 'NORMAL', '慷慨相助：花费1金币，将下次判定改为魅力或心灵判定 | 分店开业：若你拥有瑞瑞，则瑞瑞技能花费的社交点-1', NULL, NULL, NULL, '5', '4', NULL, '花费3声望或花费一个服装', '慷慨相助：花费1金币，将下次判定改为魅力或心灵判定', NULL, '分店开业：若你拥有瑞瑞，则瑞瑞技能花费的社交点-1', 1),
    (21, 'DARING_DO', '无畏', 'NORMAL', '双面作家：此牌占用伙伴栏但不视为伙伴。如果你没有其他伙伴，则你完成任务后额外获得1声望 | 冒险出发：若你没有伙伴，则立即领取一个任务（仅在招募后触发）', '-', '4', '-', '-', '-', NULL, '花费3声望或花费一个载具', '双面作家：此牌占用伙伴栏但不视为伙伴。如果你没有其他伙伴，则你完成任务后额外获得1声望', NULL, '冒险出发：若你没有伙伴，则立即领取一个任务（仅在招募后触发）', 1),
    (22, 'LIMESTONE_PIE', '石灰', 'NORMAL', '岩石收藏：此牌占用伙伴栏但不视为伙伴。如果你没有其他伙伴，则每次完成任务后，额外获得一件随机道具 | 石头家族：若你拥有萍琪派，则立即获得3点声望', '5', NULL, '-', NULL, '4', '-', '花费3声望或花费一个工具', '岩石收藏：此牌占用伙伴栏但不视为伙伴。如果你没有其他伙伴，则每次完成任务后，额外获得一件随机道具', NULL, '石头家族：若你拥有萍琪派，则立即获得3点声望', 1),
    (23, 'CHEESE_SANDWICH', '起司派', 'NORMAL', '派对策划师：你招募伙伴时，花费的声望-1 | 派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1', '-', '3', '-', '-', '-', '5', '花费3声望或花费一个杂物', '派对策划师：你招募伙伴时，花费的声望-1', NULL, '派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1', 1),
    (24, 'BIG_MAC', '大麦', 'NORMAL', '得力干将：在你完成一个任务后，额外获得2金币 | 苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1', '6', '3', '-', '-', '-', '-', '花费3声望或花费5金币', '得力干将：在你完成一个任务后，额外获得2金币', NULL, '苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1', 1),
    (25, 'ZECORA', '泽可拉', 'NORMAL', '森林原住民：此牌占用伙伴栏但不视为伙伴，你不受无尽之森地形影响 | 流言蜚语：若你没有其他伙伴，则使自己社交+2', NULL, '-', '4', '-', '4', '3', '花费3声望或到达过她的小屋', '森林原住民：此牌占用伙伴栏但不视为伙伴，你不受无尽之森地形影响', NULL, '流言蜚语：若你没有其他伙伴，则使自己社交+2', 1),
    (26, 'TRIXIE', '崔克茜', 'NORMAL', '遁走：当你偷窃失败后，可立即进行一次速度判定，≥6则避免受到惩罚 | 同流合污：若你拥有余晖，则余晖的技能额外获得1声望，且你偷窃仅花费2社交点', '-', '3', '4', '-', '1', '-', '花费3声望或花费一个法器', '遁走：当你偷窃失败后，可立即进行一次速度判定，≥6则避免受到惩罚', NULL, '同流合污：若你拥有余晖，则余晖的技能额外获得1声望，且你偷窃仅花费2社交点', 1),
    (27, 'STARLIGHT_GLIMMER', '星光', 'NORMAL', '改写历史：选择成为你队伍中一个伙伴的羁绊对象（一局一次） | 友谊学院主任：你的伙伴栏+1 | 改邪归正：若你拥有崔克茜，使其心灵变为-，立即获得5声望', '-', '-', '6', '-', '-', '4', '花费4声望或花费一个法杖', '改写历史：选择成为你队伍中一个伙伴的羁绊对象（一局一次）', '友谊学院主任：你的伙伴栏+1', '改邪归正：若你拥有崔克茜，使其心灵变为-，立即获得5声望', 1),
    (28, 'SPIKE', '斯派克', 'NORMAL', '公主来信：你可在任意地点接受任务，但需要花费所有社交点（满） | 金牌助手：若你拥有暮光闪闪，则使自己技能改为花费2社交点，并使暮光速度变为4', '3', NULL, NULL, NULL, '5', '4', '花费4声望或花费一个蛋糕', '公主来信：你可在任意地点接受任务，但需要花费所有社交点（满）', NULL, '金牌助手：若你拥有暮光闪闪，则使自己技能改为花费2社交点，并使暮光速度变为4', 1),
    (29, 'SUNSET_SHIMMER', '余晖', 'NORMAL', '异界大姐头：当你偷窃成功后，+1声望 | 大师姐：当你拥有暮光闪闪时，你可选择将暮光遣散并获得8声望，或将余晖心灵变为-并视为m6中的一员', '-', '-', '5', '4', '1', '-', '花费4声望或花费一个魔法书', '异界大姐头：当你偷窃成功后，+1声望', NULL, '大师姐：当你拥有暮光闪闪时，你可选择将暮光遣散并获得8声望，或将余晖心灵变为-并视为m6中的一员', 1),
    (30, 'APPLE_BLOOM', '小苹花', 'NORMAL', '潜力无穷：获得场上任意一个伙伴的一个技能（主动触发，一局一次，无法选择反派） | 可爱军团：若同时拥有可爱军团，则立即获得8声望', '4', '-', '-', '-', NULL, '4', '花费4声望或花费一个苹果派', '潜力无穷：获得场上任意一个伙伴的一个技能（主动触发，一局一次，无法选择反派）', NULL, '可爱军团：若同时拥有可爱军团，则立即获得8声望', 1),
    (31, 'SCOOTALOO', '飞板璐', 'NORMAL', '永不停歇：若你上回合没有使用行动点，则下回合团队速度+3；若上回合你没有使用社交点，则下回合团队社交+3（不可叠加） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望', '3', '3', '-', '-', NULL, '3', '花费4声望或花费一个滑板', '永不停歇：若你上回合没有使用行动点，则下回合团队速度+3；若上回合你没有使用社交点，则下回合团队社交+3（不可叠加）', NULL, '可爱军团：若你同时拥有可爱军团，则立即获得8点声望', 1),
    (32, 'SWEETIE_BELLE', '甜贝儿', 'NORMAL', '“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望', '-', '-', '3', '5', '4', '-', '花费4声望或花费一个蝴蝶结', '“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）', NULL, '可爱军团：若你同时拥有可爱军团，则立即获得8点声望', 1),
    (33, 'GRANNY_SMITH', '婆婆', 'NORMAL', '远房表亲：你的其他伙伴全部视为苹果家族成员 | 家族产业：你在使用交换处时花费的社交点-1 | 苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1', NULL, NULL, NULL, NULL, '5', '5', '花费4声望或花费7金币', '远房表亲：你的其他伙伴全部视为苹果家族成员', '家族产业：你在使用交换处时花费的社交点-1', '苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1', 1),
    (34, 'SHINING_ARMOR', '银甲', 'NORMAL', '出征：你的调查判定难度－2 | BBBFF：若你拥有暮光闪闪，则每当你调查成功后获得2声望', '6', '3', '5', NULL, NULL, NULL, '花费4声望或调查成功过', '出征：你的调查判定难度－2', NULL, 'BBBFF：若你拥有暮光闪闪，则每当你调查成功后获得2声望', 1),
    (37, 'THORAX', '索拉克斯', 'NORMAL', '幻型：招募后触发，抽三张伙伴卡，选择一张代替自己 | 阴影再临：若你的技能抽中星光或崔克西，则额外再抽一张伙伴卡', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '幻型：招募后触发，抽三张伙伴卡，选择一张代替自己', NULL, '阴影再临：若你的技能抽中星光或崔克西，则额外再抽一张伙伴卡', 1),
    (38, 'STARSWIRL', '星璇', 'NORMAL', '游学者：你调查成功后，可选择不要宝藏卡，而是获得5声望或10金币 | 法力并联：你每额外拥有一个独角兽或天角兽伙伴，则团队魔法+2', NULL, '3', '6', NULL, NULL, NULL, NULL, '游学者：你调查成功后，可选择不要宝藏卡，而是获得5声望或10金币', NULL, '法力并联：你每额外拥有一个独角兽或天角兽伙伴，则团队魔法+2', 1),
    (39, 'FLURRY_HEART', '风雪之心', 'NORMAL', '麻烦制造者：当你的任务栏里没有任务时，立即领取一个任务（一回合一次） | 天角降生：若你拥有银甲和音韵，则你的声望立即变为与全场做高者相同', NULL, NULL, '5', '5', NULL, NULL, NULL, '麻烦制造者：当你的任务栏里没有任务时，立即领取一个任务（一回合一次）', NULL, '天角降生：若你拥有银甲和音韵，则你的声望立即变为与全场做高者相同', 1),
    (40, 'AUTUMN_BLAZE', '秋烨', 'NORMAL', '话痨：你的伙伴栏+2，你每有一个其他伙伴，使秋烨社交+1 | 寂静之声：若你拥有小蝶或阿杰，则使秋烨额外获得1社交', NULL, NULL, '4', NULL, NULL, '4', NULL, '话痨：你的伙伴栏+2，你每有一个其他伙伴，使秋烨社交+1', NULL, '寂静之声：若你拥有小蝶或阿杰，则使秋烨额外获得1社交', 1),
    (41, 'ROCKHOOF', '石蹄', 'NORMAL', '神力：此牌占用伙伴栏但不视为伙伴，若你没有其他伙伴，则每当有牌进入道具弃牌堆时，你可选择用自己的一张道具与其交换（宝石除外） | 远古栋梁：若你拥有星璇，则星璇占用伙伴栏但不视为伙伴', '6', '4', NULL, NULL, NULL, NULL, NULL, '神力：此牌占用伙伴栏但不视为伙伴，若你没有其他伙伴，则每当有牌进入道具弃牌堆时，你可选择用自己的一张道具与其交换（宝石除外）', NULL, '远古栋梁：若你拥有星璇，则星璇占用伙伴栏但不视为伙伴', 1)
ON DUPLICATE KEY UPDATE
    `sort_order` = VALUES(`sort_order`),
    `partner_name` = VALUES(`partner_name`),
    `partner_type` = VALUES(`partner_type`),
    `description` = VALUES(`description`),
    `attr_strength` = VALUES(`attr_strength`),
    `attr_speed` = VALUES(`attr_speed`),
    `attr_magic` = VALUES(`attr_magic`),
    `attr_charm` = VALUES(`attr_charm`),
    `attr_mind` = VALUES(`attr_mind`),
    `attr_social` = VALUES(`attr_social`),
    `recruit_condition` = VALUES(`recruit_condition`),
    `skill_one` = VALUES(`skill_one`),
    `skill_two` = VALUES(`skill_two`),
    `bond_skill` = VALUES(`bond_skill`),
    `enabled` = VALUES(`enabled`);

CREATE TABLE IF NOT EXISTS `partner_attribute` (
    `partner_id` BIGINT NOT NULL,
    `attr_strength` VARCHAR(16) NULL,
    `attr_speed` VARCHAR(16) NULL,
    `attr_magic` VARCHAR(16) NULL,
    `attr_charm` VARCHAR(16) NULL,
    `attr_mind` VARCHAR(16) NULL,
    `attr_social` VARCHAR(16) NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`partner_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='partner attribute configuration';

INSERT INTO `partner_attribute` (
    `partner_id`,
    `attr_strength`,
    `attr_speed`,
    `attr_magic`,
    `attr_charm`,
    `attr_mind`,
    `attr_social`
)
SELECT
    `id`,
    `attr_strength`,
    `attr_speed`,
    `attr_magic`,
    `attr_charm`,
    `attr_mind`,
    `attr_social`
FROM `partner_config`
WHERE `enabled` = 1
ON DUPLICATE KEY UPDATE
    `attr_strength` = VALUES(`attr_strength`),
    `attr_speed` = VALUES(`attr_speed`),
    `attr_magic` = VALUES(`attr_magic`),
    `attr_charm` = VALUES(`attr_charm`),
    `attr_mind` = VALUES(`attr_mind`),
    `attr_social` = VALUES(`attr_social`);

CREATE TABLE IF NOT EXISTS `partner_recruit_condition` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `partner_id` BIGINT NOT NULL,
    `condition_type` VARCHAR(64) NOT NULL,
    `cost_prestige` INT NULL,
    `cost_coins` INT NULL,
    `cost_social` INT NULL,
    `required_item_id` BIGINT NULL,
    `required_item_category` VARCHAR(64) NULL,
    `required_item_quantity` INT NOT NULL DEFAULT 1,
    `consume_item` TINYINT NOT NULL DEFAULT 0,
    `attribute_type` VARCHAR(32) NULL,
    `required_attribute_value` INT NULL,
    `history_event_type` VARCHAR(64) NULL,
    `target_cell_name_contains` VARCHAR(64) NULL,
    `target_cell_tag` VARCHAR(64) NULL,
    `check_attribute_type` VARCHAR(32) NULL,
    `check_difficulty` INT NULL,
    `enabled` TINYINT NOT NULL DEFAULT 1,
    `sort_order` INT NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_partner_recruit_condition_partner` (`partner_id`, `enabled`, `sort_order`),
    INDEX `idx_partner_recruit_condition_type` (`condition_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='structured partner recruit conditions';

DELETE FROM `partner_recruit_condition`;

INSERT INTO `partner_recruit_condition` (
    `partner_id`,
    `condition_type`,
    `cost_prestige`,
    `required_item_quantity`,
    `consume_item`,
    `enabled`,
    `sort_order`
)
SELECT
    `partner_id`,
    'DEFAULT_PRESTIGE',
    `cost_prestige`,
    0,
    0,
    1,
    1
FROM (
    SELECT
        pc.`id` AS `partner_id`,
        CASE pc.`partner_code`
            WHEN 'TWILIGHT_SPARKLE' THEN 5
            WHEN 'PINKIE_PIE' THEN 5
            WHEN 'RAINBOW_DASH' THEN 5
            WHEN 'APPLEJACK' THEN 5
            WHEN 'RARITY' THEN 5
            WHEN 'FLUTTERSHY' THEN 5
            WHEN 'PRINCESS_CELESTIA' THEN 6
            WHEN 'PRINCESS_LUNA' THEN 6
            WHEN 'PRINCESS_CADANCE' THEN 6
            WHEN 'COZY_GLOW' THEN 6
            WHEN 'DJ_PON3' THEN 2
            WHEN 'OCTAVIA' THEN 2
            WHEN 'DOCTOR_HOOVES' THEN 2
            WHEN 'DERPY' THEN 2
            WHEN 'LYRA' THEN 2
            WHEN 'BON_BON' THEN 2
            WHEN 'FLASH_SENTRY' THEN 2
            WHEN 'MAYOR_MARE' THEN 2
            WHEN 'DIAMOND_TIARA_SILVER_SPOON' THEN 3
            WHEN 'COCO_POMMEL' THEN 3
            WHEN 'DARING_DO' THEN 3
            WHEN 'LIMESTONE_PIE' THEN 3
            WHEN 'CHEESE_SANDWICH' THEN 3
            WHEN 'BIG_MAC' THEN 3
            WHEN 'ZECORA' THEN 3
            WHEN 'TRIXIE' THEN 3
            WHEN 'STARLIGHT_GLIMMER' THEN 4
            WHEN 'SPIKE' THEN 4
            WHEN 'SUNSET_SHIMMER' THEN 4
            WHEN 'APPLE_BLOOM' THEN 4
            WHEN 'SCOOTALOO' THEN 4
            WHEN 'SWEETIE_BELLE' THEN 4
            WHEN 'GRANNY_SMITH' THEN 4
            WHEN 'SHINING_ARMOR' THEN 4
            ELSE NULL
        END AS `cost_prestige`
    FROM `partner_config` pc
    WHERE pc.`enabled` = 1
) costs
WHERE `cost_prestige` IS NOT NULL;

INSERT INTO `partner_recruit_condition` (
    `partner_id`,
    `condition_type`,
    `cost_prestige`,
    `cost_coins`,
    `cost_social`,
    `required_item_id`,
    `required_item_category`,
    `required_item_quantity`,
    `consume_item`,
    `attribute_type`,
    `required_attribute_value`,
    `history_event_type`,
    `target_cell_name_contains`,
    `target_cell_tag`,
    `check_attribute_type`,
    `check_difficulty`,
    `enabled`,
    `sort_order`
)
SELECT
    pc.`id`,
    rules.`condition_type`,
    rules.`cost_prestige`,
    rules.`cost_coins`,
    rules.`cost_social`,
    rules.`required_item_id`,
    rules.`required_item_category`,
    rules.`required_item_quantity`,
    rules.`consume_item`,
    rules.`attribute_type`,
    rules.`required_attribute_value`,
    rules.`history_event_type`,
    rules.`target_cell_name_contains`,
    rules.`target_cell_tag`,
    rules.`check_attribute_type`,
    rules.`check_difficulty`,
    1,
    rules.`sort_order`
FROM `partner_config` pc
INNER JOIN (
    SELECT 'TWILIGHT_SPARKLE' AS `partner_code`, 'ITEM_CATEGORY_SPEND' AS `condition_type`, NULL AS `cost_prestige`, NULL AS `cost_coins`, NULL AS `cost_social`, NULL AS `required_item_id`, _utf8mb4 0xE4B9A6E7B18D AS `required_item_category`, 2 AS `required_item_quantity`, 1 AS `consume_item`, NULL AS `attribute_type`, NULL AS `required_attribute_value`, NULL AS `history_event_type`, NULL AS `target_cell_name_contains`, NULL AS `target_cell_tag`, NULL AS `check_attribute_type`, NULL AS `check_difficulty`, 2 AS `sort_order`
    UNION ALL SELECT 'PINKIE_PIE', 'NO_PARTNER_ITEM_SPEND', NULL, NULL, NULL, 1009, NULL, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'RAINBOW_DASH', 'SOCIAL_CHECK', NULL, NULL, 2, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, 'SPEED', 9, 2
    UNION ALL SELECT 'APPLEJACK', 'COINS_SPEND', NULL, 10, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'RARITY', 'ATTRIBUTE_MIN', NULL, NULL, NULL, NULL, NULL, 0, 0, 'CHARM', 7, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'FLUTTERSHY', 'NO_PARTNER_PRESTIGE', 3, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'PRINCESS_CELESTIA', 'LOWEST_EQUIV_PRESTIGE', 3, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'PRINCESS_LUNA', 'LOWEST_EQUIV_PRESTIGE', 3, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'PRINCESS_CADANCE', 'LOWEST_EQUIV_PRESTIGE', 3, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'COZY_GLOW', 'LOWEST_EQUIV_PRESTIGE', 3, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'DJ_PON3', 'COINS_SPEND', NULL, 3, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'OCTAVIA', 'ITEM_OWNED', NULL, NULL, NULL, 1008, NULL, 1, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'DOCTOR_HOOVES', 'ITEM_OWNED', NULL, NULL, NULL, 1006, NULL, 1, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'DERPY', 'ITEM_OWNED', NULL, NULL, NULL, 1022, NULL, 1, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'LYRA', 'ITEM_OWNED', NULL, NULL, NULL, 1010, NULL, 1, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'BON_BON', 'ITEM_OWNED', NULL, NULL, NULL, 1031, NULL, 1, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'FLASH_SENTRY', 'ITEM_OWNED', NULL, NULL, NULL, 1018, NULL, 1, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'MAYOR_MARE', 'ITEM_OWNED', NULL, NULL, NULL, 1023, NULL, 1, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'DIAMOND_TIARA_SILVER_SPOON', 'ITEM_OWNED', NULL, NULL, NULL, 1030, NULL, 1, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'COCO_POMMEL', 'ITEM_CATEGORY_SPEND', NULL, NULL, NULL, NULL, _utf8mb4 0xE69C8DE8A385, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'DARING_DO', 'ITEM_CATEGORY_SPEND', NULL, NULL, NULL, NULL, _utf8mb4 0xE8BDBDE585B7, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'LIMESTONE_PIE', 'ITEM_CATEGORY_SPEND', NULL, NULL, NULL, NULL, _utf8mb4 0xE5B7A5E585B7, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'CHEESE_SANDWICH', 'ITEM_CATEGORY_SPEND', NULL, NULL, NULL, NULL, _utf8mb4 0xE69D82E789A9, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'BIG_MAC', 'COINS_SPEND', NULL, 5, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'ZECORA', 'ARRIVED_CELL_CONTAINS', NULL, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, _utf8mb4 0xE5B08FE5B18B, 'ZECORA_HUT', NULL, NULL, 2
    UNION ALL SELECT 'TRIXIE', 'ITEM_CATEGORY_SPEND', NULL, NULL, NULL, NULL, _utf8mb4 0xE6B395E599A8, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'STARLIGHT_GLIMMER', 'ITEM_SPEND', NULL, NULL, NULL, 1011, NULL, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'SPIKE', 'ITEM_SPEND', NULL, NULL, NULL, 1016, NULL, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'SUNSET_SHIMMER', 'ITEM_SPEND', NULL, NULL, NULL, 1013, NULL, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'APPLE_BLOOM', 'ITEM_SPEND', NULL, NULL, NULL, 1019, NULL, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'SCOOTALOO', 'ITEM_SPEND', NULL, NULL, NULL, 1014, NULL, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'SWEETIE_BELLE', 'ITEM_SPEND', NULL, NULL, NULL, 1028, NULL, 1, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'GRANNY_SMITH', 'COINS_SPEND', NULL, 7, NULL, NULL, NULL, 0, 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 2
    UNION ALL SELECT 'SHINING_ARMOR', 'HISTORY_EVENT', NULL, NULL, NULL, NULL, NULL, 0, 0, NULL, NULL, 'QUEST_CHECK_SUCCESS', NULL, NULL, NULL, NULL, 2
) rules ON pc.`partner_code` = rules.`partner_code`
WHERE pc.`enabled` = 1;

CREATE TABLE IF NOT EXISTS `partner_skill` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `partner_id` BIGINT NOT NULL,
    `skill_type` VARCHAR(32) NOT NULL,
    `skill_slot` INT NOT NULL DEFAULT 1,
    `skill_text` TEXT NOT NULL,
    `effect_id` VARCHAR(64) NULL,
    `effect_config` TEXT NULL,
    `trigger_timing` VARCHAR(64) NULL,
    `enabled` TINYINT NOT NULL DEFAULT 1,
    `sort_order` INT NOT NULL DEFAULT 0,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    INDEX `idx_partner_skill_partner` (`partner_id`, `enabled`, `sort_order`),
    INDEX `idx_partner_skill_effect` (`effect_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='partner skill and bond skill configuration';

DELETE FROM `partner_skill`;

INSERT INTO `partner_skill` (
    `partner_id`,
    `skill_type`,
    `skill_slot`,
    `skill_text`,
    `enabled`,
    `sort_order`
)
SELECT `id`, 'NORMAL', 1, `skill_one`, 1, 1
FROM `partner_config`
WHERE `enabled` = 1
AND `skill_one` IS NOT NULL
AND `skill_one` != ''
UNION ALL
SELECT `id`, 'NORMAL', 2, `skill_two`, 1, 2
FROM `partner_config`
WHERE `enabled` = 1
AND `skill_two` IS NOT NULL
AND `skill_two` != ''
UNION ALL
SELECT `id`, 'BOND', 1, `bond_skill`, 1, 10
FROM `partner_config`
WHERE `enabled` = 1
AND `bond_skill` IS NOT NULL
AND `bond_skill` != '';

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'CELESTIA_NO_PARTNER_SLOT',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'PRINCESS_CELESTIA'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'PINKIE_PARTNER_SLOT_PLUS_3',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'PINKIE_PIE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'STARLIGHT_PARTNER_SLOT_PLUS_1',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'STARLIGHT_GLIMMER'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 2;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'AUTUMN_PARTNER_SLOT_PLUS_2',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'AUTUMN_BLAZE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'TWILIGHT_ACTIVE_QUEST_LIMIT_3',
    ps.`trigger_timing` = 'QUEST_LIMIT'
WHERE pc.`partner_code` = 'TWILIGHT_SPARKLE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'TWILIGHT_QUEST_COMPLETE_PRESTIGE_PLUS_1',
    ps.`trigger_timing` = 'QUEST_COMPLETED'
WHERE pc.`partner_code` = 'TWILIGHT_SPARKLE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 2;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_CELESTIA_ANY_BOND_PARTNER',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'PRINCESS_CELESTIA'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2',
    ps.`trigger_timing` = 'QUEST_COMPLETED'
WHERE pc.`partner_code` = 'BIG_MAC'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'APPLEJACK_RECRUIT_PRESTIGE_COINS_SUBSTITUTE',
    ps.`trigger_timing` = 'RECRUIT_COST'
WHERE pc.`partner_code` = 'APPLEJACK'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1',
    ps.`trigger_timing` = 'RECRUIT_COST'
WHERE pc.`partner_code` = 'CHEESE_SANDWICH'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'LYRA_PARTNER_OFFER_CARD_PLUS_1',
    ps.`trigger_timing` = 'PARTNER_OFFER'
WHERE pc.`partner_code` = 'LYRA'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'DJ_BUILDING_CHARM_CHECK_GAIN_COINS',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'DJ_PON3'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'OCTAVIA'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'COCO_NEXT_CHECK_CHARM_OR_MIND',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'COCO_POMMEL'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'FLURRY_AUTO_ACCEPT_QUEST_IF_EMPTY_ONCE_PER_TURN',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'FLURRY_HEART'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'FLUTTERSHY_NOT_CONSIDERED_PARTNER_AURA',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'FLUTTERSHY'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'DOCTOR_NOT_CONSIDERED_PARTNER_HAND_EQUIPMENT_IF_SOLO',
    ps.`trigger_timing` = 'CHECK_MODIFIER'
WHERE pc.`partner_code` = 'DOCTOR_HOOVES'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'DERPY_NOT_CONSIDERED_PARTNER_MARKET_SELL_IF_SOLO',
    ps.`trigger_timing` = 'SHOP_SELL'
WHERE pc.`partner_code` = 'DERPY'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'DARING_NOT_CONSIDERED_PARTNER_SOLO_QUEST_PRESTIGE_PLUS_1',
    ps.`trigger_timing` = 'QUEST_COMPLETED'
WHERE pc.`partner_code` = 'DARING_DO'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'SPIKE_ACCEPT_QUEST_ANYWHERE_FULL_SOCIAL',
    ps.`trigger_timing` = 'QUEST_ACCEPT'
WHERE pc.`partner_code` = 'SPIKE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_SPIKE_TWILIGHT_ACCEPT_QUEST_SOCIAL_2_SPEED_4',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'SPIKE'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'LIMESTONE_NOT_CONSIDERED_PARTNER_SOLO_QUEST_RANDOM_ITEM',
    ps.`trigger_timing` = 'QUEST_COMPLETED'
WHERE pc.`partner_code` = 'LIMESTONE_PIE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'ZECORA_NOT_CONSIDERED_PARTNER_IGNORE_EVERFREE',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'ZECORA'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'ROCKHOOF_NOT_CONSIDERED_PARTNER_DISCARD_SWAP_IF_SOLO',
    ps.`trigger_timing` = 'ITEM_DISCARD_REACTION'
WHERE pc.`partner_code` = 'ROCKHOOF'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = CONCAT(
        'TODO_PARTNER_SKILL_',
        pc.`partner_code`,
        '_',
        ps.`skill_type`,
        '_',
        ps.`skill_slot`
    ),
    ps.`trigger_timing` = 'TODO_UNIMPLEMENTED'
WHERE ps.`effect_id` IS NULL;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BON_BON_ROYAL_CITY_INVESTIGATION_DIFFICULTY_MINUS_1',
    ps.`trigger_timing` = 'INVESTIGATION_POINT_AND_DIFFICULTY'
WHERE pc.`partner_code` = 'BON_BON'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_LYRA_BON_BON_GAIN_PRESTIGE_2',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` = 'LYRA'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_BON_BON_LYRA_GAIN_COINS_3',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` = 'BON_BON'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_DERPY_DOCTOR_MARKET_SELL_THRESHOLD_2',
    ps.`trigger_timing` = 'SHOP_SELL'
WHERE pc.`partner_code` = 'DERPY'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_DARING_SOLO_RECRUIT_ACCEPT_QUEST',
    ps.`trigger_timing` = 'RECRUIT_PARTNER'
WHERE pc.`partner_code` = 'DARING_DO'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_PINKIE_CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1',
    ps.`trigger_timing` = 'RECRUIT_COST'
WHERE pc.`partner_code` = 'PINKIE_PIE'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_CHEESE_PINKIE_RECRUIT_PRESTIGE_COST_MINUS_1',
    ps.`trigger_timing` = 'RECRUIT_COST'
WHERE pc.`partner_code` = 'CHEESE_SANDWICH'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_DJ_OCTAVIA_SOCIAL_PLUS_1',
    ps.`trigger_timing` = 'ATTRIBUTE_PASSIVE'
WHERE pc.`partner_code` = 'DJ_PON3'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_OCTAVIA_DJ_MIND_PLUS_1',
    ps.`trigger_timing` = 'ATTRIBUTE_PASSIVE'
WHERE pc.`partner_code` = 'OCTAVIA'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_MAYOR_GRANNY_SOCIAL_6_SLOT_PLUS_1',
    ps.`trigger_timing` = 'ATTRIBUTE_PASSIVE'
WHERE pc.`partner_code` = 'MAYOR_MARE'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_ZECORA_SOLO_SOCIAL_PLUS_2',
    ps.`trigger_timing` = 'ATTRIBUTE_PASSIVE'
WHERE pc.`partner_code` = 'ZECORA'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_LIMESTONE_PINKIE_GAIN_PRESTIGE_3',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` = 'LIMESTONE_PIE'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_CMC_GAIN_PRESTIGE_8',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` IN ('APPLE_BLOOM', 'SCOOTALOO', 'SWEETIE_BELLE')
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'RAINBOW_DASH'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'PARTNER_NO_EFFECT',
    ps.`trigger_timing` = 'NO_EFFECT'
WHERE pc.`partner_code` = 'PRINCESS_LUNA'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` = 'PRINCESS_LUNA'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'CADANCE_DRAW_3_TREASURE_CHOOSE_1',
    ps.`trigger_timing` = 'PARTNER_ON_ACTIVE'
WHERE pc.`partner_code` = 'PRINCESS_CADANCE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_CADANCE_FAMILY_MATCH_HIGHEST_PRESTIGE',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` = 'PRINCESS_CADANCE'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_FLURRY_FAMILY_MATCH_HIGHEST_PRESTIGE',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` = 'FLURRY_HEART'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'SHINING_INVESTIGATION_DIFFICULTY_MINUS_2',
    ps.`trigger_timing` = 'CHECK_DIFFICULTY_MODIFIER'
WHERE pc.`partner_code` = 'SHINING_ARMOR'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_SHINING_TWILIGHT_INVESTIGATION_PRESTIGE_PLUS_2',
    ps.`trigger_timing` = 'INVESTIGATION_SUCCESS'
WHERE pc.`partner_code` = 'SHINING_ARMOR'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_TWILIGHT_M6_IMMEDIATE_WIN',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` = 'TWILIGHT_SPARKLE'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_STARLIGHT_TRIXIE_REFORM_GAIN_PRESTIGE_5',
    ps.`trigger_timing` = 'BOND_ON_ACTIVE'
WHERE pc.`partner_code` = 'STARLIGHT_GLIMMER'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'RAINBOW_SONIC_RAINBOOM_GAP_JUMP',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'RAINBOW_DASH'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'RARITY_FASHION_DESIGN_DRAW_FASHION',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'RARITY'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_COCO_RARITY_SKILL_SOCIAL_COST_MINUS_1',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'COCO_POMMEL'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_FLUTTERSHY_DISCORD_CHAOS_AS_PARTNER_BUFF',
    ps.`trigger_timing` = 'BOSS_TURN_START'
WHERE pc.`partner_code` = 'FLUTTERSHY'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_COZY_ENDGAME_CHECK_DIFFICULTY_MINUS_1',
    ps.`trigger_timing` = 'CHECK_DIFFICULTY_MODIFIER'
WHERE pc.`partner_code` = 'COZY_GLOW'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'COZY_FREE_HELL_RECRUIT_VILLAIN',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'COZY_GLOW'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_RARITY_SWEETIE_SKILL_DIFFICULTY_MINUS_2',
    ps.`trigger_timing` = 'CHECK_MODIFIER'
WHERE pc.`partner_code` = 'RARITY'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'FLASH_SENTRY_UNTARGETABLE_BY_STEAL',
    ps.`trigger_timing` = 'STEAL_TARGET_PROTECTION'
WHERE pc.`partner_code` = 'FLASH_SENTRY'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_FLASH_SHINING_INVESTIGATION_SOCIAL_COST_2',
    ps.`trigger_timing` = 'INVESTIGATION_COST'
WHERE pc.`partner_code` = 'FLASH_SENTRY'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_TRIXIE_SUNSET_STEAL_SOCIAL_COST_2',
    ps.`trigger_timing` = 'STEAL_COST'
WHERE pc.`partner_code` = 'TRIXIE'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_DOCTOR_DERPY_SOCIAL_SET_4',
    ps.`trigger_timing` = 'PASSIVE_ATTRIBUTE'
WHERE pc.`partner_code` = 'DOCTOR_HOOVES'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'DIAMOND_MIND_0_STEAL_QUEST',
    ps.`trigger_timing` = 'STEAL_REWARD'
WHERE pc.`partner_code` = 'DIAMOND_TIARA_SILVER_SPOON'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_DIAMOND_CMC_MIND_MINUS_1',
    ps.`trigger_timing` = 'PASSIVE_ATTRIBUTE'
WHERE pc.`partner_code` = 'DIAMOND_TIARA_SILVER_SPOON'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'MAYOR_DISMISS_FREE_PRESTIGE_PLUS_1',
    ps.`trigger_timing` = 'PARTNER_DISMISS'
WHERE pc.`partner_code` = 'MAYOR_MARE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'GRANNY_OTHER_PARTNERS_APPLE_FAMILY',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'GRANNY_SMITH'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'GRANNY_QUEST_EXCHANGE_SOCIAL_COST_MINUS_1',
    ps.`trigger_timing` = 'QUEST_EXCHANGE_COST'
WHERE pc.`partner_code` = 'GRANNY_SMITH'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 2;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1',
    ps.`trigger_timing` = 'WORK_REWARD'
WHERE pc.`partner_code` IN ('APPLEJACK', 'BIG_MAC', 'GRANNY_SMITH')
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'TRIXIE_STEAL_FAIL_SPEED_CHECK_CANCEL_PENALTY',
    ps.`trigger_timing` = 'STEAL_FAIL_REACTION'
WHERE pc.`partner_code` = 'TRIXIE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'SUNSET_STEAL_SUCCESS_PRESTIGE_PLUS_1',
    ps.`trigger_timing` = 'STEAL_SUCCESS'
WHERE pc.`partner_code` = 'SUNSET_SHIMMER'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'SUNSET_MASTER_SISTER_CHOICE',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'SUNSET_SHIMMER'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'STARLIGHT_GLIMMER'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'APPLE_BLOOM_COPY_PARTNER_ACTIVE_SKILL',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'APPLE_BLOOM'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_AUTUMN_FLUTTERSHY_APPLEJACK_SOCIAL_PLUS_1',
    ps.`trigger_timing` = 'PASSIVE_ATTRIBUTE'
WHERE pc.`partner_code` = 'AUTUMN_BLAZE'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'STARSWIRL_INVESTIGATION_SKIP_CARD_REWARD',
    ps.`trigger_timing` = 'PARTNER_ON_INVESTIGATION_SUCCESS'
WHERE pc.`partner_code` = 'STARSWIRL'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'SWEETIE_BELLE_FREE_REROLL_ON_FAILED_CHECK',
    ps.`trigger_timing` = 'CHECK_REROLL_ON_FAIL'
WHERE pc.`partner_code` = 'SWEETIE_BELLE'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS',
    ps.`trigger_timing` = 'TURN_END'
WHERE pc.`partner_code` = 'SCOOTALOO'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'THORAX_REPLACE_SELF_WITH_DRAWN_PARTNER',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL'
WHERE pc.`partner_code` = 'THORAX'
AND ps.`skill_type` = 'NORMAL'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_THORAX_EXTRA_DRAW_STARLIGHT_TRIXIE',
    ps.`trigger_timing` = 'PARTNER_ACTIVE_SKILL_MODIFIER'
WHERE pc.`partner_code` = 'THORAX'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_STARSWIRL_UNICORN_ALICORN_MAGIC_PLUS_2',
    ps.`trigger_timing` = 'PASSIVE_ATTRIBUTE'
WHERE pc.`partner_code` = 'STARSWIRL'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;

UPDATE `partner_skill` ps
INNER JOIN `partner_config` pc ON pc.`id` = ps.`partner_id`
SET ps.`effect_id` = 'BOND_ROCKHOOF_STARSWIRL_NOT_CONSIDERED_PARTNER',
    ps.`trigger_timing` = 'PASSIVE'
WHERE pc.`partner_code` = 'ROCKHOOF'
AND ps.`skill_type` = 'BOND'
AND ps.`skill_slot` = 1;
