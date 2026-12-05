# EVENT_V2 旧局伙伴待生效记录：发布前方案

本说明仅为待确认的发布方案，本批未连接运行库，不执行盘点、修复或状态补写。无新增表、字段、索引或迁移脚本。

## 用户确认后再执行

1. 发布窗口停写并备份。只读盘点 EVENT_V2 对局的 `PENDING_ACTIVE`，核对所属玩家、对局状态、个人回合、阶段、游标和原 `game_partner_activation`。
2. 正常记录不批量转为 ACTIVE。尚未收尾的对局由新版在持有对局锁的正常 END 收尾处理；旧记录即使已到原生效回合，只要状态未切换，就不贡献六维或技能。
3. 旧 END 已停在交接游标时，保持游标：旧批次为 4，支持完整停留的批次为 5。全员离线时不主动推进；恢复连接后，先经 END 的 `PARTNER_ACTIVATION` 去重记录收尾，再交接。等待其他 END 待办的旧局仍先处理队首。
4. 已结束对局（含历史胜利、房主中止和直接胜利）不回填，不改排名、历史事件或原 requestId 回执。对局外玩家和非 EVENT_V2 不归本方案处置。
5. 如果运行中记录缺少/错绑激活依据，或生效回合异常超前，先暂停发布并逐局核实来源。禁止凭空补写时间或执行全量 UPDATE。对于正在游玩的旧局，已冻结奖励、已准备判定等历史快照不重新计算。

只读盘点示例（仅用户确认发布方案后执行）：

```sql
SELECT s.id AS game_id, s.status AS game_status,
       e.batch_id, e.phase, e.phase_cursor, e.paused_reason, e.current_player_id,
       p.id AS player_partner_id, p.player_id, p.partner_id,
       r.personal_turn_no, a.effective_personal_turn,
       a.game_id AS activation_game_id, a.player_id AS activation_player_id
FROM player_partner p
JOIN game_engine_state e ON e.game_id=p.game_id AND e.engine_version='EVENT_V2'
JOIN game_session s ON s.id=p.game_id
LEFT JOIN game_player_runtime r ON r.game_id=p.game_id AND r.player_id=p.player_id
LEFT JOIN game_partner_activation a ON a.player_partner_id=p.id
WHERE p.status='PENDING_ACTIVE'
ORDER BY p.game_id,p.player_id,p.id;
```

期望：激活所属对局及玩家匹配，个人回合存在，生效回合不大于当前个人回合加 1。异常仅登记，不由本批写库处置。

## 回退边界

没有 DDL 需要回退。新版写入的 ACTIVE、END 执行记录和激活事件都是真实历史；不建议把已产生这些事实的对局直接切回旧 START 规则。若需撤回，先停写，优先前向修正或按确认窗口恢复一致的程序与备份；不要通过删除审计事件、重置游标或把 ACTIVE 批量改回待生效来回退。
