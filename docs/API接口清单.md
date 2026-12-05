# ES 项目 API 接口清单
## 2026-12-04 公共操作同步：仅轮询（本地实现，未部署）

新预览补丁：[验收与边界](公共操作同步_新预览修复验收.md)、[真实HTTP样例](公共操作同步_新预览修复HTTP样例.md)。没有待判定/关联待奖励时，新OPEN重新生成PREVIEW，不继承旧骰点或结果；结果页重连走snapshot。待判定/待奖励仍按原规则恢复，FIFO、requestId与迟到CLOSE保护不变。无新增迁移或协议，不代表已部署。

定稿见[公共操作同步接口](公共操作同步_接口交接.md)、[完整隔离HTTP样例](公共操作同步_隔离HTTP样例.md)及[本轮验收](公共操作同步_验收记录.md)。本版替代尚未部署的旧草案，不改Godot。

GET /api/v1/games/{gameId}/public-operations 返回 operations/nextCursor/hasMore，不带snapshot；GET .../snapshot 仅用于首次和恢复，返回轻量流程；POST .../preview/open、.../preview/close 只控制展示。无推送接口。player-view 的 engineState.publicOperationVersion=2、publicOperationTransport=POLLING，publicOperation只带gameId/operationSeq/cursor，不重复卡面和流程。

约1秒轮询、一个在途请求，hasMore立即补读；已接收游标与动画进度分开，正常事件全部按序展示，积压加速，只有游标失效才恢复当前状态。原1秒player-view仍负责一般状态。只同步四类投骰及其关联奖励；普通移动、铁路、商店、查询、心跳和无关技能不广播。准备含首点，不播放两次；实际所得、待领份数和余额不可混淆。

原业务请求体、requestId指纹、本人FIFO权限及费用不变。先按累计结构审核本批计数列、事件表和每局一行轻量状态表；不操作运行库，不改变历史响应。独立公开记录不推进任务。需要用户决策的点：本轮未发现。

## 2026-11-04 普通任务主动提交（本地完成，尚未部署）

EVENT_V2已开放普通任务改为 `IN_PROGRESS → READY_TO_SUBMIT → COMPLETED`；达标只锁定目标和奖励，仍占栏，不自动发奖或抽奖励卡。
使用 `SUBMIT_QUEST`，payload仅 `{ "playerQuestId": 任务实例ID }`，沿用actions的requestId/playerId/stateVersion。只允许本人MIDDLE且无待骰/奖励阻塞；END达标下一个人回合可提交。
独立能力字段为 `player-view.data.engineState.questSubmissionVersion=1`，不能以移动版本判断。旧对局适用，不改历史回执。
查询与questUpdates新增 `submission`（达成回合、最早提交回合、canSubmit、稳定原因、冻结预览与已付奖励）；提交响应新增 `questSettlement` 实际收益和余额。
结算页确认仅打开已存在的FIFO pendingReward，不再次提交；未领取奖励不能显示为已获得道具。
本节覆盖下文对EVENT_V2普通任务“达标立即/END自动领奖”的旧说明，不改变其他关闭系统。
详细DTO、错误、迁移与结算页流程见[本批正式交接](普通任务主动提交与结算交接.md)。Godot源码未修改。


2026-11-03本地移动v2，尚未部署：[完整定稿](EVENT_V2铁路与森林移动交付说明.md)。movable-cells新增可选actionType（MOVE_ONE_STEP默认/USE_RAILWAY）；data仍为目标数组，追加costSpeed/costCoins/requiresRoll。普通移动排除铁路；USE_RAILWAY每次只到直接邻站，固定1金币+1行动值。MAZE出发的普通移动返回FOREST_MOVE待骰，复用原pending/reroll/roll，最终roll增加movement，checkResult=null；固定6右偏，非法偏移STAYED仍付1行动值。新鲜player-view.engineState.movementRulesVersion=2是能力标识，旧批次名不是识别依据。原requestId与body重试不变，不新增路径，不改房间、心跳或卡池。

2026-10-24增量：新增认证`POST /api/v1/games/{gameId}/checks/{checkId}/reroll`（requestId/stateVersion/authorizationRound，无骰点）；原`/checks/{checkId}/roll`在CORE_4新增必传authorizationRound，原actions及pending/player-view路径不变。任务/WORK/DRAW_PARTNER_OFFER先准备后确认。详见[契约、错误码及兼容](EVENT_V2主动投骰与甜贝儿接入说明.md)。未修改客户端或部署。

## 基础信息

本地服务基础地址：

```text
http://localhost:8080/api/v1
```

需要登录的接口应携带访问令牌：

```http
Authorization: Bearer <accessToken>
```

统一响应格式：

```json
{
  "code": 1,
  "msg": "success",
  "errorCode": null,
  "data": {}
}
```

## 1. 基础接口

| 方法 | 路径 | 说明 |
|---|---|---|
| `GET` | `/health` | 健康检查 |
| `GET` | `/health/error` | 测试异常处理 |
| `GET` | `/admission/formal-readiness` | 检查正式游戏数据是否准备完整 |

## 2. 认证接口

| 方法 | 路径 | 认证 | 说明 |
|---|---|---|---|
| `POST` | `/auth/register` | 否 | 注册用户 |
| `POST` | `/auth/login` | 否 | 登录并获取 Token |
| `POST` | `/auth/logout` | 是 | 退出登录 |

注册请求：

```json
{
  "username": "xiaoming",
  "password": "123456",
  "nickname": "小明"
}
```

登录请求：

```json
{
  "username": "xiaoming",
  "password": "123456"
}
```

## 3. 用户与角色接口

| 方法 | 路径 | 认证 | 说明 |
|---|---|---|---|
| `GET` | `/users/me` | 是 | 查询当前登录用户 |
| `GET` | `/characters` | 否 | 查询可用角色列表 |

## 4. 房间接口

| 方法 | 路径 | 认证 | 说明 |
|---|---|---|---|
| `POST` | `/rooms` | 是 | 创建房间 |
| `GET` | `/rooms` | 否 | 分页查询房间 |
| `GET` | `/rooms/{roomId}` | 否 | 查询房间详情 |
| `POST` | `/rooms/{roomId}/join` | 是 | 加入房间 |
| `POST` | `/rooms/{roomId}/leave` | 是 | 离开房间 |
| `POST` | `/rooms/{roomId}/ready` | 是 | 选择角色并准备 |
| `POST` | `/rooms/{roomId}/unready` | 是 | 取消准备 |
| `POST` | `/rooms/{roomId}/start` | 房主 | 开始游戏 |
| `POST` | `/rooms/{roomId}/finish-game` | 房主 | 主动结束对局 |

创建房间：

```json
{
  "roomName": "测试房间",
  "maxPlayers": 4
}
```

查询房间：

```http
GET /api/v1/rooms?status=WAITING&page=1&pageSize=20
```

准备并选择角色：

```json
{
  "selectedCharacterId": 3
}
```

## 5. 地图接口

| 方法 | 路径 | 认证 | 说明 |
|---|---|---|---|
| `GET` | `/maps/main` | 否 | 查询主地图 |
| `GET` | `/games/{gameId}/map` | 否 | 查询指定对局地图 |
| `GET` | `/games/{gameId}/cells/{cellId}` | 是 | 查询对局中的格子详情 |

地图由格子 `MapCell` 和连接边 `MapEdge` 组成。
`/maps/main` 无需登录；正式地图返回 138 个格子、385 条边（其中 98 条 `GAP`）。格子包含 `cellId, cellCode, boardCode, cellName, cellNameText, q, r, interactionTags`，边包含 `edgeId, fromCellId, toCellId, edgeType, edgeTypeText, passable, requiredAbility, requiredAbilityText`。`boardCode` 由 `cellCode` 的 A-L 前缀生成；数组字段无数据时返回空数组。地图异常使用 `MAP_NOT_FOUND`、`MAP_CONFIG_MISSING`、`MAP_DATA_INVALID` 或 `MAP_SCHEMA_MISMATCH`。

## 6. 对局查询接口

| 方法 | 路径 | 认证 | 说明 |
|---|---|---|---|
| `GET` | `/games/{gameId}/player-view` | 是 | 获取完整玩家视图 |
| `GET` | `/games/{gameId}/action-logs` | 是 | 查询行动日志 |
| `GET` | `/games/{gameId}/check-logs` | 是 | 查询检定日志 |
| `GET` | `/games/{gameId}/available-actions?playerId={id}` | 是 | 查询当前可执行行动 |
| `GET` | `/games/{gameId}/players/{playerId}/movable-cells` | 是 | 查询可移动格子 |

日志接口支持限制返回条数：

```http
GET /api/v1/games/100/action-logs?limit=20
GET /api/v1/games/100/check-logs?limit=20
```

## 7. 玩法状态接口

| 方法 | 路径 | 认证 | 说明 |
|---|---|---|---|
| `GET` | `/games/{gameId}/work/current?playerId={id}` | 是 | 查询当前位置工作 |
| `GET` | `/games/{gameId}/shop/current?playerId={id}` | 是 | 查询当前位置商店 |
| `GET` | `/games/{gameId}/items?playerId={id}` | 是 | 查询玩家道具 |
| `GET` | `/games/{gameId}/quests?playerId={id}` | 是 | 查询玩家任务 |
| `GET` | `/games/{gameId}/quest-offers?playerId={id}` | 是 | 查询可领取任务 |
| `GET` | `/games/{gameId}/partners?playerId={id}` | 是 | 查询玩家伙伴 |
| `GET` | `/games/{gameId}/bosses` | 是 | 查询本局 Boss |

这些接口负责读取玩法状态。改变游戏状态的操作统一通过行动接口提交。

## 8. 玩家连接接口

```http
POST /api/v1/games/{gameId}/players/{playerId}/connection?connected=true
Authorization: Bearer <accessToken>
```

| `connected` | 含义 |
|---|---|
| `true` | 玩家已连接 |
| `false` | 玩家已断开 |

该接口返回更新后的玩家视图。

## 9. 统一行动接口

```http
POST /api/v1/games/{gameId}/actions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求格式：

```json
{
  "playerId": 1001,
  "stateVersion": 1,
  "actionType": "MOVE_ONE_STEP",
  "payload": {
    "targetCellId": 25
  }
}
```

| 字段 | 说明 |
|---|---|
| `playerId` | 执行动作的对局玩家 ID |
| `stateVersion` | 客户端当前持有的对局状态版本 |
| `actionType` | 动作类型 |
| `payload` | 不同动作需要的参数 |

### 主要行动类型

| 类型 | 说明 |
|---|---|
| `MOVE_ONE_STEP` | 移动一步 |
| `USE_RAILWAY` | 使用铁路 |
| `END_TURN` | 结束回合 |
| `WORK` | 工作 |
| `SHOP_BUY_ITEM` | 购买道具 |
| `SHOP_SELL_ITEM` | 出售道具 |
| `SHOP_REFRESH` | 刷新商店 |
| `PLAY_ITEM` | 打出道具 |
| `EQUIP_ITEM` | 装备道具 |
| `USE_ITEM` | 使用道具 |
| `UNEQUIP_ITEM` | 卸下道具 |
| `DISCARD_ITEM` | 丢弃道具 |
| `STEAL` | 偷窃 |
| `USE_CHARACTER_SKILL` | 使用角色技能 |
| `USE_PARTNER_SKILL` | 使用伙伴技能 |
| `DRAW_PARTNER_OFFER` | 抽取伙伴候选 |
| `RECRUIT_PARTNER_FROM_OFFER` | 招募候选伙伴 |
| `RECRUIT_PARTNER` | 招募伙伴 |
| `ACCEPT_QUEST` | 接受任务 |
| `REFRESH_QUEST_OFFERS` | 刷新任务 |
| `RESOURCE_EXCHANGE` | 交换资源 |
| `INVESTIGATE` | 调查 |
| `RESOLVE_INVESTIGATION_CARD` | 处理调查卡 |
| `SUBMIT_BOSS_PROGRESS` | 提交 Boss 进度 |
| `USE_BOSS_SKILL` | 使用 Boss 相关技能 |
| `RESOLVE_TURN_START_EFFECT` | 处理回合开始效果 |
| `RESOLVE_BOSS_PENDING_EFFECT` | 处理 Boss 待定效果 |

不同 `actionType` 使用不同的 `payload`，但都通过这一接口提交。

## 10. 常见调用顺序

```text
注册或登录
  -> 查询角色
  -> 创建或加入房间
  -> 选择角色并准备
  -> 房主开始游戏
  -> 获取玩家视图
  -> 查询可用行动
  -> 提交行动
  -> 获取最新玩家视图
  -> 对局结束后离开房间
```

## 11. Controller 源码位置

- `src/main/java/com/ariaplume/es/admission/controller/FormalAdmissionController.java`
- `src/main/java/com/ariaplume/es/auth/controller/AuthController.java`
- `src/main/java/com/ariaplume/es/boss/controller/BossController.java`
- `src/main/java/com/ariaplume/es/character/controller/CharacterController.java`
- `src/main/java/com/ariaplume/es/common/health/HealthController.java`
- `src/main/java/com/ariaplume/es/game/controller/GameController.java`
- `src/main/java/com/ariaplume/es/map/controller/MapController.java`
- `src/main/java/com/ariaplume/es/room/controller/RoomController.java`
- `src/main/java/com/ariaplume/es/user/controller/UserController.java`
