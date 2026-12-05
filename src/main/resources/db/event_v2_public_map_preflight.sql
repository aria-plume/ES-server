-- 只读预检。先核对实例身份，再审核每个结果；异常时停止，不自动修复历史。
SELECT DATABASE(),@@hostname,@@port,@@version,@@default_storage_engine;
SELECT COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime' ORDER BY ORDINAL_POSITION;
SELECT CONSTRAINT_NAME,COLUMN_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME
 FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime'
 ORDER BY CONSTRAINT_NAME,ORDINAL_POSITION;
SELECT r.game_id,r.cell_id,s.map_config_id,c.map_id FROM game_cell_runtime r
 LEFT JOIN game_session s ON s.id=r.game_id LEFT JOIN map_cell c ON c.id=r.cell_id
 WHERE s.id IS NULL OR c.id IS NULL OR s.map_config_id IS NULL OR s.map_config_id<>c.map_id;
SELECT game_id,batch_id,phase FROM game_engine_state ORDER BY game_id;
-- CORE_10 是未验收实验，不将其数据静默转换为 CORE_9；如存在须人工审核后另行决定。
SELECT game_id FROM game_engine_state WHERE batch_id='CORE_10_PUBLIC_MAP';
SELECT map_id,COUNT(*) AS cells,COUNT(DISTINCT CONCAT(q,',',r)) AS coordinates FROM map_cell GROUP BY map_id;
SELECT map_id,edge_type,COUNT(*) AS edges FROM map_edge GROUP BY map_id,edge_type;
