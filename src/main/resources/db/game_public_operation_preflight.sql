-- 只读：先核验实际库名、CORE_9累计结构及备份，再由运维决定执行增量。
SELECT DATABASE(),@@version,@@default_storage_engine;
SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE()
 AND table_name IN ('game_session','game_player','game_engine_state','pending_game_check','game_pending_reward','game_public_operation','game_public_state');
SELECT column_name,column_type FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='game_public_operation';
SELECT column_name,column_type,is_nullable,column_default FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='game_session' AND column_name='public_operation_seq';
SELECT index_name,non_unique,seq_in_index,column_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='game_public_operation' ORDER BY index_name,seq_in_index;
SELECT constraint_name,column_name,referenced_table_name,referenced_column_name FROM information_schema.key_column_usage WHERE table_schema=DATABASE() AND table_name='game_public_operation' ORDER BY constraint_name,ordinal_position;
-- 本批尚未部署：三项应全部不存在才可首次安装；任意部分存在先停止核对，禁止盲目重跑。
-- 旧草案含 view_after_json 或缺少 game_public_state 时不是本版结构，不得当成安装成功。
SELECT table_name,column_name,column_type FROM information_schema.columns WHERE table_schema=DATABASE()
 AND table_name IN('game_public_operation','game_public_state') ORDER BY table_name,ordinal_position;
