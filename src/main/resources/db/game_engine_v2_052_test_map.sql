-- 052隔离验收地图增量：只为独立测试地图补充水晶集市，不修改正式地图。
-- 与基础测试地图一起人工导入；已有对局的地图副本不变。
UPDATE map_cell SET cell_name='水晶集市',interaction_tags='SHOP,CRYSTAL_MARKET'
WHERE map_id=900001 AND cell_code='V22';
