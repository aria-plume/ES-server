-- 只读预检，不执行迁移或数据修正；在已授权环境运行。
SELECT DATABASE() AS database_name, @@version AS mysql_version;
SELECT column_name, column_type, is_nullable
FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name='pending_game_check'
  AND column_name IN ('preparation_json','business_type','authorization_round','state_version','status','expires_at','dice_override');
SELECT index_name, column_name, non_unique
FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='pending_game_check'
ORDER BY index_name,seq_in_index;
-- 返回未终结新协议实例时，禁止回退到旧版随机兜底程序。
SELECT id, game_id, player_id, status, authorization_round, state_version, expires_at
FROM pending_game_check
WHERE status='WAITING_ROLL'
  AND JSON_UNQUOTE(JSON_EXTRACT(CASE WHEN JSON_VALID(preparation_json) THEN preparation_json ELSE '{}' END,'$.diceProtocol'))='SERVER_DICE_V1'
ORDER BY id;
