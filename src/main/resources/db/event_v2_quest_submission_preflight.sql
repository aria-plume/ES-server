-- 只读；核对索引、生成列表达式。已含READY_TO_SUBMIT且索引正确时跳过迁移。
SELECT column_name,column_type,generation_expression FROM information_schema.columns
 WHERE table_schema=DATABASE() AND table_name='player_quest' AND column_name IN('status','active_quest_id');
SELECT index_name,seq_in_index,column_name,non_unique FROM information_schema.statistics
 WHERE table_schema=DATABASE() AND table_name='player_quest' AND index_name='uk_quest_active_instance' ORDER BY seq_in_index;
-- 必须无结果；否则停止，不能删除历史或强行关闭约束。
SELECT game_id,player_id,quest_id,COUNT(*) AS conflicting_instances FROM player_quest
 WHERE status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT') GROUP BY game_id,player_id,quest_id HAVING COUNT(*)>1;
-- 旧等待快照必须可恢复；出现缺失应停下核查，不能重算公共配置奖励。
SELECT p.id,p.game_id,p.player_id,r.settlement_json FROM player_quest p
 LEFT JOIN game_quest_runtime r ON r.player_quest_id=p.id AND r.game_id=p.game_id
 WHERE p.status='READY_TO_SETTLE' AND (r.settlement_json IS NULL OR NOT EXISTS
 (SELECT 1 FROM quest_event_consumption c JOIN game_event_log e ON e.id=c.event_id
  WHERE c.player_quest_id=p.id AND e.game_id=p.game_id AND e.player_id=p.player_id));
