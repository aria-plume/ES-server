# CORE_9 三张道具真实隔离HTTP原包

2026-12-12，本地127.0.0.1随机端口、H2隔离数据库。三项真实HTTP测试输出19条完整请求与响应：[取样清单及SHA256](样例/机器苹果派纸笔_20261212/summary.json)。不是生产回执，不是Godot验收，也不是DTO示意投影。各记录保留method/path/requestBody/httpStatus/response/rawResponseBody；不记录Authorization或令牌。

| 原包文件 | 条数 | 覆盖 |
| --- | --- | --- |
| [machineHandEffectAndActiveCapacityRejectionRawHttp.json](样例/机器苹果派纸笔_20261212/machineHandEffectAndActiveCapacityRejectionRawHttp.json) | 5 | 真实装备机器、原单重放、HAND装备MACHINE来源、主动超载明确拒绝、拒绝后状态 |
| [appleModesReplayAndSkipExpiryRawHttp.json](样例/机器苹果派纸笔_20261212/appleModesReplayAndSkipExpiryRawHttp.json) | 6 | SELF、THROW、原THROW重放、对方可查询待跳过、正常END跳过一次、状态清除 |
| [paperReadyTransferNewRuntimeAndClaimRawHttp.json](样例/机器苹果派纸笔_20261212/paperReadyTransferNewRuntimeAndClaimRawHttp.json) | 8 | 正常接取任务、真实提交道具达READY、原主人END、目标实例查询、转移与重放、确认领取、新任务清零 |

19条均实际HTTP200；其中机器activeOverloadRejected为业务code=0、errorCode=GAME_REWARD_CAPACITY，其余18条code=1。HTTP状态与业务成功分别判断，不虚构4xx。

前置夹具包括虚拟双账号/房间选角、固定角色/资源/位置、经现有隔离助手从本局真实牌库取得实卡及准备任务候选。开局是内部调用真实EngineInitializer，不在这19条HTTP中；不是客户端开局接口验收。原包里的使用、转移、任务推进、领取、查询、END和重放实际发送到HTTP。无直接写入购买、任务进度或任务完成状态替代链路。纸笔案例的READY由HTTP SUBMIT_QUEST_ITEM真实达成，接收方任务由真实领取新建。

被盗后的机器整理、苹果派重复两次命中与道路反例、纸笔满栏仅弃和故障回滚等在13项隔离业务集成中验证，未将其内部返回值伪称为额外HTTP记录。详见[验收记录](CORE_9机器苹果派纸笔_验收记录.md)、[最终Maven日志](样例/机器苹果派纸笔_20261212/delivery-final.log)、[文件变更清单](样例/机器苹果派纸笔_20261212/change-manifest.json)。

原始生成位置为D:\ES\target\core9-items-three-20261211\http，归档直接逐字节复制至本目录样例和客户端交接样例，清单记录两端一致哈希。请求ID、版本、gameId、实卡及任务实例ID保留虚拟本局真实值；不是可跨局照抄的常量。结果未知必须使用原请求ID、路径和完整请求体重放，之后查询当前版本恢复FIFO。
