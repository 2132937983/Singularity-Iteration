---
navigation:
  title: "纳米套装单元"
  icon: mio_icif:armor/item_armor_nano_chestplate
  parent: suit/index.md
  position: 1
item_ids:
  - mio_icif:module/item_module_myofiber
  - mio_icif:module/item_module_thermoregulator
  - mio_icif:module/item_module_emp_emitter
  - mio_icif:module/item_module_optical_camo
  - mio_icif:module/item_module_kinetic_mesh
  - mio_icif:module/item_module_recon_cloud
  - mio_icif:module/item_module_jammer
  - mio_icif:module/item_module_thermal_camo
  - mio_icif:module/item_module_gecko_setae
  - mio_icif:module/item_module_shock_gel
  - mio_icif:module/item_module_heat_sink_fins
  - mio_icif:module/item_module_micro_capacitor
  - mio_icif:module/item_module_solar_skin
  - mio_icif:module/item_module_toxin_filter
  - mio_icif:module/item_module_self_repair
  - mio_icif:module/item_module_hydrophobic
  - mio_icif:module/item_module_kinetic_generator
  - mio_icif:module/item_nano_lattice_densifier
  - mio_icif:module/item_module_myofiber_mk2
  - mio_icif:module/item_module_thermoregulator_mk2
  - mio_icif:module/item_module_emp_emitter_mk2
  - mio_icif:module/item_module_optical_camo_mk2
  - mio_icif:module/item_module_kinetic_mesh_mk2
  - mio_icif:module/item_module_recon_cloud_mk2
  - mio_icif:module/item_module_jammer_mk2
  - mio_icif:module/item_module_thermal_camo_mk2
  - mio_icif:module/item_module_gecko_setae_mk2
  - mio_icif:module/item_module_shock_gel_mk2
  - mio_icif:module/item_module_heat_sink_fins_mk2
  - mio_icif:module/item_module_micro_capacitor_mk2
  - mio_icif:module/item_module_solar_skin_mk2
  - mio_icif:module/item_module_toxin_filter_mk2
  - mio_icif:module/item_module_self_repair_mk2
  - mio_icif:module/item_module_hydrophobic_mk2
  - mio_icif:module/item_module_kinetic_generator_mk2
  - mio_icif:module/item_living_nano_lining
  - mio_icif:armor/item_armor_nano_helmet
  - mio_icif:armor/item_armor_nano_chestplate
  - mio_icif:armor/item_armor_nano_leggings
  - mio_icif:armor/item_armor_nano_boots
---

# 纳米套装单元

纳米套装可以安装升级单元。纳米单元很轻：满载的纳米套装单元约耗 13 EU/t（Mk.II 单元少 20%），储备回复期间另耗 40 EU/t。
强力效果都是爆发：爆发消耗纳米储备并增加热量。
单元在武装库的模块整备舱中安装。旧的通用套装改装台也仍然可用。

## 纳米核心

- **储备**（0 至 100）：爆发会消耗它。穿戴装有单元的纳米部件时每秒回复 2 点，每点从套装扣除 400 EU，所以回复时耗 40 EU/t。太阳能皮肤在露天日光下工作时，回复加快 25%。
- **热量**（上限 100）：每次爆发都会增加热量。每秒散热 4 点。热调节膜使散热翻倍（Mk.II 2.5 倍）。
- **散热鳍片**：每个鳍片单元使上限 +50（Mk.II +75）。胸甲和护腿上的鳍片可以叠加。Mk.II 鳍片另使散热加快 25%。
- **过热**：达到上限时过热。热量降到上限的 40% 以下之前不能爆发；没有鳍片时，穿着套装移动速度也降低 20%。
- **晶格点（LP）**：头盔 4，胸甲 6，护腿 4，靴子 4。每个<ItemLink id="mio_icif:module/item_nano_lattice_densifier" />使 LP +2，每件最多 2 个。
- **重复安装**：同一单元装在两件穿着的部件上时只生效一次，按较高的等级算。散热鳍片例外，可以叠加。
- **没电时**：没有开关的单元（疏水涂层、冲击凝胶、散热鳍片、微电容晶格、动能发电机、太阳能皮肤）在套装没电时也能工作。

## 爆发键

按 **V**（主）或 **B**（副）。在奇点管理面板中为每个键分配单元。“自动”顺序：动能冲刺、光学迷彩、动能装甲网、EMP、纳米侦察云。
动能装甲网与光学迷彩不能同时分配到两个键上，也不会同时运行。

## 单元

| 单元 | 部位 | LP | 耗电 | 爆发 | 类别 |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:module/item_module_myofiber" /> | 护腿 | 2 | 3 EU/t | 冲刺 | 纳米 |
| <ItemLink id="mio_icif:module/item_module_thermoregulator" /> | 胸甲 | 2 | 2 EU/t | - | 纳米 |
| <ItemLink id="mio_icif:module/item_module_emp_emitter" /> | 胸甲 | 3 | - | EMP | 纳米 |
| <ItemLink id="mio_icif:module/item_module_optical_camo" /> | 胸甲 | 3 | - | 迷彩 | 纳米 |
| <ItemLink id="mio_icif:module/item_module_kinetic_mesh" /> | 胸甲 | 2 | - | 装甲网 | 纳米 |
| <ItemLink id="mio_icif:module/item_module_recon_cloud" /> | 头盔 | 2 | - | 侦察 | 纳米 |
| <ItemLink id="mio_icif:module/item_module_jammer" /> | 头盔 | 2 | 4 EU/t | - | 纳米 |
| <ItemLink id="mio_icif:module/item_module_thermal_camo" /> | 胸甲 | 2 | 2 EU/t | - | 纳米 |
| <ItemLink id="mio_icif:module/item_module_gecko_setae" /> | 靴子 | 2 | 1 EU/t | - | 纳米 |
| <ItemLink id="mio_icif:module/item_module_shock_gel" /> | 靴子 | 1 | - | - | 纳米 |
| <ItemLink id="mio_icif:module/item_module_heat_sink_fins" /> | 胸 / 腿 | 1 | - | - | 纳米 |
| <ItemLink id="mio_icif:module/item_module_micro_capacitor" /> | 任意 | 1 | - | - | 纳米 |
| <ItemLink id="mio_icif:module/item_module_solar_skin" /> | 头 / 胸 | 1 | +6 EU/t | - | 纳米 |
| <ItemLink id="mio_icif:module/item_module_toxin_filter" /> | 头盔 | 1 | 1 EU/t | - | 共用 |
| <ItemLink id="mio_icif:module/item_module_self_repair" /> | 任意 | 1 | 每次回血 2 000 EU | - | 共用 |
| <ItemLink id="mio_icif:module/item_module_hydrophobic" /> | 胸 / 腿 | 1 | - | - | 共用 |
| <ItemLink id="mio_icif:module/item_module_kinetic_generator" /> | 护腿 | 1 | 每格 +8 EU（疾跑 16） | - | 共用 |
| <ItemLink id="mio_icif:module/item_module_threat_sensor" /> | 胸甲 | 1 | 6 EU/t | - | 共用 |
| <ItemLink id="mio_icif:module/item_module_blast_warning" /> | 头 / 胸 | 1 | 2 EU/t | - | 共用 |

## 爆发

| 爆发 | 储备 | 热量 | 冷却 | 持续 / 范围 | Mk.II |
|---|---|---|---|---|---|
| 动能冲刺 | 20 | 22 | 2 秒 | 约 8 格 | 10 格 |
| EMP | 35 | 55 | 10 秒 | 半径 6，眩晕 3 秒 | 半径 8，眩晕 4.5 秒 |
| 光学迷彩 | 每秒 6 | 开启时 10 | 结束后 3 秒 | 最长 15 秒 | 每秒 4.5，最长 22.5 秒 |
| 纳米侦察云 | 15 | 15 | 10 秒 | 前方 90°，24 格，10 秒 | 全向 32 格，15 秒 |
| 动能装甲网 | 25 | 30 | 15 秒 | 6 秒，伤害 ×0.7 | 8 秒，伤害 ×0.6 |

- 动能冲刺：骑乘或滑翔时不能用。落地时只计算冲刺之前的摔落高度。
- EMP：抹除飞行中的敌方弹体。不打你自己的、你的僚机的、友方的、PvP 关闭时其他玩家的弹体，也不打鱼钩和插在地上的箭。使机械类和能量类生物眩晕（铁傀儡、雪傀儡、烈焰人、恼鬼、守卫者、潜影贝、旋风人），并让苦力怕停止引爆。不会眩晕你的僚机、宠物、友方和玩家造的傀儡。锁定你的目标中断 3 秒。PvP 开启时，其他玩家（队友除外）失去迷彩，制导被干扰 3 秒。
- 光学迷彩：2.5 格外的生物失去你的踪迹，也不能把你选为目标。再按一次、攻击或射击、被生物、弹体或爆炸打伤（摔落和火焰不算）、EMP 或过热都会使其结束。PvP 开启时，其他玩家的智能制导无法锁定你。
- 纳米侦察云：生物只对你发光。其他玩家只在 PvP 开关允许时显示。
- 动能装甲网：在护甲之后再减伤，最低不少于原伤害的 5%。拆下单元或胸甲时结束。

## 各单元的作用

数字先写 Mk.I，括号里是 Mk.II。

- **纳米肌纤维**：疾跑 +15%（+22%）。不潜行时可直接迈上一格。动能冲刺。高频同步来源 1 级（2 级）。
- **热调节膜**：不会冻结。火焰伤害 ×0.5（×0.3），熔岩 ×0.7（×0.5）。散热 ×2（×2.5）。
- **毒素·辐射过滤器**：挡住中毒和凋零（Mk.II 还挡饥饿和反胃）。辐射伤害 ×0.4（×0.15），辐射效果也按同样比例跳过。整套纳米套装加上工作中的过滤器可完全防辐射。
- **微电容晶格**：所在部件储能 +250 000 EU（+400 000 EU）。
- **壁虎刚毛**：潜行贴墙可攀爬，每 tick 0.2 格（0.3）。Mk.I 停下时缓慢下滑，Mk.II 贴住不动。在灵魂沙和蜂蜜块上不减速，在冰上不打滑。纳米靴可在细雪上行走。
- **冲击凝胶**：纳米靴摔落防护耗电减少 70%（85%）。从 2 格以上落地后 8 tick 内起跳，反弹 ×1.5（×1.8）。
- **散热鳍片**：每个使热量上限 +50（+75），可以叠加。过热时不减速。Mk.II 散热加快 25%。
- **热迷彩**：潜行时生物发现你的距离降到 40%，行走时 75%（25% 和 60%）。对玩家无效。
- **干扰器**：12 格（8 格）外的敌对生物失去你的踪迹，也不能把你选为目标。首领和你 5 秒内打过的生物除外。制导武器无法锁定你。
- **自修复涂层**：5 秒（4 秒）未受伤也未攻击后，每 2 秒回复 0.5 生命（1.0），每次 2 000 EU。可以在面板中关闭。只有一个生效。
- **疏水涂层**：水中不减速，游泳速度 +30%（+50%）。
- **动能发电机**：每行走 1 格 8 EU，疾跑 16 EU（Mk.II 翻倍）。先给所在部件充电，再给其他穿着的电力护甲充电。
- **太阳能皮肤**：露天日光下 6 EU/t（12 EU/t），同时储备回复加快 25%。

## 自修复

涂层开始修复时：响一声轻的晶响，单元灯淡淡亮起，生命值左边出现一个绿色小十字。第一次回血立刻发生，之后每 2 秒一次。每次回血一道薄荷绿扫描从脚扫到头（Mk.II 另有一道从头往下），回血的那颗心闪一下绿光；回满时再响一声。第一人称下扫描沿手臂扫过。

## 安静单元的表现

- 热调节膜：挡下火焰或岩浆伤害时，胸口两侧喷出白色带橙的蒸汽、轻轻嘶一声（最多每秒一次）；冻伤被清掉时身上一层霜壳裂开，冰碴和雪片往下掉，响一声清脆的碎冰。身上有热量时胸口冒一缕淡淡的热气，热量读数旁边显示 ×2（Mk.II ×2.5），表示散热加快。Mk.II 的蒸汽更白更多，胸口还会扩开一圈淡蓝的冷光。
- 散热鳍片：胸甲的鳍片在两肩后面，护腿的在腿外侧。平时收着，热量过 40% 时一片片展开，降到三成左右再收回，展开和收回各有一声轻轻的金属咔嗒。鳍片边缘随热量从暗到橙再到红，散热时冒一点热气。过热时鳍片张到最大、烧红，向身后甩火星，配一声低沉的嗡鸣，人照常跑。HUD 热量读数上的第二个刻度，标出鳍片加出来的那段从哪里开始。Mk.II 鳍片更长，末端有一道淡蓝冷光。
- 微电容晶格：装在哪件，哪件表面就浮出一层很细的金色六边形晶格，电越多越亮，满电时缓慢呼吸，没电时完全暗下去。充电时金光从下往上一格格填满，满的一刻晶格闪一下，扩开一圈金色涟漪，响一声紫水晶风铃。一下用掉很多电时，几道金色电弧从晶格流向核心，伴一声轻轻的噼啪。物品提示里的储能条，电容加出来的那段是金色的，下面写“其中微电容 +250 000 EU”；头盔装了微电容时，按住详情键看到的面罩储能条也同样标金。Mk.II 晶格密一倍、偏白金色，风铃声更高。
- 热迷彩：开着时套装接缝慢慢转成暗紫（Mk.II 更深的蓝紫），偶尔有一层很淡的冷色波纹掠过全身；潜行时接缝再暗一档，脚边贴地飘一层薄冷雾。这些都很淡，不会让别的玩家更容易看到你。下面几样只有自己看得到：附近有敌对生物时，脚下地面一圈淡紫虚线圈，就是它们现在会发现你的距离，潜行时缩小；在平时距离内、但还没发现你的敌对生物，头顶浮一个划掉的小眼睛；一旦有怪盯上你，它头顶闪一个红色感叹号，视野边缘和接缝闪暗红，响一声低沉的低音。
- 干扰器：头盔顶部两侧不时闪出几颗很小的品红噪点（Mk.II 更亮更频繁）。附近有敌对生物时，自己脚下按干扰距离显示一圈断续的淡品红圈，像信号不好一样缺口和抖动不停变化（只有自己看得到）。怪丢失你的踪迹时，它头顶冒一团品红雪花和一个问号，伴一声短促的电子杂音；你自己还会看到它和你之间的红色追踪线在中间断开、碎成雪花。别人用智能弹道诱导瞄你时，锁定框里你身上是一团雪花。
- 壁虎刚毛：爬墙时手脚按过的地方留下淡绿的六边形印子，2 秒内淡去，伴轻轻的黏脚声（Mk.II 印子更亮）。贴墙时鞋底亮起一圈细绿光；Mk.I 下滑会在墙上留下淡淡擦痕和轻微摩擦声，Mk.II 贴住的一刻墙上张开一个小绿圈并“咔”一声锁住。在冰、灵魂沙和蜂蜜块上每一步脚下闪出几点绿光，急停时脚下张开一个小绿圈伴轻咔嗒。在细雪上留下浅浅的脚印，3 秒淡去，并扬起几粒雪。爬墙的粉尘更稀。
- 冲击凝胶：从 2 格以上落地时鞋底一闪蓝光，地面荡开一圈淡蓝凝胶波纹（摔得越高越大），溅出几滴蓝色小颗粒，伴一声闷闷的“噗”。反弹窗口打开时，自己脚下一圈蓝光往里收，鞋底一闪一闪，在圈收完前起跳。反弹时脚下拉出一道短短的淡蓝拖尾。摔落防护扣电时，储备读数上方出现一短排元胞，代表全部耗电，凝胶省下的部分亮成蓝色并写出百分比。Mk.II 颜色更深，波纹两圈，反弹音更高，拖尾更长。
- 纳米肌纤维：护腿前后两面有几道细细的薄荷绿纤维。疾跑时每一步从大腿到小腿亮一道光波，小腿后面拖出短短的绿色速度线。迈上一格时纤维从脚往上一闪，脚下一道小绿弧，伴一声轻“噔”。高频同步时纤维细细地快闪，级数越高越亮；进入同步或升一级的一刻，一道光从腿经过身体和持剑的手臂，在手上散开。储备够冲刺时纤维淡淡呼吸，不够时随储备恢复从下往上重新亮起（只有自己看得到）。Mk.II 每面多一道纤维，亮时带白芯，光波更快、速度线更长、“噔”音更高。
- 太阳能皮肤：露天日光下，装着它的部件（头盔顶和额前、胸甲肩部和上胸）浮出一层细细的金色光伏格，每隔几秒一道反光从太阳那一侧扫过。走进阳光时格线从上往下依次亮起，伴一声很轻的上扬提示音；走进阴影时慢慢暗掉，不出声。正午最亮、偏白金，清晨和黄昏暗一些、偏橙（发电量不变）。HUD 上“+N EU/s”以金色写在储备读数旁。Mk.II 格子密一倍、格里透出深蓝，反光更亮更频繁，提示音更高。
- 毒素过滤：每挡下一次中毒、凋零、饥饿、反胃或辐射，头盔两侧喷出一小股淡绿的气、嘶一声，画面顶部的消息显示“已过滤：…”（辐射最多每秒一次）。
- 疏水涂层：水里身后拖一串银白的气膜光点；上岸时水珠一下甩开，响一声甩水。
- 动能发电：每一步落地脚下蹦一小道黄色电火花，疾跑时更亮，腿侧一条灯带闪着充电。
- 计算核心（量子）：后背中线几颗青色光点往上流，算力负载越高流得越快。
- 相干电容（量子）：相干超过 100 的部分让腿上三道线圈一道道亮起；充满时膝盖一圈光环加一声低鸣；花掉相干时线圈放出电弧。

## 活体纳米内衬

<ItemLink id="mio_icif:module/item_living_nano_lining" />装在量子部件上，给它 4 LP 用来装纳米单元。
从装了内衬的量子部件放出的爆发改耗量子相干：储备消耗的 0.8 倍，最少 8。不增加热量。
这里的光学迷彩每秒按每点储备消耗 0.8 相干。

## Mk.II

每个为纳米晶格设计的单元都有 Mk.II：用 Mk.I 单元、3 个同系材料和以下三档之一合成。

- **便宜档**（太阳能皮肤、动能发电机、疏水涂层、微电容晶格、冲击凝胶、散热鳍片、毒素·辐射过滤器、自修复涂层）：4 块强化铱板和 1 个超级电路板。
- **中档**（热调节膜、壁虎刚毛、热迷彩、干扰器）：4 块致密超级铱合金板和 1 个活体电路板。
- **爆发档**（纳米肌纤维、EMP 发射器、光学迷彩、纳米侦察云、动能装甲网）：4 份简并态零素和 1 个活体电路板。

纳米 Mk.I 单元不再需要纳米超流体金属：爆发单元改用强化铱板；热调节膜、干扰器、热迷彩、壁虎刚毛和微电容晶格改用高级合金板。
Mk.II 效果更强（提示中有说明），耗电减少 20%，占用的 LP 相同。
升级时把部件放入模块整备舱，在单元槽中放入 1 个 Mk.II。Mk.I 被替换并返还。

## 高频同步

主手中开启的纳米剑会与纳米肌纤维和动能装甲网的织物同步。每个 Mk.I 来源 1 级，Mk.II 来源 2 级，最多 3 级。
1 级：攻击速度 +12%，护甲穿透 15%。2 级：+15%，22%。3 级：+18%，30%。等级越高刀刃颤动越强。

## 纳米改造为量子

用纳米部件合成量子部件时，共用单元会转移到量子部件上；纳米专用单元与晶格致密剂作为物品返还。

## 服务器设置

通用配置的 NanoSuit 节包含每个单元的开关、PvP 开关（默认全部开启）以及数值。

<ItemLink id="mio_icif:producer/block_armory" />
<ItemLink id="mio_icif:producer/block_quantum_modification_station" />
