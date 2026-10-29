-- Temporary test helper: make every currently prestige-rewarding quest grant 20 prestige.
-- Use this when you want any completed prestige quest to trigger the game finish condition quickly.

UPDATE `quest_config`
SET
    `reward_prestige` = 20,
    `description` = REPLACE(
        REPLACE(`description`, '1 prestige', '20 prestige'),
        '2 prestige',
        '20 prestige'
    )
WHERE `reward_prestige` > 0;
