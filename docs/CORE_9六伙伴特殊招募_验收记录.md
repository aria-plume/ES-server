# 六伙伴特殊招募验收

2026-12-16本地完成，未部署，交回策划复核。本批只新开三条第二方式；原三条替代、第一方式费用、六伙伴池、技能、羁绊、抽候选2社交、PENDING_ACTIVE时序与普通原子替换不变。没有修改Godot或客户端目录、种子/公共配置、表结构及迁移，没有补旧局、清数据、打发布包、推送或访问运行库。

## 改动位置

- `PartnerAdmissionRules`：从按道具ID统一关闭改为精确核准LYRA+ITEM_OWNED+1010+1件+不消费、SCOOTALOO+ITEM_SPEND+1014+1件+消费、SWEETIE_BELLE+ITEM_SPEND+1028+1件+消费；同时限制第二方式、无附加费用/属性/历史/判定。新局依赖核验继续保护正式配置。其余ITEM_*组合不因处理器存在而开放，羁绊冻结逻辑未改。
- `PartnerRecruitmentRules`：方式校验和候选容量使用同一准入函数，认可上述三种精确组合；仍复用原持有、指定手牌支付、真实实卡、最终队伍预演与事务入口，不另写支付或兼容算法。
- 直接旧断言：`EnginePartnerRecruitmentIntegrationTest`两处关闭原因改为无合格道具；`EngineActiveDiceHttpTest`甜贝儿方式改为已开放但缺合格道具；`Core9EightItemsIntegrationTest`相关冻结断言改为开放。无关卡池/历史预期没有顺带修，未运行这三个完整类。`PartnerDecouplingTest`的测试侧扩展仍仅用于其余机制/非正式组合，本轮未运行或注入。
- 新增`PartnerSpecialMethodsTest`，仅三个代表性执行（一个普通测试、两个参数用例）。接口说明见[本轮专项](CORE_9六伙伴特殊招募_接口交接.md)。同步现行伙伴招募专项和解耦接口的历史边界提示；原解耦验收、旧样例与日志不回写。

## 实际验证

只用一次单套隔离H2运行；数据源拒绝MySQL环境变量并核验jdbc:h2:mem，未回退application数据源。复用原真实初始化、候选抽取/牌序、支付/实卡、事件、锁与请求重放。夹具只准备隔离账号、持有道具、余额和候选顺序，不改正式准入集合或招募条件/本局规则。明确断言Spring中没有PartnerExtensions注册。

```text
mvn -f target/partner-special-methods-20261216/work/pom.xml -Dtest=PartnerSpecialMethodsTest -DargLine=-Dfile.encoding=UTF-8 test
```

2026-12-16 14:18:06（北京时间）结束：**3项，0失败、0错误、0跳过，BUILD SUCCESS**。首次同组即通过，未再重复绿灯。编译了生产及现有测试引用，不等于执行其他测试类。

1. 天琴：缺故事书拒绝且整笔状态不动；HAND满足，EQUIPPED也满足，夹带支付实例拒绝；真实成功不扣书、不扣第二笔声望/社交，入队PENDING_ACTIVE；原单重放只入队一次。复核露娜并列最低3声望与常规6、大麦3声望/5金币。精确组合函数拒绝错误道具和其他伙伴，不用扩展登记放行。
2. 飞板璐：缺物拒绝；只有装备滑板时灰显、只读、不可直接支付；原队首中合法卸装后可选，两张同款只扣指定那张；他人错误实例拒绝不替扣。成功实卡/实例共同DISCARD，不算任务提交，不额外扣社交/声望；重放不再次弃牌。
3. 甜贝儿：与第二项共用同一参数链验证蝴蝶结，含装备灰显、卸装、指定支付及原单重放。两项同时保留起司派常规3声望/杂物1件的原报价断言。

拒绝前后比较包括版本、资源、道具、事件、幂等表、原队首、伙伴实卡/持有及offer。真实成功回执按现有字段返回，不伪造已生效或任务物品提交。

## 证据

- [最终日志](../target/partner-special-methods-20261216/focused.log)，SHA-256：`9391ff6c5311f591b89f91cc02af1e79eca7d3201b379ab33f65f39ae1b6e7e6`。
- [受测源码清单](../target/partner-special-methods-20261216/source-and-evidence.json)：497个src及pom文件与受测work哈希一致，差异0；对本批before新增/修改6个文件，删除0，正式资源变更0。before与work保留在同目录，不回退原工程。
- [样例](../target/partner-special-methods-20261216/samples/)：`lyra-owned.json`、`scootaloo-payment.json`、`sweetie_belle-payment.json`，来自本次运行，保留实际查询/请求/回执，标记`ISOLATED_H2_SERVICE_NOT_HTTP`。没有HTTP统一包装，不冒充HTTP取样；哈希见清单，无凭据。

## 未执行与发布边界

没有跑全量、MySQL、HTTP、真实重启或并发/故障注入矩阵，没有重跑上批解耦四项。当前源码编译不代表上述旧专项完整通过；其中无关旧预期保留原状。未要求用户手测，不宣称线上验收。

无需新增数据库迁移或配置增量，正式种子原已有完整条件。部署后新开局冻结并使用本轮三条方式；现存关闭副本不回填、不补卡、不另写兼容。未进行部署或打包。

需要用户决策的点：本轮未发现。完成后停在本地待策划复核。
