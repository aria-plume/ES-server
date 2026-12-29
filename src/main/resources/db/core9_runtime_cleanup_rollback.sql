-- 仅同一连接、尚未提交时有效；没有数据库备份，提交后不能恢复已删除数据。
ROLLBACK;
SELECT RELEASE_LOCK(CONCAT('core9_cleanup_',LEFT(SHA2(DATABASE(),256),40))) AS operator_lock_released;
SELECT '未提交事务已回滚；已提交的清除不能用本文件恢复' AS rollback_boundary;
