-- 停写并备份后按顺序执行，保持外键开启；只扩展已有唯一约束，不修改任何配置或任务记录。
-- 前置必须已完成CORE_8的实例历史迁移；先运行配套只读预检。
ALTER TABLE player_quest
 DROP INDEX uk_quest_active_instance,
 MODIFY active_quest_id BIGINT GENERATED ALWAYS AS
 (CASE WHEN status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT') THEN quest_id ELSE NULL END) VIRTUAL,
 ADD UNIQUE KEY uk_quest_active_instance(game_id,player_id,active_quest_id);
