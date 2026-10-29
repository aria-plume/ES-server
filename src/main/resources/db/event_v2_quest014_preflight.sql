-- 只读；规则和市政厅唯一性必须在选用的地图内成立，多个市政厅不能自动选择。
SELECT DATABASE(),@@hostname,@@port,@@version;
SELECT COLUMN_NAME,IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_quest_runtime';
SELECT quest_code,quest_pool_type,trigger_type,progress_mode,target_count,required_cell_tag,required_min_turns_after_accept,reward_coins,reward_prestige,reward_item_count,enabled FROM quest_config WHERE quest_code='OFFICIAL_QUEST_014';
SELECT map_id,COUNT(*) AS city_hall_count FROM map_cell WHERE FIND_IN_SET('CITY_HALL',interaction_tags)>0 GROUP BY map_id;
SELECT map_id,id,cell_code,cell_name,interaction_tags FROM map_cell WHERE FIND_IN_SET('CITY_HALL',interaction_tags)>0;
SELECT game_id,batch_id,phase,phase_cursor FROM game_engine_state ORDER BY game_id;
