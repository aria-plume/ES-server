# CORE_9 红方当前改点验收记录

日期：2026-12-10。范围仅本地后端、隔离测试及D:/ES接口文档；没有修改客户端项目（含其文档）、Godot、CardLab或测试场，没有访问服务器、运行库、真实账号或对局，没有部署、推送、清数据或制作发布包。

## 输入保护与根因

- 根目录未找到AGENTS.md，遵循本会话UTF-8要求。当前目录不是可用Git工作树，未修复或重置；修改前源码与pom保存在`target/core9-hongfang-20261210/baseline/`。
- 原实现将红方写成HONG_FANG_NEXT_CHECK，并在准备或下一次draw消费；公开事件也描述NEXT_DRAW，因此不能改变当前已出的有效点。新规则只修改有效待确认轮，旧生成事实不重写。
- MySQL并发额外复现：维护先普通定位，再等待对局锁时，默认REPEATABLE_READ的旧快照让后续普通版本读取仍为旧值。红方提交版本3后，该合法判定被误取消为CONTEXT_INVALIDATED、版本4。原证据为`target/core9-hongfang-20261210/mysql-race-before-fix.json`与`mysql-regression-r1.log`，仅隔离库。
- 修正维护事务为READ_COMMITTED，正式版本检查采用FOR UPDATE当前读；仍先锁对局、再锁判定，不改变120秒、软截止、取消或退款规则。新增8次真实数据库并发重复回归，不以mock异常替代事务。

## 源码修改

|文件（src/main/java/com/ariaplume/es/下）|职责|
|---|---|
|game/engine/action/EnginePartnerActions.java|共用技能资格/请求白名单、锁内本人当前判定改6、一次使用和真实事件|
|game/engine/check/EngineServerDice.java|保存本轮effectiveDice及来源，current与rolls末条一致；停止新投消费红方预挂|
|game/engine/check/EngineChecks.java|不再准备时消费红方NEXT_CHECK；上下文版本当前锁读|
|game/engine/check/EngineRerolls.java|不返回下一投红方pendingFixedDice；原甜贝儿授权不改|
|game/engine/check/EngineCheckFacade.java|维护定位后的读快照修正；原唯一final/fallback链保留|
|game/engine/EngineQueries.java|行动资格复用权威技能检查，不提前亮按钮|
|game/engine/EngineGameFacade.java|原事务和版本下重查技能请求，保留幂等与待判定精确放行|
|game/publicoperation/GamePublicOperations.java|SKILL_USED为CURRENT_ROLL/APPLIED并投影修改后点；不新增一次投骰|

没有修改公共模板、地图、初始化SQL、Mapper结构、角色/伙伴/道具准入或其他业务规则。`src/main/resources`与输入快照逐文件哈希核验；无新增结构、配置、卡池或数据迁移。

## 测试方法

- 开发前选取四类相关基线：EngineServerDiceIntegrationTest、EnginePublicOperationIntegrationTest、EngineCoreIntegrationTest、Core9NextItemsIntegrationTest。142项，0失败、0错误、1跳过；`baseline.log`。不是开发前全量结果。
- 新增Core9HongFangIntegrationTest：五业务2→6、6→6、投前/WAITING_DRAW/无资格/错误版本/轮次损坏/他人身份拒绝，免费及付费授权成功/失败、旧请求和同ID并发、真实事件及公共记录数据库约束故障回滚、两个后台入口、重连争用、原始点及快照不变、旧预挂不消费及既有覆盖保留。
- 新增Core9HongFangHttpTest：真实注册、房间选角，正常任务收益取得甜贝儿并到ACTIVE，真实SecureRandom重复合法业务寻找2及6；正常费用/移动/心跳、技能、重投、重启和确认。未直接改运行骰点、技能次数、进度、位置或资源。
- 更新旧红方时序断言，保留原任务目标、费用、药剂快照、原请求重放、森林方向、公开流程和无关夜凌断言；不删除断言或添加跳过。相关测试为Core9CardErrataIntegrationTest、Core9NextItemsIntegrationTest、EngineActiveDiceIntegrationTest、EngineCoreIntegrationTest、EngineServerDiceIntegrationTest/HttpTest、EnginePublicOperationIntegrationTest、EngineRailwayForestIntegrationTest/HttpTest。
- 所有Maven命令使用已有JDK17/Maven离线`test`，在target下独立源码快照中执行，未在根目录clean或package。没有使用新环境或发布框架。
- MySQL仅复用明确身份的127.0.0.1:33317、MySQL8.0.46/InnoDB、`D:/ES/target/isolated-mysql-pending-20261009/`；每类新建UUID隔离schema，拒绝非核定地址。H2为内存隔离库；不能以应用默认mysql profile字样判断实际验证数据库。

## 本轮日志与验证状态

最终结果如下；早期失败日志全部保留，不覆盖，不算通过：

|验证|实际结果|日志|
|---|---|---|
|修改前四类定向基线|142项，0失败/错误，1跳过|baseline.log|
|最终H2全量|762项，0失败/错误，42跳过（720执行通过）|h2-full-final-verified.log|
|最终MySQL/InnoDB定向15类|286项，0失败/错误/跳过|mysql-final-verified.log|
|红方服务级专项|H2及MySQL各33项通过，包含8次超时并发重复|上述两份最终日志|
|额外真实HTTP取样|H2 2项、MySQL 2项，均通过|http-final-h2.log / http-final-mysql.log|

H2最终全量2026-12-10 14:39:53完成，MySQL定向2026-12-10 14:36:49完成。没有删除断言或新增跳过，42个原条件跳过不算通过；MySQL这286项不是全项目测试。当前无剩余已复现业务失败；修改前没有执行完整全量，不能把开发中出现的失败一概宣称为“既有失败”。

- `h2-regression-r2.log`：154项，0失败、0错误、1跳过；发生在新增维护并发修正之前，不能代替最终源码验证。
- `h2-full-r1.log`：中间开发轮，包含旧时序断言及新增夹具问题，非终版验收。
- `mysql-regression-r1.log`：中间轮，实际发现维护误取消并发问题，非终版验收。
- `h2-full-final.log`：维护修正之前的中间全量，不冒充终版。
- `h2-full-final-source.log`：762项，0断言失败、1错误、42跳过。错误为普通商店用例随机选到1030宝石，成功出售合法生成FIFO后立即刷新被拒；该用例仅验证普通买卖不广播，现明确选择非宝石。宝石逐件领取、放弃等原专项保留，没有修改业务或删除断言。此日志不是最终全绿结果。
- `mysql-final-source.log`：15类286项，0断言失败、1错误（临时目录缺少已验收旧JAR）。该文件来自原路径、SHA-256为`c104084cae9bda9393ff105d6f9e7d6220de142690499795cd2e45b557f8366b`；原样复制测试目录后，仅重跑旧包升级方法1项通过，见`mysql-old-jar-http-retry.log`，未重建或改名旧包。
- 最终输入：`target/core9-hongfang-20261210/final-source/src`及`mysql-final/src`；最终重跑日志为`h2-full-final-verified.log`与`mysql-final-verified.log`。两者包含最后的HTTP取样键修正和普通买卖夹具修正，源码与当前工程逐文件哈希一致。415个源码/资源文件中本轮修改8个业务Java文件、11个测试文件（含2个新增）；100个main/resources文件全部与输入相同。见`final-source-sha256.json`、`changed-source-sha256.json`及`source-audit-summary.json`。
- HTTP取样单独回归`http-final-h2.log`、`http-final-mysql.log`各2项通过，最终键明确为targetPrepared、finalConfirmed，不把随机寻点期间的首次WORK确认错标成本次技能确认。另保存确认原单重放完整回执。上述修正只涉及取样测试，不改变服务端DTO。

## 接口与证据

最终MySQL/InnoDB定向回归：15类、286项，0失败、0错误、0跳过，`mysql-final-verified.log`，2026-12-10 14:36:49完成。包含红方33项、权威骰、公开轮询、旧包升级/铁路森林、伙伴生效、心跳、故事书/道具及相关任务，不是MySQL全项目测试。修正之前的误取消证据保留，不能再用旧失败结果描述修正后的状态；也不能把这286项说成MySQL全量。

HTTP额外取样回归：H2 2项、MySQL 2项，均0失败/错误/跳过；四份原件逐文件复制哈希一致、凭据字段扫描及JSON身份/版本/current与末条一致检查通过，清单`http-sample-verification.json`。两份最终大回归也执行相同HTTP用例；专项文档引用的是单独取样回归原件，不能拿不同隔离局的序号互拼。

接口路径和请求体不增加字段。本人currentRoll保留rawDice/生成身份，effectiveDice=6；公开只显示有效点和真实来源，不公开原始随机点。错误、版本、重放及动画边界见[现行契约](CORE_9红方当前改点_接口交接.md)。

真实HTTP原件保存在测试输出`target/core9-hongfang-http-20261210/`，采用完整method/path/requestBody/response统一包装，未保存Authorization或注册登录正文；最终样例索引见[HTTP样例](CORE_9红方当前改点_隔离HTTP样例.md)。投影必须按原始JSON路径读取，不能重新包装为原始响应。

## 验收边界

未进行真实公网或真实对局验证，未修改Godot，不能声称客户端动画入口已完成。服务端不能验证动画结束；用户客户端需在动画后开放技能。未扩卡、未更改普通胜利、任务提交、FIFO、甜贝儿费用、夜凌时机或观战范围。旧预挂记录没有批量处置或补偿，其他已准备覆盖仍保留；本轮无数据库迁移。

任务/招募/故事书的红方改点分别有真实数据库服务级覆盖，未另行取得这三类红方操作的专用完整HTTP样例；不能把打工样例当作三者的HTTP验收。四业务权威骰HTTP、森林红方右偏HTTP、公开轮询及相关链均执行，原件/服务级证据类型按日志和专项标注。未执行MySQL全项目测试、Godot动画或公网验收。

隔离MySQL已在本轮测试结束后核验端口、datadir、InnoDB和无其他连接，正常关闭本轮启动的进程；未关闭系统/共享MySQL，未删除隔离schema、数据目录或旧证据。未清理或访问运行库。Maven现有测试守卫明确覆盖默认数据源为内存H2并延后维护，测试不回退application连接。

需要用户决策的点：本轮未发现。
