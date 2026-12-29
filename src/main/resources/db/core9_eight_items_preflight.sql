-- 本批只读配置核对，不安装结构、不修改模板、不为已有对局补卡。
SET NAMES utf8mb4;
SELECT DATABASE() AS target_database,@@port AS port,VERSION() AS mysql_version;
SELECT id,item_name,item_type,item_category,buy_price,sell_price,deck_copy_count,purchasable,deck_type,enabled,
 attr_strength_delta,attr_speed_delta,attr_social_delta,attr_charm_delta,attr_magic_delta,attr_mind_delta,
 attribute_duration_type,attribute_duration_value,special_effect_id,item_tag
FROM item_config WHERE id IN(1003,1004,1005,1008,1009,1013,1014,1016,1017,1018,1020,1023,1027) ORDER BY id;
SELECT COUNT(*) AS expected_13_templates,SUM(deck_copy_count) AS expected_26_cards
FROM item_config WHERE id IN(1003,1004,1005,1008,1009,1013,1014,1016,1017,1018,1020,1023,1027)
 AND enabled=1 AND purchasable=1 AND deck_type='SHOP';
SELECT p.partner_code,r.condition_type,r.required_item_id,r.required_item_category,r.consume_item
FROM partner_recruit_condition r JOIN partner_config p ON p.id=r.partner_id
WHERE p.partner_code IN('LYRA','SCOOTALOO','SWEETIE_BELLE') ORDER BY p.partner_code,r.id;
