# NEXUS 审查台账

来源：2026-12-24 的只读审查，对象是 0.1.11.445 的代码。每条后面记处理状态：`待办` / `已改（版本）` / `保留（原因）`。
行号是审查时的行号，只用来找位置。

## A 数值与单位

| 编号 | 问题 | 位置 | 状态 |
|---|---|---|---|
| A1 | 电压检测仪单位写两遍（“512 EU/t EU/t”），等级名写死中文；所谓电压其实是发电总和 | `client/checker/mio_icif_checker_renderer` 55-76 | 已改（.446） |
| A2 | Jade“输出功率”多数不是输出：反应堆恒为 1000000；风力、水力恒为 0；垃圾与经验发电机停机时也报额定值；储电箱报最大输出 | `integration/jade/EUEnergyStorageProvider` 74、各发电机 `getPowerOutput` | 已改（.446） |
| A3 | 同一储能量五种写法（1000000、1,000,000、1M、1.00M…），25 个左右的格式化函数 | 见下面的清单 | 已改（.446） |
| A4 | 电压有 V、EU、EU/t、EU/pk 四种写法；变压器把包大小写成 EU/t | `TransformerScreen` 46、`gui.rated`、`VoltageHud` 98、`AimHud` 181 | 已改（.446） |
| A5 | 小数习惯：DspUi/FcsDraw 写“0.0 EU”“32.0 V”，电缆提示写“32 EU” | `DspUi.compact`、`FcsDraw.si` | 已改（.446） |
| A6 | 99.5 % 显示成“100%”而状态仍是充电；有的界面向下取整，有的四舍五入 | bat_box 192、EnergyTerminal 300、quantum_generator 181、ReactorControl 170 等 | 已改（.446） |
| A7 | 战甲能量页用 EU/s，战甲 HUD 与其他地方用 EU/t | armor_features 823 | 已改（.446） |
| A8 | 十亿：能量写 G，金币写 B；储罐 HUD 写“1.50K B”（B 是桶） | `PanelStyle`、`mio_icif_tank_renderer` 66 | 已改（.446） |
| A9 | 时长四种写法（62:05、1:02:05、1h 2m、写死的英文 1 h 2 min） | `DspUi.duration`、`WingmanService` 458、`FuturePanel` 242、`MinerReadout` 40、`RecipeViews` 239 | 已改（.446） |
| A10 | 流量 mB/t、mB/s、mB/min、桶/s、“mB / 20 ticks”混用 | `solar_distiller.per_minute`、`pump.flow`、`steam_vent` | 已改（.446） |
| A11 | 风力发电机满电不发电时大字仍显示出力 | `mio_icif_gui_wind_generator` 57 | 已改（.446） |
| A12 | 电池箱“%s total”给的是容量，且无单位 | bat_box 187 | 已改（.446） |
| A13 | 54 处 `String.format` 用系统区域设置 | EnergyTerminal、tank_renderer、MeterReadings、tachyon_disruptor… | 已改（.446） |
| A14 | 语言键缺单位：英文 `fusion.line_power`、`laser_tower.stat.energy`；`EU: %s`、`HU: %s` 前缀式 | lang | 已改（.446） |
| A15 | 反应堆的“HU”与热力 HU 相差 40 倍却同名 | `FluidReactorCycle.HU_OUTPUT_MODIFIER` | 已改（.446）：数值不变；手册写明 1 HU 元件热量 = 40 HU |
| A16 | `row.count() * 1000`、`progress * 100` 用 int | scanner 418、490 | 已改（.446） |

现有格式化函数：`EuText.compact/precise`、`UuFormat`、`DspUi.compact/duration`、`FcsDraw.si`、`ArmoryPanel.compact`、`FusionControllerScreen.brief`、
`PanelStyle.number/compact/percent`、`StructureLibraryScreen.compact`、`mio_icif_tank_renderer`、`eu_meter.formatSI`、`PowerReasonText.eu`、
`MachineConversion.number`、polymerizer `fmt/time`、`MinerReadout.time`、pump `time`、`RecipeViews.duration/seconds`、`ArmoryAdvice.clock`、
`WingmanService.formatSeconds`、`FuturePanel.clock/n`、`CalmScreen.amount/percent`、`EnergyTerminal.pct`、`ReactorAuditScreen` 百分比、12 处重复的 `%,d`。
改 `PanelStyle` 的后缀时要同时改 `FuturePanel` 的 NUMBER 正则（137）和 `fitText` 的 “kMB%u” 判断。

## B 操作与输入

| 编号 | 问题 | 位置 | 状态 |
|---|---|---|---|
| B1 | **贸易箱**最低价：失焦或关界面早于 10 tick 时不发送，但仍显示新值，会按错误的限价卖出 | `TradeBoxScreen` 73-88 | 已改（.446） |
| B2 | “HUD 布局”按钮在能量、武装、外观页是死的（`mouseClicked` 先返回） | armor_features 678 | 已改（.446） |
| B3 | Shift 在数字上有 ×64、×10、×5、×4 四种，Ctrl 有 ×10、×100、×5；同一界面里也不同（复制机） | `NumberBox` 60、Boiler、pump、ReactorControl、MinerRangePanel、CropAnalyzer、Replicator、BuilderAdjust | 已改（.446） |
| B4 | 一次点击就毁掉：吊销全部身份卡、清空储罐、债券违约退出、放弃悬赏、丢弃扫描、清空全部订单、清除区块 | TradeTerminal 688、IdCard 172、canner 162、FuturePanel 1413/2033/1623/1232/998/663、scanner 64、ChunkLoader 81、WheelAction 118 | 已改（.446） |
| B5 | 双击会下两次单、买两次；没有“处理中”状态 | FuturePanel 577、931、1120、1380、1456，TradeTerminal 538-552、698 | 已改（.446） |
| B6 | 滚轮误触：终端 1、4 页任何位置滚动都会换商品；滚列表时改了调谐值 | TradeTerminal 170、armor_features 742 | 已改（.446） |
| B7 | 滚轮调数：锅炉、复制机可以，泵、反应堆、聚变、激光塔、流量阀不行 | 各界面 | 已改（.446） |
| B8 | 循环按钮只能向前（电池箱 8 种红石模式、8 档电压），多点一次要再点 7 次；有的用右键、有的用左半边倒退 | bat_box 209、ProtectionSettings、canner、metal former、GridScada 369、BlueprintBuilder、StructureLibrary 293、armor_features 203/699/1272 | 已改（.446） |
| B9 | 输入时按 Esc 直接关掉整个交易所或终端；Enter 无效；Tab 不跳到下一格 | FuturePanel 170-191、TradeTerminal 144-164、TradeBox | 已改（.446） |
| B10 | 保护设置：完成/Esc 丢掉修改不提示；“重置”会顺带保存编辑值 | ProtectionSettings 84-105 | 已改（.446） |
| B11 | 任何鼠标键都能触发：电池箱模式、模块站弹出、单机召唤 | bat_box 209、QuantumModStation 271、piece call 91 | 已改（.446） |
| B12 | 灰掉或没反应但不说原因：终端权限、泵、样板存储、复制机、僚机手动指令、蓝图上传忙 | 见审查 | 已改（.446） |
| B13 | 重开后丢状态：交易所页/市场/滚动、终端页、能量终端 ↔ 电网面板、身份卡页、采矿矿石页、装备控制台分区、战术地图镜头 | 各界面 | 已改（.446）；采矿机矿石页、战术地图镜头不记 |
| B14 | 只能用鼠标的手绘控件：交易所、终端、贸易箱、身份卡、电网面板、锅炉、泵、反应堆、电池箱、装罐机… | 各界面 | 已改（.446）：方向键移动指针（`Pointer`），预览检查每个控件都能到达 |
| B15 | 普通 `Screen` 按 E 不关闭：身份卡、保护、反应堆审计、战术地图、HUD 布局、量子纠缠、结构库、全息台 | 各界面 | 已改（.446） |
| B16 | 列表滚轮：有的界面任何位置都滚，有的只在列表上滚 | 见审查 | 已改（.446）：规则写进 `interaction.md`，代码原本就符合 |

可以当范本的现有做法：锅炉（按键 + 滚轮 + 写全步长的提示）、复制机（Enter 确认，Esc 退一级）、武装库（拒绝时说原因，Shift 解锁）、激光塔（记住页）。

## C 机器状态与停机原因

现在有三层互不相通的状态：世界灯 `MachineStatus`（OFF/RUNNING/NO_POWER/BLOCKED）、供电 `PowerDiagnosis`（14 种原因，只管用电机器）、每台机器自己的菜单代码。
Jade 只给采矿机、反应堆、区块加载器、蒸汽隧道显示机器原因。

| 编号 | 问题 | 位置 | 状态 |
|---|---|---|---|
| C1 | `canWorkRedstone()` 把“终端远程关闭”也算进去，机器说“被红石关闭”，上方电力条却说“被能量终端关闭” | `AbstractProcessingMachineBlockEntity` 864 | 已改（.446） |
| C2 | 升级保温停机、开工事件被取消时，状态码仍是“运行” | `WorkCycle` 49 | 已改（.446） |
| C3 | `CalmScreen.state` 只会说“运行/没电/空闲”，电高炉、炼油机、磁化机、收割机靠它猜 | `CalmScreen` 168 | 已改（.446） |
| C4 | 原料不够数量时写“没有配方” | `SingleInputRecipe.blocker` | 已改（.446） |
| C5 | 装罐机五种原因（出口满、罐满、无流体、无空容器、无可混合）全写“没有配方” | `CannerBlockEntity` 209 | 已改（.446） |
| C6 | 泵：断电或红石停在半途仍显示 RUN；整拍跳过时不说 | `pump` 367-384 | 已改（.446） |
| C7 | 油井出口罐满时显示“正在开采” | oil rig 137 | 已改（.446） |
| C8 | 发电机不会说“没有连上”或“没有人取电”；`Shaft` 有存电就亮绿灯 | 各发电机、`ShaftScreen` 60 | 已改（.446） |
| C9 | 完全不说原因：作物管理机、分配器、加权分配器、调节阀、批量合成机、冷却剂注入器、车床、物品缓存、物品分配器、特斯拉、传送、地形改造 | 见审查 | 已改（.446） |
| C10 | 客户端自己推算状态的界面约 20 个（锅炉、斯特林、水轮、太阳能、地热、垃圾、经验…） | 见审查 | 已改（.446） |
| C11 | 同一原因多种说法：没电 11 种、满 9 种、红石 5 种、远程关 2 种 | lang | 已改（.446） |
| C12 | 收割机、作物管理机在自己的拍里不看红石（收割机 198-219） | — | 保留（IC2 就不看红石；规格里写明“不受红石影响”） |
| C13 | 电池箱被红石关掉输出时只有红灯，没有文字 | bat_box | 已改（.446） |

诊断入口的位置：`AbstractEnergyBlockEntity`（默认：远程关、供电）→ `AbstractProcessingMachineBlockEntity`（远程关、红石、保温、机器自己的钩子、供电）
→ `AbstractGeneratorBlockEntity`（倍率 0、存满、没燃料或能源、没人取电）；多方块核心、热机、动能机、裸 `StatefulBlockEntity` 用同一个接口各自实现。
机器会休眠，所以诊断要按需算，不能只在拍里算。`machineStatus()`（世界灯）应由同一个结果导出，灯与文字才不会矛盾。

## D 设置、红石、升级、批量

没有任何“复制设置”的接口。**不能**用载入残缺 NBT 的办法粘贴：缺的键会回到默认（`StateIO` 195-214），泵会清空储罐，贸易箱会清空货物；必须走各机器的 setter。
被扳手拆下的物品已经带设置，但同时带库存、能量和进度，不能当设置来源。

可复制的设置（setter 所在）：
超频档位（全部加工机）、负载优先级（全部用电方块）、储电箱红石模式、变压器模式、断路器保护、并网接口三项、TESU 输出口三项、聚变进料、反应堆进料与停堆温度、
风机风暴保护、锅炉流量与压力、金属成型机/装罐机模式、感应炉保温、高级打粉机保速、中子聚合器目标、批量合成 9 格、分拣机过滤与默认面、两种分配器优先级、
流体分配器模式、调节阀两项、泵四项、高级采矿机、采矿机范围、激光塔范围与名单、贸易箱设置与过滤、电缆/管道的封闭面与抽取面、建造机偏移旋转。
不复制：库存、能量、流体、热量、进度、所有者、权限、管理员锁、位置绑定（传送目标、无线目标、展示台）、区块加载范围、订单、升级物品。

| 编号 | 问题 | 位置 | 状态 |
|---|---|---|---|
| D1 | 没有设置复制、粘贴、预览、批量 | — | 已改（.446） |
| D2 | 远程关闭与拆下时丢失的设置：采矿机回收、区块选择、远程关 | — | 保留（位置绑定的状态，重放会出错） |
| D3 | 远程关闭拦不住收割机、作物管理机、冷却剂注入器、特斯拉、传送（靠缓存继续跑） | harvester 197、cropmatron 215、injector 114 | 已改（.446）：远程关闭现在能停；区块加载器有意除外 |
| D4 | 终端的开关/优先级/保护重置不检查领地权限；GridPackets 的同类操作会检查 | `EnergyTerminalBlockEntity` 346 | 已改（.446） |
| D5 | TESU 连接器与掩饰器改方块前不调用 `canEdit` | — | 已改（.446） |
| D6 | 出口堵住时：打粉/压缩/提取/电炉丢进度，成型/清洗/离心等保留进度 | `AbstractStandardMachine` 65、`WorkCycle` 63 | 已改（.446） |
| D7 | 电解机在红石停机时仍输出化学能 | electrolyzer 208 | 已改（.446） |
| D8 | 装罐机允许自动化塞入升级；磁化机、传送、地形改造的电池可被抽走 | canner 89、magnetizer 116 | 已改（.446） |
| D9 | 冷炉时高级高炉清进度、基础高炉保留 | 161 / 167 | 保留（高级高炉的规则来自 IC2 预热） |
| D10 | 加速取整、超频上限、热机弹出器不节流等差异 | 见审查 | 保留（改了会动平衡；写进手册） |
| D11 | 红石有 9 套含义，机器界面不写自己用哪一套 | — | 已改（.446） |

新工具的做法：物品流程参考 `mio_icif_frequency_transmitter`，类型化数据组件参考 `ReactorLayout`，用 `onItemUseFirst`（否则先打开界面），范围框复用 `WorkArea` 预览，数据包走 `PacketRateLimit`。
每个目标都要：`BlockEditPermission.canEdit` + 方块自己的规则（区块加载器、武装库、建造机、创造发电机、贸易终端）+ 已加载 + 距离与体积上限。

## E 知识：提示、手册、JEI/EMI、Jade、多方块、术语

| 编号 | 问题 | 位置 | 状态 |
|---|---|---|---|
| E1 | 机器物品只写电压等级，不写用途、耗电；HU/KU 机器一行都没有 | `MachineBlockItem` 59、`mio_icif_entity_block` 258-299 | 已改（.446） |
| E2 | 没有展开层：除车床毛坯外全部一次显示；Alt 冻结提示从未说明 | `TooltipInteractionHandler` | 已改（.446） |
| E3 | 完全没有说明的物品：防辐射服、风轮水轮、扳手、除草铲、废料盒、反应堆零件的速率 | 见审查 | 已改（.446） |
| E4 | 手册拿不到：GuideME 可选，生存没有获取途径，“按住 G”从未提过；没有任何界面或错误原因能打开对应页 | `GuideMeIntegration` | 已改（.446） |
| E5 | 机器界面没有配方入口（JEI/EMI 点击区） | `MachinePages`、`JEIPlugin`、`MioIcifEmiPlugin` | 已改（.446） |
| E6 | JEI/EMI 不写电压等级；高级机器列在按基础机器计算的页上；电力条没有报排除区 | `RecipeViews` 54、`MachineRecipeViews` 58 | 已改（.446） |
| E7 | Jade 空储罐显示原始键名；流体名按服务端语言解析 | `DualFluidStorageProvider` 74-88 | 已改（.446） |
| E8 | Jade 没有普通机器的进度与停机原因；没有多方块是否成形 | `integration/jade` | 已改（.446） |
| E9 | 结构不完整时不说哪一块：GESU、大型制造机、油井、流体反应堆、地磁（前三个的校验器其实知道） | 各 validator | 已改（.446） |
| E10 | 世界里没有缺块高亮，除非有蓝图建造机 | — | 已改（.446） |
| E11 | 术语：能量等级/电压等级，变压升级/高压升级，工作中/运行/RUN，没电 7 种，出口满 4 种，打粉机/粉碎机 | lang | 已改（.446）：停机原因、材料、流体各只留一种说法 |
| E12 | 写死的文字：“This block does not have a GUI!” 10 处、复制机一处中文、“x / y HU” 2 处 | `block/producer/*` | 已改（.446） |
| E13 | 模块说明里手写数字约 40 条，其中 `micro_capacitor` 会随配置出错 | `suit/nano/NanoConfig` 64 | 已改（.446）：数值由 `NanoConfig.figures` 填入 |
| E14 | 没有手册页：14 种聚变部件、TESU 外壳/单元、储物箱、储罐、脚手架、流体管道、全部升级、电池、战甲、反应堆零件 | — | 已改（.446） |
| E15 | 手册没有俄语 | — | 保留：俄语界面与提示齐全；手册没有译文时 GuideME 显示英文 |
