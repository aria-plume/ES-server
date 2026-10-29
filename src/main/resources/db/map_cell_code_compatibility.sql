-- 为已导入正式地图但缺少 cell_code 的环境补齐展示编号。
-- 本脚本不删除、不重建地图数据，只填充当前正式地图约定的 100001-100139 编号。
SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS ensure_map_cell_code;
DELIMITER $$
CREATE PROCEDURE ensure_map_cell_code()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'map_cell'
          AND COLUMN_NAME = 'cell_code'
    ) THEN
        ALTER TABLE map_cell
            ADD COLUMN cell_code VARCHAR(16) NULL AFTER map_id;
    END IF;
END$$
DELIMITER ;

CALL ensure_map_cell_code();
DROP PROCEDURE ensure_map_cell_code;

UPDATE map_cell
SET cell_code = CASE
    WHEN id BETWEEN 100001 AND 100019 THEN CONCAT('A', id - 100000)
    WHEN id BETWEEN 100020 AND 100052 THEN CONCAT('B', id - 100019)
    WHEN id BETWEEN 100054 AND 100066 THEN CONCAT('C', id - 100053)
    WHEN id BETWEEN 100067 AND 100072 THEN CONCAT('D', id - 100066)
    WHEN id BETWEEN 100073 AND 100082 THEN CONCAT('E', id - 100072)
    WHEN id BETWEEN 100083 AND 100092 THEN CONCAT('F', id - 100082)
    WHEN id BETWEEN 100093 AND 100098 THEN CONCAT('G', id - 100092)
    WHEN id BETWEEN 100099 AND 100106 THEN CONCAT('H', id - 100098)
    WHEN id BETWEEN 100107 AND 100113 THEN CONCAT('I', id - 100106)
    WHEN id BETWEEN 100114 AND 100119 THEN CONCAT('J', id - 100113)
    WHEN id BETWEEN 100120 AND 100129 THEN CONCAT('K', id - 100119)
    WHEN id BETWEEN 100130 AND 100139 THEN CONCAT('L', id - 100129)
    ELSE cell_code
END
WHERE map_id = 1
  AND cell_code IS NULL;

SELECT COUNT(*) AS map_cell_count,
       SUM(cell_code IS NULL) AS missing_cell_code_count
FROM map_cell
WHERE map_id = 1;
