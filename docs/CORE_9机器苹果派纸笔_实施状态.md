# 1006机器、1019苹果派、1022纸笔实施状态

2026-12-12当前状态：三张卡已完成接线并在验证后准入，本地未部署。当前契约见[接口交接](CORE_9机器苹果派纸笔_接口交接.md)，25项通过及修改清单见[验收记录](CORE_9机器苹果派纸笔_验收记录.md)，真实HTTP见[原包索引](CORE_9机器苹果派纸笔_隔离HTTP样例.md)。开发1号已释放共享文件，当前无等待依赖。下方全部保留为接线前历史快照，不是当前可用能力说明。

## 历史快照：共享文件释放之前

状态：独立部分已实际编写并验证；共享接线等待开发1号释放。三张卡尚未准入、尚不可通过正式行动使用。本文件不是已完成的接口交接，不把下方内部方法或预定payload当作当前HTTP能力。

## 完成的独立部分

新增正式后端源码，未修改原有共享文件：

- EngineEquipmentEligibility：真实装备与效果资格分离；机器必须真实EQUIPPED且无ACTIVE/PENDING_ACTIVE真实伙伴才启用手牌装备；不改HAND位置，不重复同一实例，消耗品不生效，提供效果来源投影。
- EngineEquipmentChanges：主动资格丢失后的状态清理/负重验证，以及被动丢失后的原FIFO整理协调方法。尚未接到请求和偷窃转移，不代表强制整理已可用。
- EngineThreeItemRules：逐项验证三张真实模板，不按enabled批量开放。
- EngineApplePie：SELF与THROW分离的内部规则；普通道路两步范围（同格允许，明确排除GAP/铁路/封路）；待跳过单份状态及消费方法。尚未接入道具分发、START和客户端状态查询。
- EnginePaperPen：按同格目标和任务实例选择，转移原任务实卡到原QUEST FIFO的独立任务专用协调方法。没有复制对抗骰/偷窃费用/冷却框架；尚未接入正式使用、领取和放弃链，尚未验收。

唯一新增测试：src/test/java/com/ariaplume/es/game/engine/Core9ThreeItemIndependentTest.java。

## 实际测试：8项通过

最终日志：D:\\ES\\target\\core9-items-three-20261211\\independent-final.log；JUnit原始报告在该目录build/surefire-reports。独占构建目录与开发1号分离，没有跑全项目或双库。

7项纯规则单元测试使用Mockito（不是HTTP/事务集成）：

1. 手牌机器不能启动，消耗品不作为装备生效。
2. 两台真实装备机器不重复同一手牌实例，位置仍为HAND，来源可投影。
3. ACTIVE/PENDING_ACTIVE真实伙伴均关闭手牌效果资格。
4. 两步普通道路/同格命中范围，GAP/铁路/封路拒绝；不依赖剩余行动。
5. 自用只产生力量/速度/社交+2，不补发资源、不产生跳回合状态。
6. 重复命中只保存一份待跳过状态，消费一次后不再消费；投掷不同时加自用属性。
7. 非法模式、范围外目标在写效果前拒绝。

另1项真实H2隔离模板预检，显式拒绝ES_ENGINE_V2_MYSQL_URL，不接触运行库。真实配置核对：1006买3卖2、1019买2卖0、1022买2卖1；各2张，效果身份/六维/持续时间与本轮核定匹配。原数据见template-preflight.json。

最初测试代码的Long参数编译错误已修正；最终8项为0失败/错误/跳过。新类全量编译通过，但这不等于三张卡运行链通过。

## 等待的共享接入点

开发1号聊天019e6969-4264-7be2-9838-7d2144ef0162最近一次只读查询仍为latestTurn.inProgress；正在偷窃满栏/回执等边界复核，尚无停止共享文件写入的完成确认。本会话没有暂停、改写或抢占它，也没有使用其构建输出目录。

释放后必须重新读取最新文件，再作窄改：

- EngineItemState/EngineAttributes/EngineItemChoices：统一实际装备与机器效果读取，完整复用耳机、眼镜、宠物、法杖/拖车START、故事书提交锁定及逐实例失效规则。
- EngineGameFacade/EngineItemActions：使用分发、普通行动门禁、原requestId去重、主动失去资格的整单回滚。
- EngineTheft/EngineRewards/EngineQueries/EnginePartnerActions：被动转移后受影响玩家免费强制整理、现有FIFO不覆盖、非本人回合的窄权限；纸笔实卡领取/满栏仅放弃、来源/状态恢复与准确回执。
- EnginePhases：苹果派下一本人START消费单份状态，按原跳回合END流程处理并按时清除，不累计skip_turns。
- EngineQuests：复用原奖励接取的新实例初始化，纸笔旧进度/目标/停留/冻结奖励不继承；满栏不得通过放弃原任务绕过本次特定规则。
- EngineAdmission/GameResourceCopies/主API/客户端索引：只在完整链通过后准入本批三张，沿用真实各2张，其他卡不动。

预定参数（未接入，不可作为客户端调用契约）：苹果派USE_ITEM为playerItemId+useMode=SELF，或useMode=THROW+targetPlayerId；纸笔USE_ITEM为playerItemId+targetPlayerId+playerQuestId。最终以接线后实测与准确接口文档为准。

## 未执行/未实现

三张卡实际准入、机器完整装备效果的数值/容量/阶段集成、主动/被动超载实际回滚/本人免费FIFO整理、苹果派真实回合跳过和清除、纸笔READY转移清零/满栏放弃/故障回滚，以及新增业务链原单重放和真实HTTP原包，均未完成，不能标通过。本阶段没有伪造HTTP样例，没有运行库迁移或部署包。

已有初始源码清单starting-files.json与本会话新增6个源码/测试的owned-files.json在独占构建目录；原件不是Git工作树，未初始化/清理/重置。未改CardLab、Godot、运行库、真实对局、线上或部署；客户端只新增此状态资料，未改源码。主API和共享索引尚未抢写。

本轮独立部分未发现新增玩法决策冲突；当前阻碍是共享写入尚未释放，不是请求再次授权玩法。后续接线若出现具体冲突，仍按原要求单独报告。
