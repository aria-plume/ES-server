-- 只读前置检查。所有结果必须人工核定；此文件不修改数据或结构。
SELECT DATABASE() AS target_database,@@hostname AS host,@@port AS port,@@version AS mysql_version;
SELECT required.table_name,required.column_name,c.COLUMN_TYPE,c.IS_NULLABLE,
       CASE WHEN c.COLUMN_NAME IS NULL THEN 'MISSING_STOP' ELSE 'CHECK_TYPE' END AS result
FROM (
 SELECT 'room' table_name,'character_selection_deadline' column_name
 UNION ALL SELECT 'game_session','state_version'
 UNION ALL SELECT 'game_player','disconnected_at'
 UNION ALL SELECT 'game_event_log','operation_id'
 UNION ALL SELECT 'game_event_log','event_sequence'
 UNION ALL SELECT 'game_event_log','actor_user_id'
 UNION ALL SELECT 'game_event_log','metadata'
 UNION ALL SELECT 'game_request_dedup','response_json'
 UNION ALL SELECT 'pending_game_check','quest_point_id'
 UNION ALL SELECT 'pending_game_check','quest_resolution'
 UNION ALL SELECT 'pending_game_check','settlement_operation_id'
 UNION ALL SELECT 'quest_event_objective_config','target_count'
 UNION ALL SELECT 'quest_event_consumption','objective_id'
 UNION ALL SELECT 'player_quest_objective_progress','internal_count'
 UNION ALL SELECT 'partner_attribute','partner_id'
 UNION ALL SELECT 'partner_skill','effect_id'
 UNION ALL SELECT 'partner_recruit_condition','condition_type'
 UNION ALL SELECT 'item_config','deck_copy_count'
) required LEFT JOIN information_schema.COLUMNS c
 ON c.TABLE_SCHEMA=DATABASE() AND c.TABLE_NAME=required.table_name AND c.COLUMN_NAME=required.column_name
ORDER BY required.table_name,required.column_name;

-- 新表已存在时停止首次迁移，先核对是否部分执行，不能用 IF NOT EXISTS 掩盖错误结构。
SELECT TABLE_NAME,'EXISTS_REVIEW_BEFORE_MIGRATION' AS result FROM information_schema.TABLES
WHERE TABLE_SCHEMA=DATABASE() AND (TABLE_NAME LIKE 'game_copy_%' OR TABLE_NAME IN
 ('game_engine_state','game_player_runtime','game_phase_execution','game_pending_reward',
 'game_extra_turn_qualification','game_runtime_effect','game_quest_deck','game_quest_runtime',
 'game_cell_runtime','game_final_result','game_partner_activation','game_effect_definition'));
SELECT TABLE_NAME,INDEX_NAME,COLUMN_NAME,SEQ_IN_INDEX FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA=DATABASE() AND INDEX_NAME IN('uk_engine_player_game_id','uk_engine_quest_game_id','uk_engine_partner_game_id')
ORDER BY TABLE_NAME,INDEX_NAME,SEQ_IN_INDEX;

-- 旧房间关联必须已完成兼容解耦，不能让删除房间级联破坏局内历史。
SELECT TABLE_NAME,COLUMN_NAME,IS_NULLABLE FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA=DATABASE() AND (TABLE_NAME='game_session' AND COLUMN_NAME='room_id'
 OR TABLE_NAME='game_player' AND COLUMN_NAME='room_member_id');
SELECT TABLE_NAME,COLUMN_NAME,REFERENCED_TABLE_NAME,CONSTRAINT_NAME
FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE()
 AND (TABLE_NAME='game_session' AND COLUMN_NAME='room_id' OR TABLE_NAME='game_player' AND COLUMN_NAME='room_member_id')
 AND REFERENCED_TABLE_NAME IS NOT NULL;

SELECT code,name,skill_effect_id,enabled FROM character_config WHERE code IN
 ('INITIAL_HONG_FANG','INITIAL_EQUATIONS','INITIAL_YE_LING','INITIAL_DAN_QING');
SELECT p.id,p.partner_code,p.enabled,s.skill_type,s.effect_id,s.enabled AS skill_enabled
FROM partner_config p LEFT JOIN partner_skill s ON s.partner_id=p.id
WHERE p.partner_code IN('PRINCESS_LUNA','BIG_MAC','PRINCESS_CELESTIA') ORDER BY p.partner_code,s.sort_order,s.id;
SELECT id,item_name,item_type,item_category,deck_copy_count FROM item_config WHERE id IN(1003,1005,1013,1018);

-- 默认地图为独立验收图。切换正式地图时同时修改本查询与 es.engine.map-id，不修改玩法源码。
SELECT map_id,COUNT(*) AS cells FROM map_cell WHERE map_id=900001 GROUP BY map_id;
SELECT edge_type,COUNT(*) AS edges FROM map_edge WHERE map_id=900001 GROUP BY edge_type;
SELECT e.id,e.from_cell_id,e.to_cell_id FROM map_edge e
LEFT JOIN map_cell a ON a.id=e.from_cell_id AND a.map_id=e.map_id
LEFT JOIN map_cell b ON b.id=e.to_cell_id AND b.map_id=e.map_id
WHERE e.map_id=900001 AND (a.id IS NULL OR b.id IS NULL);

-- 保留旧局；本版没有副本的旧局拒绝运行，不自动迁移、重建或删除。
SELECT id,status,current_turn_seq,state_version FROM game_session WHERE status='RUNNING' ORDER BY id;
