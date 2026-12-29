# public-detail：完整隔离HTTP样例

2026-12-13。本接口本地未部署、Godot未接入。本轮原件：[http-samples.json](样例/玩家公共详情_20261213/http-samples.json)。这是实际127.0.0.1随机端口HTTP，不是方法DTO或手工重包装。每条有name、method、path、requestBody、httpStatus、完整response与逐字rawResponseBody；GET的requestBody=null表示没有请求体。没有认证头、Token、密码或登录原包。

文件外层environment/setup/rawHttpSamples/readOnlyFingerprintsEqual/targetPlayerId/viewerPlayerId是取样元数据，不是API新字段。response仍为真正Result包装，读取response.data；原件保留code/msg/errorCode/data的层级、数组、null和字段省略，不根据文档补造字段。

## 夹具与真实请求

一套既有隔离H2，显式验证jdbc:h2:mem:身份，拒绝混入ES_ENGINE_V2_MYSQL_URL；没有application数据源回退。注册、房间选角、服务端权威确认、任务物品提交走实际HTTP；隔离前置确定位置、资源、实卡/伙伴状态及暂停/退房边界。049一次真实SPEED成功得到1/3；042提交药剂后READY_TO_SUBMIT，没有正式领奖。只为可复现场景控制测试骰源，不修改正式规则/卡池/费用/配置。

前置先装备机器/拖车并持两件HAND马蹄铁，取手牌生效样例；之后设置真实ACTIVE甜贝儿、PENDING_ACTIVE大麦及对应实卡/生效记录，取三类非空详情。另建隔离局提供跨局玩家ID。暂停/离线/待骰/FIFO组合和退房标记只用于读取边界，不冒充正常玩家游玩过程。

## 原包索引

|name|请求/实际证据|
|---|---|
|machineHandEffects|非行动方看目标；机器使HAND马蹄铁生效，两个同款实例不合并|
|targetNonEmpty|非行动方查看：049三项目标只有SPEED完成，042待提交，4物品、2伙伴，属性/文案和双伙伴状态|
|targetSelf|目标本人同一请求，data与他人看到的同版本白名单完全相同|
|viewerEmpty|查看者本人无持有项，quests/items/partners均[]|
|outsiderDenied|已登录但局外，AUTH_PERMISSION_DENIED，data=null|
|crossGameTargetDenied|本局成员请求另一隔离局玩家ID，AUTH_PERMISSION_DENIED，不返回目标|
|missingAuthentication|无认证头，AUTH_REQUIRED，data=null|
|privatequestsDenied|原/quests请求他人仍拒绝|
|privateitemsDenied|原/items请求他人仍拒绝|
|privatepartnersDenied|原/partners请求他人仍拒绝|
|offlinePausedPendingAndFifo|目标离线、暂停/待骰/FIFO同时存在仍可只读详情，读取不推进维护|
|leftRoomDenied|room_member.left_at撤权后拒绝，即使game_player历史仍在|
|finishedGameDeniedAfterUnbind|原终止入口已结束并解绑room.current_game_id，原成员也不能历史查询，GAME_PHASE_BLOCKED|

本轮13条均HTTP 200，其中5条成功、8条业务拒绝；成功errorCode=null，错误data=null，必须看code/errorCode。rawResponseBody是真正HTTP正文，不拿提取对象充当完整返回。

targetNonEmpty的049当前地点条件false而SPEED目标仍true；042READY_TO_SUBMIT并不返回canSubmit或奖励预览。目标详情中的equipmentState不是所有字段都有：非拖车省略state/speedDelta/loadDelta/baseLoadBonus；伙伴skillTwo及目标successful实际为null。本人和他人响应不包含私人技能链、费用、待办、操作资格或原始记录。

原始文件由测试写到`<运行目录>/target/public-detail-http/<本次UUID>/http-samples.json`，CREATE_NEW禁止覆盖；本轮从独立work取样后原样复制至此，两端副本哈希核对。不会从工程根跑测试时写到工程外，也不覆盖历史样例。

字段表、权限、按需刷新/迟到丢弃见[接口交接](玩家公共详情_接口交接.md)。最小测试、只读内容摘要和未验证边界见[验收记录](玩家公共详情_验收记录.md)。本轮没有Godot、MySQL、全量、线上或发布验收。
