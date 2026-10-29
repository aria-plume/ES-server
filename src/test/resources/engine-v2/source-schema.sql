-- 仅供隔离测试的空表结构；无账号数据、无删除语句、无关闭外键指令。
CREATE TABLE `app_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `username` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '登录用户名，唯一',
  `password_hash` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '密码哈希值，禁止存储明文密码',
  `nickname` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '玩家昵称，可重复',
  `avatar_url` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '头像地址',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app_user_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=15 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户基础表';

CREATE TABLE `boss_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'boss config id',
  `boss_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'unique boss code',
  `boss_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'boss display name',
  `suppression_skill` text COLLATE utf8mb4_unicode_ci COMMENT 'effect text that suppresses other players',
  `benefit_skill` text COLLATE utf8mb4_unicode_ci COMMENT 'effect text that benefits the releasing player',
  `attr_strength` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'strength panel value',
  `attr_speed` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'speed panel value',
  `attr_social` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'social panel value',
  `attr_magic` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'magic panel value',
  `attr_charm` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'charm panel value',
  `attr_mind` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'mind panel value',
  `main_quest_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'boss main quest name',
  `main_quest_description` text COLLATE utf8mb4_unicode_ci COMMENT 'boss main quest completion text',
  `reward_description` text COLLATE utf8mb4_unicode_ci COMMENT 'boss defeat reward text',
  `recommendation_note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'design note from source sheet',
  `release_condition` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '到达地狱，折合声望全场最低，并花费一个万能钥匙' COMMENT 'release condition text',
  `suppression_effect_id` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'java effect id placeholder',
  `benefit_effect_id` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'java effect id placeholder',
  `main_quest_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'java main quest type placeholder',
  `defeat_reward_prestige` int NOT NULL DEFAULT '4',
  `defeat_reward_coins` int NOT NULL DEFAULT '0',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1 enabled, 0 disabled',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_boss_config_code` (`boss_code`)
) ENGINE=InnoDB AUTO_INCREMENT=1130 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='boss config';

CREATE TABLE `character_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色编码，唯一',
  `name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色名称',
  `character_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色类型：INITIAL 初始角色，PARTNER 伙伴',
  `title` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_strength` int NOT NULL DEFAULT '0' COMMENT '力量',
  `attr_speed` int NOT NULL DEFAULT '0' COMMENT '速度',
  `attr_social` int NOT NULL DEFAULT '0' COMMENT '社交',
  `attr_charm` int NOT NULL DEFAULT '0' COMMENT '魅力',
  `attr_magic` int NOT NULL DEFAULT '0' COMMENT '魔法',
  `attr_mind` int NOT NULL DEFAULT '0' COMMENT '心灵',
  `description` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '角色描述',
  `background` text COLLATE utf8mb4_unicode_ci,
  `skill_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `skill_text` text COLLATE utf8mb4_unicode_ci,
  `skill_effect_id` varchar(96) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `implementation_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'TODO',
  `source_row` int DEFAULT NULL,
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用：1 启用，0 禁用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_character_config_code` (`code`),
  KEY `idx_character_config_type` (`character_type`),
  KEY `idx_character_config_enabled` (`enabled`)
) ENGINE=InnoDB AUTO_INCREMENT=111 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色配置表';

CREATE TABLE `game_action_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `state_version` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `action_type` varchar(64) NOT NULL,
  `message` varchar(500) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_game_action_log_game_id` (`game_id`),
  KEY `idx_game_action_log_player_id` (`player_id`),
  KEY `idx_game_action_log_state_version` (`game_id`,`state_version`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `game_boss` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'runtime boss id',
  `game_id` bigint NOT NULL COMMENT 'game session id',
  `boss_id` bigint NOT NULL COMMENT 'boss_config id',
  `released_by_player_id` bigint DEFAULT NULL COMMENT 'player who released this boss',
  `source_investigation_card_id` bigint DEFAULT NULL COMMENT 'game_investigation_card id that released this boss',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, DEFEATED, CONVERTED',
  `progress_count` int NOT NULL DEFAULT '0',
  `required_progress` int NOT NULL DEFAULT '1',
  `converted_partner_id` bigint DEFAULT NULL COMMENT 'partner id after boss becomes normal partner',
  `released_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `resolved_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_boss_once` (`game_id`,`boss_id`),
  KEY `idx_game_boss_game_status` (`game_id`,`status`),
  KEY `idx_game_boss_released_by` (`game_id`,`released_by_player_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss state';

CREATE TABLE `game_boss_pending_effect` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'runtime boss pending effect id',
  `game_id` bigint NOT NULL COMMENT 'game session id',
  `player_id` bigint NOT NULL COMMENT 'player who must resolve this effect',
  `game_boss_id` bigint NOT NULL COMMENT 'game_boss id',
  `effect_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'boss effect id',
  `effect_value` int DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, RESOLVED, CANCELLED',
  `result_message` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'resolution message',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_boss_pending_effect` (`game_id`,`player_id`,`game_boss_id`,`effect_id`,`status`),
  KEY `idx_game_boss_pending_active` (`game_id`,`player_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss pending effects';

CREATE TABLE `game_boss_progress_marker` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'runtime boss progress marker id',
  `game_boss_id` bigint NOT NULL COMMENT 'game_boss id',
  `player_id` bigint DEFAULT NULL,
  `marker_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'marker type, such as ATTRIBUTE',
  `marker_value` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'marker value, such as STRENGTH',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_boss_progress_marker` (`game_boss_id`,`marker_type`,`marker_value`),
  KEY `idx_game_boss_progress_marker_boss` (`game_boss_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss distinct progress markers';

CREATE TABLE `game_boss_runtime_counter` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'runtime boss counter id',
  `game_id` bigint NOT NULL COMMENT 'game session id',
  `game_boss_id` bigint NOT NULL COMMENT 'game_boss id',
  `player_id` bigint NOT NULL COMMENT 'counter owner player id',
  `counter_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'counter type',
  `turn_seq` bigint NOT NULL COMMENT 'turn sequence scope',
  `amount` int NOT NULL DEFAULT '0' COMMENT 'counter amount',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_boss_counter_scope` (`game_boss_id`,`player_id`,`counter_type`,`turn_seq`),
  KEY `idx_game_boss_counter_game` (`game_id`,`counter_type`,`turn_seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss turn counters';

CREATE TABLE `game_boss_runtime_marker` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'runtime boss marker id',
  `game_id` bigint NOT NULL COMMENT 'game session id',
  `game_boss_id` bigint NOT NULL COMMENT 'game_boss id',
  `source_player_id` bigint NOT NULL COMMENT 'player who owns this marker',
  `marker_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'marker type',
  `marker_value` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'marker payload, such as partner id',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, RESOLVED, CANCELLED',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_game_boss_runtime_marker_lookup` (`game_id`,`marker_type`,`marker_value`,`status`),
  KEY `idx_game_boss_runtime_marker_owner` (`game_boss_id`,`source_player_id`,`marker_type`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime boss state markers';

CREATE TABLE `game_check_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `state_version` bigint NOT NULL,
  `source_type` varchar(32) NOT NULL,
  `dice` int NOT NULL,
  `attribute_type` varchar(32) NOT NULL,
  `attribute_value` int NOT NULL,
  `modifier` int NOT NULL DEFAULT '0',
  `final_value` int NOT NULL,
  `difficulty` int NOT NULL,
  `result_type` varchar(32) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_game_check_log_game_id` (`game_id`),
  KEY `idx_game_check_log_player_id` (`player_id`),
  KEY `idx_game_check_log_state_version` (`game_id`,`state_version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `game_event_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint DEFAULT NULL,
  `event_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `source_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `target_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `target_id` bigint DEFAULT NULL,
  `target_code` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `target_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `state_version` bigint DEFAULT NULL,
  `round_no` int DEFAULT NULL,
  `turn_seq` bigint DEFAULT NULL,
  `metadata` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_game_event_player_type` (`game_id`,`player_id`,`event_type`),
  KEY `idx_game_event_target` (`game_id`,`player_id`,`event_type`,`target_type`,`target_id`),
  KEY `idx_game_event_name` (`game_id`,`player_id`,`event_type`,`target_name`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime game history events';

CREATE TABLE `game_investigation_card` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `investigation_card_id` bigint NOT NULL,
  `card_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DECK',
  `owner_player_id` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_investigation_card_once` (`game_id`,`investigation_card_id`),
  KEY `idx_game_investigation_card_status` (`game_id`,`card_status`),
  KEY `idx_game_investigation_card_owner` (`game_id`,`owner_player_id`)
) ENGINE=InnoDB AUTO_INCREMENT=53 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime investigation deck';

CREATE TABLE `game_item_card` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `card_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `owner_player_id` bigint DEFAULT NULL,
  `shop_shelf_id` bigint DEFAULT NULL,
  `player_item_id` bigint DEFAULT NULL,
  `discard_reason` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_item_card_shelf` (`shop_shelf_id`),
  UNIQUE KEY `uk_game_item_card_player_item` (`player_item_id`),
  KEY `idx_game_item_card_game_status` (`game_id`,`card_status`),
  KEY `idx_game_item_card_item` (`item_id`),
  KEY `idx_game_item_card_owner` (`game_id`,`owner_player_id`)
) ENGINE=InnoDB AUTO_INCREMENT=125 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='per-game real item cards';

CREATE TABLE `game_map_effect_state` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `map_id` bigint NOT NULL,
  `source_player_id` bigint DEFAULT NULL,
  `source_item_id` bigint DEFAULT NULL,
  `target_cell_id` bigint NOT NULL,
  `special_effect_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `range_distance` int NOT NULL DEFAULT '0',
  `difficulty_modifier` int NOT NULL DEFAULT '0',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `start_round` int NOT NULL,
  `start_turn_seq` bigint NOT NULL,
  `expire_round` int DEFAULT NULL,
  `expire_turn_seq` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_game_map_effect_status` (`game_id`,`special_effect_id`,`status`),
  KEY `idx_game_map_effect_cell` (`game_id`,`target_cell_id`,`status`),
  KEY `idx_game_map_effect_expire_round` (`game_id`,`expire_round`,`status`),
  KEY `idx_game_map_effect_expire_turn` (`game_id`,`expire_turn_seq`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime map markers and area effects';

CREATE TABLE `game_partner_card` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `partner_id` bigint NOT NULL,
  `card_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DECK',
  `owner_player_id` bigint DEFAULT NULL,
  `player_partner_id` bigint DEFAULT NULL,
  `offer_id` bigint DEFAULT NULL,
  `offer_slot_no` int DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_partner_card_once` (`game_id`,`partner_id`),
  UNIQUE KEY `uk_game_partner_card_player_partner` (`player_partner_id`),
  KEY `idx_game_partner_card_game_status` (`game_id`,`card_status`),
  KEY `idx_game_partner_card_owner` (`game_id`,`owner_player_id`),
  KEY `idx_game_partner_card_offer` (`offer_id`,`offer_slot_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='per-game real partner cards';

CREATE TABLE `game_player` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `game_id` bigint NOT NULL COMMENT '对局 ID',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `room_member_id` bigint NOT NULL COMMENT '来源房间成员 ID',
  `initial_character_id` bigint NOT NULL COMMENT '初始角色 ID',
  `turn_order` int NOT NULL COMMENT '本局回合顺序，从 1 开始',
  `current_cell_id` bigint NOT NULL DEFAULT '1' COMMENT '当前位置格子 ID，第一版默认 1 为起点',
  `coins` int NOT NULL DEFAULT '0' COMMENT '金币',
  `prestige` int NOT NULL DEFAULT '0' COMMENT '声望',
  `current_speed_points` int NOT NULL DEFAULT '0' COMMENT '当前剩余速度点',
  `current_social_points` int NOT NULL DEFAULT '0' COMMENT '当前剩余社交点',
  `is_connected` tinyint NOT NULL DEFAULT '1' COMMENT '是否在线：1 在线，0 断线',
  `disconnected_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_player_user` (`game_id`,`user_id`),
  UNIQUE KEY `uk_game_player_turn_order` (`game_id`,`turn_order`),
  KEY `idx_game_player_game_id` (`game_id`),
  KEY `idx_game_player_user_id` (`user_id`),
  KEY `idx_game_player_initial_character_id` (`initial_character_id`),
  KEY `fk_game_player_room_member` (`room_member_id`),
  CONSTRAINT `fk_game_player_game` FOREIGN KEY (`game_id`) REFERENCES `game_session` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_game_player_initial_character` FOREIGN KEY (`initial_character_id`) REFERENCES `character_config` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_game_player_room_member` FOREIGN KEY (`room_member_id`) REFERENCES `room_member` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_game_player_user` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='游戏玩家运行状态表';

CREATE TABLE `game_player_turn_bonus` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `attribute_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `modifier` int NOT NULL,
  `expires_round` int NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_game_player_turn_bonus` (`game_id`,`player_id`,`attribute_type`,`expires_round`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='temporary item attribute bonuses';

CREATE TABLE `game_quest_discard` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `quest_id` bigint NOT NULL,
  `reason` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_quest_discard` (`game_id`,`quest_id`),
  KEY `idx_game_quest_discard_game` (`game_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='quest cards removed from game deck';

CREATE TABLE `game_session` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `room_id` bigint NOT NULL COMMENT '来源房间 ID',
  `map_config_id` bigint NOT NULL DEFAULT '1' COMMENT '地图配置 ID，第一版默认 1',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'RUNNING' COMMENT '对局状态：RUNNING、FINISHED',
  `current_round` int NOT NULL DEFAULT '1' COMMENT '当前轮数',
  `current_turn_user_id` bigint DEFAULT NULL COMMENT '当前行动用户 ID',
  `current_turn_seq` bigint NOT NULL DEFAULT '1',
  `state_version` bigint NOT NULL DEFAULT '1' COMMENT '状态版本号，每次成功行动后递增',
  `winner_user_id` bigint DEFAULT NULL COMMENT '胜利者用户 ID',
  `started_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '开始时间',
  `ended_at` datetime DEFAULT NULL COMMENT '结束时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_game_session_room_id` (`room_id`),
  KEY `idx_game_session_status` (`status`),
  KEY `idx_game_session_current_turn_user_id` (`current_turn_user_id`),
  KEY `fk_game_session_winner_user` (`winner_user_id`),
  CONSTRAINT `fk_game_session_current_turn_user` FOREIGN KEY (`current_turn_user_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_game_session_room` FOREIGN KEY (`room_id`) REFERENCES `room` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_game_session_winner_user` FOREIGN KEY (`winner_user_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='游戏对局表';

CREATE TABLE `investigation_card_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `card_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `card_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `card_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_id` bigint NOT NULL,
  `card_text` text COLLATE utf8mb4_unicode_ci,
  `sort_order` int NOT NULL DEFAULT '0',
  `enabled` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_investigation_card_code` (`card_code`),
  KEY `idx_investigation_card_target` (`target_type`,`target_id`),
  KEY `idx_investigation_card_enabled` (`enabled`,`sort_order`)
) ENGINE=InnoDB AUTO_INCREMENT=2710 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='investigation deck card configuration';

CREATE TABLE `investigation_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cell_id` bigint DEFAULT NULL,
  `required_cell_tag` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `point_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `point_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `difficulty` int NOT NULL DEFAULT '12',
  `social_cost_mode` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'FULL',
  `enabled` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_investigation_point_code` (`point_code`),
  UNIQUE KEY `uk_investigation_cell` (`cell_id`),
  KEY `idx_investigation_enabled` (`enabled`)
) ENGINE=InnoDB AUTO_INCREMENT=898 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='investigation point configuration';

CREATE TABLE `item_config` (
  `id` bigint NOT NULL,
  `item_name` varchar(64) NOT NULL,
  `item_type` varchar(32) NOT NULL,
  `item_category` varchar(32) DEFAULT NULL,
  `buy_price` int DEFAULT NULL,
  `sell_price` int DEFAULT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `item_tag` varchar(64) DEFAULT NULL,
  `purchasable` tinyint NOT NULL DEFAULT '1',
  `deck_type` varchar(32) NOT NULL DEFAULT 'SHOP',
  `deck_copy_count` int NOT NULL DEFAULT '2',
  `attr_strength_delta` int NOT NULL DEFAULT '0',
  `attr_speed_delta` int NOT NULL DEFAULT '0',
  `attr_social_delta` int NOT NULL DEFAULT '0',
  `attr_charm_delta` int NOT NULL DEFAULT '0',
  `attr_magic_delta` int NOT NULL DEFAULT '0',
  `attr_mind_delta` int NOT NULL DEFAULT '0',
  `attribute_duration_type` varchar(32) DEFAULT NULL,
  `attribute_duration_value` int DEFAULT NULL,
  `special_effect_id` varchar(64) DEFAULT NULL,
  `effect_type` varchar(64) DEFAULT NULL,
  `effect_attribute` varchar(32) DEFAULT NULL,
  `effect_value` int DEFAULT NULL,
  `effect_config` text,
  `source_row` int DEFAULT NULL,
  `enabled` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_item_config_special_effect` (`special_effect_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `map_cell` (
  `id` bigint NOT NULL,
  `map_id` bigint NOT NULL,
  `cell_code` varchar(16) DEFAULT NULL,
  `cell_name` varchar(64) NOT NULL,
  `q` int DEFAULT NULL,
  `r` int DEFAULT NULL,
  `interaction_tags` varchar(255) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_map_cell_map_id` (`map_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `map_edge` (
  `id` bigint NOT NULL,
  `map_id` bigint NOT NULL,
  `from_cell_id` bigint NOT NULL,
  `to_cell_id` bigint NOT NULL,
  `edge_type` varchar(32) NOT NULL DEFAULT 'NORMAL',
  `passable` tinyint NOT NULL DEFAULT '1',
  `required_ability` varchar(64) DEFAULT NULL,
  `required_item_id` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_map_edge_cells` (`map_id`,`from_cell_id`,`to_cell_id`),
  KEY `idx_map_edge_from` (`map_id`,`from_cell_id`),
  KEY `idx_map_edge_to` (`map_id`,`to_cell_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `partner_attribute` (
  `partner_id` bigint NOT NULL,
  `attr_strength` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_speed` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_magic` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_charm` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_mind` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_social` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`partner_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='partner attribute configuration';

CREATE TABLE `partner_bond_trigger_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `effect_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `triggered_turn_seq` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_partner_bond_once` (`game_id`,`player_id`,`effect_id`),
  KEY `idx_partner_bond_player` (`game_id`,`player_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='one-shot partner bond trigger log';

CREATE TABLE `partner_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'partner config id',
  `partner_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'unique partner code',
  `partner_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'partner display name',
  `partner_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'NORMAL',
  `source_deck` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'NORMAL',
  `description` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'partner description',
  `sort_order` int NOT NULL DEFAULT '0',
  `attr_strength` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_speed` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_magic` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_charm` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_mind` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attr_social` varchar(16) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `recruit_condition` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `skill_one` text COLLATE utf8mb4_unicode_ci,
  `skill_two` text COLLATE utf8mb4_unicode_ci,
  `bond_skill` text COLLATE utf8mb4_unicode_ci,
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1 enabled, 0 disabled',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_partner_config_code` (`partner_code`)
) ENGINE=InnoDB AUTO_INCREMENT=6315 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='partner config';

CREATE TABLE `partner_recruit_condition` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `partner_id` bigint NOT NULL,
  `condition_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `cost_prestige` int DEFAULT NULL,
  `cost_coins` int DEFAULT NULL,
  `cost_social` int DEFAULT NULL,
  `required_item_id` bigint DEFAULT NULL,
  `required_item_category` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_item_quantity` int NOT NULL DEFAULT '1',
  `consume_item` tinyint NOT NULL DEFAULT '0',
  `attribute_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_attribute_value` int DEFAULT NULL,
  `history_event_type` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `target_cell_name_contains` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `target_cell_tag` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `check_attribute_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `check_difficulty` int DEFAULT NULL,
  `enabled` tinyint NOT NULL DEFAULT '1',
  `sort_order` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_partner_recruit_condition_partner` (`partner_id`,`enabled`,`sort_order`),
  KEY `idx_partner_recruit_condition_type` (`condition_type`)
) ENGINE=InnoDB AUTO_INCREMENT=20075 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='structured partner recruit conditions';

CREATE TABLE `partner_skill` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `partner_id` bigint NOT NULL,
  `skill_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `skill_slot` int NOT NULL DEFAULT '1',
  `skill_text` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `effect_id` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `effect_config` text COLLATE utf8mb4_unicode_ci,
  `trigger_timing` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `enabled` tinyint NOT NULL DEFAULT '1',
  `sort_order` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_partner_skill_partner` (`partner_id`,`enabled`,`sort_order`),
  KEY `idx_partner_skill_effect` (`effect_id`)
) ENGINE=InnoDB AUTO_INCREMENT=19966 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='partner skill and bond skill configuration';

CREATE TABLE `pending_game_check` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `player_quest_id` bigint NOT NULL,
  `quest_id` bigint NOT NULL,
  `quest_point_id` bigint NOT NULL,
  `quest_point_cell_id` bigint NOT NULL,
  `turn_seq` bigint NOT NULL,
  `state_version` bigint NOT NULL,
  `action_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `trigger_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `source_type` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `attribute_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `attribute_value` int DEFAULT NULL,
  `modifier` int DEFAULT NULL,
  `difficulty` int DEFAULT NULL,
  `dice_override` int DEFAULT NULL,
  `social_cost` int NOT NULL DEFAULT '0',
  `remaining_social` int NOT NULL DEFAULT '0',
  `attempt_no` int NOT NULL DEFAULT '1',
  `roll_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'INITIAL',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'WAITING_ROLL',
  `paid_reroll_requested` tinyint(1) NOT NULL DEFAULT '0',
  `continue_on_failure` tinyint(1) NOT NULL DEFAULT '0',
  `reward_choice` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attempt_history` text COLLATE utf8mb4_unicode_ci,
  `submitted_dice` int DEFAULT NULL,
  `effective_dice` int DEFAULT NULL,
  `final_value` int DEFAULT NULL,
  `success` tinyint(1) DEFAULT NULL,
  `fallback_used` tinyint(1) NOT NULL DEFAULT '0',
  `expires_at` datetime NOT NULL,
  `completed_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `active_player_id` bigint GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'WAITING_ROLL') then `player_id` else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pending_game_check_active_player` (`game_id`,`active_player_id`),
  KEY `idx_pending_game_check_expiry` (`status`,`expires_at`),
  KEY `idx_pending_game_check_player_quest` (`player_quest_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='玩家待提交骰点的判定';

CREATE TABLE `pending_turn_start_effect` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `turn_seq` bigint NOT NULL,
  `source_player_item_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `item_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `effect_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `result_message` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pending_turn_start_source` (`game_id`,`player_id`,`turn_seq`,`source_player_item_id`,`effect_id`),
  KEY `idx_pending_turn_start_active` (`game_id`,`player_id`,`turn_seq`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='optional turn start item effects waiting for player decision';

CREATE TABLE `player_effect_state` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `source_player_id` bigint DEFAULT NULL,
  `target_player_id` bigint NOT NULL,
  `source_item_id` bigint DEFAULT NULL,
  `special_effect_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `start_round` int NOT NULL,
  `start_turn_seq` bigint NOT NULL,
  `expire_round` int DEFAULT NULL,
  `expire_turn_seq` bigint DEFAULT NULL,
  `remaining_trigger_count` int DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_player_effect_target_status` (`game_id`,`target_player_id`,`status`),
  KEY `idx_player_effect_expire_round` (`game_id`,`expire_round`,`status`),
  KEY `idx_player_effect_expire_turn` (`game_id`,`expire_turn_seq`,`status`),
  KEY `idx_player_effect_special` (`special_effect_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime player effects with turn/round expiration';

CREATE TABLE `player_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `item_card_id` bigint DEFAULT NULL,
  `location` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `source_tag` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_player_item_game_player` (`game_id`,`player_id`),
  KEY `idx_player_item_item_id` (`item_id`),
  KEY `idx_player_item_card` (`item_card_id`),
  KEY `idx_player_item_source_tag` (`game_id`,`player_id`,`source_tag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='玩家道具库存';

CREATE TABLE `player_item_discard_turn` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `round_no` int NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_item_discard_turn` (`game_id`,`player_id`,`round_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='one voluntary item discard per player turn';

CREATE TABLE `player_partner` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'player partner id',
  `game_id` bigint NOT NULL COMMENT 'game session id',
  `player_id` bigint NOT NULL COMMENT 'game player id',
  `partner_id` bigint NOT NULL COMMENT 'partner config id',
  `partner_card_id` bigint DEFAULT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, LOST',
  `effective_turn_seq` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_partner_once` (`game_id`,`player_id`,`partner_id`),
  KEY `idx_player_partner_player` (`game_id`,`player_id`),
  KEY `fk_player_partner_player` (`player_id`),
  KEY `fk_player_partner_config` (`partner_id`),
  KEY `idx_player_partner_effective_turn` (`game_id`,`player_id`,`status`,`effective_turn_seq`),
  KEY `idx_player_partner_card` (`partner_card_id`),
  CONSTRAINT `fk_player_partner_config` FOREIGN KEY (`partner_id`) REFERENCES `partner_config` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_player_partner_game` FOREIGN KEY (`game_id`) REFERENCES `game_session` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_player_partner_player` FOREIGN KEY (`player_id`) REFERENCES `game_player` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='player recruited partners';

CREATE TABLE `player_partner_offer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'OPEN',
  `check_log_id` bigint DEFAULT NULL,
  `check_result` int DEFAULT NULL,
  `offered_count` int NOT NULL DEFAULT '0',
  `created_round` int NOT NULL,
  `created_turn_seq` bigint NOT NULL,
  `resolved_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_partner_offer_player_status` (`game_id`,`player_id`,`status`),
  KEY `idx_partner_offer_turn` (`game_id`,`created_turn_seq`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='temporary partner recruit offers';

CREATE TABLE `player_quest` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `quest_id` bigint NOT NULL,
  `progress` int NOT NULL DEFAULT '0',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `accepted_round` int DEFAULT NULL,
  `accepted_turn_seq` bigint DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_quest` (`game_id`,`player_id`,`quest_id`),
  KEY `idx_player_quest_game_player` (`game_id`,`player_id`),
  KEY `idx_player_quest_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='玩家任务进度';

CREATE TABLE `player_quest_check_progress` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_quest_id` bigint NOT NULL,
  `attribute_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `success` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_quest_attribute` (`player_quest_id`,`attribute_type`),
  KEY `idx_player_quest_check_game` (`game_id`),
  CONSTRAINT `fk_player_quest_check_progress_player_quest` FOREIGN KEY (`player_quest_id`) REFERENCES `player_quest` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='runtime successful quest check attributes';

CREATE TABLE `player_quest_offer` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `slot_no` int NOT NULL,
  `quest_id` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_quest_offer_slot` (`game_id`,`player_id`,`slot_no`),
  UNIQUE KEY `uk_player_quest_offer_quest` (`game_id`,`player_id`,`quest_id`),
  KEY `idx_player_quest_offer_game_player` (`game_id`,`player_id`)
) ENGINE=InnoDB AUTO_INCREMENT=12 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='player quest offers at start cell';

CREATE TABLE `player_reserved_shop_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `item_card_id` bigint DEFAULT NULL,
  `source_shelf_slot_id` bigint DEFAULT NULL,
  `buy_price` int NOT NULL DEFAULT '0',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_player_reserved_shop_item_active` (`game_id`,`player_id`,`status`),
  KEY `idx_player_reserved_shop_item_card` (`item_card_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='private shop items reserved by effects';

CREATE TABLE `player_shop_refresh_credit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `credits` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_player_shop_refresh_credit` (`game_id`,`player_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='free shop refresh credits from items';

CREATE TABLE `quest_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `quest_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `quest_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `background` text COLLATE utf8mb4_unicode_ci,
  `description` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `reward_text` text COLLATE utf8mb4_unicode_ci,
  `location_text` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `difficulty_level` int DEFAULT NULL,
  `check_attribute_types` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `trigger_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `quest_pool_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PUBLIC',
  `target_count` int NOT NULL,
  `progress_mode` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SUCCESS_COUNT',
  `reward_coins` int NOT NULL DEFAULT '0',
  `reward_prestige` int NOT NULL DEFAULT '0',
  `reward_item_count` int NOT NULL DEFAULT '0',
  `reward_special_effect_id` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `reward_margin_base` int DEFAULT NULL,
  `reward_coin_per_margin` int NOT NULL DEFAULT '0',
  `reward_prestige_per_margin` int NOT NULL DEFAULT '0',
  `reward_margin_cap` int DEFAULT NULL,
  `reward_coin_per_successful_check` int NOT NULL DEFAULT '0',
  `reward_prestige_per_successful_check` int NOT NULL DEFAULT '0',
  `reward_failure_coins` int NOT NULL DEFAULT '0',
  `reward_failure_prestige` int NOT NULL DEFAULT '0',
  `reward_failure_item_count` int NOT NULL DEFAULT '0',
  `required_success_attributes` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_check_final_value` int DEFAULT NULL,
  `required_attribute_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_attribute_value` int DEFAULT NULL,
  `required_cell_id` bigint DEFAULT NULL,
  `required_cell_tag` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_history_cell_tag` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_quest_point_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_item_id` bigint DEFAULT NULL,
  `required_item_category` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_coin_cost` int NOT NULL DEFAULT '0',
  `required_social_cost` int NOT NULL DEFAULT '0',
  `required_prestige_cost` int NOT NULL DEFAULT '0',
  `required_partner_mode` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `required_player_relation` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `require_full_social` tinyint NOT NULL DEFAULT '0',
  `required_min_turns_after_accept` int NOT NULL DEFAULT '0',
  `required_max_turns_after_accept` int NOT NULL DEFAULT '0',
  `failure_skip_turns` int NOT NULL DEFAULT '0',
  `target_count_discount_attribute_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `target_count_discount_below_value` int DEFAULT NULL,
  `target_count_discount_value` int DEFAULT NULL,
  `on_accept_special_effect_id` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `implementation_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'TODO',
  `implementation_note` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_row` int DEFAULT NULL,
  `enabled` tinyint NOT NULL DEFAULT '1',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `quest_code` (`quest_code`),
  KEY `idx_quest_trigger` (`trigger_type`,`enabled`)
) ENGINE=InnoDB AUTO_INCREMENT=12032 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='任务配置';

CREATE TABLE `quest_point_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'quest point id',
  `map_id` bigint NOT NULL COMMENT 'map id, same as map_cell.map_id',
  `cell_id` bigint DEFAULT NULL,
  `required_cell_tag` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `point_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'unique quest point code',
  `point_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'quest point display name',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '1 enabled, 0 disabled',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_quest_point_code` (`point_code`),
  UNIQUE KEY `uk_quest_point_cell` (`map_id`,`cell_id`),
  KEY `idx_quest_point_cell_enabled` (`map_id`,`cell_id`,`enabled`),
  KEY `fk_quest_point_cell` (`cell_id`),
  CONSTRAINT `fk_quest_point_cell` FOREIGN KEY (`cell_id`) REFERENCES `map_cell` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=3713 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='quest point config';

CREATE TABLE `room` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `room_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '房间名称',
  `owner_user_id` bigint NOT NULL COMMENT '房主用户 ID',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'WAITING' COMMENT '房间状态：WAITING、IN_GAME、FINISHED、CLOSED',
  `max_players` int NOT NULL DEFAULT '4' COMMENT '最大玩家数，允许 2-6',
  `current_game_id` bigint DEFAULT NULL COMMENT '当前对局 ID，游戏开始后才有',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_room_owner_user_id` (`owner_user_id`),
  KEY `idx_room_status` (`status`),
  CONSTRAINT `fk_room_owner_user` FOREIGN KEY (`owner_user_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='房间表';

CREATE TABLE `room_member` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `room_id` bigint NOT NULL COMMENT '房间 ID',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `seat_no` int NOT NULL COMMENT '座位号',
  `member_role` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MEMBER' COMMENT '成员角色：OWNER、MEMBER',
  `ready_status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'NOT_READY' COMMENT '准备状态：READY、NOT_READY',
  `selected_character_id` bigint DEFAULT NULL COMMENT '选择的初始角色 ID，准备后写入',
  `joined_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
  `left_at` datetime DEFAULT NULL COMMENT '离开时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_room_member_user` (`room_id`,`user_id`),
  UNIQUE KEY `uk_room_member_seat` (`room_id`,`seat_no`),
  KEY `idx_room_member_room_id` (`room_id`),
  KEY `idx_room_member_user_id` (`user_id`),
  KEY `idx_room_member_selected_character_id` (`selected_character_id`),
  CONSTRAINT `fk_room_member_room` FOREIGN KEY (`room_id`) REFERENCES `room` (`id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_room_member_selected_character` FOREIGN KEY (`selected_character_id`) REFERENCES `character_config` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_room_member_user` FOREIGN KEY (`user_id`) REFERENCES `app_user` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='房间成员表';

CREATE TABLE `shop_shelf` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `cell_id` bigint NOT NULL,
  `slot_no` int NOT NULL,
  `item_id` bigint NOT NULL,
  `item_card_id` bigint DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_shop_shelf_slot` (`game_id`,`cell_id`,`slot_no`),
  KEY `idx_shop_shelf_game_cell` (`game_id`,`cell_id`),
  KEY `idx_shop_shelf_item_card` (`item_card_id`)
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `steal_attempt_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  `target_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_id` bigint NOT NULL,
  `target_player_id` bigint DEFAULT NULL,
  `reward_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `result_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `round_no` int NOT NULL,
  `turn_seq` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_steal_attempt_target` (`game_id`,`player_id`,`target_type`,`target_id`,`turn_seq`),
  KEY `idx_steal_attempt_partner` (`game_id`,`player_id`,`reward_type`,`result_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='steal attempts for cooldown and once-per-game rewards';

CREATE TABLE `work_config` (
  `id` bigint NOT NULL,
  `cell_id` bigint DEFAULT NULL,
  `required_cell_tag` varchar(64) DEFAULT NULL,
  `attribute_type` varchar(32) NOT NULL,
  `difficulty` int NOT NULL,
  `social_cost` int NOT NULL,
  `reward_coins` int NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_work_config_cell_id` (`cell_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
