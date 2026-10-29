-- 第一阶段修复与小范围第二阶段增量配置。
-- 适用于已经执行过 event_driven_quest_phase1.sql 的数据库。

INSERT INTO `quest_event_objective_config`
(`quest_id`, `objective_no`, `event_type`, `required_result_type`, `required_cell_tag`, `required_object_type`, `required_object_code`, `target_count`, `enabled`)
SELECT `id`, 1, 'WORK_RESOLVED', 'SUCCESS', 'WEATHER_FACTORY', NULL, NULL, 1, 1
FROM `quest_config` WHERE `quest_code`='OFFICIAL_QUEST_050'
ON DUPLICATE KEY UPDATE `event_type`=VALUES(`event_type`), `required_result_type`=VALUES(`required_result_type`),
`required_cell_tag`=VALUES(`required_cell_tag`), `required_object_type`=VALUES(`required_object_type`),
`required_object_code`=VALUES(`required_object_code`), `target_count`=VALUES(`target_count`), `enabled`=1;

INSERT INTO `quest_event_objective_config`
(`quest_id`, `objective_no`, `event_type`, `required_result_type`, `required_cell_tag`, `required_object_type`, `required_object_code`, `target_count`, `enabled`)
SELECT `id`, 1, 'QUEST_ITEM_SUBMITTED', 'SUCCESS', 'STATION', 'ITEM_CATEGORY', 'FOOD', 1, 1
FROM `quest_config` WHERE `quest_code`='OFFICIAL_QUEST_023'
ON DUPLICATE KEY UPDATE `event_type`=VALUES(`event_type`), `required_result_type`=VALUES(`required_result_type`),
`required_cell_tag`=VALUES(`required_cell_tag`), `required_object_type`=VALUES(`required_object_type`),
`required_object_code`=VALUES(`required_object_code`), `target_count`=VALUES(`target_count`), `enabled`=1;

INSERT INTO `quest_event_objective_config`
(`quest_id`, `objective_no`, `event_type`, `required_result_type`, `required_cell_tag`, `required_object_type`, `required_object_code`, `target_count`, `enabled`)
SELECT `id`, 1, 'COINS_SPENT', 'SUCCESS', 'CRYSTAL_MARKET', 'SHOP_ITEM', NULL, 5, 1
FROM `quest_config` WHERE `quest_code`='OFFICIAL_QUEST_052'
ON DUPLICATE KEY UPDATE `event_type`=VALUES(`event_type`), `required_result_type`=VALUES(`required_result_type`),
`required_cell_tag`=VALUES(`required_cell_tag`), `required_object_type`=VALUES(`required_object_type`),
`required_object_code`=VALUES(`required_object_code`), `target_count`=VALUES(`target_count`), `enabled`=1;

SELECT 'event_driven_quest_phase1_fix_phase2 ready' AS message;
