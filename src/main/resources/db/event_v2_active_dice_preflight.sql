-- 只读：先确认实例身份、备份、前置事件/074/新引擎/心跳迁移完整，再决定停写迁移。
SELECT DATABASE() AS target_database,@@hostname AS host,@@port AS port,@@version AS mysql_version;
SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE
FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE()
AND ((TABLE_NAME='pending_game_check' AND COLUMN_NAME IN
('player_quest_id','quest_id','quest_point_id','quest_point_cell_id','quest_resolution','settlement_operation_id','business_type','business_source_id','preparation_json','personal_turn_no','authorization_round','free_reroll_used','paid_reroll_used'))
OR (TABLE_NAME='game_player_runtime' AND COLUMN_NAME IN ('personal_turn_no','sweetie_chain_check_id','sweetie_chain_personal_turn')))
ORDER BY TABLE_NAME,ORDINAL_POSITION;
SELECT INDEX_NAME,GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS columns_in_index
FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pending_game_check'
GROUP BY INDEX_NAME;
SELECT batch_id,COUNT(*) AS game_count FROM game_engine_state GROUP BY batch_id;
SELECT pc.id,pc.partner_code,pc.enabled,pa.attr_strength,pa.attr_speed,pa.attr_social,pa.attr_charm,pa.attr_magic,pa.attr_mind
FROM partner_config pc JOIN partner_attribute pa ON pa.partner_id=pc.id WHERE pc.partner_code='SWEETIE_BELLE';
SELECT ps.* FROM partner_skill ps JOIN partner_config pc ON pc.id=ps.partner_id WHERE pc.partner_code='SWEETIE_BELLE' ORDER BY ps.skill_type,ps.skill_slot;
SELECT pr.* FROM partner_recruit_condition pr JOIN partner_config pc ON pc.id=pr.partner_id WHERE pc.partner_code='SWEETIE_BELLE' ORDER BY pr.sort_order;
SELECT id,item_name,enabled FROM item_config WHERE id=1028;
SELECT id,partner_code,enabled FROM partner_config WHERE partner_code IN ('APPLE_BLOOM','SCOOTALOO');
-- 新列已存在代表可能执行过迁移，应停止并核对，不重复执行 ALTER。
