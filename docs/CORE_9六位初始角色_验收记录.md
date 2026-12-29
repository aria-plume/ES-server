# CORE_9 六位初始角色验收记录

日期：2026-12-11。仅本地实现及本轮要求的最小隔离专项；未部署、未操作运行库/真实对局、未清数据、未推送、未打发布包。客户端仅交接文档，Godot源码未改。D:/ES无AGENTS.md；用户提供的UTF-8规则适用，客户端AGENTS.md及接口索引已读取。

## 实现

正式CORE_9增加机遇骰子、大布莱恩、橙羽、循雨、蛋黄、浊星，原4位不撤销。六伙伴、21种42张道具、24普通任务及公共货架三格不变。未恢复旧引擎或CORE_1～8。丹青力量1、拖车固有负重2不回退，夜灵仍主动。

- 机遇两次/game、每次最终数值+4；同轮+8允许，普通判定不封顶，森林方向采用值封顶6。原随机点保持1～6，当前轮加成持久化，成功重投后清除、次数不返。工作/任务/招募/森林/故事书共用原判定及当前改点链；公共技能白名单只补原投骰范围。
- 大布莱恩START刷新后强制选角色本体一项+1，先角色后伙伴取最高；速度/社交特例额外发1现有资源一次，力量容量+1。END到期后超载建立不可放弃整理队首，零社交可逐件移除，仍超载不误拒，合法后继续阶段。START角色选择在原伙伴和法杖→拖车前，其他既有顺序未重排；阶段去重和持久化恢复沿用原表。
- 橙羽仅原子绕过普通任务接取地点，费用、任务栏2、候选、时机和拒绝回滚保留；成功才耗一次。
- 循雨真实位移到WEATHER_FACTORY自动4金币一次；蛋黄前两次成功相邻铁路免金币但仍1行动值，查询与回执同源。
- 浊星只改本人具体真实道具实例的有效item_category，本人END到期。查询、042与伙伴杂物支付同源读取；不改变道具类型/效果，不让装备直接交付。
- player-view新增本人characterSkills及独立版本；伙伴列表新增skills资格。动作新增可省略characterSkill实际回执，路径/包装/本人权限/幂等不改。详见[接口及示意投影](CORE_9六位初始角色_接口交接.md)。

## 修改文件

主实现均位于`src/main/java/com/ariaplume/es/`：

|文件|作用|
|---|---|
|game/engine/EngineAdmission.java|10角色与6技能正式准入，manifest能力|
|game/engine/resource/EngineCharacterRules.java（新增）|统一技能身份、次数、角色层、有效分类、铁路实际费用及冻结规则|
|game/engine/resource/GameResourceCopies.java|新局冻结6角色规则，错误技能身份拒绝|
|game/engine/action/EnginePartnerActions.java|主动技能资格/写入/查询选项、强制角色待办|
|game/engine/attribute/EngineAttributes.java|大布莱恩角色层先于伙伴最高值|
|game/engine/resource/EngineItemState.java|容量与有效实例类别|
|game/engine/check/EngineServerDice.java|本轮+4/+8持久化、森林方向采用值、损坏校验|
|game/engine/check/EngineChecks.java|唯一最终计算并入本轮加成|
|game/engine/turn/EnginePhases.java|START强制选项，END到期/整理后继续|
|game/engine/reward/EngineRewards.java|角色待办执行、禁止放弃、离线合法随机处理、有效类别支付|
|game/engine/action/EngineItemActions.java|强制整理允许合法逐件中间超载状态|
|game/engine/action/EngineQuestActions.java|有效分类提交，装备不直接交付|
|game/engine/quest/EngineQuests.java|橙羽复用真实普通任务接取|
|game/engine/EngineFacts.java|真实到达循雨被动、实际入账|
|game/engine/map/EngineMapRules.java、action/EngineMovementActions.java|蛋黄实际票价、用次、扣费回执|
|game/engine/EngineGameFacade.java、EngineQueries.java|权威校验/整理阻塞/查询/响应|
|game/publicoperation/GamePublicOperations.java、PublicOperationProjector.java|原投骰范围技能与结果展示，不扩广播|
|game/vo/GameActionResponse.java、partner/vo/PlayerPartnerVO.java|characterSkill和skills可查询DTO|

资源/测试：

- `src/main/resources/db/character_test_seed.sql`、`src/test/resources/engine-v2/source-templates.sql`：101技能文案+4；106名称蛋黄及免金币但不免行动说明，其他数值不改。
- `core9_initial_characters_20261211_preflight.sql`、`core9_initial_characters_20261211.sql`：只读检查及三字段受保护差量。
- `Core9InitialCharactersTest`新增26项，`Core9InitialCharactersSqlMySqlTest`新增2项。
- `Core9OnlyContractTest`将正式角色精确集合改为10位，其他集合断言保留；`Core9DanQingTrailerCorrectionTest`只将角色数量断言4→10，其余数值断言不改。
- 两份后端API、准入矩阵、前端迁移、进度与接口清单增加当前专项入口；客户端仅同步本专项/验收和主API/索引。

## 实际验证

证据：`D:/ES/target/core9-initial-characters-20261211/`。已有JDK17/Maven3.9.15离线执行，独立baseline/work构建目录，未在项目根目录clean。工作区不是有效Git仓库，用完整src基线副本与SHA-256差异核对，不修复或重建Git。

|实际执行|结果|日志|
|---|---|---|
|改前丹青/拖车小基线|6项，0失败/错误/跳过|baseline.log|
|主代码编译|通过|compile.log|
|同版最终H2小专项|47项，0失败/错误/跳过|focused-verified.log|
|原生MySQL配置SQL小专项|2项，0失败/错误/跳过|sql-native-mysql.log|

H2命令（在work目录，JAVA_HOME=D:/developTools/jdk/jdk17）：

```powershell
mvn -o '-Dtest=Core9InitialCharactersTest,Core9DanQingTrailerCorrectionTest,Core9OnlyContractTest,Core9HongFangIntegrationTest#五类当前投掷二变六仅确认结算并保持全部准备快照' test
```

47项=六角色26＋丹青/拖车6＋精确正式准入10＋红方5类当前投掷5。包含六角色选角建局、原卡池不扩、同轮+8、超过6的森林采用6、重投清除/失败保留、故事书、事件写入故障真实事务回滚与原请求重试、大布莱恩角色层、速度/社交特例、额外回合新选、零社交逐件超载整理/离线强制处理及持久化恢复、橙羽拒绝不耗/满栏/1社交、循雨实际到达去重、蛋黄0金币两次免票/第三次收费、浊星类别实例隔离/042/装备拒交/END到期、只读资格无副作用。

首次新增测试有断言重载编译歧义、将public表operation_type错写event_type及1013原类别误写杂物的测试错误；已修正测试。装备拒交新增断言指出旧通用提交入口未拦截EQUIPPED，本批按明确边界在真实入口拒绝。首次日志focused-1/2保留，不将其称既有全量失败。没有删除失败断言、增加skip或空处理器。

MySQL只跑`mvn -o -Dtest=Core9InitialCharactersSqlMySqlTest test`，显式ES_ENGINE_V2_MYSQL_URL指向已核验127.0.0.1:33317、原有`target/isolated-mysql-pending-20261009/`、MySQL8.0.46/InnoDB。测试再次校验地址、datadir、引擎后创建各自隔离库，实际通过原生mysql客户端执行交付脚本；不取application数据源、不做业务双库回归。测试前后比较16张账号/配置保护表全部列，只有101.skill_text、106.name/skill_text可变；updated_at不变，重复执行不变，未授权/意外原值拒绝且不修改。结束正常停止本轮启动的隔离实例，保留测试数据，无清库。

## 数据库与未验证范围

无新表/字段/索引/结构迁移。次数使用skill_used INT，临时角色/分类使用现有runtime_effect JSON和个人回合范围，待办kind在现有VARCHAR(32)内，出点加成在原preparation_json；无新重复系统。

模板升级需另外审批配置三字段差量，不能重导seed、不能批量回填局内副本。先核验目标库和正式10角色依赖→停写并按另行运维授权准备→执行受保护差量→核验三字段及其他配置不变→匹配程序。此文不是执行运行库的授权；本轮未操作运行库。配置回退只按操作前实际值恢复确实改变的字段；新角色局已创建时不可直接退回不理解它们的旧JAR。

按用户最小测试要求，未跑全项目、MySQL业务大回归、真实HTTP、旧包升级、整局长链、桌面动画或Godot验收；未新增HTTP取样，接口文档JSON标为示意投影。未重新判断历史全量缺口，不把小专项通过称作全项目通过。

需要用户决策的点：本轮未发现。仍关闭：其他卡、伙伴替代招募、未开放羁绊、调查/Boss/宝藏/偷窃、旧引擎及旧批次。完成本批后停止扩展。
