-- 仅追加独立验收地图，不更新正式地图；新格与方糖屋、宴会厅相邻。
INSERT INTO map_cell(id,map_id,cell_code,cell_name,q,r,interaction_tags) VALUES
(90000120,900001,'V220','中心城火车站',2,-1,'STATION,CANTERLOT_TRAIN_STATION');
INSERT INTO map_edge(id,map_id,from_cell_id,to_cell_id,edge_type,passable,required_ability) VALUES
(90000142,900001,90000107,90000120,'NORMAL',1,NULL),
(90000143,900001,90000108,90000120,'NORMAL',1,NULL);
