-- EVENT_V2 主动投骰增量；仅在核验前置结构并备份后执行，不重建旧局副本。
ALTER TABLE pending_game_check MODIFY player_quest_id BIGINT NULL;
ALTER TABLE pending_game_check MODIFY quest_id BIGINT NULL;
ALTER TABLE pending_game_check ADD business_type VARCHAR(32) NULL;
ALTER TABLE pending_game_check ADD business_source_id BIGINT NULL;
ALTER TABLE pending_game_check ADD preparation_json JSON NULL;
ALTER TABLE pending_game_check ADD personal_turn_no BIGINT NULL;
ALTER TABLE pending_game_check ADD authorization_round INT NOT NULL DEFAULT 0;
ALTER TABLE pending_game_check ADD free_reroll_used TINYINT NOT NULL DEFAULT 0;
ALTER TABLE pending_game_check ADD paid_reroll_used TINYINT NOT NULL DEFAULT 0;
ALTER TABLE game_player_runtime ADD sweetie_chain_check_id BIGINT NULL;
ALTER TABLE game_player_runtime ADD sweetie_chain_personal_turn BIGINT NULL;
