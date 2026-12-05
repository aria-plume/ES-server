-- 只读，先由人工核对库身份；禁止把隔离结果当运行库验收。
SELECT DATABASE(),@@hostname,@@port,@@version,@@default_storage_engine;
SELECT TABLE_NAME,COLUMN_NAME,IS_NULLABLE,GENERATION_EXPRESSION FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME IN('game_item_card','game_partner_card','game_investigation_card','game_quest_deck','game_pending_reward','player_quest','player_partner','game_quest_discard');
SELECT TABLE_NAME,INDEX_NAME,NON_UNIQUE,GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS columns_in_order FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME IN('game_item_card','game_partner_card','game_investigation_card','game_quest_deck','player_quest','player_partner','game_quest_discard') GROUP BY TABLE_NAME,INDEX_NAME,NON_UNIQUE;
SELECT game_id,player_id,quest_id,COUNT(*) AS invalid_active_count FROM player_quest WHERE status IN('IN_PROGRESS','READY_TO_SETTLE') GROUP BY game_id,player_id,quest_id HAVING COUNT(*)>1;
SELECT game_id,player_id,partner_id,COUNT(*) AS invalid_active_count FROM player_partner WHERE status IN('ACTIVE','PENDING_ACTIVE') GROUP BY game_id,player_id,partner_id HAVING COUNT(*)>1;
SELECT game_id,deck_position,COUNT(*) AS invalid_position_count FROM game_quest_deck WHERE deck_position IS NOT NULL GROUP BY game_id,deck_position HAVING COUNT(*)>1;
SELECT game_id,batch_id,phase,phase_cursor FROM game_engine_state ORDER BY game_id;
SELECT id,item_name,deck_copy_count,buy_price FROM item_config WHERE id IN(1003,1005,1013,1017,1018);
