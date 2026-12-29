-- 仅独立验收图900001：现有可达小马谷商店作为第二访问入口，不覆盖正式图。
UPDATE map_cell SET interaction_tags='SHOP,PONYVILLE_SHOP' WHERE map_id=900001 AND cell_code='V214';
