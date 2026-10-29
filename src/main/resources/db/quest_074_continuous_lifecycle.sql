-- 仅供备份、核定后人工执行；本文件不会自动运行。
-- 前提：pending_game_check 与既有结构化事件、请求幂等表已迁移。
-- 旧结果保持 NULL，不根据 success 或 continue_on_failure 推断曾经领奖或实际支付。
SET @exists_resolution = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='pending_game_check' AND column_name='quest_resolution');
SET @ddl_resolution = IF(@exists_resolution=0,
    'ALTER TABLE pending_game_check ADD COLUMN quest_resolution VARCHAR(32) NULL COMMENT ''持续任务最终结算结果，旧记录未知''',
    'SELECT ''quest_resolution 已存在，请核对类型'' AS migration_note');
PREPARE stmt_resolution FROM @ddl_resolution;
EXECUTE stmt_resolution;
DEALLOCATE PREPARE stmt_resolution;

SET @exists_operation = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema=DATABASE() AND table_name='pending_game_check' AND column_name='settlement_operation_id');
SET @ddl_operation = IF(@exists_operation=0,
    'ALTER TABLE pending_game_check ADD COLUMN settlement_operation_id VARCHAR(64) NULL COMMENT ''最终结算操作关联编号''',
    'SELECT ''settlement_operation_id 已存在，请核对类型'' AS migration_note');
PREPARE stmt_operation FROM @ddl_operation;
EXECUTE stmt_operation;
DEALLOCATE PREPARE stmt_operation;

-- target_count=1 保留；074 的完成规则由专用持续结算入口决定，不恢复旧 COMPLETED 任务。
SELECT quest_code, trigger_type, progress_mode, target_count, required_cell_tag,
       check_attribute_types, difficulty_level, reward_special_effect_id
FROM quest_config WHERE quest_code='OFFICIAL_QUEST_074';

-- 旧缺损快照仅列出，不重新计算或清理。需单独核定运行中的旧判定处置。
SELECT id, game_id, player_id, player_quest_id, status
FROM pending_game_check
WHERE status='WAITING_ROLL' AND (attribute_value IS NULL OR modifier IS NULL OR difficulty IS NULL);
