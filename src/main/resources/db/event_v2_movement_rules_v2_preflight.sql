-- 铁路及森林方向骰只读预检：不迁移、不更新地图、不重建任何旧局。
SELECT DATABASE() AS database_name, @@port AS mysql_port, @@datadir AS mysql_datadir,
       @@foreign_key_checks AS foreign_key_checks;

SELECT table_name, engine FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN
('pending_game_check','game_session','game_engine_state','game_player_runtime',
 'game_request_dedup','game_event_log','game_runtime_effect','map_cell','map_edge');

-- attribute_type 为可容纳 DIRECTION 的字符串；方向骰另外三列必须允许 NULL。
SELECT column_name,column_type,is_nullable,character_maximum_length
FROM information_schema.columns WHERE table_schema=DATABASE()
AND table_name='pending_game_check' AND column_name IN
('attribute_type','attribute_value','modifier','difficulty','business_type','business_source_id',
 'preparation_json','personal_turn_no','authorization_round','free_reroll_used','paid_reroll_used',
 'dice_override','expires_at','effective_dice','final_value','success','settlement_operation_id');

SELECT table_name,index_name,non_unique,seq_in_index,column_name
FROM information_schema.statistics WHERE table_schema=DATABASE()
AND table_name IN ('pending_game_check','game_request_dedup')
ORDER BY table_name,index_name,seq_in_index;

SELECT batch_id,COUNT(*) AS games FROM game_engine_state GROUP BY batch_id;
SELECT map_id,COUNT(*) AS stations FROM map_cell
WHERE FIND_IN_SET('STATION',interaction_tags)>0 GROUP BY map_id;
SELECT map_id,COUNT(*) AS railway_edges FROM map_edge
WHERE edge_type='STATION_ROUTE' GROUP BY map_id;
SELECT map_id,cell_code,q,r,interaction_tags FROM map_cell
WHERE cell_code IN ('B16','B19','B22') ORDER BY map_id,cell_code;

-- 重复端点、悬空或跨图铁路须先人工审核，禁止修改配置绕过。
SELECT map_id,LEAST(from_cell_id,to_cell_id) AS first_cell,
GREATEST(from_cell_id,to_cell_id) AS second_cell,COUNT(*) AS duplicates
FROM map_edge GROUP BY map_id,LEAST(from_cell_id,to_cell_id),GREATEST(from_cell_id,to_cell_id)
HAVING COUNT(*)>1;
SELECT e.id,e.map_id,e.from_cell_id,e.to_cell_id FROM map_edge e
LEFT JOIN map_cell a ON a.id=e.from_cell_id LEFT JOIN map_cell b ON b.id=e.to_cell_id
WHERE e.edge_type='STATION_ROUTE' AND
(a.id IS NULL OR b.id IS NULL OR a.map_id<>e.map_id OR b.map_id<>e.map_id
 OR e.from_cell_id=e.to_cell_id OR FIND_IN_SET('STATION',a.interaction_tags)=0
 OR FIND_IN_SET('STATION',b.interaction_tags)=0);

-- 若回退旧程序，必须先处理这些新业务待骰；不能交给旧损坏扫描误取消。
SELECT game_id,status,COUNT(*) AS direction_checks FROM pending_game_check
WHERE business_type='FOREST_MOVE' GROUP BY game_id,status;
