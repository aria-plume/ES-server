-- 只读核验；应有两个新外键、无旧副本外键、无悬空或跨图记录。
SELECT CONSTRAINT_NAME,COLUMN_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME
 FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime'
 AND REFERENCED_TABLE_NAME IS NOT NULL ORDER BY CONSTRAINT_NAME,ORDINAL_POSITION;
SELECT r.game_id,r.cell_id FROM game_cell_runtime r
 LEFT JOIN game_session s ON s.id=r.game_id LEFT JOIN map_cell c ON c.id=r.cell_id
 WHERE s.id IS NULL OR c.id IS NULL OR s.map_config_id IS NULL OR s.map_config_id<>c.map_id;
-- 历史副本允许保留；新局应无 CELL/EDGE 副本，不能据此删除旧记录。
SELECT s.id,s.map_config_id,e.batch_id,(SELECT COUNT(*) FROM game_copy_cell c WHERE c.game_id=s.id) AS cell_copies,
 (SELECT COUNT(*) FROM game_copy_edge d WHERE d.game_id=s.id) AS edge_copies FROM game_session s
 JOIN game_engine_state e ON e.game_id=s.id ORDER BY s.id;
