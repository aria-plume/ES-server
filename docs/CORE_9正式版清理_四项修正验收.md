# CORE_9 正式版清理：四项修正验收

## 范围和状态

2026-12-05，本地修正和隔离验收完成，交回策划复核。未连接服务器或共享运行库，未清除真实房间/对局，未备份数据库，未部署、推送或修改 Godot，也未通知运维执行清除。本轮最终源码的完整 H2、完整 MySQL 与专项分别记录，不互相替代。

在上轮清理成果上局部修正，不回退工作树。清理前保存点 `c99955dbcab666be0743a97d6b9aa8d413bcc28c` 保留；[本轮源码差异与冻结清单](../target/core9-review-fixes-20261205/source-audit.json) 证明生产代码只有 `GameResourceCopies.java` 改动，另改两份清除 SQL、原生测试并新增专项测试。原始公共配置、正式地图、历史迁移及其他源码不变。

仅支持 EVENT_V2 / CORE_9_PUBLIC_SHOP；4 角色、6 伙伴、5 道具、24 任务不变。保留旧批次明确拒绝、调查余量的只读地图字段及历史迁移保护，不恢复关闭玩法。

## 1. 预检不再依赖旧列

修改 `src/main/resources/db/core9_runtime_cleanup_preflight.sql`：

```sql
SELECT id,status FROM game_session ORDER BY id;
SELECT g.id AS game_id,g.status AS game_status,
       r.id AS current_room_id,r.status AS room_status
FROM game_session g
LEFT JOIN room r ON r.current_game_id=g.id
ORDER BY g.id,r.id;
```

房间继续独立列出 `id,room_name,status,current_game_id`，包括 WAITING；所有对局独立列全，不要求存在当前房间关联，已结束或运行中但失去当前指针的对局均不会漏列。没有添加旧列、没有交付补列 DDL，也没有重放运行库历史迁移。

`Core9RuntimeCleanupMySqlTest` 的所有原生用例都先从隔离夹具删除 `game_session.room_id`，并实际查询 information_schema 断言该列不存在。单独用例包含有当前房间的 RUNNING、无当前房间的 RUNNING、无当前房间的 FINISHED，以及 WAITING 房间；原生预检输出逐项核对 ID、状态和 NULL 关联。

额外使用原生客户端直接执行 **deploy 中实际交付的预检文件**，不经过 Java SQL 解析器：[只读证据](../target/core9-review-fixes-20261205/delivered-preflight-no-legacy-column.log)。文件开头 `legacy_room_column_count=0`、端口 33317、InnoDB，随后为预检原始输出。

同样无旧列的隔离库还实际覆盖 commit=0 删除后回滚、commit=1 清除成功并可再建 CORE_9。每个测试使用新生成、经过身份核验的 UUID 数据库，未使用 application 数据源。

## 2. 大麦既有加成的副本与展示

`GameResourceCopies.bigMacWorkSkill` 只按 **伙伴代码 BIG_MAC 与效果 APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1** 同时匹配。在父伙伴准入、技能启用的前提下，保留该已实现效果的 admitted=true 与 runtime_enabled=true。不会因为 skill_type=BOND 而误禁用，也不会放开整个 BOND 类型；甜贝儿、露娜等未开放羁绊仍禁用。

本人候选 `EngineQueries.rewardView` 继续读取本局技能；公开候选 `PublicOperationProjector` 仍只投影已准入技能。没有新增接口、字段或主动技能按钮。`runtime_enabled=true` 表示此既有自动加成已实现，不代表新增可点击技能。

实际结算 `EngineBusinessChecks` 没有修改：只在 ACTIVE 大麦、甜苹果园、成功打工时按既有苹果家族人数公式增加金币；PENDING_ACTIVE 仍不生效。招募、付费、END 生效、010/018 条件和其他规则不变。

同一新局的三个路径见 [完整服务级样例](../target/core9-review-fixes-20261205/focused-mysql-workspace/target/core9-review-fixes/big-mac-mysql.json) 和 [注明来源路径的投影](../target/core9-review-fixes-20261205/big-mac-service-projection.json)。它们不是 HTTP 原始响应，不伪装统一包装：

| 状态/地点 | 最终结果 | 实际收入 | 余额前→后 |
| --- | --- | --- | --- |
| PENDING_ACTIVE / 甜苹果园 | 成功 | 1 | 0→1 |
| PENDING_ACTIVE / 甜苹果园 | 失败 | 0 | 1→1 |
| ACTIVE / 甜苹果园 | 成功 | 2 | 1→3 |
| ACTIVE / 天气工厂 | 成功 | 2（原地点基础收入，无苹果加成） | 3→5 |

该局本人候选的对应 `skills[]` 返回 `runtime_enabled=true`；公开候选的 `face.skills[]` 包含同一 effect_id。其他未开放羁绊不会进入公开可执行技能列表。仍只使用合法打工属性：甜苹果园为力量，天气工厂为任选；没有改正式属性、难度或收入来凑测试。

仅修新局副本生成，不批量回填或重写已有副本、manifest、模板哈希或历史公开记录。

## 3. 移除关闭大公主的开局前提

只删除 `GameResourceCopies.validate` 末尾对 PRINCESS_CELESTIA 存在性的专用断言。没有修改公共种子或牌面，没有把大公主准入；露娜本人、原技能文字和已开放招募条件仍保留。

隔离测试删除大公主及其自有子配置后，真实调用正式初始化，新局仍有 6 张正式伙伴实卡，不含大公主。另逐一停用六位正式伙伴，六种情况均按原错误 `GAME_RULE_DEPENDENCY_MISSING` 拒绝，没有半局和房间状态误变；其余正式校验没有放宽。

另补候选 JAR 的**实际物理缺失**负例，不把停用当成删除：选择无账号/房间/对局的一次性结构盘点隔离库，校验身份后删除大麦模板及其自有子配置，并删除旧 room_id 列。以本轮新 JAR 真实启动，经过注册、登录、两人房间、准备、选角和自然 30 秒截止，后台按“准入伙伴配置缺失或停用：BIG_MAC”拒绝。结果 `missingPartnerRows=0`、旧列数量 0、`gameSessions=0`、`roomStatus=CHARACTER_SELECTING`、`currentGameId=null`。[HTTP/JAR 负例证据](../target/core9-review-fixes-20261205/candidate-negative-http.json)、[隔离复现脚本（使用既有 pwsh）](../target/core9-review-fixes-20261205/verify-missing-formal-jar.ps1)。脚本仅接受已核验的本地隔离实例和无运行记录的 UUID 库；未输出或保存密码、Token。不是公网或完整正例整局验收。

## 4. 必保表覆盖实际全部字段

修改 `core9_runtime_cleanup.sql` 中 16 张必保表的前后摘要：与可选保护表相同，从 information_schema.columns 按 ordinal_position 获取实际列，转义标识符，构造 JSON_ARRAY 全字段逐行 SHA-256 和重复行数量。前后分别读取真实列清单，列为空或生成 SQL 过长时门禁拒绝。

仍在原 SERIALIZABLE/InnoDB 事务中按原依赖清除 66 张运行表；账号、16 张必保表、可选认证/结构版本表全部保护。停写、库身份、外键开启、未知表、孤儿归属、自增与内容核验保持不变；不输出字段原文，不生成数据库备份或转储。

新增用例对 app_user 和 quest_config 分别增加额外列，在后段删除故障触发器中只改变该额外列，且显式 `updated_at=updated_at`，避免旧摘要因时间戳被连带更新而侥幸发现问题。两个用例均在内容门禁报错并整体回滚。正常成功用例也带额外账号列，清除后全部账号及配置完整内容不变。原有“行数相同但配置内容被改”验证保留。

[原生清除摘要](../target/core9-review-fixes-20261205/native-cleanup-summary.json) 记录成功提交后 66 表均为 0；详细原生日志位于本轮 focused-mysql-workspace/target/core9-cleanup。没有在共享库执行。

## 测试结果

- 初步 H2 专项 29 项通过；原试运行的编译类型歧义及测试属性选择错误已修正，只涉及新增测试，日志保留。
- 最终源码 MySQL 专项 **40 项，0 失败、0 错误、0 跳过**：新修正 3 项、原生清除 11 项、伙伴 16 项、正式批次 10 项。[日志](../target/core9-review-fixes-20261205/focused-mysql.log)。
- 最终源码完整 H2：**622 项，0 失败、0 错误、39 跳过**，14:32 北京时间结束；[日志](../target/core9-review-fixes-20261205/full-h2.log)。MySQL 专用参数化用例在条件关闭时未展开，与 MySQL 实际总数可能不同。
- 最终源码完整 MySQL/InnoDB：**623 项，0 失败、0 错误、0 跳过**，15:01 北京时间结束，耗时 29:03；[日志](../target/core9-review-fixes-20261205/full-mysql.log)。其中 16 项实际隔离 HTTP 均通过，包括完整声望胜利、返回房间及同房再开局、投骰/奖励重启恢复和历史 CORE_9 回执；不是公网或 Godot 验收。
- 上轮 MySQL 全量 617 项的一次建连超时仍作为历史事实保留；本轮专项通过不替代它，也不证明底层原因已解决。

本轮两次全量串行使用同一冻结源码，未改 JDBC/系统网络参数；新增测试没有删减原断言或增加掩盖失败的跳过条件。[逐类结果](../target/core9-review-fixes-20261205/verification-results.json)、[源码及测试/候选快照一致性](../target/core9-review-fixes-20261205/source-audit.json)。本轮未复现上轮超时，不把一次新全量通过解释为其根因已经解决。

## 候选与 SQL

候选：[ES-CORE_9-only-review-fixes-20261205.jar](../deploy/core9-only-20261205/ES-CORE_9-only-review-fixes-20261205.jar)

SHA-256：`157c174cea3e02e27915415aec1b3d339566bc1f7093fb5ad2835980f41f2346`

[构建日志](../target/core9-review-fixes-20261205/candidate-build.log)。独立目录使用既有 JDK/Maven，`-o -Dmaven.test.skip=true package` 只用于打包，不算测试通过。旧 7d581b… 候选原样保留，不用它代表本轮修正。

[包内核验](../target/core9-review-fixes-20261205/artifact-verification.json)：231 个主类，无旧入口/注册表；修正后的 GameResourceCopies 已入包，旧大公主硬依赖错误不存在。EngineAdmission、EngineBusinessChecks、EngineAttributes、EnginePhases 四个 class 与旧候选逐字节相同，证明没有改白名单、收入公式、属性或阶段实现。包内四份 SQL 与源码哈希一致。该 JAR 已独立启动并通过上述缺失配置的真实隔离 HTTP 负例；没有把 Spring 类路径测试冒充 JAR 启动，也未单独重跑候选 JAR 的完整正例整局。

交付 SQL 目录：`D:\ES\deploy\core9-only-20261205\sql`，与 src/main/resources/db 原样同步：

| 文件 | SHA-256 |
| --- | --- |
| core9_runtime_cleanup_preflight.sql | c154eac10f91b8f00e07b2b83f6c6ca9aa4dc0fa71305fa1836d5cc6b9bd71c0 |
| core9_runtime_cleanup.sql | b1ecabf6f46368e2c2cac769c2a4830cbd5e1da841d0ff54399e522d8cec9858 |
| core9_runtime_cleanup_postcheck.sql | 46b40bad129f7f3cb56a8b36f54083081a42c223c6608b8225eaa1a16826aa90 |
| core9_runtime_cleanup_rollback.sql | a2cbcefa790e46a76b84d90d3c7fc27fb440e8f96597817aa7e61db3e8061384 |

**无需结构迁移、配置增量或卡池增量**。本轮两个 SQL 修正是管理清除材料，绝不能为修预检补回旧列、重导种子或在启动时执行清除。回滚仅限未提交事务；按用户决定不备份，提交后的删除不能恢复。

## 复核边界

需要用户决策的点：本轮未发现新的玩法或清理范围决策。交回策划复核，不通知运维执行。

未验证：服务器及共享库、真实对局、Godot 界面、候选 JAR 的完整正例整局（其独立启动及拒绝负例已验证；16 项正常 HTTP 来自同源 Spring 测试进程）。旧副本/历史记录未回填；本轮无此数据修改授权。上轮连接超时的底层原因仍未定位。
