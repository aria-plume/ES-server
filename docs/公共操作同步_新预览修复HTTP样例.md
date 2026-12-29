# 公共操作同步：新预览修复 HTTP 样例

2026-12-04。本地隔离验收，尚未部署、线上未验收；未修改 Godot。

新OPEN规则不变。本轮重投技能来源及“恢复换flowId→旧CLOSE忽略→关闭当前流程”的完整原始取样见[四项补齐HTTP样例](公共操作同步_四项补齐HTTP样例.md)；这里保留原修复证据，不重写历史JSON。

## 取样来源

- h2：`D:/ES/target/verification-public-preview-fix-20261204/http/preview-fix-h2-7ef64c08-c554-4189-8ee6-183ef30b7b63.json`，真实心跳续约 2 次。
- mysql-innodb：`D:/ES/target/verification-public-preview-fix-20261204/http/preview-fix-mysql-innodb-aa393542-99e7-490a-b5fb-f86bce36bd7b.json`，真实心跳续约 2 次。

通过真实注册、房间、30秒选角和正常移动到天气工厂执行。丹青原配置有4社交，两次打工均在个人第1回合，各支付2社交；没有调高资源、改任务进度或伪造骰点。

|数据源|次序|checkId|个人回合|实际社交费用|准备后剩余社交|实际打工所得金币|
|---|---|---|---|---|---|---|
|h2|1|1|1|2|2|0|
|h2|2|2|1|2|0|0|
|mysql-innodb|1|1|1|2|2|0|
|mysql-innodb|2|2|1|2|0|0|

上表是原件的统计投影，不是HTTP响应。checkId、个人回合及准备后社交取 `samples[previewFix.prepareN].response.data.pendingCheck` / `playerViewState`，费用和所得取 `samples[previewFix.confirmN].response.data.workResult`。两个库中的checkId分别属于各自独立对局。此次四次打工均为真实随机失败，收入0；非零打工所得的snapshot恢复另由H2/MySQL服务级测试验证，未篡改随机结果凑成功。

## 客户端处理

- 新操作使用新requestId：没有原待判定、没有真实关联待奖励时，OPEN只创建PREVIEW；不能显示旧checkId、点数、result或已领取奖励。
- OPEN回执仍是PreviewReceipt，不含pendingCheck或phase。展示内容读后续公共事件payload.preview，或snapshot.view.flows[玩家ID]；新预览无旧结果字段，不是用null占位。
- 已有匹配待判定时恢复原check、点、授权和期限；真实关联待奖励时恢复原候选和FIFO，不能开始无关业务绕过。
- 当前仍打开的结果页刷新/重连用snapshot，保留真实result和actualGains。关闭后snapshot按原关闭契约隐藏内容；没有待判定/待奖励时不能用OPEN复活旧结果。
- 原requestId网络重试保留完整原体，不新建流程；迟到旧CLOSE只作用于旧flow。本批不改变投骰路径、费用、任务主动提交或本人FIFO权限。

## 完整公共 HTTP 取样

下面外层是取样元信息，`response` 为实收完整统一包装，未把提取对象重新包装。GET不发送请求体。完整/actions、confirm请求及回执保留在上面原件的samples中，未伪装成公共操作DTO。

### previewFix.open0

```json
{
  "name": "previewFix.open0",
  "method": "POST",
  "path": "/api/v1/games/1/public-operations/preview/open",
  "requestBody": {
    "actionType": "WORK",
    "attributeType": "MAGIC",
    "requestId": "ce35bc24-48ea-450c-8bff-e2a9e655000d"
  },
  "response": {
    "code": 1,
    "data": {
      "flowId": "9582c30d-6329-4922-9104-2c34de030739",
      "changed": true,
      "operationSeq": 1,
      "cursor": "1:1"
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

### previewFix.result0

```json
{
  "name": "previewFix.result0",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations/snapshot",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "operationSeq": 3,
      "cursor": "1:3",
      "view": {
        "flows": {
          "2": {
            "flowId": "9582c30d-6329-4922-9104-2c34de030739",
            "actorPlayerId": 2,
            "actionType": "WORK",
            "phase": "RESULT",
            "displayOpen": true,
            "lastOperationSeq": 3,
            "preview": {
              "actionType": "WORK",
              "businessType": "WORK",
              "socialCost": 2,
              "speedCost": 0,
              "difficulty": 8,
              "modifier": 0,
              "attributeType": "MAGIC",
              "attributeValue": 2,
              "requiresAttributeSelection": true,
              "canStart": true,
              "unavailableReasonCode": null,
              "title": "打工判定",
              "rule": {
                "attribute_type": "ANY",
                "social_cost": 2,
                "difficulty": 8,
                "reward_coins": 2,
                "required_cell_tag": null
              },
              "attributeOptions": [
                {
                  "attributeType": "STRENGTH",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "SPEED",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "SOCIAL",
                  "attributeValue": 4,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "CHARM",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "MAGIC",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "MIND",
                  "attributeValue": 3,
                  "canSelect": true,
                  "unavailableReason": null
                }
              ]
            },
            "target": {
              "attributeType": "MAGIC"
            },
            "checkId": 1,
            "check": {
              "business_type": "WORK",
              "attribute_type": "MAGIC",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 8,
              "social_cost": 2,
              "status": "COMPLETED",
              "authorization_round": 0,
              "effective_dice": 5,
              "success": false,
              "final_value": 7,
              "fallback_used": false,
              "checkId": 1,
              "cellId": 90000104,
              "expiresAt": "2026-12-04T10:13:53",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 5,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T10:11:53.6182235",
                "origin": "PLAYER"
              }
            },
            "result": {
              "checkResult": {
                "dice": 5,
                "attributeType": "MAGIC",
                "attributeValue": 2,
                "modifier": 0,
                "difficulty": 8,
                "finalValue": 7,
                "success": false
              },
              "workResult": {
                "rewardCoins": 0,
                "socialCost": 2
              },
              "pendingRewardsCreated": [],
              "deckDraws": [],
              "questUpdates": [],
              "actualGains": [],
              "check": {
                "business_type": "WORK",
                "attribute_type": "MAGIC",
                "attribute_value": 2,
                "modifier": 0,
                "difficulty": 8,
                "social_cost": 2,
                "status": "COMPLETED",
                "authorization_round": 0,
                "effective_dice": 5,
                "success": false,
                "final_value": 7,
                "fallback_used": false,
                "checkId": 1,
                "cellId": 90000104,
                "expiresAt": "2026-12-04T10:13:53",
                "diceProtocol": "SERVER_DICE_V1",
                "diceState": "COMPLETED",
                "currentRoll": {
                  "authorizationRound": 0,
                  "effectiveDice": 5,
                  "fixedEffectSource": null,
                  "generatedAt": "2026-12-04T10:11:53.6182235",
                  "origin": "PLAYER"
                }
              }
            },
            "rewards": []
          }
        }
      }
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

### previewFix.close0

```json
{
  "name": "previewFix.close0",
  "method": "POST",
  "path": "/api/v1/games/1/public-operations/preview/close",
  "requestBody": {
    "flowId": "9582c30d-6329-4922-9104-2c34de030739",
    "requestId": "23fb1d41-0933-4467-816a-a4a14789b04a"
  },
  "response": {
    "code": 1,
    "data": {
      "flowId": "9582c30d-6329-4922-9104-2c34de030739",
      "changed": true,
      "operationSeq": 4,
      "cursor": "1:4"
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

### previewFix.open1

```json
{
  "name": "previewFix.open1",
  "method": "POST",
  "path": "/api/v1/games/1/public-operations/preview/open",
  "requestBody": {
    "actionType": "WORK",
    "attributeType": "MAGIC",
    "requestId": "355c24f7-1133-4986-832a-9d81eda2498c"
  },
  "response": {
    "code": 1,
    "data": {
      "flowId": "68c72af4-4516-4a2f-beaf-5faefdb44f3d",
      "changed": true,
      "operationSeq": 5,
      "cursor": "1:5"
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

### previewFix.fresh1

```json
{
  "name": "previewFix.fresh1",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations/snapshot",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "operationSeq": 5,
      "cursor": "1:5",
      "view": {
        "flows": {
          "2": {
            "flowId": "68c72af4-4516-4a2f-beaf-5faefdb44f3d",
            "actorPlayerId": 2,
            "actionType": "WORK",
            "phase": "PREVIEW",
            "displayOpen": true,
            "lastOperationSeq": 5,
            "preview": {
              "actionType": "WORK",
              "businessType": "WORK",
              "socialCost": 2,
              "speedCost": 0,
              "difficulty": 8,
              "modifier": 0,
              "attributeType": "MAGIC",
              "attributeValue": 2,
              "requiresAttributeSelection": true,
              "canStart": true,
              "unavailableReasonCode": null,
              "title": "打工判定",
              "rule": {
                "attribute_type": "ANY",
                "social_cost": 2,
                "difficulty": 8,
                "reward_coins": 2,
                "required_cell_tag": null
              },
              "attributeOptions": [
                {
                  "attributeType": "STRENGTH",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "SPEED",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "SOCIAL",
                  "attributeValue": 4,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "CHARM",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "MAGIC",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "MIND",
                  "attributeValue": 3,
                  "canSelect": true,
                  "unavailableReason": null
                }
              ]
            },
            "target": {
              "attributeType": "MAGIC"
            },
            "rewards": []
          }
        }
      }
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

### previewFix.lateClose

```json
{
  "name": "previewFix.lateClose",
  "method": "POST",
  "path": "/api/v1/games/1/public-operations/preview/close",
  "requestBody": {
    "flowId": "9582c30d-6329-4922-9104-2c34de030739",
    "requestId": "f6fc3e7e-38e8-4d51-b2f2-1b74066e201c"
  },
  "response": {
    "code": 1,
    "data": {
      "flowId": "9582c30d-6329-4922-9104-2c34de030739",
      "changed": false,
      "operationSeq": 6,
      "cursor": "1:6"
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

### previewFix.result1

```json
{
  "name": "previewFix.result1",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations/snapshot",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "operationSeq": 8,
      "cursor": "1:8",
      "view": {
        "flows": {
          "2": {
            "flowId": "68c72af4-4516-4a2f-beaf-5faefdb44f3d",
            "actorPlayerId": 2,
            "actionType": "WORK",
            "phase": "RESULT",
            "displayOpen": true,
            "lastOperationSeq": 8,
            "preview": {
              "actionType": "WORK",
              "businessType": "WORK",
              "socialCost": 2,
              "speedCost": 0,
              "difficulty": 8,
              "modifier": 0,
              "attributeType": "MAGIC",
              "attributeValue": 2,
              "requiresAttributeSelection": true,
              "canStart": true,
              "unavailableReasonCode": null,
              "title": "打工判定",
              "rule": {
                "attribute_type": "ANY",
                "social_cost": 2,
                "difficulty": 8,
                "reward_coins": 2,
                "required_cell_tag": null
              },
              "attributeOptions": [
                {
                  "attributeType": "STRENGTH",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "SPEED",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "SOCIAL",
                  "attributeValue": 4,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "CHARM",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "MAGIC",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "MIND",
                  "attributeValue": 3,
                  "canSelect": true,
                  "unavailableReason": null
                }
              ]
            },
            "target": {
              "attributeType": "MAGIC"
            },
            "checkId": 2,
            "check": {
              "business_type": "WORK",
              "attribute_type": "MAGIC",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 8,
              "social_cost": 2,
              "status": "COMPLETED",
              "authorization_round": 0,
              "effective_dice": 1,
              "success": false,
              "final_value": 3,
              "fallback_used": false,
              "checkId": 2,
              "cellId": 90000104,
              "expiresAt": "2026-12-04T10:13:53",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T10:11:53.9540385",
                "origin": "PLAYER"
              }
            },
            "result": {
              "checkResult": {
                "dice": 1,
                "attributeType": "MAGIC",
                "attributeValue": 2,
                "modifier": 0,
                "difficulty": 8,
                "finalValue": 3,
                "success": false
              },
              "workResult": {
                "rewardCoins": 0,
                "socialCost": 2
              },
              "pendingRewardsCreated": [],
              "deckDraws": [],
              "questUpdates": [],
              "actualGains": [],
              "check": {
                "business_type": "WORK",
                "attribute_type": "MAGIC",
                "attribute_value": 2,
                "modifier": 0,
                "difficulty": 8,
                "social_cost": 2,
                "status": "COMPLETED",
                "authorization_round": 0,
                "effective_dice": 1,
                "success": false,
                "final_value": 3,
                "fallback_used": false,
                "checkId": 2,
                "cellId": 90000104,
                "expiresAt": "2026-12-04T10:13:53",
                "diceProtocol": "SERVER_DICE_V1",
                "diceState": "COMPLETED",
                "currentRoll": {
                  "authorizationRound": 0,
                  "effectiveDice": 1,
                  "fixedEffectSource": null,
                  "generatedAt": "2026-12-04T10:11:53.9540385",
                  "origin": "PLAYER"
                }
              }
            },
            "rewards": []
          }
        }
      }
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

完整边界见[接口定稿](公共操作同步_接口交接.md)，本次测试及未验证范围见[补丁验收](公共操作同步_新预览修复验收.md)。需要用户决策的点：本轮未发现。
