# 公共操作同步：隔离 HTTP 样例

> 红方历史时机说明：旧NEXT_DRAW/ARMED样例不再是现行规则，旧原件不改写。2026-12-10本地改为SKILL_USED影响CURRENT_ROLL，公开最新effectiveDice=6；本轮原始HTTP及验证边界见[红方专项](CORE_9红方当前改点_隔离HTTP样例.md)。轮询v2、关联奖励、游标与关闭契约不变，未部署。

2026-12-04。仅本地隔离数据，尚未部署、线上未验收；未改 Godot。

本轮新增重投技能来源、limit=1完整补读、flowId关闭及跨回合领奖取样见[四项补齐HTTP样例](公共操作同步_四项补齐HTTP样例.md)，验证边界见[四项补齐验收](公共操作同步_四项补齐验收.md)。下列历史响应保持原样，不补造新字段。

本文件保留轮询首轮取样。后续修正的新OPEN/连续两次判定完整取样见[新预览修复HTTP样例](公共操作同步_新预览修复HTTP样例.md)：新OPEN是新预览；仅原待判定/真实待奖励恢复原业务；当前结果页重连读取snapshot，不再按同回合和属性恢复旧结果。

本版替代已撤回的推送/全快照草案样例。历史原始证据仍保留在原 target 目录，不用旧结果充当本轮验证。

取样原件：`D:/ES/target/verification-public-polling-20261204/http/public-b2d7543f-b4ca-4cc2-af53-5a49af1c1e8d.json`。由最终 H2 HTTP 流程注册、房间选角、正常资源与任务获取、四业务投骰、重投、领取/放弃和重启恢复产生。未写运行库，测试持续真实心跳。MySQL验证日志另见[验收记录](公共操作同步_验收记录.md)。

以下每块的外层是取样元信息；**response 才是实际收到的完整 HTTP 统一包装**，未将投影重新包装。GET没有请求体。所有公开投骰字段从 response.data.operations[i].payload.check 或 snapshot 的 response.data.view.flows[玩家ID].check 读取，不解析成私有 PendingCheckVO。

轮询每秒一次、一个在途请求；hasMore立即补页。Page无snapshot，Operation无viewAfter，player-view扩展仅为游标Marker。重投授权后currentRoll省略，再次出点才出现；准备含首点，只播放一次。result.actualGains是本次所得，rewards是待选而非已获得；候选张数不等于claimCount。

## previewOpen

```json
{
  "name": "previewOpen",
  "method": "POST",
  "path": "/api/v1/games/1/public-operations/preview/open",
  "requestBody": {
    "requestId": "92328ca4-c931-45f6-9e4d-6a54d0e5fa15",
    "attributeType": "MAGIC",
    "actionType": "WORK"
  },
  "response": {
    "code": 1,
    "data": {
      "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
      "changed": true,
      "operationSeq": 26,
      "cursor": "1:26"
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## previewClose

```json
{
  "name": "previewClose",
  "method": "POST",
  "path": "/api/v1/games/1/public-operations/preview/close",
  "requestBody": {
    "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
    "requestId": "101f6cc9-9a1d-403a-980b-2b3cf0a85199"
  },
  "response": {
    "code": 1,
    "data": {
      "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
      "changed": true,
      "operationSeq": 27,
      "cursor": "1:27"
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## pendingReopened

```json
{
  "name": "pendingReopened",
  "method": "POST",
  "path": "/api/v1/games/1/public-operations/preview/open",
  "requestBody": {
    "requestId": "de886ed0-53f1-471b-b83b-a0a33575547e",
    "attributeType": "MAGIC",
    "actionType": "WORK"
  },
  "response": {
    "code": 1,
    "data": {
      "flowId": "467f8d87-e045-42b9-b6b9-6b78c727ccc4",
      "changed": true,
      "operationSeq": 29,
      "cursor": "1:29"
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## lateCloseIgnored

```json
{
  "name": "lateCloseIgnored",
  "method": "POST",
  "path": "/api/v1/games/1/public-operations/preview/close",
  "requestBody": {
    "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
    "requestId": "b80378ab-cdd1-4fae-9816-b509bd926919"
  },
  "response": {
    "code": 1,
    "data": {
      "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
      "changed": false,
      "operationSeq": 30,
      "cursor": "1:30"
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## firstActions.QUEST

```json
{
  "name": "firstActions.QUEST",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:0&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:2",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 1,
          "cursor": "1:1",
          "operationId": "59c6ec92-6df4-4f0f-bd9c-0922fc620074",
          "flowId": "8c27a1e6-2556-4901-bea7-6e7e3ad8e70b",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_OPENED",
          "origin": "PLAYER",
          "payload": {
            "preview": {
              "actionType": "QUEST_SOCIAL_CHECK",
              "businessType": "QUEST",
              "socialCost": 2,
              "speedCost": 0,
              "difficulty": 7,
              "modifier": 0,
              "attributeType": "SOCIAL",
              "attributeValue": 2,
              "requiresAttributeSelection": false,
              "canStart": true,
              "unavailableReasonCode": null,
              "questId": 113,
              "playerQuestId": 1,
              "content": "到方糖屋成功进行一次≥7的社交判定，判定一次消耗2社交点",
              "title": "任务判定",
              "attributeOptions": [
                {
                  "attributeType": "SOCIAL",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                }
              ]
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:43.090224"
        },
        {
          "gameId": 1,
          "operationSeq": 2,
          "cursor": "1:2",
          "operationId": "848b2e86-0970-4f4b-9862-aedbb0dfba93",
          "flowId": "8c27a1e6-2556-4901-bea7-6e7e3ad8e70b",
          "actorPlayerId": 2,
          "operationType": "CHECK_PREPARED",
          "origin": "PLAYER",
          "payload": {
            "actionType": "QUEST_SOCIAL_CHECK",
            "deckDraws": [],
            "questUpdates": [
              {
                "playerQuestId": 1,
                "questId": 113,
                "questName": "软糖派对",
                "progress": 0,
                "targetCount": 1,
                "status": "IN_PROGRESS",
                "statusText": "IN_PROGRESS",
                "rewardCoins": 0,
                "rewardPrestige": 0,
                "rewardItemCount": 0,
                "objectivesStatus": "SUPPORTED",
                "objectives": [
                  {
                    "objectiveKey": "OFFICIAL_QUEST_013:MAIN",
                    "text": "到方糖屋成功进行一次≥7的社交判定，判定一次消耗2社交点",
                    "completed": false,
                    "currentValue": 0,
                    "requiredValue": 1,
                    "unit": "次",
                    "successful": null,
                    "stateAvailable": true
                  }
                ],
                "conditions": [
                  {
                    "conditionKey": "CURRENT_LOCATION",
                    "text": "当前位于任务指定地点",
                    "satisfied": true
                  }
                ]
              }
            ],
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "QUEST",
              "attribute_type": "SOCIAL",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 7,
              "social_cost": 2,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 1,
              "cellId": 90000107,
              "expiresAt": "2026-12-04T09:12:43",
              "playerQuestId": 1,
              "questId": 113,
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 6,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:43.1317399",
                "origin": "PLAYER"
              },
              "questFace": {
                "id": 113,
                "quest_code": "OFFICIAL_QUEST_013",
                "quest_name": "软糖派对",
                "description": "到方糖屋成功进行一次≥7的社交判定，判定一次消耗2社交点",
                "reward_text": "+2声望",
                "location_text": "方糖屋"
              }
            },
            "baseCost": {
              "social": 2,
              "speed": 0
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:43.163429"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## firstActions.PARTNER_RECRUIT

```json
{
  "name": "firstActions.PARTNER_RECRUIT",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:33&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:35",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 34,
          "cursor": "1:34",
          "operationId": "d09149b0-05a8-4b5a-94d5-6fa89dd39a80",
          "flowId": "1dbd8cb7-048e-411d-ac3e-9c3be36f0742",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_OPENED",
          "origin": "PLAYER",
          "payload": {
            "preview": {
              "actionType": "DRAW_PARTNER_OFFER",
              "businessType": "PARTNER_RECRUIT",
              "socialCost": 2,
              "speedCost": 0,
              "difficulty": 0,
              "modifier": 0,
              "attributeType": "SOCIAL",
              "attributeValue": 2,
              "requiresAttributeSelection": false,
              "canStart": true,
              "unavailableReasonCode": null,
              "title": "伙伴招募判定",
              "attributeOptions": [
                {
                  "attributeType": "SOCIAL",
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                }
              ]
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.438719"
        },
        {
          "gameId": 1,
          "operationSeq": 35,
          "cursor": "1:35",
          "operationId": "662cd60e-463d-465b-b6ae-aa2e4d770262",
          "flowId": "1dbd8cb7-048e-411d-ac3e-9c3be36f0742",
          "actorPlayerId": 2,
          "operationType": "CHECK_PREPARED",
          "origin": "PLAYER",
          "payload": {
            "actionType": "DRAW_PARTNER_OFFER",
            "deckDraws": [],
            "questUpdates": [],
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "PARTNER_RECRUIT",
              "attribute_type": "SOCIAL",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 0,
              "social_cost": 2,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 8,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 6,
                "fixedEffectSource": "PREPARED_OVERRIDE",
                "generatedAt": "2026-12-04T09:10:46.4512384",
                "origin": "PLAYER"
              }
            },
            "baseCost": {
              "social": 2,
              "speed": 0
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.457801"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## firstActions.FOREST_MOVE

```json
{
  "name": "firstActions.FOREST_MOVE",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:39&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:41",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 40,
          "cursor": "1:40",
          "operationId": "769b7de3-8036-4949-b1e5-db4c59df132a",
          "flowId": "fe96a6c8-88cd-42b5-98aa-dcdcb9105692",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_OPENED",
          "origin": "PLAYER",
          "payload": {
            "preview": {
              "actionType": "MOVE_ONE_STEP",
              "businessType": "FOREST_MOVE",
              "socialCost": 0,
              "speedCost": 1,
              "difficulty": null,
              "modifier": null,
              "attributeType": null,
              "attributeValue": null,
              "requiresAttributeSelection": false,
              "canStart": true,
              "unavailableReasonCode": null,
              "title": "森林方向骰",
              "attributeOptions": [],
              "movement": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000101,
                "directionIndex": 4,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.833882"
        },
        {
          "gameId": 1,
          "operationSeq": 41,
          "cursor": "1:41",
          "operationId": "59898826-93b8-4ce0-a913-d82a15e8521e",
          "flowId": "fe96a6c8-88cd-42b5-98aa-dcdcb9105692",
          "actorPlayerId": 2,
          "operationType": "CHECK_PREPARED",
          "origin": "PLAYER",
          "payload": {
            "actionType": "MOVE_ONE_STEP",
            "deckDraws": [],
            "questUpdates": [],
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "FOREST_MOVE",
              "attribute_type": null,
              "attribute_value": null,
              "modifier": null,
              "difficulty": null,
              "social_cost": 0,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 9,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 3,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:46.8459869",
                "origin": "PLAYER"
              },
              "direction": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000101,
                "directionIndex": 4,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "baseCost": {
              "social": 0,
              "speed": 1
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.870506"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## forestRerollAuthorized

```json
{
  "name": "forestRerollAuthorized",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:41&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:42",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 42,
          "cursor": "1:42",
          "operationId": "66931ab4-c5ee-46ec-aeee-de6a4134f984",
          "flowId": "fe96a6c8-88cd-42b5-98aa-dcdcb9105692",
          "actorPlayerId": 2,
          "operationType": "REROLL_AUTHORIZED",
          "origin": "PLAYER",
          "payload": {
            "socialSpent": 0,
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "FOREST_MOVE",
              "attribute_type": null,
              "attribute_value": null,
              "modifier": null,
              "difficulty": null,
              "social_cost": 0,
              "status": "WAITING_ROLL",
              "authorization_round": 1,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 9,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "WAITING_DRAW",
              "direction": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000101,
                "directionIndex": 4,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.908015"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## forestDrawGenerated

```json
{
  "name": "forestDrawGenerated",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:42&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:43",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 43,
          "cursor": "1:43",
          "operationId": "62e51f8e-b6bf-4855-9ecb-b4571b98f972",
          "flowId": "fe96a6c8-88cd-42b5-98aa-dcdcb9105692",
          "actorPlayerId": 2,
          "operationType": "DICE_GENERATED",
          "origin": "PLAYER",
          "payload": {
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "FOREST_MOVE",
              "attribute_type": null,
              "attribute_value": null,
              "modifier": null,
              "difficulty": null,
              "social_cost": 0,
              "status": "WAITING_ROLL",
              "authorization_round": 1,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 9,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 1,
                "effectiveDice": 5,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:46.9345257",
                "origin": "PLAYER"
              },
              "direction": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000101,
                "directionIndex": 4,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.937524"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## confirm.FOREST_MOVE

```json
{
  "name": "confirm.FOREST_MOVE",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:43&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:44",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 44,
          "cursor": "1:44",
          "operationId": "70748a00-0b76-465f-a5c2-e18e22bdd1ef",
          "flowId": "fe96a6c8-88cd-42b5-98aa-dcdcb9105692",
          "actorPlayerId": 2,
          "operationType": "CHECK_RESOLVED",
          "origin": "PLAYER",
          "payload": {
            "movement": {
              "movementOutcome": "MOVED",
              "requestedTargetCellId": 90000101,
              "actualTargetCellId": 90000101,
              "fromCellId": 90000103,
              "fromCellCode": "V23",
              "fromCellName": "伙伴招募处",
              "requestedTargetCellCode": "V21",
              "requestedTargetCellName": "市政厅",
              "actualTargetCellCode": "V21",
              "actualTargetCellName": "市政厅",
              "costSpeed": 1,
              "costCoins": 0
            },
            "pendingRewardsCreated": [],
            "deckDraws": [],
            "questUpdates": [],
            "actualGains": [],
            "check": {
              "business_type": "FOREST_MOVE",
              "attribute_type": null,
              "attribute_value": null,
              "modifier": null,
              "difficulty": null,
              "social_cost": 0,
              "status": "COMPLETED",
              "authorization_round": 1,
              "effective_dice": 5,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 9,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 1,
                "effectiveDice": 5,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:46.9345257",
                "origin": "PLAYER"
              },
              "direction": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000101,
                "directionIndex": 4,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.963034"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## confirm.PARTNER_RECRUIT

```json
{
  "name": "confirm.PARTNER_RECRUIT",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:35&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:37",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 36,
          "cursor": "1:36",
          "operationId": "7b11347c-743f-4c45-8259-6a0aba09bee1",
          "flowId": "1dbd8cb7-048e-411d-ac3e-9c3be36f0742",
          "actorPlayerId": 2,
          "operationType": "CANDIDATES_REVEALED",
          "origin": "PLAYER",
          "payload": {
            "reward": {
              "rewardId": 2,
              "ownerPlayerId": 2,
              "queueSeq": 2,
              "kind": "PARTNER",
              "sourceType": "PARTNER_RECRUIT",
              "sourceId": 1,
              "claimCount": 1,
              "drawResult": {
                "deckType": "PARTNER",
                "source": "PARTNER_RECRUIT",
                "requestedCount": 3,
                "actualCount": 3,
                "shortage": false,
                "shortageCode": null,
                "message": null
              },
              "candidates": [
                {
                  "cardId": 6,
                  "partnerId": 45,
                  "face": {
                    "id": 45,
                    "partner_code": "SWEETIE_BELLE",
                    "partner_name": "甜贝儿",
                    "description": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                    "attr_strength": "-",
                    "attr_speed": "-",
                    "attr_social": "-",
                    "attr_charm": "5",
                    "attr_magic": "3",
                    "attr_mind": "4",
                    "recruit_condition": "花费4声望或花费一个蝴蝶结",
                    "skill_one": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                    "skill_two": null,
                    "bond_skill": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                    "attributes": [
                      {
                        "attr_strength": "-",
                        "attr_speed": "-",
                        "attr_social": "-",
                        "attr_charm": "5",
                        "attr_magic": "3",
                        "attr_mind": "4"
                      }
                    ],
                    "skills": [
                      {
                        "skill_text": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                        "effect_id": "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN"
                      }
                    ]
                  }
                },
                {
                  "cardId": 3,
                  "partnerId": 36,
                  "face": {
                    "id": 36,
                    "partner_code": "CHEESE_SANDWICH",
                    "partner_name": "起司派",
                    "description": "派对策划师：你招募伙伴时，花费的声望-1 | 派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1",
                    "attr_strength": "-",
                    "attr_speed": "3",
                    "attr_social": "5",
                    "attr_charm": "-",
                    "attr_magic": "-",
                    "attr_mind": "-",
                    "recruit_condition": "花费3声望或花费一个杂物",
                    "skill_one": "派对策划师：你招募伙伴时，花费的声望-1",
                    "skill_two": null,
                    "bond_skill": "派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1",
                    "attributes": [
                      {
                        "attr_strength": "-",
                        "attr_speed": "3",
                        "attr_social": "5",
                        "attr_charm": "-",
                        "attr_magic": "-",
                        "attr_mind": "-"
                      }
                    ],
                    "skills": [
                      {
                        "skill_text": "派对策划师：你招募伙伴时，花费的声望-1",
                        "effect_id": "CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1"
                      }
                    ]
                  }
                },
                {
                  "cardId": 4,
                  "partnerId": 37,
                  "face": {
                    "id": 37,
                    "partner_code": "BIG_MAC",
                    "partner_name": "大麦",
                    "description": "得力干将：在你完成一个任务后，额外获得2金币 | 苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1",
                    "attr_strength": "6",
                    "attr_speed": "3",
                    "attr_social": "-",
                    "attr_charm": "-",
                    "attr_magic": "-",
                    "attr_mind": "-",
                    "recruit_condition": "花费3声望或花费5金币",
                    "skill_one": "得力干将：在你完成一个任务后，额外获得2金币",
                    "skill_two": null,
                    "bond_skill": "苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1",
                    "attributes": [
                      {
                        "attr_strength": "6",
                        "attr_speed": "3",
                        "attr_social": "-",
                        "attr_charm": "-",
                        "attr_magic": "-",
                        "attr_mind": "-"
                      }
                    ],
                    "skills": [
                      {
                        "skill_text": "得力干将：在你完成一个任务后，额外获得2金币",
                        "effect_id": "BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2"
                      },
                      {
                        "skill_text": "苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1",
                        "effect_id": "APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1"
                      }
                    ]
                  }
                }
              ]
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.528347"
        },
        {
          "gameId": 1,
          "operationSeq": 37,
          "cursor": "1:37",
          "operationId": "99a96dd4-5631-4995-b202-fa2e5024cca2",
          "flowId": "1dbd8cb7-048e-411d-ac3e-9c3be36f0742",
          "actorPlayerId": 2,
          "operationType": "CHECK_RESOLVED",
          "origin": "PLAYER",
          "payload": {
            "partnerOfferId": 1,
            "checkResult": {
              "dice": 6,
              "attributeType": "SOCIAL",
              "attributeValue": 2,
              "modifier": 0,
              "difficulty": 0,
              "finalValue": 8,
              "success": true
            },
            "pendingRewardsCreated": [
              {
                "rewardId": 2,
                "kind": "PARTNER",
                "sourceType": "PARTNER_RECRUIT",
                "sourceId": 1,
                "claimCount": 1
              }
            ],
            "deckDraws": [
              {
                "deckType": "PARTNER",
                "source": "PARTNER_RECRUIT",
                "requestedCount": 3,
                "actualCount": 3,
                "shortage": false,
                "shortageCode": null,
                "message": null,
                "drawBatchId": "66724ea8-87b2-4ecc-b53b-099b3e146026"
              }
            ],
            "questUpdates": [],
            "actualGains": [],
            "check": {
              "business_type": "PARTNER_RECRUIT",
              "attribute_type": "SOCIAL",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 0,
              "social_cost": 2,
              "status": "COMPLETED",
              "authorization_round": 0,
              "effective_dice": 6,
              "success": true,
              "final_value": 8,
              "fallback_used": false,
              "checkId": 8,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 6,
                "fixedEffectSource": "PREPARED_OVERRIDE",
                "generatedAt": "2026-12-04T09:10:46.4512384",
                "origin": "PLAYER"
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.570595"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## workResultRecovery

```json
{
  "name": "workResultRecovery",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations/snapshot",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "operationSeq": 32,
      "cursor": "1:32",
      "view": {
        "flows": {
          "2": {
            "flowId": "467f8d87-e045-42b9-b6b9-6b78c727ccc4",
            "actorPlayerId": 2,
            "actionType": "WORK",
            "phase": "RESULT",
            "displayOpen": true,
            "lastOperationSeq": 32,
            "target": {
              "attributeType": "MAGIC"
            },
            "checkId": 7,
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
              "checkId": 7,
              "cellId": 90000104,
              "expiresAt": "2026-12-04T09:12:44",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:44.8971731",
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
                "checkId": 7,
                "cellId": 90000104,
                "expiresAt": "2026-12-04T09:12:44",
                "diceProtocol": "SERVER_DICE_V1",
                "diceState": "COMPLETED",
                "currentRoll": {
                  "authorizationRound": 0,
                  "effectiveDice": 1,
                  "fixedEffectSource": null,
                  "generatedAt": "2026-12-04T09:10:44.8971731",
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

## REWARD_CLAIMED

```json
{
  "name": "REWARD_CLAIMED",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:35&limit=7",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:42",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 36,
          "cursor": "1:36",
          "operationId": "7b11347c-743f-4c45-8259-6a0aba09bee1",
          "flowId": "1dbd8cb7-048e-411d-ac3e-9c3be36f0742",
          "actorPlayerId": 2,
          "operationType": "CANDIDATES_REVEALED",
          "origin": "PLAYER",
          "payload": {
            "reward": {
              "rewardId": 2,
              "ownerPlayerId": 2,
              "queueSeq": 2,
              "kind": "PARTNER",
              "sourceType": "PARTNER_RECRUIT",
              "sourceId": 1,
              "claimCount": 1,
              "drawResult": {
                "deckType": "PARTNER",
                "source": "PARTNER_RECRUIT",
                "requestedCount": 3,
                "actualCount": 3,
                "shortage": false,
                "shortageCode": null,
                "message": null
              },
              "candidates": [
                {
                  "cardId": 6,
                  "partnerId": 45,
                  "face": {
                    "id": 45,
                    "partner_code": "SWEETIE_BELLE",
                    "partner_name": "甜贝儿",
                    "description": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                    "attr_strength": "-",
                    "attr_speed": "-",
                    "attr_social": "-",
                    "attr_charm": "5",
                    "attr_magic": "3",
                    "attr_mind": "4",
                    "recruit_condition": "花费4声望或花费一个蝴蝶结",
                    "skill_one": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                    "skill_two": null,
                    "bond_skill": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                    "attributes": [
                      {
                        "attr_strength": "-",
                        "attr_speed": "-",
                        "attr_social": "-",
                        "attr_charm": "5",
                        "attr_magic": "3",
                        "attr_mind": "4"
                      }
                    ],
                    "skills": [
                      {
                        "skill_text": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                        "effect_id": "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN"
                      }
                    ]
                  }
                },
                {
                  "cardId": 3,
                  "partnerId": 36,
                  "face": {
                    "id": 36,
                    "partner_code": "CHEESE_SANDWICH",
                    "partner_name": "起司派",
                    "description": "派对策划师：你招募伙伴时，花费的声望-1 | 派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1",
                    "attr_strength": "-",
                    "attr_speed": "3",
                    "attr_social": "5",
                    "attr_charm": "-",
                    "attr_magic": "-",
                    "attr_mind": "-",
                    "recruit_condition": "花费3声望或花费一个杂物",
                    "skill_one": "派对策划师：你招募伙伴时，花费的声望-1",
                    "skill_two": null,
                    "bond_skill": "派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1",
                    "attributes": [
                      {
                        "attr_strength": "-",
                        "attr_speed": "3",
                        "attr_social": "5",
                        "attr_charm": "-",
                        "attr_magic": "-",
                        "attr_mind": "-"
                      }
                    ],
                    "skills": [
                      {
                        "skill_text": "派对策划师：你招募伙伴时，花费的声望-1",
                        "effect_id": "CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1"
                      }
                    ]
                  }
                },
                {
                  "cardId": 4,
                  "partnerId": 37,
                  "face": {
                    "id": 37,
                    "partner_code": "BIG_MAC",
                    "partner_name": "大麦",
                    "description": "得力干将：在你完成一个任务后，额外获得2金币 | 苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1",
                    "attr_strength": "6",
                    "attr_speed": "3",
                    "attr_social": "-",
                    "attr_charm": "-",
                    "attr_magic": "-",
                    "attr_mind": "-",
                    "recruit_condition": "花费3声望或花费5金币",
                    "skill_one": "得力干将：在你完成一个任务后，额外获得2金币",
                    "skill_two": null,
                    "bond_skill": "苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1",
                    "attributes": [
                      {
                        "attr_strength": "6",
                        "attr_speed": "3",
                        "attr_social": "-",
                        "attr_charm": "-",
                        "attr_magic": "-",
                        "attr_mind": "-"
                      }
                    ],
                    "skills": [
                      {
                        "skill_text": "得力干将：在你完成一个任务后，额外获得2金币",
                        "effect_id": "BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2"
                      },
                      {
                        "skill_text": "苹果家族：你每有一个苹果家族成员，在甜苹果园打工获得的金币+1",
                        "effect_id": "APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1"
                      }
                    ]
                  }
                }
              ]
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.528347"
        },
        {
          "gameId": 1,
          "operationSeq": 37,
          "cursor": "1:37",
          "operationId": "99a96dd4-5631-4995-b202-fa2e5024cca2",
          "flowId": "1dbd8cb7-048e-411d-ac3e-9c3be36f0742",
          "actorPlayerId": 2,
          "operationType": "CHECK_RESOLVED",
          "origin": "PLAYER",
          "payload": {
            "partnerOfferId": 1,
            "checkResult": {
              "dice": 6,
              "attributeType": "SOCIAL",
              "attributeValue": 2,
              "modifier": 0,
              "difficulty": 0,
              "finalValue": 8,
              "success": true
            },
            "pendingRewardsCreated": [
              {
                "rewardId": 2,
                "kind": "PARTNER",
                "sourceType": "PARTNER_RECRUIT",
                "sourceId": 1,
                "claimCount": 1
              }
            ],
            "deckDraws": [
              {
                "deckType": "PARTNER",
                "source": "PARTNER_RECRUIT",
                "requestedCount": 3,
                "actualCount": 3,
                "shortage": false,
                "shortageCode": null,
                "message": null,
                "drawBatchId": "66724ea8-87b2-4ecc-b53b-099b3e146026"
              }
            ],
            "questUpdates": [],
            "actualGains": [],
            "check": {
              "business_type": "PARTNER_RECRUIT",
              "attribute_type": "SOCIAL",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 0,
              "social_cost": 2,
              "status": "COMPLETED",
              "authorization_round": 0,
              "effective_dice": 6,
              "success": true,
              "final_value": 8,
              "fallback_used": false,
              "checkId": 8,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 6,
                "fixedEffectSource": "PREPARED_OVERRIDE",
                "generatedAt": "2026-12-04T09:10:46.4512384",
                "origin": "PLAYER"
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.570595"
        },
        {
          "gameId": 1,
          "operationSeq": 38,
          "cursor": "1:38",
          "operationId": "6b1ac557-2c8a-4e2a-8b8b-9bcc80d01694",
          "flowId": "1dbd8cb7-048e-411d-ac3e-9c3be36f0742",
          "actorPlayerId": 2,
          "operationType": "REWARD_CLAIMED",
          "origin": "PLAYER",
          "payload": {
            "rewardId": 2,
            "kind": "PARTNER",
            "claimCount": 1,
            "actualGains": [
              {
                "content": {
                  "cardId": 6,
                  "partnerId": 45,
                  "face": {
                    "id": 45,
                    "partner_code": "SWEETIE_BELLE",
                    "partner_name": "甜贝儿",
                    "description": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                    "attr_strength": "-",
                    "attr_speed": "-",
                    "attr_social": "-",
                    "attr_charm": "5",
                    "attr_magic": "3",
                    "attr_mind": "4",
                    "recruit_condition": "花费4声望或花费一个蝴蝶结",
                    "skill_one": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                    "skill_two": null,
                    "bond_skill": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                    "attributes": [
                      {
                        "attr_strength": "-",
                        "attr_speed": "-",
                        "attr_social": "-",
                        "attr_charm": "5",
                        "attr_magic": "3",
                        "attr_mind": "4"
                      }
                    ],
                    "skills": [
                      {
                        "skill_text": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                        "effect_id": "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN"
                      }
                    ]
                  },
                  "playerPartnerId": 1
                },
                "type": "PARTNER",
                "quantity": 1
              }
            ],
            "selected": {
              "cardId": 6,
              "partnerId": 45,
              "face": {
                "id": 45,
                "partner_code": "SWEETIE_BELLE",
                "partner_name": "甜贝儿",
                "description": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                "attr_strength": "-",
                "attr_speed": "-",
                "attr_social": "-",
                "attr_charm": "5",
                "attr_magic": "3",
                "attr_mind": "4",
                "recruit_condition": "花费4声望或花费一个蝴蝶结",
                "skill_one": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                "skill_two": null,
                "bond_skill": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                "attributes": [
                  {
                    "attr_strength": "-",
                    "attr_speed": "-",
                    "attr_social": "-",
                    "attr_charm": "5",
                    "attr_magic": "3",
                    "attr_mind": "4"
                  }
                ],
                "skills": [
                  {
                    "skill_text": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                    "effect_id": "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN"
                  }
                ]
              },
              "playerPartnerId": 1
            },
            "payment": {
              "method": "DEFAULT_PRESTIGE",
              "conditionIndex": 1,
              "playerItemId": null,
              "cost": {
                "coins": 0,
                "prestige": 4,
                "social": 0,
                "itemQuantity": 0
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.732305"
        },
        {
          "gameId": 1,
          "operationSeq": 39,
          "cursor": "1:39",
          "operationId": "502e3187-819e-453e-948b-b71f3b1434d6",
          "flowId": "1dbd8cb7-048e-411d-ac3e-9c3be36f0742",
          "actorPlayerId": 2,
          "operationType": "FLOW_TERMINATED",
          "origin": "SYSTEM",
          "payload": {
            "reason": "TURN_CHANGED",
            "displayOpen": false
          },
          "createdAt": "2026-12-04T09:10:46.769605"
        },
        {
          "gameId": 1,
          "operationSeq": 40,
          "cursor": "1:40",
          "operationId": "769b7de3-8036-4949-b1e5-db4c59df132a",
          "flowId": "fe96a6c8-88cd-42b5-98aa-dcdcb9105692",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_OPENED",
          "origin": "PLAYER",
          "payload": {
            "preview": {
              "actionType": "MOVE_ONE_STEP",
              "businessType": "FOREST_MOVE",
              "socialCost": 0,
              "speedCost": 1,
              "difficulty": null,
              "modifier": null,
              "attributeType": null,
              "attributeValue": null,
              "requiresAttributeSelection": false,
              "canStart": true,
              "unavailableReasonCode": null,
              "title": "森林方向骰",
              "attributeOptions": [],
              "movement": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000101,
                "directionIndex": 4,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.833882"
        },
        {
          "gameId": 1,
          "operationSeq": 41,
          "cursor": "1:41",
          "operationId": "59898826-93b8-4ce0-a913-d82a15e8521e",
          "flowId": "fe96a6c8-88cd-42b5-98aa-dcdcb9105692",
          "actorPlayerId": 2,
          "operationType": "CHECK_PREPARED",
          "origin": "PLAYER",
          "payload": {
            "actionType": "MOVE_ONE_STEP",
            "deckDraws": [],
            "questUpdates": [],
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "FOREST_MOVE",
              "attribute_type": null,
              "attribute_value": null,
              "modifier": null,
              "difficulty": null,
              "social_cost": 0,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 9,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 3,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:46.8459869",
                "origin": "PLAYER"
              },
              "direction": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000101,
                "directionIndex": 4,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "baseCost": {
              "social": 0,
              "speed": 1
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.870506"
        },
        {
          "gameId": 1,
          "operationSeq": 42,
          "cursor": "1:42",
          "operationId": "66931ab4-c5ee-46ec-aeee-de6a4134f984",
          "flowId": "fe96a6c8-88cd-42b5-98aa-dcdcb9105692",
          "actorPlayerId": 2,
          "operationType": "REROLL_AUTHORIZED",
          "origin": "PLAYER",
          "payload": {
            "socialSpent": 0,
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "FOREST_MOVE",
              "attribute_type": null,
              "attribute_value": null,
              "modifier": null,
              "difficulty": null,
              "social_cost": 0,
              "status": "WAITING_ROLL",
              "authorization_round": 1,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 9,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:46",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "WAITING_DRAW",
              "direction": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000101,
                "directionIndex": 4,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.908015"
        }
      ],
      "hasMore": true
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## REWARD_ABANDONED

```json
{
  "name": "REWARD_ABANDONED",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:21&limit=7",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:28",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 22,
          "cursor": "1:22",
          "operationId": "c8e59bbb-1601-4e0a-bca1-05cfb63e299e",
          "flowId": "0c9f21fb-bc13-4096-b568-d617306a141d",
          "actorPlayerId": 2,
          "operationType": "REWARD_ABANDONED",
          "origin": "PLAYER",
          "payload": {
            "rewardId": 1,
            "kind": "ITEM",
            "claimCount": 0,
            "actualGains": [],
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:44.626716"
        },
        {
          "gameId": 1,
          "operationSeq": 23,
          "cursor": "1:23",
          "operationId": "04a7cc09-dde1-406b-809b-423e40bb3ccd",
          "flowId": "a68459b6-4a20-4633-8e27-42c2196524fc",
          "actorPlayerId": 2,
          "operationType": "CHECK_PREPARED",
          "origin": "PLAYER",
          "payload": {
            "actionType": "MOVE_ONE_STEP",
            "deckDraws": [],
            "questUpdates": [],
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "FOREST_MOVE",
              "attribute_type": null,
              "attribute_value": null,
              "modifier": null,
              "difficulty": null,
              "social_cost": 0,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 6,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:44",
              "diceProtocol": null,
              "direction": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000104,
                "directionIndex": 3,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "baseCost": {
              "social": 0,
              "speed": 1
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:44.71319"
        },
        {
          "gameId": 1,
          "operationSeq": 24,
          "cursor": "1:24",
          "operationId": "f8e3dc41-b811-4833-b1c0-9550142e2782",
          "flowId": "a68459b6-4a20-4633-8e27-42c2196524fc",
          "actorPlayerId": 2,
          "operationType": "CHECK_RESOLVED",
          "origin": "PLAYER",
          "payload": {
            "movement": {
              "movementOutcome": "MOVED",
              "requestedTargetCellId": 90000104,
              "actualTargetCellId": 90000104,
              "fromCellId": 90000103,
              "fromCellCode": "V23",
              "fromCellName": "伙伴招募处",
              "requestedTargetCellCode": "V24",
              "requestedTargetCellName": "天气工厂",
              "actualTargetCellCode": "V24",
              "actualTargetCellName": "天气工厂",
              "costSpeed": 1,
              "costCoins": 0
            },
            "deckDraws": [],
            "questUpdates": [],
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "FOREST_MOVE",
              "attribute_type": null,
              "attribute_value": null,
              "modifier": null,
              "difficulty": null,
              "social_cost": 0,
              "status": "COMPLETED",
              "authorization_round": 0,
              "effective_dice": 3,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 6,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T09:12:44",
              "diceProtocol": null,
              "direction": {
                "fromCellId": 90000103,
                "requestedTargetCellId": 90000104,
                "directionIndex": 3,
                "costSpeed": 1,
                "costCoins": 0
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:44.731758"
        },
        {
          "gameId": 1,
          "operationSeq": 25,
          "cursor": "1:25",
          "operationId": "2169ff64-1002-4457-9f3d-67f2fd3d890a",
          "flowId": "a68459b6-4a20-4633-8e27-42c2196524fc",
          "actorPlayerId": 2,
          "operationType": "FLOW_TERMINATED",
          "origin": "SYSTEM",
          "payload": {
            "reason": "TURN_CHANGED",
            "displayOpen": false
          },
          "createdAt": "2026-12-04T09:10:44.767276"
        },
        {
          "gameId": 1,
          "operationSeq": 26,
          "cursor": "1:26",
          "operationId": "f3d3fad9-8727-4708-8d94-b6f43a11d020",
          "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_OPENED",
          "origin": "PLAYER",
          "payload": {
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
                  "attributeValue": 3,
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
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "CHARM",
                  "attributeValue": 3,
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
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                }
              ]
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:44.87605"
        },
        {
          "gameId": 1,
          "operationSeq": 27,
          "cursor": "1:27",
          "operationId": "39a3f865-a0f8-4d5c-9f5c-9119188acb21",
          "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_CLOSED",
          "origin": "PLAYER",
          "payload": {
            "reason": "CLOSED",
            "displayOpen": false
          },
          "createdAt": "2026-12-04T09:10:44.889167"
        },
        {
          "gameId": 1,
          "operationSeq": 28,
          "cursor": "1:28",
          "operationId": "e8da7afa-7dac-4912-ba88-2f0eda8bb23e",
          "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
          "actorPlayerId": 2,
          "operationType": "CHECK_PREPARED",
          "origin": "PLAYER",
          "payload": {
            "actionType": "WORK",
            "deckDraws": [],
            "questUpdates": [],
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "WORK",
              "attribute_type": "MAGIC",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 8,
              "social_cost": 2,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 7,
              "cellId": 90000104,
              "expiresAt": "2026-12-04T09:12:44",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:44.8971731",
                "origin": "PLAYER"
              }
            },
            "baseCost": {
              "social": 2,
              "speed": 0
            },
            "displayOpen": false
          },
          "createdAt": "2026-12-04T09:10:44.904334"
        }
      ],
      "hasMore": true
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## firstActions.WORK

```json
{
  "name": "firstActions.WORK",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:25&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:30",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 26,
          "cursor": "1:26",
          "operationId": "f3d3fad9-8727-4708-8d94-b6f43a11d020",
          "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_OPENED",
          "origin": "PLAYER",
          "payload": {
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
                  "attributeValue": 3,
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
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                },
                {
                  "attributeType": "CHARM",
                  "attributeValue": 3,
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
                  "attributeValue": 2,
                  "canSelect": true,
                  "unavailableReason": null
                }
              ]
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:44.87605"
        },
        {
          "gameId": 1,
          "operationSeq": 27,
          "cursor": "1:27",
          "operationId": "39a3f865-a0f8-4d5c-9f5c-9119188acb21",
          "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_CLOSED",
          "origin": "PLAYER",
          "payload": {
            "reason": "CLOSED",
            "displayOpen": false
          },
          "createdAt": "2026-12-04T09:10:44.889167"
        },
        {
          "gameId": 1,
          "operationSeq": 28,
          "cursor": "1:28",
          "operationId": "e8da7afa-7dac-4912-ba88-2f0eda8bb23e",
          "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
          "actorPlayerId": 2,
          "operationType": "CHECK_PREPARED",
          "origin": "PLAYER",
          "payload": {
            "actionType": "WORK",
            "deckDraws": [],
            "questUpdates": [],
            "actualGains": [],
            "pendingRewardsCreated": [],
            "check": {
              "business_type": "WORK",
              "attribute_type": "MAGIC",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 8,
              "social_cost": 2,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 7,
              "cellId": 90000104,
              "expiresAt": "2026-12-04T09:12:44",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:44.8971731",
                "origin": "PLAYER"
              }
            },
            "baseCost": {
              "social": 2,
              "speed": 0
            },
            "displayOpen": false
          },
          "createdAt": "2026-12-04T09:10:44.904334"
        },
        {
          "gameId": 1,
          "operationSeq": 29,
          "cursor": "1:29",
          "operationId": "f144ecd2-2b8a-4056-81de-09cb1fddc3e6",
          "flowId": "467f8d87-e045-42b9-b6b9-6b78c727ccc4",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_OPENED",
          "origin": "PLAYER",
          "payload": {
            "resumed": true,
            "check": {
              "business_type": "WORK",
              "attribute_type": "MAGIC",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 8,
              "social_cost": 2,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 7,
              "cellId": 90000104,
              "expiresAt": "2026-12-04T09:12:44",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:44.8971731",
                "origin": "PLAYER"
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:44.910339"
        },
        {
          "gameId": 1,
          "operationSeq": 30,
          "cursor": "1:30",
          "operationId": "87871107-8bc5-48c9-9d78-f29fa5d9dce7",
          "flowId": "9bfd5d01-4b49-4103-993a-46e05dc48bd9",
          "actorPlayerId": 2,
          "operationType": "PREVIEW_CLOSE_IGNORED",
          "origin": "PLAYER",
          "payload": {
            "reason": "STALE_OR_CLOSED"
          },
          "createdAt": "2026-12-04T09:10:44.917504"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

## hongAfterPointSkill

```json
{
  "name": "hongAfterPointSkill",
  "method": "GET",
  "path": "/api/v1/games/1/public-operations?cursor=1:30&limit=100",
  "response": {
    "code": 1,
    "data": {
      "gameId": 1,
      "nextCursor": "1:31",
      "operations": [
        {
          "gameId": 1,
          "operationSeq": 31,
          "cursor": "1:31",
          "operationId": "e8aa91d7-3ed3-42c5-8578-7bb4416b92f3",
          "flowId": "467f8d87-e045-42b9-b6b9-6b78c727ccc4",
          "actorPlayerId": 2,
          "operationType": "SKILL_USED",
          "origin": "PLAYER",
          "payload": {
            "skill": {
              "skill_name": "神之一手",
              "skill_text": "将骰子点数变为6（一局一次）",
              "skill_effect_id": "CHARACTER_HONG_FANG_SET_DICE_6"
            },
            "effect": {
              "affectsCurrentRoll": false,
              "status": "ARMED",
              "appliesTo": "NEXT_DRAW"
            },
            "check": {
              "business_type": "WORK",
              "attribute_type": "MAGIC",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 8,
              "social_cost": 2,
              "status": "WAITING_ROLL",
              "authorization_round": 0,
              "effective_dice": null,
              "success": null,
              "final_value": null,
              "fallback_used": false,
              "checkId": 7,
              "cellId": 90000104,
              "expiresAt": "2026-12-04T09:12:44",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "ROLLED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T09:10:44.8971731",
                "origin": "PLAYER"
              }
            },
            "displayOpen": true
          },
          "createdAt": "2026-12-04T09:10:46.181886"
        }
      ],
      "hasMore": false
    },
    "errorCode": null,
    "msg": "success"
  }
}
```

需要用户决策的点：本轮未发现。本人业务写权限、费用、任务主动提交和FIFO均不变。完整字段及恢复规则见[接口交接](公共操作同步_接口交接.md)。
