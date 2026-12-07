---
navigation:
  title: "量子行动"
  icon: siteration:module/item_module_phase_jump_drive
  parent: suit/index.md
  position: 3
item_ids:
  - siteration:module/item_module_phase_jump_drive
  - siteration:module/item_module_phase_jump_drive_mk2
  - siteration:module/item_module_phase_modulator
  - siteration:module/item_module_phase_modulator_mk2
  - siteration:module/item_module_coherence_capacitor
  - siteration:module/item_module_entanglement_relay
  - siteration:module/item_module_deflector_mk2
  - siteration:module/item_module_behavior_predictor_mk2
  - siteration:module/item_quantum_bay_expander
---

# 量子行动

自 0.1.10.0 起，量子套装拥有主动行动。使用行动键 **V** 与 **B**（与纳米爆发相同的按键）。在奇点管理面板中选择各键的行动：选中一件量子部件，使用“量子核心”下方的两行按键设置。默认情况下按键使用你穿戴的前两个行动。

## 相干度

行动消耗 **相干度**，显示为准星周围的圆环（0 至 100）。最后一次行动 1.5 秒后自动回复，每秒 8 点，消耗套装的 EU。
降到 0 时核心 **退相干**：4 秒内无法使用任何行动，正在运行的力场消失，面罩出现故障效果，传感器刷新减半。

## 行动

| 行动 | 单元 | 相干度 | 冷却 |
|---|---|---|---|
| 量子跃迁 | <ItemLink id="siteration:module/item_module_phase_jump_drive" /> | 25 | 每次充能 2.5 秒 |
| 相位偏移 | <ItemLink id="siteration:module/item_module_phase_modulator" /> | 35 | 8 秒 |
| 力场展开 | <ItemLink id="siteration:module/item_module_deflector_mk2" /> | 15，之后每秒 10 | 消失后 6 秒 |
| 时间扭曲 | <ItemLink id="siteration:module/item_module_behavior_predictor_mk2" /> | 60 | 25 秒 |
| 纠缠齐射 | <ItemLink id="siteration:module/item_module_entanglement_relay" /> | 20 | 10 秒 |

- **量子跃迁：** 瞬移到视线所指的位置，最远 12 格（Mk.II：20 格，两次充能）。不会穿墙：眼睛、腰部与脚部到落点之间必须畅通，并且落点要容得下身体。跃迁后短时间内不受摔落伤害。
  有充能且相干度够时，落点地面上有一圈淡紫色光环、头顶高度一个小紫菱形，只有自己看得到；没有落点或没有充能时不显示。被挡住时，一圈紫色涟漪从眼前冲到障碍物上散开。Mk.II 的跃迁光束上下各一道金线，落地冲击环外多一圈金环；用掉的充能回来时轻响一声，快捷栏旁对应的充能点闪一下。
- **相位偏移：** 1 秒内（Mk.II：1.5 秒）生物攻击、投射物与爆炸从你身上穿过。期间不能攻击或挖掘。岩浆、火焰、溺水与虚空仍会造成伤害。Mk.II 结束时释放冲击波。
  有东西穿过时，全息像上荡开一圈紫青涟漪、瞬间错开成两层；箭会一路扭动着穿过、留下扭曲的紫色尾迹，伴一声空洞的嗡鸣。最后 0.3 秒身体一闪一闪地变回实体，一圈白光往中间收，自己听到一声短的上升音。Mk.II 多一道金色螺旋。第一人称下手臂也闪成全息网格。
- **力场展开：** 按一次展开半径 4 格的力场罩，再按一次收起。敌方投射物停在空中，力场消失时落下；火球会在力场上爆开。敌对生物被推出去。
  生物被推出去时，碰到的地方亮起一小片六边形网格、白光一闪带火花。火球在罩面上炸开一团橙光，荡开橙白两圈涟漪，冒火星和烟。相干度不够撑 1 秒时，力场转成琥珀色一闪一闪、相干度条也变琥珀色，自己听到滴滴的提示；不够 0.4 秒时闪得和滴得更快。有东西被挡下时，屏幕上那一侧边缘闪一下蓝光，准星外一小段弧线指向它。
- **时间扭曲：** 4 秒内 10 格范围的敌对生物移动减慢 70%（首领减半），其投射物速度降为四分之一，你的移动加快 20%。游戏对所有人只有一个时钟，因此这是局部减速。服务器选项（仅限单人，默认关闭）可以让整个游戏变慢。
  开启时一圈金色钟波贴着地面扫开，钟面指针先飞快倒转一圈再正常走，一声钟响。被减速的敌对生物身后拖淡紫残影，你跑动时也拖很淡的残影。投射物飞进来时边界荡开一圈紫色涟漪、一声往下沉的嗡，之后裹着紫光慢慢飘。最后 3 秒自己听到每秒一声滴答（最后半秒加快），最后 1.2 秒气泡闪烁；结束时气泡往里一收碎成紫色光点，中间一圈白光，被放开的投射物拖一道白色加速线。
- **纠缠齐射：** 本维度内的所有僚机向你的智能制导锁定目标（或你注视的生物）开火。发射时刻经过调整，所有弹体同时命中。自 0.1.11.303 起，每架僚机的伤害随手里的武器变化：铁剑或弓为配置值（默认 8），按武器伤害换算，最低 0.5 倍、最高 2.5 倍。
  下令时胸口扩开一圈青绿光，丝线一根根伸向僚机，接上的那架眼睛一闪、轻嘀一声；射程外的僚机丝线是红色，伸到一半断掉，表示它没参加。命中那一刻所有目标之间闪出青色连线，每个目标一个大十字星芒和一圈紫环，镜头一震、一声低沉的重击；准星下方显示“同步命中 ×N”，有击杀时再轻响一声。冻结齐射的弹体是金色，倒数环换成钟面。没有目标时眼前扫出一道淡青扇面，没有僚机时胸口伸出的丝线散掉。

Mk.I 量子偏转器与行为预测器保持原有效果；Mk.II 物品增加行动。只有开启 PvP 时行动才会影响其他玩家（服务器配置 QuantumSuit 中每个行动都有开关）。

## 连击与协同

自 0.1.10.1 起，行动可以组成连锁连击（量子隧穿、冻结齐射、静止弹幕），量子单元可以两两纠缠获得协同。套装计算机还有演算带宽。见“纠缠与协同”。

## 扩展槽

把 <ItemLink id="siteration:module/item_quantum_bay_expander" /> 与量子部件一起放入通用套装改装台的单元槽。该部件增加一个单元槽：头盔 5、胸甲 4、护腿 3、靴子 3。扩展是永久的；未扩展的部件保持原来的单元数。

## 相干电容器

<ItemLink id="siteration:module/item_module_coherence_capacitor" />（护腿或靴子）使相干度上限增加 50，回复加快 25%。

## 配方

<RecipesFor id="siteration:module/item_module_phase_jump_drive" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_jump_drive_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_modulator" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_phase_modulator_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_coherence_capacitor" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_entanglement_relay" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_deflector_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_module_behavior_predictor_mk2" fallbackText="-" />

<RecipesFor id="siteration:module/item_quantum_bay_expander" fallbackText="-" />
