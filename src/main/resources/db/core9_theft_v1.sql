-- 新偷窃协调记录；先核对同名preflight。仅首次安装，不导入配置、不改历史判定。
CREATE TABLE game_theft (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,flow_id CHAR(36) NOT NULL,
 game_id BIGINT NOT NULL,attacker_player_id BIGINT NOT NULL,defender_player_id BIGINT NULL,
 target_type VARCHAR(24) NOT NULL,target_key VARCHAR(64) NOT NULL,cell_id BIGINT NOT NULL,
 attribute_type VARCHAR(16) NOT NULL,personal_turn_no BIGINT NOT NULL,social_cost INT NOT NULL,
 status VARCHAR(24) NOT NULL,success TINYINT NULL,
 attacker_check_id BIGINT NULL,defender_check_id BIGINT NULL,
 attacker_confirmed TINYINT NOT NULL DEFAULT 0,defender_confirmed TINYINT NOT NULL DEFAULT 0,
 attacker_result_json JSON NULL,defender_result_json JSON NULL,result_json JSON NULL,
 selection_reward_id BIGINT NULL,received_reward_id BIGINT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,completed_at DATETIME NULL,
 active_game_id BIGINT GENERATED ALWAYS AS (CASE WHEN status IN('CHECKING','SELECTING','REWARD_PENDING') THEN game_id ELSE NULL END) STORED,
 UNIQUE KEY uk_theft_active_game(active_game_id),
 KEY idx_theft_cooldown(game_id,attacker_player_id,target_key,personal_turn_no),
 KEY idx_theft_partner_success(game_id,attacker_player_id,target_type,success),
 CONSTRAINT fk_theft_game FOREIGN KEY(game_id) REFERENCES game_session(id),
 CONSTRAINT fk_theft_attacker FOREIGN KEY(game_id,attacker_player_id) REFERENCES game_player(game_id,id),
 CONSTRAINT fk_theft_defender FOREIGN KEY(game_id,defender_player_id) REFERENCES game_player(game_id,id),
 CONSTRAINT fk_theft_attack_check FOREIGN KEY(attacker_check_id) REFERENCES pending_game_check(id),
 CONSTRAINT fk_theft_defend_check FOREIGN KEY(defender_check_id) REFERENCES pending_game_check(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
