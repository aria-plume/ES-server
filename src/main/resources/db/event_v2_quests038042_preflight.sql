-- 只读前置检查，不更新配置、不重建旧局、不执行运行库迁移。
SELECT DATABASE() AS database_name,@@hostname AS hostname,@@port AS port,@@version AS version;
SELECT quest_code,quest_name,quest_pool_type,enabled,implementation_status,trigger_type,
       progress_mode,target_count,required_cell_tag,difficulty_level,check_attribute_types,
       required_social_cost,required_coin_cost,required_prestige_cost,require_full_social,
       required_item_id,required_item_category,reward_prestige,reward_coins,reward_item_count
FROM quest_config WHERE quest_code IN ('OFFICIAL_QUEST_038','OFFICIAL_QUEST_042','OFFICIAL_QUEST_074') ORDER BY quest_code;
-- 038应为PUBLIC/SOCIAL_CHECK/SUCCESS_COUNT/3/SUGARCUBE_CORNER/难度7/六维/社交1/声望1金币3。
-- 042应为PUBLIC/SUBMIT_ITEM/SUCCESS_COUNT/1/TWILIGHT_CASTLE/法器/提交无额外费用/声望2金币3。
SELECT id,item_name,item_category,item_type,buy_price,sell_price,deck_copy_count,enabled
FROM item_config WHERE id=1017;
SELECT map_id,cell_code,cell_name,interaction_tags FROM map_cell
WHERE FIND_IN_SET('SUGARCUBE_CORNER',interaction_tags)>0 OR FIND_IN_SET('TWILIGHT_CASTLE',interaction_tags)>0
ORDER BY map_id,id;
SELECT batch_id,COUNT(*) AS games FROM game_engine_state GROUP BY batch_id;
SELECT TABLE_NAME,COLUMN_NAME,IS_NULLABLE FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA=DATABASE() AND
 ((TABLE_NAME='pending_game_check' AND COLUMN_NAME IN('business_type','business_source_id','preparation_json','personal_turn_no','authorization_round','free_reroll_used','paid_reroll_used'))
 OR (TABLE_NAME='game_player_runtime' AND COLUMN_NAME IN('sweetie_chain_check_id','sweetie_chain_personal_turn')))
ORDER BY TABLE_NAME,ORDINAL_POSITION;
-- 仍须完成既有事件、074、EVENT_V2、心跳及主动投骰结构前提；本批不新增表列。
