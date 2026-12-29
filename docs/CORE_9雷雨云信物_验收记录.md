# CORE_9 雷雨云、信物最小验收

2026-12-15，本地完成，尚未部署，未改Godot/客户端项目。根AGENTS.md不存在，遵守用户给定UTF-8及中文注释。工作区保留其他改动；未提交或推送。

## 修改位置

- EngineAdmission、GameResourceCopies、EngineCloudTokenRules：只开放1024/1029，新局30种60张，普通货架3格；精确数值校验与本局核定文案，保留原描述。公共模板/价格/数量/地图/卡图未改，旧局不补牌或回填。
- EngineItemUseEligibility、EngineGameFacade、EngineQueries、PlayerItemVO、EngineItemActions：逐真实实例资格及USE/PLAY同源读写/汇总，只有信物可回合外；装备/整理/别名及原费用限制保持，通用动作不再先一刀切拒绝信物。
- EngineThunderclouds：原地图效果表+运行效果保存本局范围/真实来源；动态当前位置投影、固定难度增量、有效骰面最终解除。
- EngineChecks、EngineCheckContext、EngineTheft、EngineItemChoices：预览/准备/上下文及冻结难度统一，普通/森林/故事书/招募/偷窃确认链使用正确骰面；不把方向值或机遇总数当骰面，不给无固定难度业务加难度。
- EnginePartnerToken、EngineRewards、EngineMaintenance：精确最近批次证据、独占30秒待办、只扣指定卡、回合外解决/放弃/超时不END，实际预留持久化。
- EngineCardLifecycle、EngineBusinessChecks：DECK→RESERVED及余牌完整洗牌、正常抽取后一次追加预留，修正空牌提前返回，保留普通费用、天琴实效、少抽和只选一位。PublicOperationProjector只补原已公开候选的来源/预留身份，不新建广播流程。
- 新增Core9CloudTokenTest、只读core9_cloud_token_preflight.sql。三个既有道具专项仅同步28→30/56→60的本批总数断言，未删断言、增跳过或更改原业务断言；未执行这三个旧专项。

## 本轮实际执行

复用一套明确Primary隔离H2内存库，拒绝ES_ENGINE_V2_MYSQL_URL并核对JDBC身份；没有连接默认application数据源。日志中的mysql是profile名称，不是MySQL验证。

在`target/core9-cloud-token-20261215/work`运行：

```powershell
mvn -o '-Dfile.encoding=UTF-8' '-Dtest=Core9CloudTokenTest' test
```

终版[accepted-final.log](/D:/ES/target/core9-cloud-token-20261215/accepted-final.log)：**7项，0失败、0错误、0跳过，BUILD SUCCESS**，主/测试源码编译通过。不同迭代不能相加或当全量通过；[源码与证据清单](/D:/ES/target/core9-cloud-token-20261215/source-and-evidence.json)核对最终受测副本。

实际覆盖：

1. 30种/60张严格名单及关闭卡保护；本人真实手牌资格、普通卡/装备PLAY不能回合外绕过，信物无候选不耗卡，非法云中心拒绝，查询/拒绝状态不变。
2. 两片重叠云包含本人和其他玩家，位置进出动态变化不删标记；眼镜叠加，预览/准备/结算难度一致，最终1点解除全部，未确认GET无副作用。
3. 森林机遇使方向采用值达到6但真实骰面2不清云；红方当前改6解除出发范围，其他云保留；无固定难度玩家对抗不加难度，单方锁定1不提前清云，双方确认后按已锁定1解除覆盖云。损坏判定取消保持云不变。
4. 整批放弃全部未选、成功领取排除所选；只看最新批次、真实DECK/归还事实。其他来源由查询明确限定PARTNER_RECRUIT，未另建其他来源专项。
5. 信物回合外PLAY/USE、原请求重放、全局独占、读不续时、禁止END/再使用；主动放弃和离线超过10秒仍等待，持久化期限到期自动放弃不退卡、不改变原行动者或其回合；重复维护不误END。
6. 同人两张信物预留不同实卡，RESERVED不在牌堆；其他卡合法持有导致普通可抽为0，仍一次追加两张预留，随后原招募整批放弃都归还DECK，预留机会不恢复。
7. 隔离数据库真实CHECK约束故障，预留/洗牌/运行记录/待办/版本/事件/幂等整体回滚；解除故障后同原请求并发只预留一次。

固定随机源仅用于可复现点数，未mock事务、实卡、牌堆或故障回滚。[五份完整服务对象](CORE_9雷雨云信物_隔离样例.md)明确非HTTP，未伪造统一包装。

开发日志保留：focused-1为新增夹具一次更新两名玩家触发原“影响行数必须1”保护，已逐人更新；focused-2为测试误写打工基础难度7（实际该点为8），已按原配置核定期望。没有放宽原写入保护或改业务数值。后续终版7项通过，不使用旧日志冒充当前验证。

## 数据库与未验证范围

无新增表/字段或公共配置差量，不需要本批迁移。使用既有game_map_effect_state、game_runtime_effect JSON、game_pending_reward以及game_partner_card的VARCHAR状态RESERVED；旧结构仍须齐备。新增[只读预检](/D:/ES/src/main/resources/db/core9_cloud_token_preflight.sql)仅提供，不在MySQL/运行库执行。没有执行历史SQL或重导种子。

未执行：全量、双库、MySQL、真实HTTP、真实进程重启/升级、长局、全部角色/物品组合、每种任务/故事书/招募/系统超时与雷雨云的全排列。公共骰/队首复用路径已实现，但未将以上未逐项实测的路径写成全部验收。原历史卡池断言/既有失败未扩围修复，不能宣称全项目通过。

本轮只改后端、必要测试与D:\ES交接资料；未改客户端或CardLab、未访问运行库/服务器/真实账号或对局，未清理或回填数据，未打发布包、部署或推送。

需要用户决策的点：本轮未发现。按已确认的信物不退卡/不END和全部覆盖云同时解除规则实施，完成后停止扩展。

2026-12-15后续窄修另见[道具资格与信物提示验收](CORE_9道具资格与信物提示_窄修验收.md)，6项单套H2通过。原本批7项日志及5份历史样例保留，不将旧验证冒充窄修验证；未部署。
