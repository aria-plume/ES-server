# CORE_9 偷窃四道具隔离样例

2026-12-14，本地服务级证据，尚未部署，Godot未适配。本页链接的是单套H2中通过真实业务服务/事务/Mapper/实卡/FIFO/公共操作得到的**完整服务返回对象**，不是通过HTTP采集，不含HTTP状态、Result包装或认证报文。外层`evidenceType=ISOLATED_H2_SERVICE_RESPONSE_NOT_HTTP`和data由测试证据记录器写入，不能称为原始HTTP响应。

原件保留在`target/core9-theft-items-20261214/work/target/core9-theft-items/samples/<本次UUID>/`。本目录仅复制本轮终版四份，不改历史响应或手工补字段。前置为原测试建局夹具，发牌/位置/属性与可控随机点仅用于隔离服务级场景，包含为合并多实例验证而提高的本局角色负重，不代表按真实游玩获得。正式模板、卡量、费用、门槛未改。

|文件|实际服务返回对象|准确读取路径|
|---|---|---|
|[护身符及重投](样例/CORE_9偷窃四道具_20261214/talisman.json)|CheckRollResponse，重投后最终确认|data.checkResult.modifier；data.theft.attacker.modifierSources；data.theft.result.attackerResult.finalValue|
|[碎片与机器手牌](样例/CORE_9偷窃四道具_20261214/suppression.json)|CheckRollResponse，双方最终结算|data.theft.defender.disabledTargets；data.theft.defender.attributeValue；data.theft.defender.modifier=0|
|[面具待选择](样例/CORE_9偷窃四道具_20261214/mask-waiting.json)|CheckRollResponse，失败后未处罚|data.theft.stage=PENALTY_CHOICE；data.theft.result.penalty；data.playerViewState.engineState.pendingReward|
|[面具已免罚](样例/CORE_9偷窃四道具_20261214/mask-used.json)|GameActionResponse，选定一张面具后|data.theft.result.penalty.status=EXEMPTED；data.theft.result.penalty.consumedItems；data.playerViewState.engineState.phase|

最后一行的`data.pendingCheck`实际为null；免罚选择不创建新check。前两行是判定控制接口的服务对象，不是首次/actions的GameActionResponse，不能互换DTO。

以上文件保留实际null/省略、完整层级和实例身份，不包含密码、Token或认证头。不提供手拼“完整HTTP”以弥补未执行验证；真实HTTP、本地产物启动、MySQL/Godot尚未验证。拒绝、超时和无面具结果本轮有自动化服务级断言，未另做完整HTTP原包。

准确payload、枚举和时序见[专项契约](CORE_9偷窃四道具_接口交接.md)。
