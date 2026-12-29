# CORE_9 三张道具验收记录

2026-12-12后续交叉修正及打包：偷窃预览现在复用已有机器HAND眼镜权益，单组WORK/SHOP两例通过；另完成原生MySQL偷窃DDL专项及独立候选JAR启动/health，见[发布候选与有条件SQL顺序](CORE_9三道具与偷窃_发布候选20261212.md)。下方25项为此前三道具验收，不冒称本次重跑；当前已本地打包，未部署、未改运行库。

日期：2026-12-12。本批在D:\ES本地源码完成，未部署；CardLab、Godot源码、地图/PCK、运行库与真实对局未操作，无数据清理、Git初始化/重置/推送或部署包。

## 结果及准入顺序

| 项目 | 结果 | 核心证据 |
| --- | --- | --- |
| 1006机器 | 完成 | HAND不改位置、同实例不重复；数值/容量/START/提交锁定；真实伙伴关闭；主动超载回滚；被盗后受影响玩家免费FIFO整理 |
| 1019苹果派 | 完成 | SELF/THROW互斥，普通道路两步范围、缝/铁路拒绝；重复命中只跳一次；原END与状态清除；原单重放 |
| 1022纸笔 | 完成 | READY原实卡权威转移；原实例历史保留，新实例完整清零；满栏仅放弃且不退；故障整单回滚与重放 |
| 等待依赖 | 无 | 开发1号已completed/idle，释放后重读共享源码再接线 |
| 本批范围内未实现 | 无 | Godot适配、部署、运行库迁移、全项目回归不属本批实做 |

开发1号只读复核：聊天019e6969-4264-7be2-9838-7d2144ef0162，完成回合01a26418-ae2f-7082-a4e5-26aa89b324d1，状态completed/idle。保留其偷窃基础与文档，不暂停、不覆盖。共享文件释放后哈希见target/core9-items-three-20261211/released-shared-before.json。

先在隔离验证入口下保留原21种正式名单，完整新增链24项通过后，才将静态ITEMS/EFFECTS明确增加本批3种，移除临时验证开关；再按最终真实名单复验。最后因卡池扩充同步唯一受影响的旧池数量断言（21/42→24/48），并删除未使用注入，最终25项全部通过。无按enabled批量开放，无可在运行中切回验证准入的系统开关；新局24种48张，不回填旧局。

## 实际测试与边界

最终日志：[delivery-final.log](样例/机器苹果派纸笔_20261212/delivery-final.log)，原始JUnit XML在D:\ES\target\core9-items-three-20261211\build\surefire-reports。25项，失败0、错误0、跳过0：

| 测试类 | 实际执行 | 层级 |
| --- | --- | --- |
| Core9ThreeItemIndependentTest | 8 | 7项Mockito纯规则，1项真实H2模板预检 |
| Core9ThreeItemsIntegrationTest | 13 | 隔离H2真实Spring业务事务、引擎、实卡、事件、FIFO、幂等 |
| Core9ThreeItemsHttpTest | 3 | 127.0.0.1随机端口，真实HTTP及上述引擎，19条完整请求/响应 |
| Core9NextItemsIntegrationTest | 1 | 只运行受影响的24种/48张池与原后八种副本数断言 |

使用现有EngineTestDatabase/H2和测试助手，无新测试框架、无MySQL第二份或全项目执行。各Spring上下文有独立H2实例，不能称为一个物理库。即使日志profile名显示mysql，测试@Primary DataSource明确为EngineTestDatabase.create()；新增集成/HTTP/模板预检拒绝ES_ENGINE_V2_MYSQL_URL。HTTP服务显式server.address=127.0.0.1，独立测试token密钥，只在内存测试期使用；输出不含Bearer或令牌。

夹具：本地虚拟账号、房间/选角前置、资源、位置以及经原测试助手从本局真实牌库准备道具/任务候选。不是测试中的移动验收。开局经真实EngineInitializer；HTTP原包中的使用/转移/接取/领取/查询/重放是真实HTTP；集成中的正常任务READY由真实提交药剂达成，不直接改任务进度或购买事件。待骰测试固定骰源只为稳定覆盖偷窃被动丢失分支，不宣称概率统计或线上投骰验证。

13项集成代表断言：

1. 两台实际机器不重复HAND耳机/眼镜/拖车；属性、难度、容量与物理装备槽一致；EQUIP原单重放。
2. 主动卸机器超载整笔失败，版本/事件/实卡/余额不变；ACTIVE及PENDING_ACTIVE伙伴均关闭机器，投影同步。
3. HAND宠物占伙伴栏且有效果；正常装备后不重复，不伪造真实伙伴事件。
4. HAND法杖/拖车原START选择，故事书READY不锁、正式SUBMIT才锁。
5. 真实卸拖车保留原转换回退，机器仍生效的HAND固有负重不丢；不补发点数。
6. 苹果派SELF只+指定三维、本回合结束消失，不补资源；成功请求重放不重复耗卡。
7. 两次THROW只一份待跳过，不加自用属性，不增加skip_turns；目标只跳一次，后续本人回合正常。
8. 查询和正式提交均拒绝真实配置的可通行缝/铁路捷径，不因passable=1误放行。
9. 真实招募伙伴导致机器HAND拖车失效超载，领取、费用、PENDING_ACTIVE与队列整体回滚。
10. 纸笔转READY实卡，原运行历史原样留存；新playerQuestId进度0、无旧目标成功/冻结结算；无社交接取费；原单重放不再转移。
11. 接收方两格满只能弃待领实卡，不能先弃旧任务，原主人不回收；无个人任务放弃惩罚，放弃请求重放。
12. 纸笔事件写入故障注入使任务/实卡/道具/版本全部回滚；解除故障后同requestId可成功一次。
13. 真实STEAL双方draw/confirm后偷走对方HAND拖车；攻击者ITEM FIFO在前，受害者FORCED_ORGANIZE在后；攻击者不能替弃；受害者0社交非本人回合免费整理，原当前玩家保持。

这不是全量装备×角色×业务组合回归；未验线上、MySQL原生DDL或Godot显示。阶段规则复用既有实现，未新增玩法决策点。本轮未发现需要用户另行拍板的冲突。

## 复现

在D:\ES运行（只使用本批独占构建目录，不占开发1号目录）：

```powershell
chcp 65001 > $null
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new()
& 'C:\Users\Ariaplume\.m2\wrapper\dists\apache-maven-3.9.15-bin\4rlcemksed9vjmkvgss0jpc4po\apache-maven-3.9.15\bin\mvn.cmd' -o -f D:\ES\target\core9-items-three-20261211\pom.xml '-Dtest=Core9ThreeItemIndependentTest,Core9ThreeItemsIntegrationTest,Core9ThreeItemsHttpTest,Core9NextItemsIntegrationTest#二十四种四十八张严格名单和副本完整' '-Dfile.encoding=UTF-8' test
```

可复用根POM运行同样-Dtest选择，但本批实际命令如上，根POM未修改。独占POM只调整源码/资源路径及输出位置，不新增框架。重跑会覆盖该目录HTTP本轮取样；归档原包见[HTTP索引](CORE_9机器苹果派纸笔_隔离HTTP样例.md)。

## 文件、结构及保护

新增5个引擎类：EngineEquipmentEligibility、EngineEquipmentChanges、EngineThreeItemRules、EngineApplePie、EnginePaperPen；新增3个专项测试。共享窄改为EngineAdmission、EngineGameFacade、EngineQueries、EngineRewards、EngineItemChoices、EngineItemState、GameResourceCopies、EngineItemActions、EnginePartnerActions、EngineQuests、EnginePhases、EngineTheft；旧测试只改池计数/用例名。具体路径及前后SHA256见[改动清单](样例/机器苹果派纸笔_20261212/change-manifest.json)。

前后清单区分新增、自有文件与释放后共享快照；starting-files.json是首次整体观察，包含别的会话期间差异，不能把其全部差异归给本批。原件不是可用Git工作树，未初始化、重置或清理；保留所有已有未提交改动。根POM哈希核对见清单protections。接口专项、验收、原包索引及样例双端同步，主API/索引只加本批入口，保留新偷窃和客户端已有内容。

本批无新增结构迁移。src/main/resources/db/core9_three_items_preflight.sql仅只读查询模板及必要已有表。新偷窃game_theft需要此前core9_theft_v1.sql，未对运行库执行；无正式数据回填/清理。模板按真实配置核验，未改价、改效果或批量enabled。测试HTTP进程随Spring上下文关闭；最终进程/端口核对见样例目录process-check.json，不保留常驻服务。
