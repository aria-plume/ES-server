-- Run quest_test_seed.sql first if quest_config/player_quest do not exist yet.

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
VALUES (
    'QUEST_POINT_FULL_SOCIAL_CHECK',
    'Quest Point Full Social Check',
    'At a quest point, spend full social points for a check. On success, reward 2 coins and 20 prestige.',
    'FULL_SOCIAL_CHECK',
    1,
    2,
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
