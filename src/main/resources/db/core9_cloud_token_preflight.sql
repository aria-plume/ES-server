-- 只读前置核对；本批复用现有表，无DDL/配置更新/旧局补牌。
SELECT id,item_name,item_type,deck_type,buy_price,sell_price,deck_copy_count,
       special_effect_id,enabled,purchasable,description
FROM item_config WHERE id IN(1024,1029) ORDER BY id;
-- 应有两张模板：CONSUMABLE/SHOP、价格2/1、数量2、零六维、无持续时间。
SELECT COUNT(*) AS expected_two_templates,
       SUM(CASE WHEN item_type='CONSUMABLE' AND deck_type='SHOP' AND buy_price=2 AND sell_price=1
                     AND deck_copy_count=2 AND enabled=1 AND purchasable=1
                     AND attr_strength_delta=0 AND attr_speed_delta=0 AND attr_social_delta=0
                     AND attr_charm_delta=0 AND attr_magic_delta=0 AND attr_mind_delta=0
                     AND attribute_duration_type IS NULL AND attribute_duration_value IS NULL
                     AND effect_type IS NULL AND effect_attribute IS NULL AND effect_value IS NULL AND effect_config IS NULL
                     AND ((id=1024 AND special_effect_id='THUNDERCLOUD_PLACE_CHECK_DIFFICULTY_MARKER')
                       OR (id=1029 AND special_effect_id='TOKEN_HOLD_REJECTED_PARTNER')) THEN 1 ELSE 0 END) AS expected_two_rules
FROM item_config WHERE id IN(1024,1029);
SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE
FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND
 ((TABLE_NAME='game_map_effect_state' AND COLUMN_NAME IN('game_id','source_item_id','target_cell_id','special_effect_id','status','difficulty_modifier'))
  OR (TABLE_NAME='game_partner_card' AND COLUMN_NAME IN('card_status','owner_player_id','deck_position'))
  OR (TABLE_NAME='game_runtime_effect' AND COLUMN_NAME IN('source_key','source_code','payload_json','status'))
  OR (TABLE_NAME='game_pending_reward' AND COLUMN_NAME IN('kind','source_type','candidates_json','queue_seq','status'))
  OR (TABLE_NAME='game_event_log' AND COLUMN_NAME IN('operation_id','target_type','target_id','object_type','object_id','metadata')))
ORDER BY TABLE_NAME,ORDINAL_POSITION;
