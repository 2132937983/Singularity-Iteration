# 僚机与武装机库重做：任务记录（0.1.11.445 起）

依据：`C:\Users\21329\Downloads\僚机系统.txt`（智能重做）与 `武装库.txt`（武装库、武装机库重做），2026-12-24 由用户交付，授权自行设计并实施到完成。
**本任务严禁启动游戏**：不得运行 runClient、runServer、任何 GameTestServer。只做编译、JUnit、`check`、离线模拟和离线预览。需要实机确认的内容必须标注，不得虚构。

## 状态

| 阶段 | 内容 | 状态 |
|---|---|---|
| 0 | 审查现有系统、资料调研、建立本记录 | 完成 |
| W1 | 僚机决策核心（纯 Java，`common/armory/mind`，30 个类） | 完成，JUnit 67 项 |
| W2 | 离线实验室 `tools/wingman_lab`（18 个场景、指标、新旧对比、三维观察器） | 完成，见其 README 与 results |
| W3 | 接入游戏（感知、分工、飞行、编队、射击、闪避、拦截、能力轮流） | 完成并编译通过；GameTest 已改到新接口，未运行（本任务禁止） |
| W4 | 指挥、意图显示、动作联动、开发者工具、手册、语言 | 完成；JUnit 与架构检查通过，GameTest 未运行（禁止） |
| A1 | 机库与武装库设计语言、模型、贴图、真实战甲离线预览 | 完成（说明见 `docs/design/resonator_hangar.md`） |
| A2 | 运动系统、状态、出动与归库编排 | 完成并编译通过；JUnit 见 A3；GameTest 未运行（禁止） |
| A3 | 界面、展示柜协同、迁移与物品安全 | 完成并编译通过；JUnit 与 A2 合计 29 项（含界面 5 项）；GameTest 未运行（禁止） |
| A4 | 手册、语言、预览图、性能分析 | 完成：手册三种语言，界面四种语言；预览图在 `docs/design/resonator_hangar/`，可重出 |
| Z | 自审、三份独立审查与修正、变更日志、版本号、最终检查 | 完成（0.1.11.445） |

## 构建须知

* Gradle 包装器要 8.12.1，本机没有（VS Code 的 Gradle 插件在下载，锁不能动）。直接用已装好的 8.11.1：
  `~/.gradle/wrapper/dists/gradle-8.11.1-bin/bpt9gzteqjrbo1mjrsomdt32c/gradle-8.11.1/bin/gradle --offline test`。不改包装器配置。
* 用管道接 `tail` 会吃掉失败的退出码，日志写进文件再看。
* 离线缺 JUnit 依赖：用初始化脚本从 `~/.m2` 取 5.12.2（会话草稿目录 `junit.init.gradle`：给 test 源集加 `mavenLocal()` 与平台依赖），不改 build.gradle。
* `common/armory/*.java` 原有文件是 CRLF，`mind/` 与本任务新文件是 LF；用脚本按原行尾改，不要 `sed -i`。
* test 源集没有 Minecraft 类：能单测的数学都放在 `mind`。
* `mind` 包不含 Minecraft 类：`javac src/main/java/.../mind/*.java` 两秒编完。
* 工作树里有 414 个不属于本任务的未提交改动（贴图拆分），不动。

## 资料与取舍

* Killzone（Straatman、Beij，GDC Europe 2005）：位置评估函数，加权和；先算便宜的项，视线只查还可能胜出的位置。用于 `Firing`。
* Verweij 2007（Guerrilla 分层机器人论文）：各层更新频率不同，上层慢可防止策略来回切换；重新分组以连续性为先，不抽走正在执行命令的人；下层把成败报上去。用于 `Nerve`、`Tactics`、`Setbacks`。
* Days Gone（Karlsson，80.lv 转述）：按双方实力估计"信心"，分档决定进退。用于 `Nerve`。
* ORCA（van den Berg 等，2011）：互惠避碰，每方让一半。用于 `Deconflict`（自行推导实现，未用库）。
* 没有采用：行为树、GOAP、HTN（现有活动次序加指派已经够用，任务都是一两步，没有需要搜索的长计划）、影响图（最多几十个目标，直接算更准）、机器学习。

## 审查结论（改之前的事实）

### 僚机：有价值、保留
执行层（近战连段、接力、剑术、破绽、投掷、枪械、音画）、生命周期（出击令牌、名册、归库、击落维修、换装、救援）、网格寻路、地面形态、卡死监测、友军判定。

### 僚机：智能上的问题
1. 每架各自选目标，靠"别人已在打"的扣分错开；同一 tick 里看到的都是旧值，会一起扑同一个，也会来回换。没有承诺期，也不记得失败。
2. 没有整队的局势判断：打不打得过都一样冲。
3. "被追踪"的目标隔墙也能拿到实时位置，等于透视。
4. 飞行没有转弯半径：加速度是一个球，方向可瞬间反转；看前方的距离与制动距离无关。
5. 队形只有四个位置，`slot % 4`：第 5、6 架与第 1、2 架重叠。
6. 每架都会去拦同一支箭；引力阱、电弧没有先后（四套推进核心一起放电）。
7. 射击站位不看队友的射线；高速时绕圈。
8. 头目规则写在命令之前：集火、待命的僚机会自己去打水晶。
9. 坦途之外：`WingmanSkills.foes` 会打到中立生物；终结技会把重伤撤退中的僚机拉回来；归库时没清救援标志，别人不能再救。
10. 有重力核心的扫描、天然的窄道、门：没有让路。

### 僚机：不能破坏
* 存档键：Owner Armory Set Sortie Reserve Close State Protected ShotDown DeathGuard GuardUntil HoldFire FallBack RoleLock Order OrderX/Y/Z SwapOut SwapIn CareerKills Kills CleanSlate Stance。
* 旧测试按名字反射 `WingmanEntity` 及其**同包公开字段**（`ArmoryServiceGameTests.call/field/set`）：方法 setReserve state upkeep swapPhase free tickSwap suitUp role reserve order boostCount secure interceptCharges engageMelee engageRanged enduranceSeconds tickPiloted setStance updateRole roleLock setRoleLock cycleRoleLock lockedRole tickAuto currentTarget drawAggro pullUp place catchUp backOff tickDeparture leaveAfterFight facingError perception nav navProbe due deathGuard orderPos orderTargetId setMode syncTarget watch；字段 target formationYaw formationYawAt slot role ownerStill landPost landOwner kills interceptRest interceptCharge fallBackTicks cleanSlate lastCallout；静态 WingmanTactics.avoid WingmanRole.assign WingmanRole$Fighter WingmanStuck() WingmanImpact.behind/stagger/staggered。
* 数值：20 血、维持费 160 EU/s、储备 96000 EU、撤退 25 %、回场 60 %、拦截次数 4/6/8 等都不提高。

### 武装库：数据
* 41 格：0 电池，1–36 套装（`1+套*6+列`），37 装模块，38–40 升级。`ArmoryPiece` 序号 FEET LEGS CHEST HEAD OFFHAND MAINHAND 与 `COLUMNS` 次序不能动。
* 召唤：物品请求时即离开格子进入 `ArmoryPieceEntity`（随区块存档）；`dock()` 穿上。身上换下的先入库，飞回去的是影子。
* 机库只显示，不存物品。3×3×3：中心垫 `block_armory_hangar`，八块甲板 dy 0，四角柱 dy 1–2；六个架 `(i-2.5)*0.78 rad`、半径 17/16、0.55 倍。遥控器配对，16 格内。
* 方块 ID、BE ID、菜单、存档键见审查；`tools/armory_1x2_assets.py`、`armory_art.py`、`gui_armory.py` 已过时，不可重跑。

### 武装库：已确认的缺陷（计划在 A3 修）
a. **吊舱与机库的连接重新载入后丢失**：只在 `writeIcons`（同步用）里写。
b. 界面用常量容量除，装了储能升级后读数错。
c. `signature()` 只看物品种类，同种物品换了组件不刷新显示。
d. 归库的部件飞向展示柜中心而不是光圈，光圈不开；从架子出去的回到武装库方块。
e. `summonShowcase` 的 `latest` 算了没用：没有占用、日志、事件。
f. `returnSuit` 对绑定诅咒的部件收费但不脱；`dock()` 会挤掉飞行途中穿上的绑定部件。
g. 载入为空的部件实体不会消失。
h. 管理员能打开界面但改名静默失败；动作包没有限速。
i. 界面看不到出击、维修、占用、吊舱、机库状态，也没有召唤按钮。
j. 怀疑：部件跟着坠入虚空的主人时，原版以 DISCARDED 移除，物品丢失。
k. 展示柜 `useRemote` 不查主人。

### 指挥与表现：已确认的缺陷（计划在 W4 修）
驾驶默认键未绑定时没有退出入口；`eject` 与 `deploy` 不一致；HUD 忽略 helpPercent；续航估计忽略落地与速度费用；`WingmanCommand` 事件漏发；手册提到不存在的轮盘页。


## 接入后的结构（W3）

`WingmanSquad`（每个玩家一份，每 tick 想一次）→ `mind.SquadMind`（所知、胆气、分工）→ `WingmanWork`（每架：躲、拦、做自己的活）→ `WingmanHelm`/`WingmanMelee`/`WingmanGunnery`（飞、砍、射）。
`WingmanGround` 把方块世界翻译成 `mind.Terrain`；`WingmanKit` 把装备翻译成 `mind.Kit`；`WingmanFault` 兜住单架出错（悬停 2 秒，1 分钟内三次则带装备回库；开发环境直接抛出）。
服务器总预算每 tick 600 次视线或扫掠：`LOOKOUT` 150 次归巡视（谁在附近），`BUDGET` 450 次归动作（路通不通、射线干不干净）。用完时巡视分到后面几 tick 看完，最长 20 tick 一轮。

改掉的旧问题：1–9 全部；另外滑流里编队收成一列（`Shape.wake`），窄道里一架跟一架走主人走过的路。

## 指挥与表现（W4）

* 命令：`WingmanOrder.PROTECT`（护友）；集火是临时命令，结束后回到之前的驻守/护友（`WingmanDuty.resume/over`）；到不了、丢目标、对象倒下都有喊话；残血的驻守僚机在主人 48 格内先回来修再回岗。整队倾向 `temper`（谨慎/自行/大胆）只移动 `Nerve` 的分档与撤离线，不改数值。
* 解释：`WingmanIntent`（在做什么）+ `WingmanReason`（为什么）→ 小队卡片两行；`Roster.posture` 画整队态势。事件 `ArmoryEvent.WingmanCommand` 覆盖全部命令。
* 选择：`SquadClient.PICKED` 任意多架；数据包 `Command(action, units[], …)`，空表 = 全部。
* 动作：`WingmanBearing.flavour`（推进：压得深、停得猛、侧闪滚一圈；引力：几乎不倾、四肢松垂；日光：张臂滑翔）；`WingmanGaze.faceFlight` 头先看威胁或转弯方向；威胁取自小队所知，不再每架自己扫。
* 开发者：`/mio_icif wingman why`、`/mio_icif wingman record [秒]`（权限 2，`WingmanRecorder`），录制文件用 `tools/wingman_lab` 观察器回放。
* 离线画面：`tools/field_preview` 地址后加 `#name=…&shots=[…]` 可无窗口出图。
* `checkCoreBytecode` 在本任务之前就失败（`core/prefab` 三处签名暴露 runtime 类型，未改动过），不属于本任务。

## 全尺寸机库（A1、A2）

* 纯数学（可单测）：`HangarHall`（布局）、`HangarMotion`（机头、拱环）、`HangarPassage`（僚机进出的路线）、`client/armory/HangarLight`（光的几何）、`client/armory/ArmoryTableRules`（键的高度）。`$SP/run/hangar.sh` 几秒跑完。
* 游戏侧：`ArmoryHangarBlockEntity`（成型、亮灯、座位）、`ArmoryDispatch`（谁先走、走哪条路）、`WingmanPassage`、`ArmoryFlight.Way`；画面在 `HangarHallRenderer`、`ArmoryHangarRenderer`（旧的小机库）、`ArmoryRenderer`、`ArmorShowcaseRenderer`。
* 武装库向客户端同步每件的状况字节 `ArmoryCondition`（36 字节，每秒最多一次）。缺陷 c、d、e 已修。
* 旧 3×3×3 仍然成立，不会自动变大；八倍充能与 16 格距离不变，没有平衡改动。
* 模型由 `tools/hangar/` 生成；`table.py`、`paint.py` 是 CRLF，其余是 LF。
* 旧武装库贴图 20 张与两个旧方块状态文件已无引用，核对后删除（git 里仍有）。`tools/armory_1x2_assets.py` 会覆盖新模型，现在要加 `--old-shape` 才运行。

## 界面与物品安全（A3）

* 界面由三个不含 Minecraft 类的类决定：`ArmoryLayout`（在哪里）、`client/armory/ArmoryPanel`（长什么样，只通过小接口 `Ui` 画）、`client/armory/ArmoryAdvice`（为什么不行）。`ArmoryScreen` 只接输入、物品和战甲；`tools/hangar/window.py` 用同样三个类加游戏字体离线出图（四种语言）。
* 服务器说了算：按钮只发包，`ArmoryActionPacket` 限速并重新检查；`mio_icif_armory.modRefusal` 是装模块的唯一理由来源，界面与服务器共用。
* 物品：部件要么在格子里，要么在 `ArmoryPieceEntity` 身上。发不出去（保护插件拒绝实体）立即放回；先发成功再扣费；飞行途中主人掉线、死亡、坠入虚空、换维度都回库（掉线给 60 tick 宽限），所在区块睡眠则下一 tick 直接回库，不在运行的每秒清点一次；武装库没了进背包，背包满掉在脚下。服务器关闭时随区块存盘，重启后继续飞。
* 吊舱、机库的连接现在存盘（`ArmoryPods`、`ArmoryHangar`，有才写）；旧存档由展示舱和机库一侧补登记一次。
* 展示柜：只有主人能改链接，遥控器只能链接自己的武装库；有发射舱的套装不在机库里出现、不加速。
* 审查表里的 a–k 都已修；独立审查又找出的见下一节。剩下一个无法消除的：两个区块存盘之间服务器崩溃，飞行中的一件可能多出或丢失，与原版掉落物相同。
* `golden/menus.snbt` 的 `producer/block_armory` 按新布局手改（格子位置、六个按钮、五个新值），等 GameTest 验证。

## 三份独立审查（Z）

三个只看代码、不知道结论的审查各看一块：物品安全 10 条，僚机 11 条，客户端 8 条。都已处理，其中能单测的写进 JUnit，其余写成 GameTest（只编译）。

* **物品安全**：保护插件拒收飞行部件时物品会出现两份；只按真正发出去的件收费；死亡或已离线的玩家不再收到物品；创造模式背包满时不再吞物品；部件只回同一主人的武装库或展示柜；各种破坏途径（扳手、范围挖掘、机器）都要过主人检查（`ArmoryGuard`）；换维度被别的模组取消时僚机先把装备送回；召回按出击令牌找人，不按套装序号；远处的武装库先让区块运行再扣费。
* **僚机**：冲刺计时从真正开始冲时算；追击停过 12 tick 重新计时；带有 NaN 数值的生物不再让整队失去判断；一只会抛异常的生物只跳过它自己；预算不够时巡视分批做完；PvP 关闭时不拦玩家的箭；结束任务要有空的射线；落地冲击不再伤到中立、已命名、拴着的生物和墙后的目标。
* **客户端**：改名框压住文字；打开时选中的舱位；按不下去的键吞掉松手事件；双击收集只收背包；几个渲染缓存换世界后不清空；靠近机库的无关僚机被当作在库内。
* **自己看图又改的**：台面光圈把蓝光画死在贴图上，断电也亮；缺电的红光叠在常亮的蓝缝上看不出来；断电时仍有全息像。现在正面窗口只表示有没有电，键下的缝只在有事时亮。

## 需要实机验收（不得写成已验证）

GameTest 全部（尤其 WingmanAutonomy、WingmanBoss、WingmanMelee、WingmanAttackSlot、Round111220–111224、Round111303–111308、Round11541–11553），高速掠击的手感与停顿，滑流编队的观感，窄道与门，服务器 TPS，多人。
全尺寸机库：方块光照下的明暗、光影包（Iris）下的光与甲、旋转镜像后的摆放、蓝图建造、六架同时进出、跨区块边界、键与折叠臂在真实视角下的比例、文字清晰度、客户端帧率。
物品安全：领地插件拒绝实体时、主人死亡或掉线时、武装库在模拟距离外时召唤；陌生人用扳手或范围工具拆。
界面：拖放、Shift 点击、双击收集、改名、GUI 缩放 1–4、JEI/EMI 侧栏避让、舱位里小人的真实光照、`golden/menus.snbt`。手册里全尺寸机库的场景（`<SiStructure>`）。
