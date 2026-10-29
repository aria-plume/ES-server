-- 先备份并执行只读前置检查，旧目标source_id和历史进度不变；不在运行库自动执行。
ALTER TABLE game_copy_quest_objective MODIFY source_id BIGINT NULL;
ALTER TABLE game_copy_quest_objective ADD CONSTRAINT uk_copy_quest_objective_logical UNIQUE (game_id,logical_code);
