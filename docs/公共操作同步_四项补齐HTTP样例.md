# 公共操作轮询四项补齐：原始HTTP取样

日期：2026-12-04。全部来自显式隔离数据源和本机随机端口HTTP；不是公网或Godot验收。

原始证据目录：`D:\ES\target\verification-public-completion-20261204\http`。
跨项目同步说明：证据链接使用同机后端的绝对路径；只同步交接文档，不复制target日志、数据库或发布产物。链接仅在保有D:\ES原始证据的本机可用，外发文档不等于附带原始证据。
取样文件保留请求method/path/body及完整响应包装。JSON省略字段与null不同，不用投影对象伪造原始HTTP。

## 本轮HTTP原件与读取方法

H2真实HTTP公共档案：[public-h2-b906dd31-732d-449a-9bb7-cea8c3b8bfcc.json](/D:/ES/target/verification-public-completion-20261204/http/public-h2-b906dd31-732d-449a-9bb7-cea8c3b8bfcc.json)。同次注册、房间选角、任务板接取、移动、支付和招募均使用正常接口，持续认证心跳；日志中SERVER_DICE_SAMPLE_EVIDENCE指向对应完整本人请求/回执。

以下完整响应直接选自此档案，不重包data、不删除null或补造省略字段。原始档案中snapshotResponse/pageResponse分别是完整GET响应；snapshot/page是同一响应的data投影，不能把投影当原始包装。

## 免费重投公开来源

GET /api/v1/games/1/public-operations?cursor=1:59&limit=100

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "nextCursor": "1:60",
    "operations": [
      {
        "gameId": 1,
        "operationSeq": 60,
        "cursor": "1:60",
        "operationId": "74ce42a3-ef95-4d9e-8be0-4164cf952abe",
        "flowId": "48deadd8-19ed-48e4-9893-b381a3c0135e",
        "actorPlayerId": 1,
        "operationType": "REROLL_AUTHORIZED",
        "origin": "PLAYER",
        "payload": {
          "socialSpent": 0,
          "skill": {
            "skill_effect_id": "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN",
            "skill_name": "帮助"
          },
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
            "checkId": 12,
            "cellId": 90000103,
            "expiresAt": "2026-12-04T13:52:01",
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
        "createdAt": "2026-12-04T13:50:01.714100"
      }
    ],
    "hasMore": false
  },
  "errorCode": null,
  "msg": "success"
}
```


## 付费重投公开来源

GET /api/v1/games/1/public-operations?cursor=1:61&limit=100

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "nextCursor": "1:62",
    "operations": [
      {
        "gameId": 1,
        "operationSeq": 62,
        "cursor": "1:62",
        "operationId": "71db71e8-a4a5-49b2-8d7e-115631e2771e",
        "flowId": "48deadd8-19ed-48e4-9893-b381a3c0135e",
        "actorPlayerId": 1,
        "operationType": "REROLL_AUTHORIZED",
        "origin": "PLAYER",
        "payload": {
          "socialSpent": 1,
          "skill": {
            "skill_effect_id": "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN",
            "skill_name": "帮助"
          },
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
            "authorization_round": 2,
            "effective_dice": null,
            "success": null,
            "final_value": null,
            "fallback_used": false,
            "checkId": 12,
            "cellId": 90000103,
            "expiresAt": "2026-12-04T13:52:01",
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
        "createdAt": "2026-12-04T13:50:01.760193"
      }
    ],
    "hasMore": false
  },
  "errorCode": null,
  "msg": "success"
}
```


## limit=1完整分页

该真实档案保存64页连续补读：从/api/v1/games/1/public-operations?cursor=1:0&limit=1到/api/v1/games/1/public-operations?cursor=1:63&limit=1。每页最多一条、不跳页、不重排，完整pages数组见上述原件的pollingCatchupArchive条目。这里逐页选录候选和其对应结算，序号及ID保持原值；其余页并未省略于原始档案。

## 候选 1，公共序号 29

GET /api/v1/games/1/public-operations?cursor=1:28&limit=1

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "nextCursor": "1:29",
    "operations": [
      {
        "gameId": 1,
        "operationSeq": 29,
        "cursor": "1:29",
        "operationId": "8cba6908-44ea-4650-8b88-18792e30a6e4",
        "flowId": "c2ee7608-1392-4da3-97e7-d44e7a140901",
        "actorPlayerId": 1,
        "operationType": "CANDIDATES_REVEALED",
        "origin": "PLAYER",
        "payload": {
          "reward": {
            "rewardId": 1,
            "ownerPlayerId": 1,
            "queueSeq": 1,
            "kind": "ITEM",
            "sourceType": "QUEST_REWARD",
            "sourceId": 2,
            "claimCount": 1,
            "drawResult": {
              "deckType": "ITEM",
              "source": "QUEST_REWARD",
              "requestedCount": 1,
              "actualCount": 1,
              "shortage": false,
              "shortageCode": null,
              "message": null
            },
            "candidates": [
              {
                "cardId": 6,
                "itemId": 1013,
                "face": {
                  "id": 1013,
                  "item_name": "魔法书",
                  "description": "装备后团队魔法+2",
                  "item_type": "EQUIPMENT",
                  "item_category": "书籍",
                  "buy_price": 2,
                  "sell_price": 1,
                  "attr_strength_delta": 0,
                  "attr_speed_delta": 0,
                  "attr_social_delta": 0,
                  "attr_charm_delta": 0,
                  "attr_magic_delta": 2,
                  "attr_mind_delta": 0
                }
              }
            ]
          },
          "displayOpen": true
        },
        "createdAt": "2026-12-04T13:49:59.046061"
      }
    ],
    "hasMore": true
  },
  "errorCode": null,
  "msg": "success"
}
```


## 候选 1 的对应结算，公共序号 30

GET /api/v1/games/1/public-operations?cursor=1:29&limit=1

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "nextCursor": "1:30",
    "operations": [
      {
        "gameId": 1,
        "operationSeq": 30,
        "cursor": "1:30",
        "operationId": "8e6df3a8-d018-48f0-81a1-db3a2b09a159",
        "flowId": "c2ee7608-1392-4da3-97e7-d44e7a140901",
        "actorPlayerId": 1,
        "operationType": "QUEST_REWARD_SETTLED",
        "origin": "PLAYER",
        "payload": {
          "actionType": "SUBMIT_QUEST",
          "questSettlement": {
            "playerQuestId": 2,
            "questId": 116,
            "coinsGranted": 0,
            "prestigeGranted": 3,
            "partnerBonusCoins": 0,
            "pendingItemRewardCount": 1
          },
          "deckDraws": [
            {
              "deckType": "ITEM",
              "source": "QUEST_REWARD",
              "requestedCount": 1,
              "actualCount": 1,
              "shortage": false,
              "shortageCode": null,
              "message": null,
              "drawBatchId": "51b0505c-b254-4968-acff-c77fac2a90f9"
            }
          ],
          "questUpdates": [
            {
              "playerQuestId": 2,
              "questId": 116,
              "questName": "毒玩笑",
              "progress": 1,
              "targetCount": 1,
              "status": "COMPLETED",
              "statusText": "已完成",
              "rewardCoins": 0,
              "rewardPrestige": 3,
              "rewardItemCount": 1,
              "objectivesStatus": "SUPPORTED",
              "objectives": [
                {
                  "objectiveKey": "OFFICIAL_QUEST_016:MAIN",
                  "text": "到达泽可拉小屋，成功进行一次≥7的魔法判定，判定一次消耗2社交点",
                  "completed": true,
                  "currentValue": 1,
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
          "actualGains": [
            {
              "source": "QUEST_SETTLEMENT",
              "type": "PRESTIGE",
              "quantity": 3
            }
          ],
          "pendingRewardsCreated": [
            {
              "rewardId": 1,
              "kind": "ITEM",
              "sourceType": "QUEST_REWARD",
              "sourceId": 2,
              "claimCount": 1
            }
          ],
          "displayOpen": true
        },
        "createdAt": "2026-12-04T13:49:59.053185"
      }
    ],
    "hasMore": true
  },
  "errorCode": null,
  "msg": "success"
}
```


## 候选 2，公共序号 50

GET /api/v1/games/1/public-operations?cursor=1:49&limit=1

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "nextCursor": "1:50",
    "operations": [
      {
        "gameId": 1,
        "operationSeq": 50,
        "cursor": "1:50",
        "operationId": "ab1431c0-4cb2-46e9-b779-07db885610ff",
        "flowId": "13b78606-1f83-42ca-b77d-50705361b4aa",
        "actorPlayerId": 1,
        "operationType": "CANDIDATES_REVEALED",
        "origin": "PLAYER",
        "payload": {
          "reward": {
            "rewardId": 2,
            "ownerPlayerId": 1,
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
                "cardId": 1,
                "partnerId": 21,
                "face": {
                  "id": 21,
                  "partner_code": "PRINCESS_LUNA",
                  "partner_name": "露娜",
                  "description": "孩子早点睡，梦里啥都有 | 日月同辉：若你拥有大公主，则你的声望立即变为与全场最高者相同",
                  "attr_strength": "5",
                  "attr_speed": "5",
                  "attr_social": "5",
                  "attr_charm": "5",
                  "attr_magic": "5",
                  "attr_mind": "5",
                  "recruit_condition": "花费6声望或你的折合声望全场最低时花费3声望",
                  "skill_one": "孩子早点睡，梦里啥都有",
                  "skill_two": null,
                  "bond_skill": "日月同辉：若你拥有大公主，则你的声望立即变为与全场最高者相同",
                  "attributes": [
                    {
                      "attr_strength": "5",
                      "attr_speed": "5",
                      "attr_social": "5",
                      "attr_charm": "5",
                      "attr_magic": "5",
                      "attr_mind": "5"
                    }
                  ],
                  "skills": [
                    {
                      "skill_text": "孩子早点睡，梦里啥都有",
                      "effect_id": "PARTNER_NO_EFFECT"
                    },
                    {
                      "skill_text": "日月同辉：若你拥有大公主，则你的声望立即变为与全场最高者相同",
                      "effect_id": "BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE"
                    }
                  ]
                }
              },
              {
                "cardId": 5,
                "partnerId": 44,
                "face": {
                  "id": 44,
                  "partner_code": "SCOOTALOO",
                  "partner_name": "飞板璐",
                  "description": "永不停歇：若你上回合没有使用行动点，则下回合团队速度+3；若上回合你没有使用社交点，则下回合团队社交+3（不可叠加） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                  "attr_strength": "3",
                  "attr_speed": "3",
                  "attr_social": "3",
                  "attr_charm": "-",
                  "attr_magic": "-",
                  "attr_mind": null,
                  "recruit_condition": "花费4声望或花费一个滑板",
                  "skill_one": "永不停歇：若你上回合没有使用行动点，则下回合团队速度+3；若上回合你没有使用社交点，则下回合团队社交+3（不可叠加）",
                  "skill_two": null,
                  "bond_skill": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                  "attributes": [
                    {
                      "attr_strength": "3",
                      "attr_speed": "3",
                      "attr_social": "3",
                      "attr_charm": "-",
                      "attr_magic": "-",
                      "attr_mind": null
                    }
                  ],
                  "skills": [
                    {
                      "skill_text": "永不停歇：若你上回合没有使用行动点，则下回合团队速度+3；若上回合你没有使用社交点，则下回合团队社交+3（不可叠加）",
                      "effect_id": "SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS"
                    }
                  ]
                }
              }
            ]
          },
          "displayOpen": true
        },
        "createdAt": "2026-12-04T13:50:01.258263"
      }
    ],
    "hasMore": true
  },
  "errorCode": null,
  "msg": "success"
}
```


## 候选 2 的对应结算，公共序号 51

GET /api/v1/games/1/public-operations?cursor=1:50&limit=1

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "nextCursor": "1:51",
    "operations": [
      {
        "gameId": 1,
        "operationSeq": 51,
        "cursor": "1:51",
        "operationId": "e06ac378-fba5-4ebb-87fe-27af0d77fd5d",
        "flowId": "13b78606-1f83-42ca-b77d-50705361b4aa",
        "actorPlayerId": 1,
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
              "drawBatchId": "ef1e711a-ad88-4d94-af15-3e896e55485e"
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
            "checkId": 11,
            "cellId": 90000103,
            "expiresAt": "2026-12-04T13:52:01",
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "COMPLETED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 6,
              "fixedEffectSource": "PREPARED_OVERRIDE",
              "generatedAt": "2026-12-04T13:50:01.201645100",
              "origin": "PLAYER"
            }
          },
          "displayOpen": true
        },
        "createdAt": "2026-12-04T13:50:01.294128"
      }
    ],
    "hasMore": true
  },
  "errorCode": null,
  "msg": "success"
}
```


## 尾游标再次查询为空

GET /api/v1/games/1/public-operations?cursor=1:64&limit=1

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "nextCursor": "1:64",
    "operations": [],
    "hasMore": false
  },
  "errorCode": null,
  "msg": "success"
}
```


## OPEN、恢复及CLOSE的完整序列

这里保留OPEN回执和逐步snapshot。首次OPEN在准备前已被关闭，业务准备不取消；随后OPEN恢复原待骰会换flowId。旧CLOSE只指旧flow，changed=false不会改变当前展示；关闭当前flow后snapshot隐藏正文。最后再OPEN恢复同一业务待骰，未重复扣费、随机或延期。

## previewOpen

POST /api/v1/games/1/public-operations/preview/open

请求体：
```json
{
  "actionType": "WORK",
  "requestId": "4bed4ff2-3fa0-4961-900d-43958198c40f",
  "attributeType": "MAGIC"
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "flowId": "21010ebe-05a8-47c8-9838-e10826474393",
    "changed": true,
    "operationSeq": 38,
    "cursor": "1:38"
  },
  "errorCode": null,
  "msg": "success"
}
```


## firstOpenSnapshot

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 38,
    "cursor": "1:38",
    "view": {
      "flows": {
        "1": {
          "flowId": "21010ebe-05a8-47c8-9838-e10826474393",
          "actorPlayerId": 1,
          "actionType": "WORK",
          "phase": "PREVIEW",
          "displayOpen": true,
          "lastOperationSeq": 38,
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
```


## previewClose

POST /api/v1/games/1/public-operations/preview/close

请求体：
```json
{
  "requestId": "bc77acfe-cd8c-4a0d-9541-6e30653c984e",
  "flowId": "21010ebe-05a8-47c8-9838-e10826474393"
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "flowId": "21010ebe-05a8-47c8-9838-e10826474393",
    "changed": true,
    "operationSeq": 39,
    "cursor": "1:39"
  },
  "errorCode": null,
  "msg": "success"
}
```


## pendingReopened

POST /api/v1/games/1/public-operations/preview/open

请求体：
```json
{
  "actionType": "WORK",
  "requestId": "621f0279-1e10-466d-883f-f900a54403af",
  "attributeType": "MAGIC"
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "flowId": "91d5f96a-06bf-4d88-9007-b64af6337e7b",
    "changed": true,
    "operationSeq": 41,
    "cursor": "1:41"
  },
  "errorCode": null,
  "msg": "success"
}
```


## beforeLateCloseSnapshot

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 41,
    "cursor": "1:41",
    "view": {
      "flows": {
        "1": {
          "flowId": "91d5f96a-06bf-4d88-9007-b64af6337e7b",
          "actorPlayerId": 1,
          "actionType": "WORK",
          "phase": "CHECK_PREPARED",
          "displayOpen": true,
          "lastOperationSeq": 41,
          "target": {
            "attributeType": "MAGIC"
          },
          "checkId": 10,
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
            "checkId": 10,
            "cellId": 90000104,
            "expiresAt": "2026-12-04T13:51:59",
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "ROLLED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 4,
              "fixedEffectSource": null,
              "generatedAt": "2026-12-04T13:49:59.468837400",
              "origin": "PLAYER"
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
```


## lateCloseIgnored

POST /api/v1/games/1/public-operations/preview/close

请求体：
```json
{
  "requestId": "091218af-d1f5-45f5-b342-582315d88bfe",
  "flowId": "21010ebe-05a8-47c8-9838-e10826474393"
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "flowId": "21010ebe-05a8-47c8-9838-e10826474393",
    "changed": false,
    "operationSeq": 42,
    "cursor": "1:42"
  },
  "errorCode": null,
  "msg": "success"
}
```


## pendingReopenedSnapshot

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 42,
    "cursor": "1:42",
    "view": {
      "flows": {
        "1": {
          "flowId": "91d5f96a-06bf-4d88-9007-b64af6337e7b",
          "actorPlayerId": 1,
          "actionType": "WORK",
          "phase": "CHECK_PREPARED",
          "displayOpen": true,
          "lastOperationSeq": 41,
          "target": {
            "attributeType": "MAGIC"
          },
          "checkId": 10,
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
            "checkId": 10,
            "cellId": 90000104,
            "expiresAt": "2026-12-04T13:51:59",
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "ROLLED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 4,
              "fixedEffectSource": null,
              "generatedAt": "2026-12-04T13:49:59.468837400",
              "origin": "PLAYER"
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
```


## currentClose

POST /api/v1/games/1/public-operations/preview/close

请求体：
```json
{
  "requestId": "fb81c312-dd38-45c2-8b9a-9d2a32d7cee6",
  "flowId": "91d5f96a-06bf-4d88-9007-b64af6337e7b"
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "flowId": "91d5f96a-06bf-4d88-9007-b64af6337e7b",
    "changed": true,
    "operationSeq": 43,
    "cursor": "1:43"
  },
  "errorCode": null,
  "msg": "success"
}
```


## currentClosedSnapshot

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 43,
    "cursor": "1:43",
    "view": {
      "flows": {
        "1": {
          "flowId": "91d5f96a-06bf-4d88-9007-b64af6337e7b",
          "actorPlayerId": 1,
          "actionType": "WORK",
          "phase": "CHECK_PREPARED",
          "displayOpen": false,
          "invalidatedReason": "CLOSED",
          "lastOperationSeq": 43
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## pendingReopenedAgain

POST /api/v1/games/1/public-operations/preview/open

原始响应体：
```json
{
  "code": 1,
  "data": {
    "flowId": "4c75c332-42d7-453f-8970-ee81e6b15a44",
    "changed": true,
    "operationSeq": 44,
    "cursor": "1:44"
  },
  "errorCode": null,
  "msg": "success"
}
```


## pendingReopenedAgainSnapshot

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 44,
    "cursor": "1:44",
    "view": {
      "flows": {
        "1": {
          "flowId": "4c75c332-42d7-453f-8970-ee81e6b15a44",
          "actorPlayerId": 1,
          "actionType": "WORK",
          "phase": "CHECK_PREPARED",
          "displayOpen": true,
          "lastOperationSeq": 44,
          "target": {
            "attributeType": "MAGIC"
          },
          "checkId": 10,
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
            "checkId": 10,
            "cellId": 90000104,
            "expiresAt": "2026-12-04T13:51:59",
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "ROLLED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 4,
              "fixedEffectSource": null,
              "generatedAt": "2026-12-04T13:49:59.468837400",
              "origin": "PLAYER"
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
```


## 跨回合关联任务领奖、待候选重开

任务016在判定达标后，经过真实END和下一个人回合才SUBMIT_QUEST。候选随后重开，parentFlowId用于追踪旧流程，FIFO及rewardId不变。下列是完整原始GET快照，含result、actualGains和候选；该样例不把候选当到账。

## crossTurnQuestResult.116

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 30,
    "cursor": "1:30",
    "view": {
      "flows": {
        "1": {
          "flowId": "c2ee7608-1392-4da3-97e7-d44e7a140901",
          "actorPlayerId": 1,
          "actionType": "QUEST_SOCIAL_CHECK",
          "phase": "RESULT",
          "displayOpen": true,
          "lastOperationSeq": 30,
          "target": {
            "questId": 116,
            "playerQuestId": 2,
            "attributeType": "MAGIC"
          },
          "checkId": 7,
          "check": {
            "business_type": "QUEST",
            "attribute_type": "MAGIC",
            "attribute_value": 2,
            "modifier": 0,
            "difficulty": 7,
            "social_cost": 2,
            "status": "COMPLETED",
            "authorization_round": 0,
            "effective_dice": 5,
            "success": true,
            "final_value": 7,
            "fallback_used": false,
            "checkId": 7,
            "cellId": 90000109,
            "expiresAt": "2026-12-04T13:51:58",
            "playerQuestId": 2,
            "questId": 116,
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "COMPLETED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 5,
              "fixedEffectSource": null,
              "generatedAt": "2026-12-04T13:49:58.910903100",
              "origin": "PLAYER"
            },
            "questFace": {
              "id": 116,
              "quest_code": "OFFICIAL_QUEST_016",
              "quest_name": "毒玩笑",
              "description": "到达泽可拉小屋，成功进行一次≥7的魔法判定，判定一次消耗2社交点",
              "reward_text": "+3声望+一个随机道具",
              "location_text": "泽科拉小屋"
            }
          },
          "result": {
            "checkResult": {
              "dice": 5,
              "attributeType": "MAGIC",
              "attributeValue": 2,
              "modifier": 0,
              "difficulty": 7,
              "finalValue": 7,
              "success": true
            },
            "pendingRewardsCreated": [
              {
                "rewardId": 1,
                "kind": "ITEM",
                "sourceType": "QUEST_REWARD",
                "sourceId": 2,
                "claimCount": 1
              }
            ],
            "deckDraws": [
              {
                "deckType": "ITEM",
                "source": "QUEST_REWARD",
                "requestedCount": 1,
                "actualCount": 1,
                "shortage": false,
                "shortageCode": null,
                "message": null,
                "drawBatchId": "51b0505c-b254-4968-acff-c77fac2a90f9"
              }
            ],
            "questUpdates": [
              {
                "playerQuestId": 2,
                "questId": 116,
                "questName": "毒玩笑",
                "progress": 1,
                "targetCount": 1,
                "status": "COMPLETED",
                "statusText": "已完成",
                "rewardCoins": 0,
                "rewardPrestige": 3,
                "rewardItemCount": 1,
                "objectivesStatus": "SUPPORTED",
                "objectives": [
                  {
                    "objectiveKey": "OFFICIAL_QUEST_016:MAIN",
                    "text": "到达泽可拉小屋，成功进行一次≥7的魔法判定，判定一次消耗2社交点",
                    "completed": true,
                    "currentValue": 1,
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
            "actualGains": [
              {
                "source": "QUEST_SETTLEMENT",
                "type": "PRESTIGE",
                "quantity": 3
              }
            ],
            "check": {
              "business_type": "QUEST",
              "attribute_type": "MAGIC",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 7,
              "social_cost": 2,
              "status": "COMPLETED",
              "authorization_round": 0,
              "effective_dice": 5,
              "success": true,
              "final_value": 7,
              "fallback_used": false,
              "checkId": 7,
              "cellId": 90000109,
              "expiresAt": "2026-12-04T13:51:58",
              "playerQuestId": 2,
              "questId": 116,
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 5,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T13:49:58.910903100",
                "origin": "PLAYER"
              },
              "questFace": {
                "id": 116,
                "quest_code": "OFFICIAL_QUEST_016",
                "quest_name": "毒玩笑",
                "description": "到达泽可拉小屋，成功进行一次≥7的魔法判定，判定一次消耗2社交点",
                "reward_text": "+3声望+一个随机道具",
                "location_text": "泽科拉小屋"
              }
            },
            "actionType": "SUBMIT_QUEST",
            "questSettlement": {
              "playerQuestId": 2,
              "questId": 116,
              "coinsGranted": 0,
              "prestigeGranted": 3,
              "partnerBonusCoins": 0,
              "pendingItemRewardCount": 1
            }
          },
          "parentFlowId": "44769aad-82c2-4381-9865-b87247017eed",
          "rewards": [
            {
              "rewardId": 1,
              "ownerPlayerId": 1,
              "queueSeq": 1,
              "kind": "ITEM",
              "sourceType": "QUEST_REWARD",
              "sourceId": 2,
              "claimCount": 1,
              "drawResult": {
                "deckType": "ITEM",
                "source": "QUEST_REWARD",
                "requestedCount": 1,
                "actualCount": 1,
                "shortage": false,
                "shortageCode": null,
                "message": null
              },
              "candidates": [
                {
                  "cardId": 6,
                  "itemId": 1013,
                  "face": {
                    "id": 1013,
                    "item_name": "魔法书",
                    "description": "装备后团队魔法+2",
                    "item_type": "EQUIPMENT",
                    "item_category": "书籍",
                    "buy_price": 2,
                    "sell_price": 1,
                    "attr_strength_delta": 0,
                    "attr_speed_delta": 0,
                    "attr_social_delta": 0,
                    "attr_charm_delta": 0,
                    "attr_magic_delta": 2,
                    "attr_mind_delta": 0
                  }
                }
              ]
            }
          ]
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## pendingRewardRestored.116

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 31,
    "cursor": "1:31",
    "view": {
      "flows": {
        "1": {
          "flowId": "8f643f37-fe41-47d5-888e-f08659271954",
          "actorPlayerId": 1,
          "actionType": "QUEST_SOCIAL_CHECK",
          "phase": "RESULT",
          "displayOpen": true,
          "lastOperationSeq": 31,
          "target": {
            "questId": 116
          },
          "checkId": 7,
          "check": {
            "business_type": "QUEST",
            "attribute_type": "MAGIC",
            "attribute_value": 2,
            "modifier": 0,
            "difficulty": 7,
            "social_cost": 2,
            "status": "COMPLETED",
            "authorization_round": 0,
            "effective_dice": 5,
            "success": true,
            "final_value": 7,
            "fallback_used": false,
            "checkId": 7,
            "cellId": 90000109,
            "expiresAt": "2026-12-04T13:51:58",
            "playerQuestId": 2,
            "questId": 116,
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "COMPLETED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 5,
              "fixedEffectSource": null,
              "generatedAt": "2026-12-04T13:49:58.910903100",
              "origin": "PLAYER"
            },
            "questFace": {
              "id": 116,
              "quest_code": "OFFICIAL_QUEST_016",
              "quest_name": "毒玩笑",
              "description": "到达泽可拉小屋，成功进行一次≥7的魔法判定，判定一次消耗2社交点",
              "reward_text": "+3声望+一个随机道具",
              "location_text": "泽科拉小屋"
            }
          },
          "result": {
            "checkResult": {
              "dice": 5,
              "attributeType": "MAGIC",
              "attributeValue": 2,
              "modifier": 0,
              "difficulty": 7,
              "finalValue": 7,
              "success": true
            },
            "pendingRewardsCreated": [
              {
                "rewardId": 1,
                "kind": "ITEM",
                "sourceType": "QUEST_REWARD",
                "sourceId": 2,
                "claimCount": 1
              }
            ],
            "deckDraws": [
              {
                "deckType": "ITEM",
                "source": "QUEST_REWARD",
                "requestedCount": 1,
                "actualCount": 1,
                "shortage": false,
                "shortageCode": null,
                "message": null,
                "drawBatchId": "51b0505c-b254-4968-acff-c77fac2a90f9"
              }
            ],
            "questUpdates": [
              {
                "playerQuestId": 2,
                "questId": 116,
                "questName": "毒玩笑",
                "progress": 1,
                "targetCount": 1,
                "status": "COMPLETED",
                "statusText": "已完成",
                "rewardCoins": 0,
                "rewardPrestige": 3,
                "rewardItemCount": 1,
                "objectivesStatus": "SUPPORTED",
                "objectives": [
                  {
                    "objectiveKey": "OFFICIAL_QUEST_016:MAIN",
                    "text": "到达泽可拉小屋，成功进行一次≥7的魔法判定，判定一次消耗2社交点",
                    "completed": true,
                    "currentValue": 1,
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
            "actualGains": [
              {
                "source": "QUEST_SETTLEMENT",
                "type": "PRESTIGE",
                "quantity": 3
              }
            ],
            "check": {
              "business_type": "QUEST",
              "attribute_type": "MAGIC",
              "attribute_value": 2,
              "modifier": 0,
              "difficulty": 7,
              "social_cost": 2,
              "status": "COMPLETED",
              "authorization_round": 0,
              "effective_dice": 5,
              "success": true,
              "final_value": 7,
              "fallback_used": false,
              "checkId": 7,
              "cellId": 90000109,
              "expiresAt": "2026-12-04T13:51:58",
              "playerQuestId": 2,
              "questId": 116,
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 5,
                "fixedEffectSource": null,
                "generatedAt": "2026-12-04T13:49:58.910903100",
                "origin": "PLAYER"
              },
              "questFace": {
                "id": 116,
                "quest_code": "OFFICIAL_QUEST_016",
                "quest_name": "毒玩笑",
                "description": "到达泽可拉小屋，成功进行一次≥7的魔法判定，判定一次消耗2社交点",
                "reward_text": "+3声望+一个随机道具",
                "location_text": "泽科拉小屋"
              }
            },
            "actionType": "SUBMIT_QUEST",
            "questSettlement": {
              "playerQuestId": 2,
              "questId": 116,
              "coinsGranted": 0,
              "prestigeGranted": 3,
              "partnerBonusCoins": 0,
              "pendingItemRewardCount": 1
            }
          },
          "parentFlowId": "c2ee7608-1392-4da3-97e7-d44e7a140901",
          "rewards": [
            {
              "rewardId": 1,
              "ownerPlayerId": 1,
              "queueSeq": 1,
              "kind": "ITEM",
              "sourceType": "QUEST_REWARD",
              "sourceId": 2,
              "claimCount": 1,
              "drawResult": {
                "deckType": "ITEM",
                "source": "QUEST_REWARD",
                "requestedCount": 1,
                "actualCount": 1,
                "shortage": false,
                "shortageCode": null,
                "message": null
              },
              "candidates": [
                {
                  "cardId": 6,
                  "itemId": 1013,
                  "face": {
                    "id": 1013,
                    "item_name": "魔法书",
                    "description": "装备后团队魔法+2",
                    "item_type": "EQUIPMENT",
                    "item_category": "书籍",
                    "buy_price": 2,
                    "sell_price": 1,
                    "attr_strength_delta": 0,
                    "attr_speed_delta": 0,
                    "attr_social_delta": 0,
                    "attr_charm_delta": 0,
                    "attr_magic_delta": 2,
                    "attr_mind_delta": 0
                  }
                }
              ]
            }
          ]
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## 伙伴招募推进010后领奖：用户批准的内部关联修正

真实HTTP先从任务板接取010，按正常招募取得甜贝儿；关闭原招募流程、新OPEN为新PREVIEW，轮转后提交010。公共结算为2声望；旧伙伴领取是历史rewardOutcomes，不是本次新得伙伴。

## partnerClaimAdvancesQuest

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 52,
    "cursor": "1:52",
    "view": {
      "flows": {
        "1": {
          "flowId": "13b78606-1f83-42ca-b77d-50705361b4aa",
          "actorPlayerId": 1,
          "actionType": "DRAW_PARTNER_OFFER",
          "phase": "RESULT",
          "displayOpen": true,
          "lastOperationSeq": 52,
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
          "target": {
            "attributeType": "SOCIAL"
          },
          "checkId": 11,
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
            "checkId": 11,
            "cellId": 90000103,
            "expiresAt": "2026-12-04T13:52:01",
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "COMPLETED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 6,
              "fixedEffectSource": "PREPARED_OVERRIDE",
              "generatedAt": "2026-12-04T13:50:01.201645100",
              "origin": "PLAYER"
            }
          },
          "result": {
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
                "drawBatchId": "ef1e711a-ad88-4d94-af15-3e896e55485e"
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
              "checkId": 11,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T13:52:01",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 6,
                "fixedEffectSource": "PREPARED_OVERRIDE",
                "generatedAt": "2026-12-04T13:50:01.201645100",
                "origin": "PLAYER"
              }
            }
          },
          "rewardOutcomes": [
            {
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
              }
            }
          ],
          "rewards": []
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## recruitQuestSourceClosed

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 53,
    "cursor": "1:53",
    "view": {
      "flows": {
        "1": {
          "flowId": "13b78606-1f83-42ca-b77d-50705361b4aa",
          "actorPlayerId": 1,
          "actionType": "DRAW_PARTNER_OFFER",
          "phase": "RESULT",
          "displayOpen": false,
          "invalidatedReason": "CLOSED",
          "lastOperationSeq": 53
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## recruitQuestUnrelatedPreview

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 54,
    "cursor": "1:54",
    "view": {
      "flows": {
        "1": {
          "flowId": "8e85c7d8-70b2-401e-ba29-5681a8006115",
          "actorPlayerId": 1,
          "actionType": "DRAW_PARTNER_OFFER",
          "phase": "PREVIEW",
          "displayOpen": true,
          "lastOperationSeq": 54,
          "preview": {
            "actionType": "DRAW_PARTNER_OFFER",
            "canStart": false,
            "unavailableReasonCode": "RESOURCE_NOT_ENOUGH",
            "unavailableReason": "资源不足",
            "title": "伙伴招募判定"
          },
          "target": {},
          "rewards": []
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## recruitQuestFreshSnapshot

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 54,
    "cursor": "1:54",
    "view": {
      "flows": {
        "1": {
          "flowId": "8e85c7d8-70b2-401e-ba29-5681a8006115",
          "actorPlayerId": 1,
          "actionType": "DRAW_PARTNER_OFFER",
          "phase": "PREVIEW",
          "displayOpen": true,
          "lastOperationSeq": 54,
          "preview": {
            "actionType": "DRAW_PARTNER_OFFER",
            "canStart": false,
            "unavailableReasonCode": "RESOURCE_NOT_ENOUGH",
            "unavailableReason": "资源不足",
            "title": "伙伴招募判定"
          },
          "target": {},
          "rewards": []
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## crossTurnQuestSubmit.110

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 56,
    "cursor": "1:56",
    "view": {
      "flows": {
        "1": {
          "flowId": "425d6c54-2cbe-4a8a-9582-c883a9bd4011",
          "actorPlayerId": 1,
          "actionType": "DRAW_PARTNER_OFFER",
          "phase": "RESULT",
          "displayOpen": true,
          "lastOperationSeq": 56,
          "target": {
            "attributeType": "SOCIAL"
          },
          "checkId": 11,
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
            "checkId": 11,
            "cellId": 90000103,
            "expiresAt": "2026-12-04T13:52:01",
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "COMPLETED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 6,
              "fixedEffectSource": "PREPARED_OVERRIDE",
              "generatedAt": "2026-12-04T13:50:01.201645100",
              "origin": "PLAYER"
            }
          },
          "result": {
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
            "pendingRewardsCreated": [],
            "deckDraws": [],
            "questUpdates": [
              {
                "playerQuestId": 3,
                "questId": 110,
                "questName": "新生入校",
                "progress": 1,
                "targetCount": 1,
                "status": "COMPLETED",
                "statusText": "已完成",
                "rewardCoins": 0,
                "rewardPrestige": 2,
                "rewardItemCount": 0,
                "objectivesStatus": "SUPPORTED",
                "objectives": [
                  {
                    "objectiveKey": "OFFICIAL_QUEST_010:MAIN",
                    "text": "招募一个伙伴",
                    "completed": true,
                    "currentValue": 1,
                    "requiredValue": 1,
                    "unit": "次",
                    "successful": null,
                    "stateAvailable": true
                  }
                ],
                "conditions": []
              }
            ],
            "actualGains": [
              {
                "source": "QUEST_SETTLEMENT",
                "type": "PRESTIGE",
                "quantity": 2
              }
            ],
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
              "checkId": 11,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T13:52:01",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 6,
                "fixedEffectSource": "PREPARED_OVERRIDE",
                "generatedAt": "2026-12-04T13:50:01.201645100",
                "origin": "PLAYER"
              }
            },
            "actionType": "SUBMIT_QUEST",
            "questSettlement": {
              "playerQuestId": 3,
              "questId": 110,
              "coinsGranted": 0,
              "prestigeGranted": 2,
              "partnerBonusCoins": 0,
              "pendingItemRewardCount": 0
            }
          },
          "rewardOutcomes": [
            {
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
              }
            }
          ],
          "parentFlowId": "13b78606-1f83-42ca-b77d-50705361b4aa",
          "rewards": []
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## recruitQuestSubmittedSnapshot

GET /api/v1/games/1/public-operations/snapshot

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "operationSeq": 56,
    "cursor": "1:56",
    "view": {
      "flows": {
        "1": {
          "flowId": "425d6c54-2cbe-4a8a-9582-c883a9bd4011",
          "actorPlayerId": 1,
          "actionType": "DRAW_PARTNER_OFFER",
          "phase": "RESULT",
          "displayOpen": true,
          "lastOperationSeq": 56,
          "target": {
            "attributeType": "SOCIAL"
          },
          "checkId": 11,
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
            "checkId": 11,
            "cellId": 90000103,
            "expiresAt": "2026-12-04T13:52:01",
            "diceProtocol": "SERVER_DICE_V1",
            "diceState": "COMPLETED",
            "currentRoll": {
              "authorizationRound": 0,
              "effectiveDice": 6,
              "fixedEffectSource": "PREPARED_OVERRIDE",
              "generatedAt": "2026-12-04T13:50:01.201645100",
              "origin": "PLAYER"
            }
          },
          "result": {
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
            "pendingRewardsCreated": [],
            "deckDraws": [],
            "questUpdates": [
              {
                "playerQuestId": 3,
                "questId": 110,
                "questName": "新生入校",
                "progress": 1,
                "targetCount": 1,
                "status": "COMPLETED",
                "statusText": "已完成",
                "rewardCoins": 0,
                "rewardPrestige": 2,
                "rewardItemCount": 0,
                "objectivesStatus": "SUPPORTED",
                "objectives": [
                  {
                    "objectiveKey": "OFFICIAL_QUEST_010:MAIN",
                    "text": "招募一个伙伴",
                    "completed": true,
                    "currentValue": 1,
                    "requiredValue": 1,
                    "unit": "次",
                    "successful": null,
                    "stateAvailable": true
                  }
                ],
                "conditions": []
              }
            ],
            "actualGains": [
              {
                "source": "QUEST_SETTLEMENT",
                "type": "PRESTIGE",
                "quantity": 2
              }
            ],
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
              "checkId": 11,
              "cellId": 90000103,
              "expiresAt": "2026-12-04T13:52:01",
              "diceProtocol": "SERVER_DICE_V1",
              "diceState": "COMPLETED",
              "currentRoll": {
                "authorizationRound": 0,
                "effectiveDice": 6,
                "fixedEffectSource": "PREPARED_OVERRIDE",
                "generatedAt": "2026-12-04T13:50:01.201645100",
                "origin": "PLAYER"
              }
            },
            "actionType": "SUBMIT_QUEST",
            "questSettlement": {
              "playerQuestId": 3,
              "questId": 110,
              "coinsGranted": 0,
              "prestigeGranted": 2,
              "partnerBonusCoins": 0,
              "pendingItemRewardCount": 0
            }
          },
          "rewardOutcomes": [
            {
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
              }
            }
          ],
          "parentFlowId": "13b78606-1f83-42ca-b77d-50705361b4aa",
          "rewards": []
        }
      }
    }
  },
  "errorCode": null,
  "msg": "success"
}
```


## 010准确实际所得公共记录

GET /api/v1/games/1/public-operations?cursor=1:55&limit=1

原始响应体：
```json
{
  "code": 1,
  "data": {
    "gameId": 1,
    "nextCursor": "1:56",
    "operations": [
      {
        "gameId": 1,
        "operationSeq": 56,
        "cursor": "1:56",
        "operationId": "64d3ca05-0a4c-434f-b2ac-f2da5d84834d",
        "flowId": "425d6c54-2cbe-4a8a-9582-c883a9bd4011",
        "actorPlayerId": 1,
        "operationType": "QUEST_REWARD_SETTLED",
        "origin": "PLAYER",
        "payload": {
          "actionType": "SUBMIT_QUEST",
          "questSettlement": {
            "playerQuestId": 3,
            "questId": 110,
            "coinsGranted": 0,
            "prestigeGranted": 2,
            "partnerBonusCoins": 0,
            "pendingItemRewardCount": 0
          },
          "deckDraws": [],
          "questUpdates": [
            {
              "playerQuestId": 3,
              "questId": 110,
              "questName": "新生入校",
              "progress": 1,
              "targetCount": 1,
              "status": "COMPLETED",
              "statusText": "已完成",
              "rewardCoins": 0,
              "rewardPrestige": 2,
              "rewardItemCount": 0,
              "objectivesStatus": "SUPPORTED",
              "objectives": [
                {
                  "objectiveKey": "OFFICIAL_QUEST_010:MAIN",
                  "text": "招募一个伙伴",
                  "completed": true,
                  "currentValue": 1,
                  "requiredValue": 1,
                  "unit": "次",
                  "successful": null,
                  "stateAvailable": true
                }
              ],
              "conditions": []
            }
          ],
          "actualGains": [
            {
              "source": "QUEST_SETTLEMENT",
              "type": "PRESTIGE",
              "quantity": 2
            }
          ],
          "pendingRewardsCreated": [],
          "displayOpen": true
        },
        "createdAt": "2026-12-04T13:50:01.548744"
      }
    ],
    "hasMore": true
  },
  "errorCode": null,
  "msg": "success"
}
```


## 系统代掷、关闭及取消：服务级证据，不是HTTP取样

本轮隔离MySQL系统招募原始落库记录见[系统候选与结算](/D:/ES/target/verification-public-completion-20261204/service/system-recruit-candidates-mysql-read.json)：gameId=22、候选序号2、SYSTEM_TERMINAL序号3，通过rewardId=6关联。这是身份核验隔离库的只读查询证据，非HTTP响应。

此分支由真实隔离数据库事务测试直接调用维护服务，并使用隔离夹具调整expiresAt或损坏准备快照；没有等待HTTP的120秒周期，不能称为HTTP闭环。

- [system-terminal-then-close-h2-66b36aac-48ba-4311-bcfb-77f256eb92e1.json](/D:/ES/target/verification-public-completion-20261204/service/system-terminal-then-close-h2-66b36aac-48ba-4311-bcfb-77f256eb92e1.json)：原始Java DTO序列化证据，不是统一包装HTTP响应。

- [cancelled-flow-h2-0ba105a7-24f6-43c2-893c-c9c1c6168d35.json](/D:/ES/target/verification-public-completion-20261204/service/cancelled-flow-h2-0ba105a7-24f6-43c2-893c-c9c1c6168d35.json)：原始Java DTO序列化证据，不是统一包装HTTP响应。

- [cross-turn-work-quest-h2-a35dae44-ac37-4d14-baa5-2e1a8469ae17.json](/D:/ES/target/verification-public-completion-20261204/service/cross-turn-work-quest-h2-a35dae44-ac37-4d14-baa5-2e1a8469ae17.json)：原始Java DTO序列化证据，不是统一包装HTTP响应。

- [recruit-task-association-fixed-h2-a1f71502-becb-4bf8-a677-2486266e8a5a.json](/D:/ES/target/verification-public-completion-20261204/service/recruit-task-association-fixed-h2-a1f71502-becb-4bf8-a677-2486266e8a5a.json)：原始Java DTO序列化证据，不是统一包装HTTP响应。

- [fixture-reveal-without-following-settlement-h2-1f4f2fe6-2d64-4553-bb43-cac19a6aaf66.json](/D:/ES/target/verification-public-completion-20261204/service/fixture-reveal-without-following-settlement-h2-1f4f2fe6-2d64-4553-bb43-cac19a6aaf66.json)：原始Java DTO序列化证据，不是统一包装HTTP响应。


系统代掷产生候选时，对应终点是SYSTEM_TERMINAL，不等待CHECK_RESOLVED。当前正常客户端确认及任务主动领奖的limit=1关联见前文；夹具直接入队可以没有后续结算，必须按真实来源标注。

完整原件保留在新证据目录，旧文档与旧回执不改写。

## 本人重投、再次出点和确认的完整响应

原件：[run-27a5dfd5-2278-41d3-86b1-cfe0a576c7d5/http-h2.json](/D:/ES/target/verification-public-completion-20261204/http/run-27a5dfd5-2278-41d3-86b1-cfe0a576c7d5/http-h2.json)。下列/reroll回执没有新增skill字段；技能来源在前文公共GET的REROLL_AUTHORIZED.payload.skill中。

### forestRerollAuthorized

POST /api/v1/games/1/checks/12/reroll

请求体：
```json
{
  "authorizationRound": 0,
  "requestId": "1465c84a-6a79-4733-9bfc-6165acea1cba",
  "stateVersion": 63
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "attemptNo": 1,
    "attributeType": null,
    "attributeValue": null,
    "authorizationRound": 1,
    "businessSourceId": 90000103,
    "businessType": "FOREST_MOVE",
    "canConfirm": false,
    "canDraw": true,
    "canReroll": false,
    "cancellationReason": null,
    "checkId": 12,
    "confirmUnavailableReason": "AWAITING_SERVER_DRAW",
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "WAITING_DRAW",
    "difficulty": null,
    "expiresAt": "2026-12-04T13:52:01",
    "fallbackUsed": false,
    "gameId": 1,
    "modifier": null,
    "nextRerollSocialCost": 1,
    "personalTurnNo": 13,
    "playerId": 1,
    "preparation": {
      "fromCellId": 90000103,
      "requestedTargetCellId": 90000101,
      "fromQ": 0,
      "fromR": 1,
      "targetQ": 0,
      "targetR": 0,
      "directionIndex": 4,
      "costSpeed": 1,
      "costCoins": 0,
      "businessType": "FOREST_MOVE",
      "sourceId": 90000103,
      "cellId": 90000103,
      "socialCost": 0,
      "operationId": "f9b3af02-8f33-4e7c-b2d7-f83d4766bbcc",
      "diceProtocol": "SERVER_DICE_V1",
      "serverDice": {
        "rolls": [
          {
            "authorizationRound": 0,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.670837800",
            "origin": "PLAYER"
          }
        ],
        "phase": "WAITING_DRAW"
      }
    },
    "questId": null,
    "questResolution": null,
    "remainingSocial": 2,
    "rerollChain": {
      "personalTurnNo": 13,
      "claimed": true,
      "checkId": 12,
      "status": "OPEN",
      "freeUsed": true,
      "paidUsed": false
    },
    "rerollUnavailableReason": "AWAITING_SERVER_DRAW",
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 0,
    "stateVersion": 64,
    "status": "WAITING_ROLL"
  },
  "errorCode": null,
  "msg": "success"
}
```

### forestDrawGenerated

POST /api/v1/games/1/checks/12/draw

请求体：
```json
{
  "authorizationRound": 1,
  "requestId": "1baf27ee-8988-493c-9823-60cb66ef5163",
  "stateVersion": 64
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "attemptNo": 1,
    "attributeType": null,
    "attributeValue": null,
    "authorizationRound": 1,
    "businessSourceId": 90000103,
    "businessType": "FOREST_MOVE",
    "canConfirm": true,
    "canDraw": false,
    "canReroll": true,
    "cancellationReason": null,
    "checkId": 12,
    "currentRoll": {
      "authorizationRound": 1,
      "rawDice": 4,
      "effectiveDice": 4,
      "fixedEffectSource": null,
      "fixedEffectId": null,
      "generatedAt": "2026-12-04T13:50:01.733659",
      "origin": "PLAYER"
    },
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "ROLLED",
    "difficulty": null,
    "drawUnavailableReason": "ALREADY_GENERATED",
    "expiresAt": "2026-12-04T13:52:01",
    "fallbackUsed": false,
    "gameId": 1,
    "modifier": null,
    "nextRerollSocialCost": 1,
    "personalTurnNo": 13,
    "playerId": 1,
    "preparation": {
      "fromCellId": 90000103,
      "requestedTargetCellId": 90000101,
      "fromQ": 0,
      "fromR": 1,
      "targetQ": 0,
      "targetR": 0,
      "directionIndex": 4,
      "costSpeed": 1,
      "costCoins": 0,
      "businessType": "FOREST_MOVE",
      "sourceId": 90000103,
      "cellId": 90000103,
      "socialCost": 0,
      "operationId": "f9b3af02-8f33-4e7c-b2d7-f83d4766bbcc",
      "diceProtocol": "SERVER_DICE_V1",
      "serverDice": {
        "rolls": [
          {
            "authorizationRound": 0,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.670837800",
            "origin": "PLAYER"
          },
          {
            "authorizationRound": 1,
            "rawDice": 4,
            "effectiveDice": 4,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.733659",
            "origin": "PLAYER"
          }
        ],
        "phase": "ROLLED",
        "current": {
          "authorizationRound": 1,
          "rawDice": 4,
          "effectiveDice": 4,
          "fixedEffectSource": null,
          "fixedEffectId": null,
          "generatedAt": "2026-12-04T13:50:01.733659",
          "origin": "PLAYER"
        }
      }
    },
    "questId": null,
    "questResolution": null,
    "remainingSocial": 2,
    "rerollChain": {
      "personalTurnNo": 13,
      "claimed": true,
      "checkId": 12,
      "status": "OPEN",
      "freeUsed": true,
      "paidUsed": false
    },
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 0,
    "stateVersion": 65,
    "status": "WAITING_ROLL"
  },
  "errorCode": null,
  "msg": "success"
}
```

### forestPaidRerollAuthorized

POST /api/v1/games/1/checks/12/reroll

请求体：
```json
{
  "authorizationRound": 1,
  "requestId": "9a6d8adb-90bc-4269-95f3-6906d0cf8a23",
  "stateVersion": 65
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "attemptNo": 1,
    "attributeType": null,
    "attributeValue": null,
    "authorizationRound": 2,
    "businessSourceId": 90000103,
    "businessType": "FOREST_MOVE",
    "canConfirm": false,
    "canDraw": true,
    "canReroll": false,
    "cancellationReason": null,
    "checkId": 12,
    "confirmUnavailableReason": "AWAITING_SERVER_DRAW",
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "WAITING_DRAW",
    "difficulty": null,
    "expiresAt": "2026-12-04T13:52:01",
    "fallbackUsed": false,
    "gameId": 1,
    "modifier": null,
    "nextRerollSocialCost": 1,
    "personalTurnNo": 13,
    "playerId": 1,
    "preparation": {
      "fromCellId": 90000103,
      "requestedTargetCellId": 90000101,
      "fromQ": 0,
      "fromR": 1,
      "targetQ": 0,
      "targetR": 0,
      "directionIndex": 4,
      "costSpeed": 1,
      "costCoins": 0,
      "businessType": "FOREST_MOVE",
      "sourceId": 90000103,
      "cellId": 90000103,
      "socialCost": 0,
      "operationId": "f9b3af02-8f33-4e7c-b2d7-f83d4766bbcc",
      "diceProtocol": "SERVER_DICE_V1",
      "serverDice": {
        "rolls": [
          {
            "authorizationRound": 0,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.670837800",
            "origin": "PLAYER"
          },
          {
            "authorizationRound": 1,
            "rawDice": 4,
            "effectiveDice": 4,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.733659",
            "origin": "PLAYER"
          }
        ],
        "phase": "WAITING_DRAW"
      }
    },
    "questId": null,
    "questResolution": null,
    "remainingSocial": 1,
    "rerollChain": {
      "personalTurnNo": 13,
      "claimed": true,
      "checkId": 12,
      "status": "OPEN",
      "freeUsed": true,
      "paidUsed": true
    },
    "rerollUnavailableReason": "CHAIN_EXHAUSTED",
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 0,
    "stateVersion": 66,
    "status": "WAITING_ROLL"
  },
  "errorCode": null,
  "msg": "success"
}
```

### forestPaidDrawGenerated

POST /api/v1/games/1/checks/12/draw

请求体：
```json
{
  "authorizationRound": 2,
  "requestId": "8bb543ee-3957-48e3-90e0-dbe514773d3b",
  "stateVersion": 66
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "attemptNo": 1,
    "attributeType": null,
    "attributeValue": null,
    "authorizationRound": 2,
    "businessSourceId": 90000103,
    "businessType": "FOREST_MOVE",
    "canConfirm": true,
    "canDraw": false,
    "canReroll": false,
    "cancellationReason": null,
    "checkId": 12,
    "currentRoll": {
      "authorizationRound": 2,
      "rawDice": 2,
      "effectiveDice": 2,
      "fixedEffectSource": null,
      "fixedEffectId": null,
      "generatedAt": "2026-12-04T13:50:01.793732800",
      "origin": "PLAYER"
    },
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "ROLLED",
    "difficulty": null,
    "drawUnavailableReason": "ALREADY_GENERATED",
    "expiresAt": "2026-12-04T13:52:01",
    "fallbackUsed": false,
    "gameId": 1,
    "modifier": null,
    "nextRerollSocialCost": 1,
    "personalTurnNo": 13,
    "playerId": 1,
    "preparation": {
      "fromCellId": 90000103,
      "requestedTargetCellId": 90000101,
      "fromQ": 0,
      "fromR": 1,
      "targetQ": 0,
      "targetR": 0,
      "directionIndex": 4,
      "costSpeed": 1,
      "costCoins": 0,
      "businessType": "FOREST_MOVE",
      "sourceId": 90000103,
      "cellId": 90000103,
      "socialCost": 0,
      "operationId": "f9b3af02-8f33-4e7c-b2d7-f83d4766bbcc",
      "diceProtocol": "SERVER_DICE_V1",
      "serverDice": {
        "rolls": [
          {
            "authorizationRound": 0,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.670837800",
            "origin": "PLAYER"
          },
          {
            "authorizationRound": 1,
            "rawDice": 4,
            "effectiveDice": 4,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.733659",
            "origin": "PLAYER"
          },
          {
            "authorizationRound": 2,
            "rawDice": 2,
            "effectiveDice": 2,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.793732800",
            "origin": "PLAYER"
          }
        ],
        "phase": "ROLLED",
        "current": {
          "authorizationRound": 2,
          "rawDice": 2,
          "effectiveDice": 2,
          "fixedEffectSource": null,
          "fixedEffectId": null,
          "generatedAt": "2026-12-04T13:50:01.793732800",
          "origin": "PLAYER"
        }
      }
    },
    "questId": null,
    "questResolution": null,
    "remainingSocial": 1,
    "rerollChain": {
      "personalTurnNo": 13,
      "claimed": true,
      "checkId": 12,
      "status": "OPEN",
      "freeUsed": true,
      "paidUsed": true
    },
    "rerollUnavailableReason": "CHAIN_EXHAUSTED",
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 0,
    "stateVersion": 67,
    "status": "WAITING_ROLL"
  },
  "errorCode": null,
  "msg": "success"
}
```

### confirm.FOREST_MOVE

POST /api/v1/games/1/checks/12/confirm

请求体：
```json
{
  "authorizationRound": 2,
  "requestId": "14f43b1f-363a-42e5-995f-98575d5f44b3",
  "stateVersion": 67
}
```

原始响应体：
```json
{
  "code": 1,
  "data": {
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": null,
      "attributeValue": null,
      "authorizationRound": 2,
      "businessSourceId": 90000103,
      "businessType": "FOREST_MOVE",
      "canConfirm": false,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 12,
      "confirmUnavailableReason": "CHECK_FINALIZED",
      "currentRoll": {
        "authorizationRound": 2,
        "rawDice": 2,
        "effectiveDice": 2,
        "fixedEffectSource": null,
        "fixedEffectId": null,
        "generatedAt": "2026-12-04T13:50:01.793732800",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "COMPLETED",
      "difficulty": null,
      "drawUnavailableReason": "CHECK_FINALIZED",
      "expiresAt": "2026-12-04T13:52:01",
      "fallbackUsed": false,
      "gameId": 1,
      "modifier": null,
      "nextRerollSocialCost": 1,
      "personalTurnNo": 13,
      "playerId": 1,
      "preparation": {
        "fromCellId": 90000103,
        "requestedTargetCellId": 90000101,
        "fromQ": 0,
        "fromR": 1,
        "targetQ": 0,
        "targetR": 0,
        "directionIndex": 4,
        "costSpeed": 1,
        "costCoins": 0,
        "businessType": "FOREST_MOVE",
        "sourceId": 90000103,
        "cellId": 90000103,
        "socialCost": 0,
        "operationId": "f9b3af02-8f33-4e7c-b2d7-f83d4766bbcc",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 6,
              "effectiveDice": 6,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-12-04T13:50:01.670837800",
              "origin": "PLAYER"
            },
            {
              "authorizationRound": 1,
              "rawDice": 4,
              "effectiveDice": 4,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-12-04T13:50:01.733659",
              "origin": "PLAYER"
            },
            {
              "authorizationRound": 2,
              "rawDice": 2,
              "effectiveDice": 2,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-12-04T13:50:01.793732800",
              "origin": "PLAYER"
            }
          ],
          "phase": "COMPLETED",
          "current": {
            "authorizationRound": 2,
            "rawDice": 2,
            "effectiveDice": 2,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-12-04T13:50:01.793732800",
            "origin": "PLAYER"
          }
        }
      },
      "questId": null,
      "questResolution": null,
      "remainingSocial": 1,
      "rerollChain": {
        "personalTurnNo": 13,
        "claimed": true,
        "checkId": 12,
        "status": "CLOSED",
        "freeUsed": true,
        "paidUsed": true
      },
      "rerollUnavailableReason": "CHECK_FINALIZED",
      "rollType": "INITIAL",
      "settlementOperationId": "14f43b1f-363a-42e5-995f-98575d5f44b3",
      "socialCost": 0,
      "stateVersion": 68,
      "status": "COMPLETED"
    },
    "submittedDice": 2,
    "effectiveDice": 2,
    "checkResult": null,
    "questUpdates": [],
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 13,
      "currentTurnUserId": 1,
      "currentTurnSeq": 25,
      "stateVersion": 68,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 1,
          "currentSpeedPoints": 1,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 5,
            "magic": 3,
            "mind": 4
          },
          "equivalentPrestige": 7,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 3,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "initialGraceSeconds": 45,
          "reconnectWaitSeconds": 10,
          "heartbeatSeconds": 5,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 13,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 13,
            "playerId": 1
          },
          {
            "personalTurnNo": 12,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1018,
              "itemName": "蹄铁",
              "itemType": "EQUIPMENT",
              "itemCategory": "工具",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队力量+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1005,
              "itemName": "花束",
              "itemType": "CONSUMABLE",
              "itemCategory": "杂物",
              "buyPrice": 1,
              "sellPrice": 0,
              "description": "使用后此回合团队心灵和魅力+2",
              "itemTag": null,
              "itemTypeText": "消耗品"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 68
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1018,
                "itemName": "蹄铁",
                "itemType": "EQUIPMENT",
                "itemCategory": "工具",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队力量+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1005,
                "itemName": "花束",
                "itemType": "CONSUMABLE",
                "itemCategory": "杂物",
                "buyPrice": 1,
                "sellPrice": 0,
                "description": "使用后此回合团队心灵和魅力+2",
                "itemTag": null,
                "itemTypeText": "消耗品"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 68
          }
        ],
        "shopAccessPoints": [
          {
            "cellNameText": "水晶集市",
            "cellId": 90000102,
            "cellName": "水晶集市"
          },
          {
            "cellNameText": "小马谷商店",
            "cellId": 90000114,
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "放弃任务",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": true,
            "reason": null,
            "actionTypeText": "接取任务",
            "reasonText": null
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "弃置道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "遣散伙伴需要2社交点",
            "actionTypeText": "遣散伙伴",
            "reasonText": "遣散伙伴需要2社交点"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "请先到招募点",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "请先到招募点"
          },
          {
            "actionType": "END_TURN",
            "available": true,
            "reason": null,
            "actionTypeText": "结束回合",
            "reasonText": null
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "装备道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": true,
            "reason": null,
            "actionTypeText": "移动",
            "reasonText": null
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "支付任务资源",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "打出道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "满社交任务判定",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "任务判定",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "招募伙伴",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": true,
            "reason": null,
            "actionTypeText": "刷新公共任务",
            "reasonText": null
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "购买商店道具",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "刷新商店",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "出售道具",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "没有当前可提交的已达成任务",
            "actionTypeText": "提交任务结算",
            "reasonText": "没有当前可提交的已达成任务"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "提交任务道具",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "收回装备",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": false,
            "reason": "没有尚未使用的主动角色技能",
            "actionTypeText": "使用角色技能",
            "reasonText": "没有尚未使用的主动角色技能"
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "使用道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "当前位置没有合法铁路目标",
            "actionTypeText": "使用铁路",
            "reasonText": "当前位置没有合法铁路目标"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "当前位置不是打工点",
            "actionTypeText": "打工",
            "reasonText": "当前位置不是打工点"
          }
        ],
        "pendingCheck": null,
        "finalResult": null,
        "publicOperationVersion": 2,
        "publicOperationTransport": "POLLING",
        "publicOperation": {
          "gameId": 1,
          "operationSeq": 64,
          "cursor": "1:64"
        }
      },
      "gameStatusText": "游戏中"
    },
    "playerFacingMessage": "森林方向骰已结算，已移动到实际落点。",
    "idempotentReplay": false,
    "deckDraws": [],
    "logs": [
      "森林方向骰已结算，已移动到实际落点。"
    ],
    "movement": {
      "actualTargetCellCode": "V21",
      "actualTargetCellId": 90000101,
      "actualTargetCellName": "市政厅",
      "coinsAfter": 0,
      "costCoins": 0,
      "costSpeed": 1,
      "fromCellCode": "V23",
      "fromCellId": 90000103,
      "fromCellName": "伙伴招募处",
      "movementOutcome": "MOVED",
      "remainingSpeed": 1,
      "requestedTargetCellCode": "V21",
      "requestedTargetCellId": 90000101,
      "requestedTargetCellName": "市政厅"
    },
    "pendingRewardsCreated": []
  },
  "errorCode": null,
  "msg": "success"
}
```

字段解析以[主契约](公共操作同步_接口交接.md)为准；原[隔离HTTP样例](公共操作同步_隔离HTTP样例.md)、[新预览修复HTTP样例](公共操作同步_新预览修复HTTP样例.md)保留为历史证据，新字段不补造进旧回执。
