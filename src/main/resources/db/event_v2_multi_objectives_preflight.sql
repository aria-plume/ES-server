-- 只读。存在重复逻辑键时停止迁移，不自动删除或改写历史目标。
SELECT DATABASE(),@@hostname,@@port,@@version;
SELECT game_id,logical_code,COUNT(*) AS duplicates FROM game_copy_quest_objective
WHERE logical_code IS NOT NULL GROUP BY game_id,logical_code HAVING COUNT(*)>1;
SELECT COLUMN_NAME,IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE()
AND TABLE_NAME='game_copy_quest_objective' AND COLUMN_NAME='source_id';
SELECT INDEX_NAME,NON_UNIQUE,COLUMN_NAME,SEQ_IN_INDEX FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_copy_quest_objective' ORDER BY INDEX_NAME,SEQ_IN_INDEX;
SELECT quest_code,quest_pool_type,trigger_type,progress_mode,target_count,required_cell_tag,
required_success_attributes,check_attribute_types,difficulty_level,required_social_cost,reward_prestige,reward_coins
FROM quest_config WHERE quest_code='OFFICIAL_QUEST_049';
SELECT map_id,cell_code,interaction_tags FROM map_cell WHERE FIND_IN_SET('CANTERLOT_TRAIN_STATION',interaction_tags)>0;
