-- 事件驱动任务框架第一阶段：只读前置检查。
-- 本文件不会删除、更新或创建任何数据，可在迁移前人工执行。

SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('game_event_log', 'game_request_dedup', 'quest_event_objective_config',
                     'player_quest_objective_progress', 'quest_event_consumption');

SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'game_event_log'
ORDER BY ORDINAL_POSITION;

SELECT quest_code, trigger_type, progress_mode, implementation_status, enabled
FROM quest_config
WHERE quest_code IN ('OFFICIAL_QUEST_019', 'OFFICIAL_QUEST_023', 'OFFICIAL_QUEST_043',
                     'OFFICIAL_QUEST_044', 'OFFICIAL_QUEST_050', 'OFFICIAL_QUEST_074')
ORDER BY quest_code;

-- 三条迁移任务必须各得到 exactly_one_correct_row=1；0 表示缺失或字段错误。
SELECT 'OFFICIAL_QUEST_050' AS quest_code,
       COUNT(*) = 1 AS exactly_one_correct_row
FROM quest_event_objective_config qeo
JOIN quest_config qc ON qc.id=qeo.quest_id
WHERE qc.quest_code='OFFICIAL_QUEST_050' AND qeo.objective_no=1 AND qeo.enabled=1
  AND qeo.event_type='WORK_RESOLVED' AND qeo.required_result_type='SUCCESS'
  AND qeo.required_cell_tag='WEATHER_FACTORY' AND qeo.required_object_type IS NULL
  AND qeo.required_object_code IS NULL AND qeo.target_count=1
UNION ALL
SELECT 'OFFICIAL_QUEST_023', COUNT(*) = 1
FROM quest_event_objective_config qeo
JOIN quest_config qc ON qc.id=qeo.quest_id
WHERE qc.quest_code='OFFICIAL_QUEST_023' AND qeo.objective_no=1 AND qeo.enabled=1
  AND qeo.event_type='QUEST_ITEM_SUBMITTED' AND qeo.required_result_type='SUCCESS'
  AND qeo.required_cell_tag='STATION' AND qeo.required_object_type='ITEM_CATEGORY'
  AND qeo.required_object_code='FOOD' AND qeo.target_count=1
UNION ALL
SELECT 'OFFICIAL_QUEST_052', COUNT(*) = 1
FROM quest_event_objective_config qeo
JOIN quest_config qc ON qc.id=qeo.quest_id
WHERE qc.quest_code='OFFICIAL_QUEST_052' AND qeo.objective_no=1 AND qeo.enabled=1
  AND qeo.event_type='COINS_SPENT' AND qeo.required_result_type='SUCCESS'
  AND qeo.required_cell_tag='CRYSTAL_MARKET' AND qeo.required_object_type='SHOP_ITEM'
  AND qeo.required_object_code IS NULL AND qeo.target_count=5;

SELECT COUNT(*) AS running_game_count FROM game_session WHERE status = 'RUNNING';
