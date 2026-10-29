DROP PROCEDURE IF EXISTS `ensure_boss_reward_columns`;
DELIMITER //
CREATE PROCEDURE `ensure_boss_reward_columns`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'boss_config'
        AND COLUMN_NAME = 'defeat_reward_prestige'
    ) THEN
        ALTER TABLE `boss_config`
            ADD COLUMN `defeat_reward_prestige` INT NOT NULL DEFAULT 4 AFTER `main_quest_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'boss_config'
        AND COLUMN_NAME = 'defeat_reward_coins'
    ) THEN
        ALTER TABLE `boss_config`
            ADD COLUMN `defeat_reward_coins` INT NOT NULL DEFAULT 0 AFTER `defeat_reward_prestige`;
    END IF;
END//
DELIMITER ;
CALL `ensure_boss_reward_columns`();
DROP PROCEDURE IF EXISTS `ensure_boss_reward_columns`;

UPDATE `boss_config`
SET
    `defeat_reward_prestige` = 4,
    `defeat_reward_coins` = 0
WHERE `defeat_reward_prestige` IS NULL
   OR `defeat_reward_coins` IS NULL;

SELECT 'boss_reward_schema done' AS message;
