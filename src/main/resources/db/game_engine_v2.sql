-- 本脚本只提供迁移，禁止由应用启动自动执行。旧局不回填、不重建、不删除。
-- 先执行既有事件、主动掷骰、074迁移与前置检查，再在停写窗口执行本脚本。
-- 新引擎的任务地点可直接由标签和格子副本确定，不伪造任务点配置编号。
ALTER TABLE pending_game_check MODIFY quest_point_id BIGINT NULL;
-- 先核对前置检查中的索引，本次迁移只执行一次；不改动旧实例编号。
ALTER TABLE game_player ADD UNIQUE KEY uk_engine_player_game_id(game_id,id);
ALTER TABLE player_quest ADD UNIQUE KEY uk_engine_quest_game_id(game_id,id);
ALTER TABLE player_partner ADD UNIQUE KEY uk_engine_partner_game_id(game_id,id);
CREATE TABLE IF NOT EXISTS game_copy_cell (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_cell (game_id, source_id),
 UNIQUE KEY uk_copy_cell_parent (game_id, id),
 CONSTRAINT fk_copy_cell_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_edge (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_edge (game_id, source_id),
 UNIQUE KEY uk_copy_edge_parent (game_id, id),
 CONSTRAINT fk_copy_edge_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_character (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_character (game_id, source_id),
 UNIQUE KEY uk_copy_character_parent (game_id, id),
 CONSTRAINT fk_copy_character_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_partner (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_partner (game_id, source_id),
 UNIQUE KEY uk_copy_partner_parent (game_id, id),
 CONSTRAINT fk_copy_partner_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_partner_attribute (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_partner_attribute (game_id, source_id),
 UNIQUE KEY uk_copy_partner_attribute_parent (game_id, id),
 CONSTRAINT fk_copy_partner_attribute_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT,
 CONSTRAINT fk_copy_partner_attribute_parent FOREIGN KEY (game_id,parent_copy_id) REFERENCES game_copy_partner(game_id,id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_partner_skill (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_partner_skill (game_id, source_id),
 UNIQUE KEY uk_copy_partner_skill_parent (game_id, id),
 CONSTRAINT fk_copy_partner_skill_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT,
 CONSTRAINT fk_copy_partner_skill_parent FOREIGN KEY (game_id,parent_copy_id) REFERENCES game_copy_partner(game_id,id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_partner_recruit (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_partner_recruit (game_id, source_id),
 UNIQUE KEY uk_copy_partner_recruit_parent (game_id, id),
 CONSTRAINT fk_copy_partner_recruit_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT,
 CONSTRAINT fk_copy_partner_recruit_parent FOREIGN KEY (game_id,parent_copy_id) REFERENCES game_copy_partner(game_id,id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_item (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_item (game_id, source_id),
 UNIQUE KEY uk_copy_item_parent (game_id, id),
 CONSTRAINT fk_copy_item_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_quest (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_quest (game_id, source_id),
 UNIQUE KEY uk_copy_quest_parent (game_id, id),
 CONSTRAINT fk_copy_quest_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_quest_objective (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_quest_objective (game_id, source_id),
 UNIQUE KEY uk_copy_quest_objective_parent (game_id, id),
 CONSTRAINT fk_copy_quest_objective_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT,
 CONSTRAINT fk_copy_quest_objective_parent FOREIGN KEY (game_id,parent_copy_id) REFERENCES game_copy_quest(game_id,id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_investigation (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_investigation (game_id, source_id),
 UNIQUE KEY uk_copy_investigation_parent (game_id, id),
 CONSTRAINT fk_copy_investigation_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_treasure (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_treasure (game_id, source_id),
 UNIQUE KEY uk_copy_treasure_parent (game_id, id),
 CONSTRAINT fk_copy_treasure_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_boss (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_boss (game_id, source_id),
 UNIQUE KEY uk_copy_boss_parent (game_id, id),
 CONSTRAINT fk_copy_boss_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_work (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_work (game_id, source_id),
 UNIQUE KEY uk_copy_work_parent (game_id, id),
 CONSTRAINT fk_copy_work_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_copy_quest_point (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 source_id BIGINT NOT NULL,
 logical_code VARCHAR(128) NULL,
 admitted TINYINT NOT NULL DEFAULT 0,
 parent_copy_id BIGINT NULL,
 config_json JSON NOT NULL,
 UNIQUE KEY uk_copy_quest_point (game_id, source_id),
 UNIQUE KEY uk_copy_quest_point_parent (game_id, id),
 CONSTRAINT fk_copy_quest_point_game FOREIGN KEY (game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_engine_state (
 game_id BIGINT NOT NULL PRIMARY KEY,
 engine_version VARCHAR(32) NOT NULL,
 batch_id VARCHAR(32) NOT NULL,
 admission_json JSON NOT NULL,
 phase VARCHAR(32) NOT NULL,
 phase_cursor INT NOT NULL DEFAULT 0,
 current_player_id BIGINT NULL,
 is_extra TINYINT NOT NULL DEFAULT 0,
 resume_player_id BIGINT NULL,
 paused_reason VARCHAR(64) NULL,
 template_hash VARCHAR(64) NOT NULL,
 init_complete TINYINT NOT NULL DEFAULT 0,
 maintenance_after DATETIME NULL,
 UNIQUE KEY uk_engine_game (game_id,engine_version),
 CONSTRAINT fk_engine_game FOREIGN KEY(game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_player_runtime (
 player_id BIGINT NOT NULL PRIMARY KEY, game_id BIGINT NOT NULL,
 personal_turn_no BIGINT NOT NULL DEFAULT 0, skip_turns INT NOT NULL DEFAULT 0,
 opening_processed TINYINT NOT NULL DEFAULT 0,
 skill_used INT NOT NULL DEFAULT 0,
 UNIQUE KEY uk_player_runtime_game (game_id,player_id),
 CONSTRAINT fk_player_runtime_game FOREIGN KEY(game_id) REFERENCES game_session(id) ON DELETE RESTRICT,
 CONSTRAINT fk_player_runtime_player FOREIGN KEY(game_id,player_id) REFERENCES game_player(game_id,id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_phase_execution (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT NOT NULL, player_id BIGINT NOT NULL,
 personal_turn_no BIGINT NOT NULL,phase VARCHAR(32) NOT NULL,effect_code VARCHAR(128) NOT NULL,
 priority INT NOT NULL,status VARCHAR(32) NOT NULL,result_json JSON NULL,
 UNIQUE KEY uk_phase_once(game_id,player_id,personal_turn_no,phase,effect_code),
 CONSTRAINT fk_phase_player FOREIGN KEY(game_id,player_id) REFERENCES game_player_runtime(game_id,player_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_pending_reward (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT NOT NULL,player_id BIGINT NOT NULL,
 queue_seq BIGINT NOT NULL,kind VARCHAR(32) NOT NULL,source_type VARCHAR(64) NOT NULL,
 source_id BIGINT NULL,status VARCHAR(32) NOT NULL,candidates_json JSON NOT NULL,
 source_operation_id VARCHAR(64) NOT NULL,unavailable_reason VARCHAR(255) NULL,
 UNIQUE KEY uk_reward_fifo(game_id,queue_seq),
 CONSTRAINT fk_reward_player FOREIGN KEY(game_id,player_id) REFERENCES game_player_runtime(game_id,player_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_extra_turn_qualification (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT NOT NULL,player_id BIGINT NOT NULL,
 source_code VARCHAR(128) NOT NULL,source_key VARCHAR(128) NOT NULL,priority INT NOT NULL,status VARCHAR(32) NOT NULL,
 UNIQUE KEY uk_extra_source(game_id,player_id,source_key),
 CONSTRAINT fk_extra_player FOREIGN KEY(game_id,player_id) REFERENCES game_player_runtime(game_id,player_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_runtime_effect (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT NOT NULL,player_id BIGINT NOT NULL,
 source_code VARCHAR(128) NOT NULL,source_key VARCHAR(128) NOT NULL,
 phase VARCHAR(32) NOT NULL,priority INT NOT NULL,payload_json JSON NOT NULL,
 starts_personal_turn BIGINT NOT NULL,expires_personal_turn BIGINT NULL,status VARCHAR(32) NOT NULL,
 UNIQUE KEY uk_runtime_effect_source(game_id,player_id,source_key),
 CONSTRAINT fk_effect_player FOREIGN KEY(game_id,player_id) REFERENCES game_player_runtime(game_id,player_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_quest_deck (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT NOT NULL,quest_id BIGINT NOT NULL,
 deck_position INT NOT NULL,status VARCHAR(32) NOT NULL,
 UNIQUE KEY uk_quest_deck_once(game_id,quest_id),
 CONSTRAINT fk_quest_deck_copy FOREIGN KEY(game_id,quest_id) REFERENCES game_copy_quest(game_id,source_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_quest_runtime (
 player_quest_id BIGINT NOT NULL PRIMARY KEY,game_id BIGINT NOT NULL,
 accepted_personal_turn BIGINT NOT NULL,accepted_phase VARCHAR(32) NOT NULL,
 accepted_event_id BIGINT NOT NULL DEFAULT 0,
 settlement_json JSON NULL,
 remaining_turns INT NULL,last_counted_turn BIGINT NULL,terminal_reason VARCHAR(128) NULL,
 CONSTRAINT fk_quest_runtime_instance FOREIGN KEY(game_id,player_quest_id) REFERENCES player_quest(game_id,id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_cell_runtime (
 game_id BIGINT NOT NULL,cell_id BIGINT NOT NULL,investigation_available TINYINT NOT NULL DEFAULT 1,
 PRIMARY KEY(game_id,cell_id),
 CONSTRAINT fk_cell_runtime_copy FOREIGN KEY(game_id,cell_id) REFERENCES game_copy_cell(game_id,source_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_final_result (
 game_id BIGINT NOT NULL PRIMARY KEY,result_kind VARCHAR(32) NOT NULL,
 winner_user_ids JSON NOT NULL,ranking_json JSON NOT NULL,settlement_key VARCHAR(128) NOT NULL,
 CONSTRAINT fk_final_game FOREIGN KEY(game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_partner_activation (
 player_partner_id BIGINT NOT NULL PRIMARY KEY,game_id BIGINT NOT NULL,player_id BIGINT NOT NULL,
 effective_personal_turn BIGINT NOT NULL,
 CONSTRAINT fk_activation_partner FOREIGN KEY(game_id,player_partner_id) REFERENCES player_partner(game_id,id) ON DELETE RESTRICT,
 CONSTRAINT fk_activation_player FOREIGN KEY(game_id,player_id) REFERENCES game_player_runtime(game_id,player_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS game_effect_definition (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT NOT NULL,effect_code VARCHAR(128) NOT NULL,
 phase VARCHAR(32) NOT NULL,priority INT NOT NULL,trigger_json JSON NOT NULL,
 UNIQUE KEY uk_effect_definition(game_id,effect_code),
 CONSTRAINT fk_effect_definition_game FOREIGN KEY(game_id) REFERENCES game_session(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

