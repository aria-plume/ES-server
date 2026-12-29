-- 仅人工停写、备份、前检后执行；不回填旧局牌序，不重建副本，不重导配置。
ALTER TABLE game_item_card ADD deck_position INT NULL;
ALTER TABLE game_item_card ADD UNIQUE KEY uk_item_deck_order(game_id,deck_position);
ALTER TABLE game_partner_card ADD deck_position INT NULL;
ALTER TABLE game_partner_card ADD UNIQUE KEY uk_partner_deck_order(game_id,deck_position);
ALTER TABLE game_investigation_card ADD deck_position INT NULL;
ALTER TABLE game_investigation_card ADD UNIQUE KEY uk_treasure_deck_order(game_id,deck_position);
ALTER TABLE game_quest_deck MODIFY deck_position INT NULL;
ALTER TABLE game_quest_deck ADD owner_player_id BIGINT NULL;
ALTER TABLE game_quest_deck ADD player_quest_id BIGINT NULL;
ALTER TABLE game_quest_deck ADD UNIQUE KEY uk_quest_deck_order(game_id,deck_position);
ALTER TABLE game_quest_deck ADD UNIQUE KEY uk_quest_deck_holder(game_id,player_quest_id);
ALTER TABLE game_pending_reward ADD draw_summary_json JSON NULL;
ALTER TABLE player_quest ADD active_quest_id BIGINT GENERATED ALWAYS AS (CASE WHEN status IN('IN_PROGRESS','READY_TO_SETTLE') THEN quest_id ELSE NULL END) VIRTUAL;
ALTER TABLE player_quest ADD UNIQUE KEY uk_quest_active_instance(game_id,player_id,active_quest_id);
ALTER TABLE player_quest ADD KEY idx_quest_instance_history(game_id,player_id,quest_id,id);
-- 使用索引化虚拟列，保留partner_id原有级联外键；不能改成受该外键限制的存储生成列。
ALTER TABLE player_partner ADD active_partner_id BIGINT GENERATED ALWAYS AS (CASE WHEN status IN('ACTIVE','PENDING_ACTIVE') THEN partner_id ELSE NULL END) VIRTUAL;
ALTER TABLE player_partner ADD UNIQUE KEY uk_partner_active_instance(game_id,player_id,active_partner_id);
ALTER TABLE player_partner ADD KEY idx_partner_instance_history(game_id,player_id,partner_id,id);
ALTER TABLE player_quest DROP INDEX uk_player_quest;
ALTER TABLE player_partner DROP INDEX uk_player_partner_once;
ALTER TABLE game_quest_discard ADD quest_card_id BIGINT NULL;
ALTER TABLE game_quest_discard ADD player_quest_id BIGINT NULL;
ALTER TABLE game_quest_discard ADD KEY idx_quest_discard_history(game_id,quest_id,id);
ALTER TABLE game_quest_discard DROP INDEX uk_game_quest_discard;
