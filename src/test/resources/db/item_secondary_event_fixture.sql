-- 仅由隔离内存库测试加载，不是运行库迁移。
CREATE TABLE game_session (
 id BIGINT PRIMARY KEY, map_config_id BIGINT, status VARCHAR(32), current_round INT,
 current_turn_user_id BIGINT, current_turn_seq INT, state_version BIGINT, winner_user_id BIGINT,
 started_at TIMESTAMP, ended_at TIMESTAMP, created_at TIMESTAMP, updated_at TIMESTAMP
);
CREATE TABLE game_player (
 id BIGINT PRIMARY KEY, game_id BIGINT, user_id BIGINT, initial_character_id BIGINT, turn_order INT,
 current_cell_id BIGINT, coins INT, prestige INT, current_speed_points INT, current_social_points INT,
 is_connected INT, disconnected_at TIMESTAMP, created_at TIMESTAMP, updated_at TIMESTAMP
);
CREATE TABLE item_config (
 id BIGINT PRIMARY KEY, item_name VARCHAR(100), item_type VARCHAR(32), item_category VARCHAR(32),
 buy_price INT, sell_price INT, description VARCHAR(300), item_tag VARCHAR(100), enabled INT
);
CREATE TABLE player_item (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, game_id BIGINT, player_id BIGINT, item_id BIGINT,
 item_card_id BIGINT, location VARCHAR(32), source_tag VARCHAR(100), created_at TIMESTAMP DEFAULT NOW()
);
CREATE TABLE game_item_card (
 id BIGINT PRIMARY KEY, game_id BIGINT, item_id BIGINT, card_status VARCHAR(32), owner_player_id BIGINT,
 shop_shelf_id BIGINT, player_item_id BIGINT, discard_reason VARCHAR(64),
 created_at TIMESTAMP, updated_at TIMESTAMP
);
CREATE TABLE player_item_discard_turn (
 game_id BIGINT, player_id BIGINT, round_no INT, PRIMARY KEY(game_id, player_id, round_no)
);
CREATE TABLE player_shop_refresh_credit (
 game_id BIGINT, player_id BIGINT, credits INT, PRIMARY KEY(game_id, player_id)
);
CREATE TABLE player_effect_state (
 game_id BIGINT, target_player_id BIGINT, source_item_id BIGINT, special_effect_id VARCHAR(100),
 status VARCHAR(32), remaining_trigger_count INT
);
CREATE TABLE game_player_turn_bonus (
 game_id BIGINT, player_id BIGINT, attribute_type VARCHAR(32), modifier INT, expires_round INT
);
CREATE TABLE player_reserved_shop_item (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, game_id BIGINT, player_id BIGINT, item_id BIGINT,
 item_card_id BIGINT, source_shelf_slot_id BIGINT, buy_price INT, status VARCHAR(32)
);
CREATE TABLE shop_shelf (
 id BIGINT PRIMARY KEY, game_id BIGINT, cell_id BIGINT, slot_no INT, item_id BIGINT, item_card_id BIGINT
);
CREATE TABLE game_event_log (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, game_id BIGINT, player_id BIGINT, operation_id VARCHAR(64),
 actor_user_id BIGINT, action_type VARCHAR(64), event_type VARCHAR(64), source_type VARCHAR(64),
 target_type VARCHAR(64), target_id BIGINT, target_code VARCHAR(100), target_name VARCHAR(100),
 object_type VARCHAR(64), object_id BIGINT, object_code VARCHAR(100), result_type VARCHAR(64),
 change_type VARCHAR(64), change_amount INT, state_version BIGINT, round_no INT, turn_seq INT,
 event_sequence INT, origin VARCHAR(32), metadata CLOB, created_at TIMESTAMP DEFAULT NOW(),
 UNIQUE(game_id, operation_id, event_sequence)
);
CREATE TABLE game_request_dedup (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, game_id BIGINT, player_id BIGINT, request_id VARCHAR(64),
 request_kind VARCHAR(32), request_hash VARCHAR(64), status VARCHAR(32), response_json CLOB,
 created_at TIMESTAMP DEFAULT NOW(), completed_at TIMESTAMP, UNIQUE(game_id, player_id, request_id)
);
CREATE TABLE quest_config (id BIGINT PRIMARY KEY, quest_code VARCHAR(64), trigger_type VARCHAR(64));
CREATE TABLE player_quest (id BIGINT PRIMARY KEY, game_id BIGINT, player_id BIGINT, quest_id BIGINT, status VARCHAR(32));
CREATE TABLE quest_event_objective_config (
 id BIGINT PRIMARY KEY, quest_id BIGINT, objective_no INT, event_type VARCHAR(64), required_result_type VARCHAR(32),
 required_cell_tag VARCHAR(64), required_object_type VARCHAR(64), required_object_code VARCHAR(100),
 target_count INT, enabled INT
);
CREATE TABLE quest_event_consumption (
 event_id BIGINT, player_quest_id BIGINT, objective_id BIGINT, PRIMARY KEY(event_id, player_quest_id, objective_id)
);
CREATE TABLE player_quest_objective_progress (
 player_quest_id BIGINT, objective_id BIGINT, internal_count INT DEFAULT 0, completed_count INT DEFAULT 0,
 PRIMARY KEY(player_quest_id, objective_id)
);
INSERT INTO game_session(id,status,current_round,current_turn_user_id,current_turn_seq,state_version)
 VALUES(1,'RUNNING',1,3,1,7);
INSERT INTO game_player(id,game_id,user_id,initial_character_id,current_cell_id,coins,prestige,current_speed_points,current_social_points)
 VALUES(2,1,3,101,9,10,0,4,4);
INSERT INTO item_config VALUES(11,'旧卡','CONSUMABLE','TEST',2,1,'','',1),
 (12,'换出装备','EQUIPMENT','TEST',2,1,'','',1), (13,'新商品','EQUIPMENT','TEST',3,2,'','',1);
ALTER TABLE item_config ADD COLUMN special_effect_id VARCHAR(100);
INSERT INTO player_item(id,game_id,player_id,item_id,item_card_id,location)
 VALUES(20,1,2,11,100,'HAND'),(21,1,2,12,101,'EQUIPPED');
ALTER TABLE player_item ALTER COLUMN id RESTART WITH 22;
INSERT INTO game_item_card(id,game_id,item_id,card_status,owner_player_id,player_item_id)
 VALUES(100,1,11,'HAND',2,20),(101,1,12,'EQUIPPED',2,21),(102,1,13,'DECK',NULL,NULL);
INSERT INTO player_shop_refresh_credit VALUES(1,2,1);
INSERT INTO shop_shelf VALUES(30,1,9,1,11,103);
INSERT INTO game_item_card(id,game_id,item_id,card_status,shop_shelf_id) VALUES(103,1,11,'SHELF',30);
