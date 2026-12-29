# 六位初始角色：完整隔离HTTP原包与字段解析

日期：2026-12-11。本轮按追加授权直接完成最小隔离取样及资料同步，不转派开发。后端六角色本地完成但未部署，Godot本批尚未适配；本页不是线上验收或客户端实施授权。

## 证据边界

- [六角色接口契约](CORE_9六位初始角色_接口交接.md)中的JSON仍是**示意投影**，不能直接反序列化为完整HTTP包装。
- [六角色原验收记录](CORE_9六位初始角色_验收记录.md)记录此前服务级及配置SQL验证，不能计为本轮执行。本轮新增5条代表链、38条完整HTTP记录，实际共48次HTTP请求（包含场景心跳和准备操作）；全部保存在下方原包，不裁剪为业务投影。
- 红方三份专项和四份JSON从后端按字节复制；夜灵复用客户端已经保存的隔离原件。复制不等于对当前六角色版本重新执行验证。
- 红方旧采集器只保存method/path/requestBody/response，**没有保存HTTP状态码**；本轮标记为“原采集未记录”，不补写200。夜灵原件使用request字段并有httpStatus，保持原格式。
- 本轮使用当前六角色实现的既有编译产物；其424个src文件与当前后端逐文件哈希一致。只编译target下的采集助手，未编译修改业务源码、未运行Maven测试套件。环境及文件哈希见[取样清单](样例/六位初始角色_20261211/provenance.json)，执行汇总见[summary.json](样例/六位初始角色_20261211/summary.json)。
- 唯一隔离服务监听127.0.0.1:41367，唯一数据源是本次独立H2内存库；显式加载target下的采集配置，不读取正式application.yml后启动。服务已退出、端口已释放。本轮未连接正式服务、运行库或真实对局，未用MySQL重复取样。
- 本轮新增记录保留method、path、requestBody、httpStatus、response；response保留完整code/msg/errorCode/data及真实字段。顶层runId、scenario、fixtures、samples和viewerPlayerId是采集元数据，不是HTTP接口新增字段。请求头、密码、令牌和登录敏感响应均未归档。

## 可直接复用的完整原件

| 原件 | 已有内容 | 证据限制 |
| --- | --- | --- |
| [红方H2 2到6](样例/红方当前改点_20261210/h2-2-to6.raw.json) | 当前点修改、原单重放、公开事件/快照、恢复、合法重投及最终确认 | 完整业务请求/响应；HTTP状态原采集未记录；不是六角色版本能力列表样例 |
| [红方H2 6到6](样例/红方当前改点_20261210/h2-6-to6.raw.json) | 已为6仍耗技能次数、确认及重放 | 同上 |
| [红方MySQL 2到6](样例/红方当前改点_20261210/mysql-2-to6.raw.json) | 隔离MySQL真实链路 | 同上；不同文件的局ID和判定ID不能拼接 |
| [红方MySQL 6到6](样例/红方当前改点_20261210/mysql-6-to6.raw.json) | 隔离MySQL当前6确认 | 同上 |
| [夜灵额外回合](样例/既有角色技能/yeling-extra-turn-isolated-http.json) | before、activate、replaySameRequest、endOriginalTurn、extraTurn、rejectedSecondSkill、endExtraTurn、afterHandoff | 既有隔离真实HTTP，有httpStatus；不是本轮重跑，不证明新增characterSkills字段 |

红方样例的完整业务段定位见[原HTTP专项](CORE_9红方当前改点_隔离HTTP样例.md)：技能用samples.skillCurrentSix，技能重放用skillReplay，准备用targetPrepared，确认用finalConfirmed。不要把随机寻点期间其他WORK样例当成本次技能的准备或确认。

夜灵样例保留samples各项的viewerPlayerId、method、path、httpStatus、request、response。request和requestBody是两套旧采集器的记录键，不是新增服务端请求字段；response才是实际完整Result包装。登录、密码、认证头和令牌不在这些原件中。

## 本轮新增原包与逐项覆盖

同一次隔离运行的runId为`ddc5c875-b5a6-4df8-9231-3b3aec5ef46b`，HTTP采集时间为北京时间2026-12-11 13:36:03至13:36:08。五个不同隔离局分别归档；身份以文件的runId/gameId及原响应为准，不与其他历史文件中的相同数字ID拼接。

| 原包 | 隔离局 | 完整记录数 | 按samples键阅读 |
| --- | --- | --- | --- |
| [chance-work.raw.json](样例/六位初始角色_20261211/chance-work.raw.json) | gameId=1 | 13 | viewNoCheck / partnersNoCheck → workPrepared → viewWithCheck / partnersWithCheck → skillPlus4 → skillPlus4Replay → skillPlus8 → publicSkills → pendingAfterSkills / viewAfterSkills → confirmed；另保留setup.otherEndTurn |
| [chance-forest.raw.json](样例/六位初始角色_20261211/chance-forest.raw.json) | gameId=2 | 6 | forestPrepared → viewWithCheck → skillPlus4 → publicSkill → pendingAfterSkill → confirmed |
| [orange.raw.json](样例/六位初始角色_20261211/orange.raw.json) | gameId=3 | 3 | eligibility → accepted → questsAfter |
| [turbid.raw.json](样例/六位初始角色_20261211/turbid.raw.json) | gameId=4 | 4 | equipped → eligibility → categoryChanged → itemsAfter |
| [brian.raw.json](样例/六位初始角色_20261211/brian.raw.json) | gameId=5 | 12 | startHead → startChoose → afterStartChoice → equipTrailer → endTurn → overloadHead → discardTrailer → stillOverloaded → discardNext1 → discardNext2 → organizedFinal；另保留setup.otherEndTurn |

`setup.otherEndTurn`是包含点号的samples键，访问时用`samples["setup.otherEndTurn"]`，不是嵌套对象。其是否存在取决于真实随机先手，不人工改回合顺序。

| 本次要求 | 文件与samples键 | 核对结果 |
| --- | --- | --- |
| 机遇完整资格、次数、check及空数组 | chance-work：viewNoCheck、viewWithCheck、viewAfterSkills | 无check时省略check；有check时含checkId/stateVersion/authorizationRound；targets/categories均[] |
| 橙羽公共板目标 | orange：eligibility | 三个真实offerId/questId，非人工合成技能列表 |
| 浊星实例目标与分类选项 | turbid：eligibility | 真实EQUIPPED实例，8个categories；没有用模板修改模拟成功 |
| 大布莱恩强制技能与可空次数 | brian：startHead | FORCED_START，maxUses/remainingUses=null；完整队首和六候选 |
| 甜贝儿两种资格状态 | chance-work：partnersNoCheck、partnersWithCheck | 完整skills[]；无待骰时checkId/authorizationRound/nextSocialCost/chain=null；有待骰时保留未认领chain的真实空值 |
| 机遇普通+4、同轮+8与公开事件 | chance-work：skillPlus4、skillPlus4Replay、skillPlus8、publicSkills | 自然骰1；skillBonus=4/8，finalValuePreview=8/12；重放无新增公共操作 |
| 森林改点与公开字段省略 | chance-forest：skillPlus4、publicSkill、pendingAfterSkill、confirmed | 自然骰2，加4后directionDice=6；finalValuePreview省略；最终以movement为准 |
| 橙羽原子接取及实例关联 | orange：accepted、questsAfter | USE_CHARACTER_SKILL；characterSkill.questId=149，对应questUpdates中playerQuestId=1及后续查询 |
| 浊星改类及后续道具查询 | turbid：categoryChanged、itemsAfter | 同一playerItemId=1，工具→法器，EQUIPPED，expiresPersonalTurn=1 |
| 大布莱恩START选择后权威状态 | brian：startChoose、afterStartChoice | RESOLVE_TURN_START_EFFECT；选择STRENGTH，随后MIDDLE、pendingReward=null |
| 大布莱恩END免费整理全链 | brian：overloadHead至organizedFinal | 社交0，连续使用同一队首；保留仍超载状态，达标后轮到另一玩家且无队首 |

一个player-view只返回当前查看者自己的角色技能，没有拼接不存在的“全角色player-view”。以上具体点数与数字ID仅描述本次自然取样，不是固定配置或客户端常量。

### 前置夹具与HTTP边界

每份文件的fixtures记录设置发生在第几条样例之前。账号、房间和选角用既有隔离夹具准备，实际EngineInitializer建局；令牌只在进程内生成，因此本轮不验注册登录。两个账号通过本机HTTP心跳保持在线，心跳不含本次新增结构，不归档到samples。正式对局没有参与。

- 机遇WORK：先用隔离夹具定位到天气工厂并赋予ACTIVE甜贝儿；不是HTTP移动或HTTP招募的证据。之后准备、资格查询、技能、重放、公开查询和确认均是真实HTTP。
- 机遇森林：准备前定位到B1，请求现有合法目标A8；未伪造骰点。真实确认落点为A13，按6右偏结算。
- 橙羽：准备前定位到天气工厂，使用真正公共板中的049；技能接取、扣费和个人任务实例由真实HTTP产生。
- 浊星：通过既有acquireItem夹具获得马蹄铁，装备操作走HTTP；技能前后模板未改。
- 大布莱恩：START选择力量走HTTP，夹具获得拖车后通过HTTP装备，再用夹具加入四件道具并将社交设为0。END及三次免费整理全走HTTP，未直接写入待办或修改响应。

### 大布莱恩连续状态读法

本次startHead有六种属性选项，startChoose选择cardId=1。选择后无后续队首是本场景的实际结果，不能推断其他局不会有法杖、拖车等后续队首。

| samples键 | phase | 当前队首 | heldCount/loadCapacity | 本次状态 |
| --- | --- | --- | --- | --- |
| overloadHead | END | rewardId=2、BRIAN_END | 5/4 | 回收力量后超载，canAbandon=false |
| discardTrailer / stillOverloaded | END | 仍为rewardId=2 | 4/2 | 丢弃已装备拖车，容量同时下降，仍须整理 |
| discardNext1 | END | 仍为rewardId=2 | 3/2 | 再丢一件，合法中间状态 |
| discardNext2 / organizedFinal | MIDDLE | null | 队首已关闭，不再提供队首heldCount | engineState.currentPlayerId=9，不是原大布莱恩playerId=10；itemState.loadCapacity=2，大布莱恩社交仍0 |

超载队首里的capacitySatisfied以及候选里的capacitySatisfied实际均为true，**不能据此认定不超载**。是否仍需整理读needsOrganization、heldCount/loadCapacity与权威pendingReward；该标志不能覆盖本次强制整理资格。免费弃置回执data.itemOperation含socialAfter=0，本路径不额外发送DISCARD_ITEM。

## 统一包装与准确层级

以下路径从**HTTP响应JSON根**开始。统一Result保留code、msg、errorCode、data，实际null和省略按原件处理。当前没有新增URL。

| 请求 | 读取路径及类型 |
| --- | --- |
| GET /api/v1/games/{gameId}/player-view | data为PlayerViewResponse；data.engineState.characterSkillsVersion及characterSkills[]；待判定和队首分别为data.engineState.pendingCheck/pendingReward |
| GET /api/v1/games/{gameId}/partners?playerId=... | data.partners[]；每个实例的skills[]只描述该伙伴 |
| POST /api/v1/games/{gameId}/actions | data为GameActionResponse；data.characterSkill为可省略的本次技能结果；data.pendingCheck为当前判定镜像；data.playerViewState为完整最新视图；data.nextAvailableActions为后续行动；data.questUpdates为任务实例更新数组 |
| GET .../checks/pending | data本身是PendingCheckVO或null，不是data.pendingCheck |
| POST .../checks/{checkId}/reroll、/draw | data本身是PendingCheckVO；WAITING_DRAW省略currentRoll，不能保留旧点 |
| POST .../checks/{checkId}/confirm | data为CheckRollResponse，读取各业务最终结果，不等于/actions响应 |
| GET .../items?playerId=... | data.items[].itemCategory为当前实例有效第二分类；按playerItemId匹配实例 |

`data.nextAvailableActions`不等于`data.playerViewState.engineState.availableActions`路径；不要混用名称。actions没有HTTP响应根pendingCheck。技能后可以从data.pendingCheck或data.playerViewState.engineState.pendingCheck读取，但必须按stateVersion、checkId和authorizationRound过滤迟到历史回执，不能让旧请求重放覆盖新轮状态。

## 技能资格与可空值

角色项字段：skillEffectId、skillName、sourceType、sourceId、activationType、actionType、canExecute、unavailableReasonCode、unavailableReason、maxUses、used、remainingUses、targets、categories。存在本人待判定时才附check，其中有checkId、authorizationRound、stateVersion；无判定时check省略。

- ACTIVE才走USE_CHARACTER_SKILL；FORCED_START走队首；PASSIVE自动结算。被动canExecute=false不是技能失效。
- 非主动actionType可为null；不限本局次数的强制/开局技能maxUses及remainingUses为null，不能转成0。
- 本轮大布莱恩FORCED_START项实际canExecute=false、unavailableReasonCode=PASSIVE_SKILL，中文为“被动或强制阶段技能，无需主动发动”。这表示不走USE_CHARACTER_SKILL；真正可选择的资格在pendingReward及candidates中，不把该项置灰当作无法完成强制选择。
- targets/categories始终数组，空值为[]。橙羽目标为offerId/questId；浊星目标含playerItemId/itemId/gameItemCardId/location/effectiveCategory。
- 资格只用于显示，提交仍重查。技能名、费用和次数不从卡图或effect ID中的数字推算，例如机遇稳定ID含PLUS_3而实际是+4。

伙伴skills[]与角色项不是同一个DTO。共同字段为skillEffectId、skillName、skillText、sourceType、playerPartnerId、activationType、canExecute、unavailableReasonCode、actionType；目前actionType为null。甜贝儿activationType=REROLL，额外有checkId、authorizationRound、nextSocialCost、chain，无待判定时这些值为null；skillName也可能null，用既有skillText作说明，不猜造名称。伙伴项没有承诺角色项的maxUses、used、remainingUses或中文unavailableReason。甜贝儿仍用/reroll，不提交USE_CHARACTER_SKILL；PENDING_ACTIVE不提供技能。

本轮partnersWithCheck中，甜贝儿外层checkId=1、authorizationRound=0、nextSocialCost=0、canExecute=true，而chain.checkId=null、claimed=false、status=UNCLAIMED。含义是本次判定可申请尚未认领的重投链，不能因为chain.checkId为空就丢弃外层判定身份。未开放羁绊项也保留在skills[]，其字段不能按REROLL项强行补齐。

## 私有点数与公开事件

- 红方：本人合法ROLLED且未确认，客户端动画结束后请求USE_CHARACTER_SKILL；当前effectiveDice改6，含6改6。rawDice、生成身份、授权轮次与期限不变，不确认、不随机、不额外发DICE_GENERATED。合法重投成功才失效，已用次数不退；失败不清旧结果。
- 机遇：当前普通判定skillBonus加4，可同轮两次；rawDice/effectiveDice仍1到6，finalValuePreview是本轮普通判定总值预览。森林返回directionDice=min(6,effectiveDice+skillBonus)，不提供普通判定finalValuePreview；最终落点以confirm的movement为准。
- 私有PendingCheckVO.currentRoll可包含rawDice、effectiveDice、authorizationRound、generatedAt、origin、fixedEffectSource、fixedEffectId及相关技能字段。红方原件的fixedEffectId为null，不应造出下一投效果ID。
- 公开事件位置是`Operation.payload.check.currentRoll`，不是`Operation.check.currentRoll`。白名单为authorizationRound、effectiveDice、fixedEffectSource、generatedAt、origin、skillBonus、skillEffectSource、directionDice、finalValuePreview，并仅输出来源中实际存在的键。**不公开rawDice或fixedEffectId**，也不凭私有DTO补齐公开字段。
- 红方公开effect为CURRENT_ROLL/APPLIED/affectsCurrentRoll=true。旧NEXT_DRAW/ARMED是历史，不覆盖新契约。公共广播仍限既有四业务和关联奖励，不因这次角色接入自动扩范围。

## 橙羽与浊星结果解析

橙羽单次/actions同时带USE_CHARACTER_SKILL、skillEffectId和当前公共板questId；成功才扣1社交及一次技能，只绕过地点。`data.characterSkill.questId`是任务定义身份；从`data.questUpdates[]`中按本次questId找到对应更新，再以**playerQuestId**标识新个人任务实例。不能拿questId当实例ID、取数组首项或靠名字识别。后端为请求questId附该玩家最新实例的展示快照，状态和目标以该更新为准；缺失时刷新本人任务查询并报告缺口，不伪造新实例。

浊星请求带playerItemId、targetCategory，以及可选originalCategory一致性保护；后端读取真实原分类，不信任客户端声明。成功读取data.characterSkill中的原/新分类，再通过items查询按同一playerItemId读取itemCategory。只改本回合实例第二分类，不改模板、实卡效果或EQUIPMENT/CONSUMABLE类型；HAND/EQUIPPED均可标记，但已装备不能借改分类绕过任务或招募的HAND要求。到期以重新查询为准，不改卡图或全局缓存模板。

## 大布莱恩强制队首

两种队首统一从player-view的data.engineState.pendingReward，或actions的data.playerViewState.engineState.pendingReward读取。身份、权限及每个candidate.canExecute均按后端，不使用本地估算。

| 阶段 | 身份与原因 | 候选与处理 |
| --- | --- | --- |
| START | kind=CHARACTER_START、sourceType=BRIAN_START、reasonCode=BRIAN_ATTRIBUTE_REQUIRED | 六候选包含cardId、attributeType、ownValueBefore/After、amount、canExecute；cardId是本次选项身份，不是角色ID |
| END超载 | kind=FORCED_ORGANIZE、sourceType=BRIAN_END、reasonCode=LOAD_CAPACITY_EXCEEDED、needsOrganization=true | 候选含cardId、playerItemId、itemId、location；heldCount/loadCapacity显示真实超载量，允许选择合法手牌或装备 |

客户端统一使用现有`POST /actions`，actionType=RESOLVE_TURN_START_EFFECT，payload={rewardId,cardId}，连同原playerId/stateVersion/requestId。本表只是请求字段说明，不伪装完整HTTP样例。**同一次弃置不再发送DISCARD_ITEM。**

两种队首均不可放弃；按playerId/hasAuthority/canResolve/canExecute判断谁可提交，旁观者无权代选。START选择成功后读取回执中的后续权威队首，可能仍有法杖、拖车等待办，不能直接切普通行动。END整理免费，不要求社交余额，不受普通弃置次数影响；一件丢完仍超载属于合法中间状态，继续同类队首。丢装备后容量可能进一步变化，不能按丢弃数量自行计算已解决。达到容量后由后端继续END，读取返回phase/当前玩家/后续pendingReward，不假定“一次点击必然无队首”。

## 重放与本次交付范围

新操作用新requestId；不确定结果重试必须原路径、完整原body及原requestId，不改stateVersion后复用原ID。查询与原单重放不能再次扣费、用技能、丢卡或新增公共操作。

本轮在chance-work链实际重放了skillPlus4的同一路径、同一完整请求体和requestId，response与首次结果相同，未再消耗次数；服务内核对查询和重放前后公共序号未增加。publicSkills只有一次CHECK_PREPARED和两次实际SKILL_USED。其他角色没有为重复验证幂等再展开测试。

实际执行范围：一次H2隔离服务、5条代表链、48次HTTP请求、38条保存记录，均为HTTP 200且code=1。只编译采集助手，没有运行全项目测试或历史测试套件，没有重采红方、夜灵，没有展开循雨、蛋黄整局。首次Java命令因PowerShell参数引号失败，发生在服务启动前；修正启动参数后单次完成上述采集，无业务失败响应，原启动日志保留在target取样目录。

本轮要求的代表性原包缺项：无。未覆盖：MySQL重复采集、正式服务/Godot联调、服务重启、并发、所有失败分支、所有属性/装备/业务排列、浊星到期回收及循雨/蛋黄整局。这些没有被算成本轮通过；原验收记录仍独立保留。

后端src/POM共425个文件、客户端scripts共344个文件取样前后逐文件哈希一致；只新增target采集助手/证据和更新交接文档。没有修改业务源码、Godot、正式配置、数据库结构或正式数据，没有部署、推送或自动转派。原有红方四份原包与夜灵原包未改写。

客户端策划本轮只需确认解析方案和DTO差异，不实施、不连接正式服务。状态仍为“后端本地完成未部署，Godot本批未适配”。完成后停止，等待用户确认。需要用户决策的点：本轮未发现。
