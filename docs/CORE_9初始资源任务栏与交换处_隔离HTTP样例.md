# CORE_9初始资源任务栏与交换处隔离HTTP样例

2026-12-08。仅隔离MySQL真实HTTP，本地未部署。注册登录凭据不保存。配套JSON根verification/databaseKind/samples是证据容器，不是服务端DTO；其中每个response和initial/restored才是原始Result，保留缺失/null和所有字段，不将投影伪装成完整响应。

[完整原始JSON](CORE_9初始资源任务栏与交换处_隔离HTTP样例.json)；[准确契约](CORE_9初始资源任务栏与交换处_接口交接.md)；[验收范围](CORE_9初始资源任务栏与交换处_验收记录.md)。

## 初始资源

原始GET player-view存于samples.initial。以下仅为samples.initial.data.players的实际玩家资源投影，不是完整Result：

```json
[
  {
    "playerId": 5,
    "userId": 16,
    "coins": 3,
    "prestige": 0
  },
  {
    "playerId": 6,
    "userId": 15,
    "coins": 3,
    "prestige": 0
  }
]
```
## coinsToPrestige

真实POST /api/v1/games/3/actions，完整请求：

```json
{
  "actionType": "RESOURCE_EXCHANGE",
  "payload": {
    "groups": 1,
    "direction": "COINS_TO_PRESTIGE"
  },
  "stateVersion": 3,
  "playerId": 6,
  "requestId": "a8ec0780-4e2a-47b6-b17b-92538f4bd104"
}
```
仅投影samples.coinsToPrestige.response.data.resourceExchange（完整GameActionResponse、playerViewState及availableActions均保留在原始JSON）：

```json
{
  "direction": "COINS_TO_PRESTIGE",
  "groups": 1,
  "coinsChange": -3,
  "prestigeChange": 1,
  "socialChange": -2,
  "coinsAfter": 0,
  "prestigeAfter": 1,
  "socialAfter": 0
}
```
## prestigeToCoins

真实POST /api/v1/games/3/actions，完整请求：

```json
{
  "actionType": "RESOURCE_EXCHANGE",
  "payload": {
    "groups": 1,
    "direction": "PRESTIGE_TO_COINS"
  },
  "stateVersion": 6,
  "playerId": 6,
  "requestId": "e391cc4e-93b4-45ec-a45c-a5f4f78b6048"
}
```
仅投影samples.prestigeToCoins.response.data.resourceExchange（完整GameActionResponse、playerViewState及availableActions均保留在原始JSON）：

```json
{
  "direction": "PRESTIGE_TO_COINS",
  "groups": 1,
  "coinsChange": 3,
  "prestigeChange": -1,
  "socialChange": -2,
  "coinsAfter": 3,
  "prestigeAfter": 0,
  "socialAfter": 0
}
```
## 整笔不足拒绝

真实请求：

```json
{
  "actionType": "RESOURCE_EXCHANGE",
  "payload": {
    "groups": 2,
    "direction": "COINS_TO_PRESTIGE"
  },
  "stateVersion": 4,
  "playerId": 6,
  "requestId": "df997b92-aefe-4780-abfd-f37c02bbd9c7"
}
```
完整原始Result：

```json
{
  "code": 0,
  "data": null,
  "errorCode": "RESOURCE_NOT_ENOUGH",
  "msg": "兑换来源余额或社交点不足，整笔未执行"
}
```
测试断言业务版本和余额未改变。原成功请求使用原body/旧stateVersion重放，整个首次Result一致，没有再扣款。

## 应用重启恢复

原始GET player-view位于samples.restored，不是重建游戏；以下仅投影其data.players：

```json
[
  {
    "playerId": 5,
    "coins": 3,
    "prestige": 0
  },
  {
    "playerId": 6,
    "coins": 3,
    "prestige": 0
  }
]
```
注册后未直接写运行金币、位置或进度，真实心跳请求4次。只在隔离初始化为可达测试V23追加EXCHANGE，正式E2/L2由服务级测试，不把本文件写成正式地图HTTP验收。多组、任务栏和连弃等分支为服务级真实事务，不冒充HTTP。未修改客户端、未访问运行库、未部署。
