-- 只读核验；结果须人工确认。缺少CORE_1或本列/表已经存在时停止首次迁移并审核。
SELECT DATABASE() AS target_database,@@hostname AS host,@@port AS port,@@version AS version;
SELECT @@session.time_zone AS session_time_zone,NOW(6) AS database_now,UTC_TIMESTAMP(6) AS database_utc;
SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA=DATABASE() AND
 (TABLE_NAME='game_player_runtime' AND COLUMN_NAME IN('player_id','game_id','connection_grace_until')
 OR TABLE_NAME='game_player' AND COLUMN_NAME IN('is_connected','disconnected_at')
 OR TABLE_NAME='pending_game_check' AND COLUMN_NAME IN('state_version','quest_resolution','settlement_operation_id'));
SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE()
AND TABLE_NAME IN('game_engine_state','game_request_dedup','game_player_connection');
SELECT INDEX_NAME,COLUMN_NAME,SEQ_IN_INDEX FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE()
AND TABLE_NAME='game_player' AND INDEX_NAME='uk_engine_player_game_id' ORDER BY SEQ_IN_INDEX;
SELECT s.id,s.status,e.engine_version,e.batch_id FROM game_session s JOIN game_engine_state e ON e.game_id=s.id WHERE s.status='RUNNING';
