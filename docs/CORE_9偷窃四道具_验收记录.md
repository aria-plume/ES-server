# CORE_9 偷窃四道具验收记录

2026-12-14。本地后端及新增最小专项完成，尚未部署，Godot未适配。项目根目录AGENTS.md不存在，遵守用户给定UTF-8与中文注释规范。保留原工作区；D:\ES不是Git工作树，未提交或推送。

## 修改与唯一入口

- EngineAdmission、EngineTheftItemRules、GameResourceCopies：四卡精确准入/模板校验，新局28种56张；未改正式种子、价格、数量、地图、旧局副本或manifest。
- EngineItemRules、EngineItemActions：常规装备及生命周期；面具不能作为普通USE_ITEM使用。
- EngineOpponentTargets、EngineApplePie、EnginePaperPen、EngineRewards：统一蝴蝶结目标保护，读写同源，原范围目标保留灰态；通用强制目标执行亦校验。
- EngineEquipmentEligibility、EngineAttributes、EngineTheftEquipment：实例级判定计算排除；机器依赖重算，伙伴不离队、实际容量与资源不改。
- EngineChecks、EngineTheft、EngineRerolls：护身符攻击方modifier冻结；双方禁用实例快照及恢复、既有甜贝儿来源检查；重投不叠加，角色改点仍走原链。
- EngineTheftPenalty、EngineTheft、EngineRewards：失败统一资格，原FIFO的THEFT_PENALTY选择；唯一面具实卡弃置入口为原EngineItemActions.change；唯一处罚决定事实/公开事件为EngineTheftPenalty.finish。
- EngineGameFacade、EngineQueries：选择期间只放行本人原队首解决，普通行动、整理及END拒绝；回执与恢复展示三种处罚状态。
- EngineMaintenance：对局锁内按持久化30秒先处理免罚待办，原离线宽限不能提前消费；处罚仍调用原EnginePhases.end，不另造回合流程。
- 新增Core9TheftItemsTest及只读core9_theft_items_preflight.sql；Core9NextItemsIntegrationTest/Core9ThreeItemsIntegrationTest仅同步本次明确变化的24→28种、48→56张总数断言，其他断言及现有SQL不改。

## 实际验证

仅一套Primary隔离H2内存数据库，显式拒绝ES_ENGINE_V2_MYSQL_URL并检查实际JDBC身份。没有连接默认application数据源。日志中的profile名称mysql不是MySQL执行证据。

在独立`target/core9-theft-items-20261214/work`执行：

```powershell
mvn -o '-Dfile.encoding=UTF-8' '-Dtest=Core9TheftItemsTest' test
```

终版日志：[accepted-focused.log](/D:/ES/target/core9-theft-items-20261214/accepted-focused.log)。主源码/测试编译及**9项专项通过，0失败、0错误、0跳过**；多次开发迭代执行的是同一组9项，不能相加为额外测试或称全量通过。最终源码/证据摘要见[清单](/D:/ES/target/core9-theft-items-20261214/source-and-evidence.json)。

开发中`acceptance-final.log`记录过新增“ARRIVE_CELL必须为0”断言失败：建局本身已有两条真实到达事实。已改为对比处罚前后的计数不增加，并继续断言原地、skip_turns不变及END仅一次，不删除断言、不改业务迁就测试。此前运行日志保留，不冒充终版。

实际断言：

1. 新局28种56张、公共货架至多3；双护身符心灵-2、攻击modifier+4，耳机不翻倍负数；重投后modifier仍4，骰面保持真实点。
2. 蝴蝶结阈值、本人自用不拦、目标灰态；偷窃先保护再禁用、苹果派/纸笔绕过提交被拒，版本/资源/持有/公共记录不变。
3. 双碎片禁用按类型+实例，重复实例在扣费前拒绝；禁唯一机器后手牌属性重算，防守护身符modifier仍0；同请求重放、双方最终确认与真实装备恢复。
4. 另有机器保留手牌效果；伙伴仍真实持有，禁用不冒充离队；有伙伴时失效机器不列禁用候选。
5. 面具失败待办、读取恢复不续期、禁止提前END；同一选择并发重放只弃指定一张，免罚后仍MIDDLE、没有TURN_ENDED，内部发布去重标记不公开。
6. 双人由防守方最后确认时，仍只向攻击方询问；主动拒绝不消耗面具、原地且正常END一次，无ARRIVE_CELL/未来skip_turns。
7. 离线超过原10秒宽限但未到面具期限仍等待；隔离夹具将持久化期限置过去后维护处罚，不消耗面具，重复维护不再次END/改版本。未修改机器系统时间。
8. 无面具时系统代结算使用正常失败处罚，保持原地并走正常END。
9. 在隔离数据库加真实CHECK约束故障，面具消费后的公共记录失败时，实卡/队首/协调状态/资源/版本/幂等整体回滚；解除约束后原请求可重试。

服务级完整样例见[索引](CORE_9偷窃四道具_隔离样例.md)，不是HTTP原包。固定随机源仅确定测试点数，没有mock事务、持久化或故障回滚。

## 迁移与验证边界

无新增结构或配置增量。现有模板已含四卡及正确值；只交付[只读前置核对](/D:/ES/src/main/resources/db/core9_theft_items_preflight.sql)，本轮未在MySQL执行该文件。使用原pending_game_check.preparation_json、game_theft.result_json、game_pending_reward的现有字符串类型/JSON及唯一活动约束，不需改变生成列。新待办仍使用REWARD_PENDING协调状态，不新增表、字段或独立队列。

未执行：全量回归、MySQL/InnoDB、真实HTTP、Godot、实际进程重启、长局/全角色属性组合、与所有历史技能的并发排列、旧包升级或发布。上述两处总数断言只编译，未执行它们的专项；新增同样卡池总数由本轮9项中的首项执行核验。另只读发现Core9EightItemsIntegrationTest仍有更早的21种/42张及后续卡未开放历史断言，本轮未顺带修正或执行，不宣称现存全量无失败。读取持久化恢复和最小同单并发已测，不冒称完成真实重启/公网验收。旧未开放玩法及卡池保持关闭；不在本批修其他遗留问题。

未操作服务器/运行库或真实账号/对局，未清理数据、回填、部署、推送或打发布包。配置SQL只读，不通知运维执行。

需要用户决策的点：本轮未发现。原地关押与四卡规则均按本次明确授权实现；完成后停止扩展。
