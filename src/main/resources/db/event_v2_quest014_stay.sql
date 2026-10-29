-- 停写备份并完成只读前检后人工执行；不重建对局，不回填旧局，不在启动时执行。
ALTER TABLE game_quest_runtime ADD stay_state_json JSON NULL;
