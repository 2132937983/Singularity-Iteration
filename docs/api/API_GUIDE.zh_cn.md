# 奇点迭代（Singularity Iteration）API 指南（0.1.10.2）

本指南面向附属模组作者。文字遵循 ASD-STE100 简明技术语言原则：短句、主动语态、每个步骤只有一个指令。

## 1. 制品

| 制品 | 内容 | 用途 |
|---|---|---|
| `mio_icif-api-<版本>.jar` | 仅 `com.miophas.singularity_iteration.core.api.**` | 编译只使用 API 的附属模组。 |
| `singularity-iteration-core-<版本>.jar` | API、运行时、预制类、平台辅助类 | 编译继承预制方块实体的附属模组。 |
| `singularity-iteration-<版本>.jar` | 完整模组 | 运行游戏。 |

API 包不引用任何运行时、预制或 `common` 类。构建会检查这一点（`checkCoreArchitecture`）。示例附属（`src/addonExample`）只依赖核心 JAR 编译。

### 1.1 步骤：添加依赖

1. 把 API JAR 作为仅编译（compileOnly）依赖加入构建。
2. 把完整模组 JAR 加入运行类路径。
3. 在 `neoforge.mods.toml` 中添加对 `mio_icif` 的依赖。附属离不开它时，设置 `type="required"`；只做联动时，设置 `type="optional"`。
4. 如果依赖是可选的，把每个 API 调用放进一个只在 `ModList.get().isLoaded("mio_icif")` 为真时才加载的类中。

## 2. 通用规则

* 除非某节另有规定，在服务器线程上调用 API。
* 在模组构造期间或初始化事件中注册。服务器启动后不要注册。
* API 中的注册表在两端都开放。请在两端都注册，因为客户端使用这些数据显示名称、颜色和界面。
* `core.api` 主要类型（`docs/dev/trilingual_manifest.txt`）的注释包含英文（ASD-STE100）、中文与日文三部分（见 `docs/dev/COMMENT_STYLE.md`），以英文为准。
* API 不改变世界存档格式。附属添加的数据保存在附属自己的数据组件或附件中。

**注意：** 不要保留 API 传给回调的 `ItemStack` 引用。回调之后该物品堆可能改变。

## 3. 量子套装单元（`core.api.suit`）

附属可以为量子套装添加升级单元。该单元与内置单元行为相同：量子改装台安装和拆卸它，奇点管理面板显示它的开关，它的能量消耗使用整套能量池。

| 类型 | 功能 |
|---|---|
| `SuitModuleSpec` | 单元数据：ID、部位、耗电（EU/t）、颜色、是否需要面罩、单元物品。 |
| `ISuitModuleItem` | 单元物品的接口，返回 spec。 |
| `SuitModuleBehavior` | 单元的工作。单元生效时，每个服务器 tick 运行一次。 |
| `SuitModuleRegistry` | 注册，以及查询 `isActive(player, id)`。 |

### 3.1 规则

* ID 必须带有你的模组命名空间，例如 `myaddon:sonar`。内置单元没有命名空间。
* 附属单元计入该部件的单元容量（头盔 4、胸甲 3、护腿 2、靴子 2）。
* "生效"指：安装在已穿戴的量子部件中、在面板中已开启、能量足够（至少一个 tick 的耗电），并且 `needsVisor` 为真时已穿戴量子头盔。
* 耗电每秒收取一次。部件的节能附魔适用。
* 抛出异常的行为会被记录日志，该 tick 内单元保持关闭。
* 模组被移除后，部件仍保留其单元 ID。该单元不起作用，也不占用容量。

### 3.2 步骤：添加单元

1. 编写继承 `Item` 并实现 `ISuitModuleItem` 的物品类。
2. 创建 `SuitModuleSpec`。示例：

   ```java
   public static final SuitModuleSpec SPEC = new SuitModuleSpec(
       ResourceLocation.fromNamespaceAndPath("myaddon", "sonar"),
       Set.of(EquipmentSlot.HEAD), 3, 0x33CCAA, true,
       ResourceLocation.fromNamespaceAndPath("myaddon", "sonar_unit"));
   ```

3. 在模组构造函数中注册 spec 和行为：

   ```java
   SuitModuleRegistry.register(SPEC, (player, piece) -> {
       if (player.tickCount % 40 == 0) { /* 单元的工作 */ }
   });
   ```

4. 添加翻译键 `module.myaddon.sonar`（名称）和 `module.myaddon.sonar.desc`（说明）。
5. 为单元物品添加配方。

面板开关键为 `fcs_<命名空间>_<路径>`（`SuitModuleSpec.featureKey()`）。

### 3.3 纳米套装单元与爆发（0.1.8.5）

自 0.1.8.5 起纳米套装也可以安装单元。纳米部件按晶格点数（LP）计：头盔 4、胸甲 6、护腿 4、靴子 4，每个致密剂 +2，最多 2 个。
两参数的 `register` 不变：这样注册的单元仅限量子。

| 类型 | 作用 |
|---|---|
| `SuitClass` | `QUANTUM` 或 `NANO`。 |
| `SuitModuleTraits` | 纳米部件上的 LP（1..6）、适用的套装类别与可选的爆发。`nano(lp, burst)`、`shared(lp)`、`QUANTUM_ONLY`。 |
| `SuitBurstSpec` | 爆发消耗：储备点、热量、冷却 tick、是否持续型。 |
| `SuitBurstBehavior` | 服务器上的 `fire(player, piece, input)`。爆发成功时返回真；只有此时才支付消耗。 |
| `SuitNanoCore` | 玩家储备、热量、热量上限与过热状态的只读视图。0.1.11.2 起另有 `trySpendReserve` 与 `addHeat`（27.3）。 |
| `ArmorCapacityBonus`（`core.api.item`） | 单件电力护甲由自身数据带来的额外 EU 容量。 |

步骤：带特性注册。

```java
SuitModuleRegistry.register(SPEC, SuitModuleBehavior.NONE,
    SuitModuleTraits.nano(2, new SuitBurstSpec(15, 10, 60, false)),
    (player, piece, input) -> { /* 爆发内容 */ return true; });
```

规则：

* 爆发单元必须同时提供 `traits.burst()` 与爆发行为。
* 穿戴者在奇点管理面板中把爆发分配给 V 或 B 键。
* 调用 `fire` 之前，奇点迭代会检查单元（装在已穿戴的纳米部件中、已开启、有电）、过热锁定、冷却与储备。
* 附属爆发为单次型；0.1.8.5 中附属单元的持续型标志会被忽略。

### 3.4 框架核心（0.1.9.0）

套装头盔或胸甲的核心插槽可装一个框架核心。插槽是数据组件 `mio_icif:suit_core`（字符串 ID：`solar_array_1`、`solar_array_2`、`solar_array_3`、`graviton`、`propulsion`）。可读取它来显示或响应核心；不要写入，请使用通用套装改装台。

| 钩子（`core.prefab.flight.JetpackFlightController`） | 作用 |
|---|---|
| `THRUST_SCALE` | 胸甲喷气背包物品的推力倍率（高级推进：1.15）。 |
| `NO_CEILING` | 胸甲喷气背包物品没有飞行高度上限时为 true。 |

奇点迭代在启动时设置这两个钩子。附属若要修改，必须保留原函数并与之组合。

太阳能头盔系列、高级量子胸甲与重型量子胸甲已退役。其 ID 保留为隐藏的旧式外壳，会转换为装有核心的标准部件。其类（`mio_icif_*_solar_helmet`、`mio_icif_chestplate_advanced_quantum`、`mio_icif_chestplate_heavy_quantum`）已删除；引用它们的附属应改为检查核心。

### 3.5 量子行动（0.1.10.0）

自 0.1.10.0 起，量子单元可以在行动键（V 与 B，与纳米爆发共用）上拥有主动能力。行动消耗量子相干度（0..100，每个相干电容器 +50，由 EU 回复）。相干度降到 0 时核心退相干数秒，拒绝一切行动。没有行动的单元不受影响：0.1.9.2 的所有类型与签名均未改变。

| 类型 | 作用 |
|---|---|
| `SuitActionSpec` | 相干度消耗、冷却 tick、是否持续型、持续型每秒消耗。`single(cost, cooldown)`、`sustained(start, perSecond, cooldown)`。 |
| `SuitActionBehavior` | 服务器上的 `fire(player, piece, input)`；成功时返回真（只有此时才支付消耗）。持续型行动每 tick 还会收到 `sustain`（返回假则结束）与最后的 `end`。 |
| `SuitQuantumActions` | `register(unitId, spec, behavior)`、`get(key)`、`all()`。 |
| `SuitQuantumCore` | 玩家相干度、相干度上限与退相干锁定的只读视图。0.1.11.2 起另有 `trySpendCoherence`（27.3）。 |

步骤：照旧注册单元，再注册其行动。

```java
SuitModuleRegistry.register(SPEC, SuitModuleBehavior.NONE);                // 量子单元
SuitQuantumActions.register(SPEC.id(), SuitActionSpec.single(15, 200),
    (player, piece, input) -> { /* 行动 */ return true; });
```

规则：

* 单元必须允许量子类别，并位于穿戴中的量子部件上；穿戴者在奇点管理面板（量子核心分区）把行动分配给 V 或 B。
* 奇点迭代在 `fire` 之前检查单元（已安装、开启、有能量）、退相干锁定、冷却与相干度。持续型行动需要多于启动消耗的相干度；再次按键、`sustain` 返回假、相干度耗尽（退相干）或单元停止时结束。
* ID 必须带附属命名空间；请在服务器启动前在两端注册。

### 3.6 纠缠协同与演算带宽（0.1.10.1）

自 0.1.10.1 起，穿戴者可以在量子胸甲上把两个量子单元链接起来（2 条链接，演算核心启用时 3 条）。链接的一对单元构成协同。
量子部件上每个生效的单元还会占用套装计算机（演算带宽，QB）。超出预算（20 QB，装有演算核心时 28 QB）时，传感器刷新减半，相干度回复速度减半。
现有附属不受影响：0.1.10.0 的所有类型与签名均未改变。

| 类型 | 功能 |
|---|---|
| `SuitSynergies` | `register(id, unitA, unitB)`、`get(key)`、`all()`、`active(player, id)`。这一对单元会显示在纠缠矩阵中；效果由附属在 `active` 为真处实现。名称：`Entry.nameKey()` 与 `nameKey + ".desc"`。 |
| `SuitBandwidth` | `register(unitId, cost)`（0..16 QB）、`cost(key)`、`load(player)`、`budget(player)`。 |

步骤：注册协同，然后在效果生效处检测。

```java
SuitSynergies.register(ResourceLocation.fromNamespaceAndPath(MODID, "deep_scan"), MODID + ":sonar_unit", "ore_scanner");
SuitBandwidth.register(ResourceLocation.fromNamespaceAndPath(MODID, "sonar_unit"), 2);

if (SuitSynergies.active(player, DEEP_SCAN)) { /* 协同效果 */ }
```

规则：

* 两个单元都必须安装在穿戴中的量子部件上并处于生效状态（已安装、开启、有能量）。
* 单元键为内置 ID（`"entity_esp"`）或已注册的附属 ID（`"addon:unit"`）。两个键必须不同。
* 未注册消耗的附属单元占用 0 QB（与 0.1.10.0 相同）。
* ID 必须带附属命名空间；请在服务器启动前在两端注册。指向已移除附属协同的链接会保留在胸甲上，但不起作用。

## 4. 弹道（`core.api.item`）

火控 HUD、智能弹道诱导单元和无人机使用同一个弹道模型。每一步为一个 tick：先移动，再阻力，再重力。

| 类型 | 功能 |
|---|---|
| `BallisticProfile` | 发射速度、重力、阻力、水中阻力、"就绪"标志。工厂方法：`arrow`、`thrown`、`straight`。 |
| `IBallisticWeapon` | 武器物品的接口，返回当前射击的参数。 |
| `BallisticProfiles` | 查询，以及为其他模组物品注册的提供器。 |

查询顺序：

1. 物品实现了 `IBallisticWeapon`。
2. 已注册的提供器（`BallisticProfiles.register`），按注册顺序。
3. 客户端从该物品的射击中学习到的参数（见 4.2）。
4. 内置原版参数（弓、弩、三叉戟、投掷物）。

### 4.1 步骤：描述武器

1. 在武器物品上实现 `IBallisticWeapon`。
2. 返回本次射击的参数。有蓄力时间的武器使用 `useTicks`。`BallisticProfile.drawPower(useTicks, fullDrawTicks)` 给出原版的蓄力曲线。
3. 武器无法射击时返回 `null`。

对于其他模组的物品，请注册提供器。提供器对不认识的物品必须返回 `null`。

### 4.2 学习到的参数

本地玩家用没有参数的武器射击时，客户端观察新弹射物一个 tick，测量发射速度、阻力和重力。每个物品最多保存 12 次射击，存放在 `config/mio_icif-ballistics.json`。在流体中的射击、带推力的射击和立即命中的射击不被采用。

### 4.3 喷气背包推进器音效（0.1.8.1）

实现 `IJetpackItem` 并调用 `JetpackFlightController.tick` 的喷气背包物品，无需其他代码即可获得推进器音效。客户端播放点火音、随推力变化的循环音和熄火音。其他玩家通过服务器只在推力状态变化时发送的小数据包听到声音。

1. 覆盖 `getThrusterSound()` 选择音效档：`THRUSTER_ELECTRIC`（轻型涡轮，默认）、`THRUSTER_ADVANCED`（重型轰鸣）或 `THRUSTER_IONIC`（低沉离子嗡鸣）。
2. 不要为同一次飞行再播放自己的循环音，两种声音会重叠。

未知值使用 electric 档。
## 5. 军械库（`core.api.armory`）

奇点迭代在服务器线程上把以下事件发布到 `NeoForge.EVENT_BUS`。

| 事件 | 时机 | 可取消 |
|---|---|---|
| `ArmoryEvent.Summon` | 套装飞向穿戴者（玩家或同伴）之前。 | 是。不消耗能量，不移动物品。 |
| `ArmoryEvent.PieceDocked` | 飞行部件装备完成之后。 | 否。 |
| `ArmoryEvent.WingmanDeploy` | 储存的套装作为僚机出动之前。 | 是。 |
| `ArmoryEvent.WingmanCommand`（0.1.10.2） | 来自指挥轮盘或全息台的量子指挥命令执行之前：MOVE、HOLD、SUPPRESS、FOCUS、FORM_UP、MODE、SQUAD、RETURN、QUANTUM_RECALL。`getOrder()`、`getWingmen()`、`getPoint()`（定点命令）、`getTarget()`（FOCUS）。 | 是：该命令不改变任何东西。 |

### 5.1 数据标签

| 标签 | 类型 | 功能 |
|---|---|---|
| `mio_icif:armory/remote_equip` | 实体类型 | 可以从军械库接收套装的同伴。实体必须是 `OwnableEntity` 且归该玩家所有。默认：`touhou_little_maid:maid`（可选条目）。 |
| `mio_icif:armory/drawn_blade` | 物品 | 以拔刀姿态飞到手中的物品。拔刀剑：重锋（SlashBlade: Resharped）的刀无需此标签即可识别。 |
| `mio_icif:wingman/fulton_immune` | 实体类型 | 富尔顿回收不能带走的生物。首领（`c:bosses`）始终免疫。 |
| `mio_icif:resonance_immune` | 方块 | 力场共振解体不会破坏的方块。 |
| `mio_icif:radiation_shielding`（0.1.10.5） | 方块 | 强辐射屏蔽：直线上每个方块只让 10 % 通过。默认：铅块与 `#c:storage_blocks/lead`。 |
| `mio_icif:radiation_shielding_weak`（0.1.10.5） | 方块 | 弱辐射屏蔽：每个方块让 50 % 通过。默认：强化石头、黑曜石、哭泣的黑曜石、强化深板岩、铁块、下界合金块、`#c:storage_blocks/steel`。 |
| `mio_icif:blast_warning`（0.1.10.5） | 实体类型 | 爆炸预警单元把该实体视为爆炸物（半径 4）。半径、引信与标签用同名数据映射设置（见第 12 节）。 |
| `c:capturing_not_supported` 等（0.1.10.5） | 实体类型 | 僚机加入 `c:capturing_not_supported`、`c:teleporting_not_supported`、`industrialforegoing:mob_imprisonment_tool_blacklist`、`ars_nouveau:jar_blacklist`、`enderio:soul_vial_blacklist`。 |

### 5.2 僚机的出击令牌与崩溃保护（0.1.10.5）

* 每次出动生成一个出击令牌（实体 NBT `Sortie`，世界数据 `mio_icif_wingman_sorties`）。套装归还时令牌关闭。带着已关闭令牌、或与已加载僚机同令牌进入世界的僚机是副本：`EntityJoinLevelEvent` 被取消，其物品清空且不掉落。没有令牌的旧僚机会被收养。
* 对僚机使用任何物品都无效（`mobInteract` 返回 CONSUME，`PlayerInteractEvent.EntityInteract` 与 `EntityInteractSpecific` 被取消）。不要依赖“对僚机右键物品”的交互。
* `LevelEntityTickGuardMixin` 包住每个实体的 tick：僚机或其所有者链通向僚机的实体（或带实体标签 `mio_icif.wingman_owned`）抛出异常时，僚机归还套装并离开，衍生实体被移除；其他实体照常走原版崩溃报告。
* 僚机拥有玩家的全部属性（`ENTITY_INTERACTION_RANGE`、`SWEEPING_DAMAGE_RATIO` 等），给 `Mob` 读取玩家属性的武器模组不再抛出异常。

## 6. 能量（`core.api.energy`）

0.1.8.0 没有改变能量 API 的约定。EU 网络使用公平分配（0.1.11.32 起是唯一的分配方式，`distributionMode` 已移除）。

1. 用 `EnergyNodeRegistry.register(id, profile)` 注册每个方块的角色。使用 `EnergyNodeProfile.generator(packet)`、`storage(packet)` 或 `consumer()`。
2. 提供方块能力 `EUApi.SIDED`。对于预制方块实体，调用 `CoreCapabilityRegistration.registerEntity(event, type)`。
3. 网络按负荷优先级（重要、普通、可延后）逐级供电，一级分完才到下一级。同一级内分四个阶段：用电器的额定份额 → 储能设备的额定份额 → 用电器的剩余空间 → 储能设备的剩余空间（0.1.11.276 起；之前是用电器的两个阶段在前）。每个阶段内按最大最小公平（注水）分配（0.1.10.12 起）。额定输入（`maxReceive`）是每 tick 优先分到的份额，不是上限；每个电包仍不能超过方块的电压等级。电源的先后见第 21 节。

### 6.1 电池堆叠（`core.prefab.item.AbstractBattery`，0.1.10.3）

* 只有空电池可以堆叠。堆叠数大于 1 的电池在没有电量时可堆叠到该数量；一旦有电量，`getMaxStackSize(ItemStack)` 使该堆不再增长，因此两个有电的电池即使电量相同也不会合并。
* 新构造函数 `AbstractBattery(Properties, maxEnergy, initialEnergy, chargeRate, maxStackSize, emptyStackSize)`：`maxStackSize` 为 1 时保留不可堆叠的存储方式（默认组件保存 `initialEnergy`，旧存档电量不变），空电池仍可堆叠到 `emptyStackSize`。`getEmptyStackSize()` 返回该数量。
* 可堆叠的空电池不带 `mio_icif:battery_energy` 组件：新的、合成的与放空的电池是同一种堆。旧版本以显式 0 保存的堆在加载时规范化（`verifyComponentsAfterLoad`）。
* 多于一个的电池堆从不接收或输出电量：`addEnergy`、`extractEnergy`、FE 能力与物品 API 的转移都拒绝它；对可堆叠电池的这种堆，`setEnergy` 忽略正值。机器电池槽只放一个电池，所以把一堆放进充电槽时只留下一个。
* 依赖“同电量的有电电池可堆叠”的附属电池可以重写 `getMaxStackSize(ItemStack)`。

### 6.2 机器关闭的面（`IEnergyBlock#canConnect`，0.1.10.4）

* EU 网络建立端口时，会向每个基于 `AbstractEnergyBlockEntity` 的机器询问 `canConnect(side)`。返回 false 的面不接收也不输出 EU，直接相贴的发电机或多方块电源（核反应堆及其反应仓）也一样；该面的外部 EU 与 FE 能力同样拒绝。
* 基类开放全部六个面，因此现有机器的面不变。
* 结果会变化的机器（例如取决于相邻方块）调用 `IndependentSiEnergy.changed(blockEntity)`，让网络重建端口。反应堆冷却液注入器用它关闭接触反应堆的面。

### 6.3 节能附魔与费用检查（`core.api.item.EnergySaving`，0.1.10.5）

* 每次扣费都先经过 `EnergySaving.apply`，实际扣除的 EU 低于名义费用，而且小额费用可能为 0。**不要拿实际扣除量和名义费用比较。**
* 扣费前的电量检查使用新方法 `EnergySaving.maxCost(stack, amount)`（节能后的费用向上取整，`apply` 永远不会更多）。`IWeaponItem#canShoot`、`IJetpackItem#canFlyTick`、`IElectricToolItem#hasEnoughEnergy`、`IElectricArmorItem#hasEnoughEnergy` 与预制类 `AbstractElectricTool`、`AbstractElectricArmor` 的同名方法已改用它。
* 套装费用：`SuitEnergyPool.canPay` / `payAll`（全有或全无，返回是否付清）/ `payPart`（返回名义费用中被覆盖的部分）。旧版本中智能诱导把扣除量与名义费用比较，带节能头盔时从不生效。

## 7. 蓝图建造机与资材接口

* 军械库资材接口提供 `Capabilities.ItemHandler.BLOCK`（27 个槽位）。相邻的、提供同一能力的任何存储都可以为无人机供料。
* 无人机只使用普通物品堆：没有修改过的组件（内容物、名称、附魔）。
* 建造机读取 `schematics` 文件夹中的 `.nbt` 结构文件和 `.litematic` 文件，以及已部署的机械动力蓝图（数据组件 `create:schematic_*`）。
* 每次放置都以带有所有者档案的假玩家触发 `BlockEvent.EntityPlaceEvent`。保护类模组可以取消它。

## 8. 文档挂钩

* GuideME：手册是代码构建的指南（`mio_icif:manual`）。标签 `<ReactorSimulator chambers="N" preset="行/行/..."/>` 显示核反应堆模拟器。预设的每一行是以逗号分隔的组件键（`_` 表示空位）。
* 机械动力思索（Ponder）：军械库、核反应堆发电机、蓝图建造机和喷射管道的场景。文本键：`mio_icif.ponder.<场景>.header` 与 `.text_N`。

## 9. Mixin

0.1.8.0 移除了调用器 mixin `CropBiomeAccessor`，由访问转换器（`META-INF/accesstransformer.cfg`）替代。以下功能使用 NeoForge 事件或数据附件，不使用 mixin：电力护甲吸收（`LivingDamageEvent.Pre`）、套装能量池、军械库来源（玩家附件 `mio_icif:armory_origin`）、僚机所有者登记、智能诱导和共振力场（tick 事件）。

保留的 mixin 及原因：

| Mixin | 原因 |
|---|---|
| `ItemStackMaxStackMixin`、`DataComponentMaxStackMixin` | 存取超过 99 的物品堆（物品数量与 `max_stack_size` 组件）。NeoForge 没有针对编解码器上限的挂钩。自 0.1.10.16 起只放宽编解码范围，不会让任何物品堆得更多。 |
| `LargeStackContainerMixin`、`LargeStackSlotMixin`（0.1.10.16） | `Container#getMaxStackSize(ItemStack)` 与 `Slot#getMaxStackSize(ItemStack)` 只对奇点迭代的 `LargeStackItem`（工业货币）给出超过 99 的上限，并且只在默认上限为 99、能保存大堆叠的容器中（原版容器、奇点迭代的 `LargeStackContainer`）。取代此前让所有容器报告 9,999 的全局 `ContainerMaxStackMixin`。可选（`require = 0`），启动时自检。 |
| `LivingEquipEnergyMixin` | 只有储能不同的物品堆不能触发装备音效和游戏事件。没有可取消的 NeoForge 事件。 |
| `ArmorEquipSoundMixin` | 其他模组的空装备音效会使脚步声模组崩溃。该 mixin 提供回退值。 |
| `client.ItemInHandReequipMixin` | 对所有物品（包括附属物品）的纯能量变化不播放重新装备动画。`IItemExtension` 只覆盖本模组的物品。 |
| `client.AdvancementTabMiophaMixin`、`client.AdvancementWidgetHintMixin` | 进度界面布局。没有对应事件。 |
| `client.FcsGlowMixin`、`client.FcsTeamColorMixin` | 套装传感器的客户端描边发光。没有对应事件。 |
| `client.PlayerManeuverPoseMixin` | 飞行时的肢体姿态。`RenderPlayerEvent` 只能修改姿态矩阵，不能修改模型部件。 |
| `LevelEntityTickGuardMixin`（0.1.10.5） | 包住 `Level#guardEntityTick` 中的实体 tick：僚机及其衍生实体出错时不再让世界崩溃。没有对应事件。 |
| `IndependentChunkMixin`（核心） | 能量网络拓扑时钟，以及电缆/变压器方块实体工厂。NeoForge 没有创建方块实体的挂钩。 |

## 10. 版本规则（建议方案）

以下规则是对 API 的建议，项目尚未正式采用。

* 版本迭代规则中，版本格式为 0.1.x.y
* 在该版本格式下，0 意为非正式版，1 代表奇点迭代第一系列版本，x代表该系列里第x个大更新内容，y代表在第x个更新内容的基础上进行的第y个增添或漏洞补正
* 小版本（0.1.8.x）保持 API 源码兼容。删除内容会提前一个版本公告。
* 标记为 `@Deprecated` 的 API 保留一个小版本。
* 运行时请检查 `MioIcifAPI.instance()`。不要调用内部类。

## 11. 作物与次世代作物扫描仪（0.1.8.2）

### 11.1 新增的默认方法

| 方法 | 作用 |
|---|---|
| `IPlanter#doManualHarvest(Player)` | 为玩家手动收获。掉落物放入物品栏，放不下的掉在脚下。不会产出物品的收获不执行（植物保持阶段）。默认实现调用 `doManualHarvest()`。 |
| `IPlanter#markTended(long)` / `isTended()` | 作物监护机照料。被照料的作物至少获得所需环境品质 + 50（无惩罚，生长至少 +50%）。默认实现不做任何事。 |
| `ICropSeedItem#setCropTraits(ItemStack, int, int, int)` | 写入生长／产量／抗性（各 0..31）。基因编辑使用它。种子物品有自己的存储格式时请覆盖。 |

### 11.2 数据

* 配方材料 `mio_icif:crop_seed`：指定植物与产量范围的种子袋。使用 `Ingredient#test` 检查配方的机器可以按产量调整产物。
  `{"type": "mio_icif:crop_seed", "plant": "mio_icif:wheat", "min_gain": 8, "max_gain": 15}`（`min_gain` 默认 0，`max_gain` 默认 31）。
* 物品标签 `mio_icif:crop_seed_bags`：种子袋。种子袋不在 `c:seeds` 中，因为多个模组在配方中消耗 `#c:seeds`（种子油、磨盘），会毁掉已分析的种子袋。
* 附属植物的学名（扫描仪 HUD 与菜单）：语言键 `<modId>.plant.<typeId>.scientific`。没有该键时显示 “<类型> sp.”。

### 11.3 规则

* 交配研究列出自然杂交的候选（`PlantHybridization#calculateRatio`）。自然杂交无法产生的植物也无法研究。
* 附属不要调用 `CropAnalyzerMenu`。它是内部类，菜单与槽位布局可能改变。

## 12. 数据包扩展（0.1.10.5）

### 12.1 复制清单（`data/<命名空间>/uu_replication/*.json`）

0.1.11.441 起，每种物品只有一个价格：原料的价格写在 `data/mio_icif/uu/scanner/base_materials.json` 里，其他物品一律按最便宜的配方计算（IC2 参照表已删除）。复制清单在其上加入固定价格、能量费用或禁止项：清单里的价格优先于原料表和配方，由它们合成的物品也按它计算。因此附属模组只需要给原料定价，不要给能合成的物品定价。

```json
{
  "entries": [
    { "item": "minecraft:netherite_scrap", "uu": 1500 },
    { "item": "minecraft:nether_star", "uu": 100000, "eu": 60000000 },
    { "tag": "c:ores/tin", "uu": 1.4 },
    { "item": "minecraft:dragon_egg", "deny": true },
    { "item": "othermod:gem", "uu": 40, "required": false }
  ]
}
```

* `item` 或 `tag`（二选一）；`uu`：每件 mB（大于 0）；`eu`：可选，每件 EU（默认每 mB 5,120 EU，复制机每 tick 最多 8,192 EU）；`deny: true`：不可扫描、不可复制；`required: false`：未知 ID 静默跳过。
* 文件按 ID（命名空间、路径）排序加载，同一物品以后者为准。错误条目只写警告并跳过，不影响其他价格。上限 4096 个物品，每个标签 512 个。
* 默认清单 `data/mio_icif/uu_replication/defaults.json`（95 条）；数据包在同一路径放文件即可替换。
* 运行时：`UuQuoteBook.energy(server, item)` 返回清单给出的每件 EU（无则 -1）。

### 12.2 爆炸预警数据映射（`mio_icif:blast_warning`）

实体类型数据映射，同步到客户端：`data/<命名空间>/data_maps/entity_type/blast_warning.json`。

```json
{ "values": { "othermod:c4": { "radius": 6, "fuse": 5, "label": "C4" } } }
```

* `radius`：危险半径（格，必填）；`fuse`：完整引信秒数（可选）；`label`：HUD 标签（可选，最多 9 个字符）。
* 计时来源顺序：实体的公开 `getFuse()`（或 `getFuseTime`、`getFuseTicks`、`getFuseTimer`，单位 tick）→ `fuse` 减去客户端上的实体年龄 → 无计时（HUD 显示“--”）。
* 没有数据映射时，实体类型标签 `mio_icif:blast_warning`、原版 `PrimedTnt` 子类、苦力怕子类、爆炸类投射物和名称含爆炸词的实体也会被识别（见指南“爆炸预警计时器”）。

### 12.3 发酵机配方（`"type": "mio_icif:fermenter"`）

发酵机没有内置配方：它发酵配方类型 `mio_icif:fermenter` 中列出的流体。默认配方为 `data/mio_icif/recipe/fermenter/biomass_to_biogas.json`（IC2 数值）。

```json
{
  "type": "mio_icif:fermenter",
  "input": { "fluid": "mio_icif:biomass", "amount": 20 },
  "heat": 4000,
  "output": { "id": "mio_icif:biogas", "amount": 400 },
  "byproduct": { "id": "mio_icif:resource/item_fertilizer", "count": 1 },
  "byproduct_interval": 500
}
```

* 每次运行消耗 `input`（流体或流体 `tag`，以及每次的 mB）与 `heat`（HU，大于 0），产出 `output`。
* 每发酵 `byproduct_interval` mB 输入（默认 500）产出一次 `byproduct`（可选）。
* 一种流体只对应一个发酵配方：第一个接受它的配方。输入罐只接受配方输入，输出罐只接受配方输出。
* Java：`IRecipeRegistrationAPI#registerFermenterRecipe(id, FluidStack input, int heat, FluidStack output)`（无副产物）与 `IRecipeAPI#findFermenterRecipe(FluidStack, Level)`。两者的物品形式已弃用且不起作用：发酵机处理的是流体。

### 12.4 配方 API 与机器（0.1.10.14）

`IRecipeAPI#getAllRecipeTypeIds()` 中的每个配方类型都已注册，各类型的配方都能同步（0.1.10.14 之前，一个未注册类型的配方会让全部运行时配方同步失败）。机器读取以下类型：

| 配方类型 | 机器 | 配方的作用 |
|---|---|---|
| `mio_icif:electric_furnace` | 电炉、感应炉 | 先于原版冶炼配方使用，并给予其经验。 |
| `mio_icif:recycler` | 回收机 | 该物品按配方的概率给出配方产物（未给概率时为 1/8），否则什么也不给。 |
| `mio_icif:electrolyzer` | 电解机 | 水单元之外的另一种输入：给出产物，并像水单元一样储存 200 EU。针对水单元的配方优先。 |
| `mio_icif:mass_fabricator` | 物质生成机 | 增幅剂：每个物品增加 `credit` EU 的增幅额度，优先于内置的废料数值。 |
| `blender`、`welder`、`laser_engraver`、`precision_assembler`、`vacuum_freezer`、`plasma_furnace`、`fusion_reactor`、`lathe`、`scanner`、`replicator` | 无 | 供附属模组的机器使用（`IRecipeAPI#find...`）。 |

* 机器保持自身的速度与 EU/t（IC2 数值），与其 JSON 配方相同：配方的 `processTime` 与 EU/t 供附属模组的机器使用。
* 物质生成机增幅剂：`IRecipeRegistrationAPI#registerMassFabricatorAmplifier(id, Ingredient, int euCredit)`，或数据包配方：

```json
{ "type": "mio_icif:mass_fabricator", "ingredient": { "item": "minecraft:nether_star" }, "credit": 700000 }
```

* 车床部件：`IRecipeRegistrationAPI#registerLatheShape(id, blank, int[] profile, ItemStack part)` 把一个型面（5 个位置，铁坯料 1 到 5，木坯料 1 到 3）命名为某物品的部件。车到该型面的坯料显示其名称（翻译键 `lathe_shape.<命名空间>.<路径>`，没有时显示型面），JEI 也会列出。合成配方用 `{"type": "mio_icif:lathe_state", "item": "mio_icif:normal/item_iron_turning_blanks", "state": [5, 4, 3, 2, 1]}` 要求该部件。型面不是配方：请在两端注册（例如在 `FMLCommonSetupEvent` 中）。
* JSON 回收机配方可写 `"chance"`（0 到 1，可选）。
* 已弃用，始终返回 `false`：`registerLatheRecipe`（改用 `registerLatheShape`）、`registerMassFabricatorRecipe`（改用 `registerMassFabricatorAmplifier`）、`registerScannerRecipe` 与 `registerReplicatorRecipe`（扫描机与复制机依据 UU 物质价格工作：请使用复制清单，见 12.1）。
* `syncToRecipeManager()` 只改变服务端的配方；客户端（以及 JEI）看到的是数据包配方。

## 13. 机器预制类：物流路由、超频调节、流体容器（0.1.10.6）

### 13.1 弹出与抽入升级的物品路由（`AbstractProcessingMachineBlockEntity`）

* 未设定方向时按以下顺序尝试各面：先存储，再其他方块，最后机器。`protected int neighbourKind(Direction)` 返回 0（存储：方块标签 `mio_icif:automation/storage`、箱子、木桶、潜影盒）、1（其他）或 2（机器：方块标签 `mio_icif:automation/processor`、所有 `AbstractProcessingMachineBlockEntity`、熔炉类、酿造台）。`protected Direction[] byTargetPriority(Iterable<Direction>)` 按此稳定排序。特殊邻居可重写 `neighbourKind`。
* 防来回传递，`protected boolean pingPong(Direction face, boolean eject)`：机器不会弹出到最近 `PING_PONG_TICKS`（200 tick）内从中抽入过的机器，不会从自己弹出过的机器抽入，也不会弹出到弹出口朝向自己的相邻机器（`public boolean ejectsToward(Direction)`）。存储邻居从不受限。
* 标签：`mio_icif:automation/storage`（默认 `#c:chests`、`#c:barrels`、`#minecraft:shulker_boxes` 与 SI 的储物箱）与 `mio_icif:automation/processor`（空）。可把你的模组方块加入其中。

### 13.2 超频调节

* `getInstalledOverclockers()`、`getOverclockThrottle()`（0～100 %）、`getActiveOverclockers()`、`setOverclockThrottle(int percent)`（服务器端；会限制范围、重算属性并标记方块实体已更改）。`static activeOverclockers(int installed, int percent)` 四舍五入到整数个超频升级。
* 属性来自 `MachineUpgradeStats.withActiveOverclockers(int)`：速度与能耗按生效的超频升级计算，储能加成保留全部已安装的升级。自行构建属性的子类调用 `throttled(MachineUpgradeStats)`。
* 保存为 NBT 键 `scex_oc_throttle`（不存在即 100 %）。安装至少 1 个超频升级时机器界面显示滑块，发送 C2S 数据包 `mio_icif:machine_overclock`（容器 ID、百分比）。服务器只在该机器的菜单打开且有效时应用。

### 13.3 显示用进度

* 超频后的快速加工可能在同一 tick 内完成并重置进度，界面因此总是显示 0。`getDisplayProgress()` 在加工完成后的那一 tick 返回满进度；菜单同步它而不是 `getProgress()`。`getDisplayProgressPerTick()` 与 `getTicksPerOperation()` 给出当前设定下的速度。

### 13.4 流体容器与标签

* 流体机器通过物品流体能力（`Capabilities.FluidHandler.ITEM`）接受所有流体容器：桶、部分装满的单元、其他模组的容器。仍有流体的容器留在原槽，倒空的容器进入空容器槽。你的容器只需提供正确的 `IFluidHandlerItem`（`getContainer()` 返回剩下的物品）。
* 作物监管机从任意面接收水与除草剂；其流体抽入升级按名称向相邻方块分别索取每种流体（`drain(FluidStack)`）。
* 除草剂流体类型的描述 ID 为 `fluid_type.mio_icif.weed_ex`。
* 牛奶疣（`mio_icif:resource/item_milk_wart`）属于物品标签 `c:buckets/milk`、`c:drinks/milk`、`c:milks` 与 `forge:milk`。需要牛奶的配方请使用这些标签。
* 次世代作物扫描仪把 UU 物质保存在扫描仪自定义数据中（`Scanner` / `UuMb`，最多 4,000 mB）；1 mB 等于 1 个基因编辑催化剂。

### 13.5 量子演算核心

* 胸甲与护腿上的核心可以叠加：每个启用的核心增加 1 条链接与 8 QB。

## 14. 服务器性能（0.1.10.7）

以下改动不改变任何结果（电力分配、损耗、熔断、电击、电表数值），只是让同样的工作更省。除非特别说明，附属模组无需修改。

### 14.1 电网

* `IndependentEnergyMode`：过载开关（`voltageOverload`、`enetExplosions`、`enetCableMeltdown`、`enetShockDamage`）在 `CoreConfig.revision()` 变化（每次 `CoreConfig.overrideBool` 都计入）或本类的设置方法运行之前保持缓存。`enabled()` 与 `feature(String)` 是常量（0.1.11.270 起独立电网是唯一的电网）。线损模型与 `dispatchMode` 在每次调用时读取系统属性；分配模式与损耗取整已移除。
* 路径档案：每个导线快照、每条送电路径，引擎保存该路径的最低熔断上限、绝缘击穿值与绝缘吸收值。不高于全部限值的送电无需逐格遍历；其他送电，以及有未加载区块或缺少方块实体的路径，照旧遍历。发生熔断或绝缘烧毁时清空档案。
* 电表采样（`IEnergyNetAPI#getNodeStats`）：一个 tick 的采样先排队，读取电表时按采样顺序加入（数值与以前相同）。
* 若原生结算中没有任何电源还有配额，则复用之前 tick 同一轮结算的结果（快照、路由代次、端点编辑次数与起始游标都相同）。
* 窗口提交时，若同一窗口刚校验过且其间没有任何写入，则复用该校验；提交仍会检查每个被写入的储能。
* 诊断：`IndependentSiEnergy#optimizationCounters()`（档案命中、路径遍历、空闲复用、校验复用）以及管理员命令 `/mio_icif perf`。

### 14.2 电缆

* 独立电网的电缆没有方块实体 ticker。`AbstractWireBlockEntity#isPowered()` 用游戏时间与最近一次 `onEnergyPass()` 的时间比较（20 tick）；`poweredTicksRemaining` 仍会设置，只由仍在 tick 的电线递减。
* 0.1.11.283：`IEnergyConductor#showsPower()`（默认 `true`）表示 `onEnergyPass()` 会不会改变玩家能碰到的东西。`AbstractWireBlockEntity` 只在会触电时返回 `true`（有自身触电伤害，或未绝缘且等级有触电伤害；玻璃纤维、绝缘线为 `false`）。一整个导线岛都是普通导线、全部返回 `false`、且送电不超过岛上最低的熔断/绝缘值时，引擎不建路线档案，也不调用这些导线的 `onEnergyPass()`。附属的导线如果在 `onEnergyPass()` 里做别的事，保持默认 `true`。
* 方块实体继承 `AbstractWireBlockEntity` 的附属电缆方块，在 `IndependentSiEnergy.controls(state)` 为真时应返回空 ticker。

### 14.3 机器与自动化

* 物品弹出／抽入升级（`AbstractProcessingMachineBlockEntity`）：一次未移动任何物品后依次等待 4、8、16、20 tick（`core.runtime.processing.AutomationPacing`；配置 `Performance.automationPacing`）。`onInventoryChanged` 会唤醒它们。自带物品传输的子类在移动后调用新方法 `noteAutomationMove()`。流体升级每 tick 运行。
* `neighbourKind(Direction)` 按面缓存，直到该面的方块变化（能力失效通知），最长 200 tick。
* `WorldFuelCollection`（物品与经验发电机）：一次搜索为空后，10 tick 后再搜索。
* 地磁发电机在相邻天线或底座放置／移除时、加载后以及每 40 tick 检查结构；生物群系每 600 tick 检查一次。

## 15. 服务器性能 Phase C（0.1.10.8）

与第 14 节相同，电网的结果不变。机器休眠与流体升级节流会改变机器再次检查的时机（最迟 1 秒），二者都有配置开关。

### 15.1 电网

* 路由计划缓存：有多个原生窗口的电网（超过 32 个电源、超过 128 个可达用电器，或达到路由顶点上限）在窗口结算后保留该窗口的计划。下一轮在导线快照、路由视图与代次、端点编辑次数、首个电源与首个接收端都相同时直接取用；这样的计划与重新构建的计划相同。每个电网最多缓存 64 个计划、1,000,000 个路由数组单元以及两个完整计划的路由；任一键变化时清空。每个窗口仍照常预留每 tick 的路由预算。
* 窗口的余额变化改为在 `EnergyAmount` 中分别累加收入与支出（此前每个端口一个带符号的 `BigInteger`）；结果与异常都相同。
* `IndependentSiEnergy#optimizationCounters()` 增加第 5 个值：从计划缓存取用的窗口数。`/mio_icif perf` 同时显示休眠跳过的机器 tick 数。

### 15.2 机器

* `AbstractProcessingMachineBlockEntity#idleSleepAllowed()`（新增，protected，默认 `false`）：返回 `true` 的机器空闲 20 tick 后休眠（不工作、无进度、红石允许工作、无 `setChanged()`、储电不变、电池槽为空）。休眠期间只运行自动化升级。任何 `setChanged()`（包括每次物品栏变化）、储电变化、`forceStartWork()` 或 20 tick 后都会唤醒。只有当 `canWork()` 不依赖其他条件时才应返回 `true`。SI 为粉碎机、电炉、提取机、压缩机、回收机与金属成型机启用。`isIdleAsleep()` 与 `wakeFromIdleSleep()` 为 public。配置 `Performance.machineSleep`；`core.runtime.processing.MachineSleep`。
* 使用内置传输的机器，其流体弹出／抽入升级与物品升级采用相同的等待（一次未移动后 4、8、16、20 tick）；自身储罐或物品栏变化时下一 tick 运行。重写了 `handleFluidUpgrades`、`ejectFluids` 或 `pullFluids` 的机器照旧每 tick 运行。配置 `Performance.automationPacing` 同时控制二者。
* 回收机空闲时不再每 tick 调用 `setChanged()`。

### 15.3 套装与僚机

* 套装同步哈希改为无装箱计算（数值与 `Objects.hash` 相同）。
* 僚机的目标选择与射击位置：每次选择只获取一次小队与附近敌对生物，视线射线只对得分最高的候选计算。选择结果相同。护卫模式的分离推力与弹道扫描每 2 tick 运行一次。
* 套装 HUD 的储备、热量与相干度条会平滑趋近同步值。

## 16. 服务器性能 Phase D（0.1.10.10）

结果不变；这些改动去掉的是没有效果的工作。

* `core.runtime.TickMarks.saved(BlockEntity)`：只标记区块需要保存，不做 `setChanged()` 的邻居与比较器更新。SI 发电机与热能／动能机器用它记录每 tick 的计数。需要邻居响应或比较器数值可能变化时，仍应调用 `setChanged()`。
* `core.runtime.NeighbourCaps.get(owner, capability, face)`：`face` 面邻居的能力（上下文为 `face.getOpposite()`），在邻居的方块状态对象与方块实体不变时保留，最长 100 tick；邻居未加载时返回 `null`（从不加载区块）。答案依赖方块实体内部数据的提供者至少每 100 tick 重新询问；可用 `NeighbourCaps.forget(owner)` 清除某个所有者保存的答案。
* `core.runtime.sync.ClientSyncThrottle.request(be)` 现在被更多 SI 方块使用；每次变化都发送方块实体更新的附属模组也应使用它（每 5 tick 最多一次，最终状态必定送达）。
* `MachineStatusTracker.sentStatus(machine)`：对于无人观察的区块中的机器，返回当前状态（追踪器只读取有人观察的区块，每个区块在 10 tick 间隔中的固定一 tick 读取）。
* 电网：公平模式下，所有用电器都没有空间的窗口在分配之前结束（`optimizationCounters()[5]`）。端口的方块类型、导线面与发射位置按方块实体保留，直到其方块状态或端点编辑次数变化；机器开放的面（`canConnect`）、储电输出面、输出开关与遥控开关每 tick 读取。
* 诊断：`core.runtime.PerfCounters`（最近 100 tick 的每 tick 平均值）与 `/mio_icif perf` 新增的负载行。`AbstractEnergyBlockEntity`、`AbstractHeatBlockEntity` 与 `AbstractKineticBlockEntity` 统计服务器端的 `setChanged()` 调用次数。

## 17. 无过载效果的调试电源（0.1.10.11）

* `core.api.energy.IOverloadFreeEnergySource`：实现该接口（且 `ignoresOverload()` 返回 `true`）的电源方块实体，在独立电网中无论数据包多大都不会造成过载效果：不熔断导线、不击穿绝缘层、不电击、不使接收端爆炸。其输送照常结算、计量（EU 检测导线看到真实电压），并受接收端剩余容量与额定输入限制；导线损耗照常计算。仅用于创造模式与测试方块；SI 创造模式发电机将其与 `IEnergyPacketSource` 一起使用（每 tick 一个包含全部输出的数据包）。
* SI 区块加载器归放置它的玩家所有，并遵守配置 `ChunkLoaders` 节的服务器规则；为玩家放置加载器的附属模组应通过方块放置（由 `setPlacedBy` 设置所有者）。

## 18. 最大最小公平分配与反应堆事故调查（0.1.10.12）

* 公平模式在每个阶段内按最大最小公平（注水）分配：每个接收端得到 `min(需求, 水位)`，水位是预算能支付的最高值。需求小的接收端先被完全满足，需求大的才得到更多。0.1.10.12 之前每个接收端得到相同的需求满足比例，因此额定输入无上限的接收端（分子重组仪，剩余空间 1.2 亿 EU）几乎拿走全部输出，储电设备后面的机器断电。`maxReceive` 极大的附属模组机器仍至少得到水位，但不再占用其他设备的份额。当时阶段顺序不变：先负载与变压器，后储电设备（0.1.11.276 改为额定份额在前，见第 6 节）。
* `core.runtime.energy.engine.FairShareDistributor.Receiver` 新增第四个分量 `relay`（本 tick 的 EU）。带有 relay 的储电设备（类别 1）在阶段 0 与负载一起请求 `min(额定, relay)`。引擎把 relay 设为一 tick 输出（数据包大小乘以包数）中储电设备无法用自身储量提供的部分，并且只在其输出能到达其他接收端时设置。不向任何设备供电的储电设备照旧在负载之后充电。三参数构造器保留（relay 为 0）。
* 接收端窗口（每个最多 128 个接收端）轮换：每个 tick 的第一个窗口从上一 tick 停下的接收端之后开始，长母线上的接收端轮流分配。
* `core.runtime.energy.OverloadBlastLog`：最近 64 次接收端过电压爆炸（维度、坐标、游戏时间），`near(dimension, x, y, z, radius, since)`。服务器停止时清空。反应堆事故调查用它判断外部过电压原因。
* 反应堆事故调查（位于 common，不属于 API）：核反应堆发电机在内存中保留最近 40 个周期。事故、关闭爆炸时的熔毁，以及运行中或高温时被拆除，都会成为一起事故记录（`/mio_icif reactor audit`）。摧毁反应堆的附属模组应正常移除方块，以便 `onRemove` 记录拆除。

## 19. 不含库存的更新标签（0.1.10.17）

方块实体的更新标签（`getUpdateTag`）会在每次区块加载时、以及每个方块实体数据包（`getUpdatePacket`）中，发送给追踪该区块的每个玩家。自 0.1.10.17 起，SI 的更新标签只包含客户端代码会读取的数据。

* `AbstractProcessingMachineBlockEntity`、`AbstractEnergyStorageBlockEntity`、`AbstractGeneratorBlockEntity`、`AbstractHeatGeneratorBlockEntity` 与 `AbstractKineticGeneratorBlockEntity` 新增 `syncInventoryToClient()`（protected，默认 `false`）：只有返回 `true` 时，更新标签才包含库存（`inventory` 或 `Items`）。0.1.10.17 之前库存总在标签中。
* 当客户端代码读取附属模组方块实体的物品时（例如绘制所存物品的方块实体渲染器），请返回 `true`。界面不需要：菜单打开时由原版的槽位同步取得物品。
* 预制基类的加载器只在标签含有库存时才应用库存，因此不含库存的标签不会清空客户端副本的物品（区块加载与方块实体数据包两种情况都是如此）。
* 附属模组 `getUpdateTag` 的规则：写入客户端读取的键，而不是存档（`saveWithoutMetadata` 或 `saveAdditional`）。存档可能包含服务器数据（所有者、积分、计时器），并会发送给方块附近的每个玩家。若方块实体还会发送数据包，请让其 `loadAdditional` 能容忍缺失的键，或在 `handleUpdateTag` 与 `onDataPacket` 中自行应用更新标签：两者的原版默认实现都会对标签执行完整的 `loadAdditional`。

## 20. 反应堆布局与多方块建造图（0.1.10.19）

两个只保存数据的注册表为 JEI 分类“反应堆布局”“多方块结构”与手册提供内容。请在模组构造函数或初始化事件中注册。同一 ID 的第二次注册会替换第一次；拒绝命名空间 `minecraft`。JEI 在加载配方时（进入世界时）读取这两个注册表。

* `core.api.reactor.ReactorLayout` / `ReactorLayoutRegistry`：反应堆设计，使用手册模拟器的预设形式：自上而下的行用 `/` 分隔，单元格用 `,` 分隔。单元格可以是 SI 组件键（`uranium_quad`、`iridium_vent`）、SI 反应堆组件的物品 ID，或表示空槽的 `_`。第一行决定列数（3 到 9 = 3 + 反应仓数）。SI 用反应堆模型让每个布局运行一次完整的铀燃料周期（20,000 个周期，或到达稳态为止），并显示 EU/t、热量平衡、风险（稳定、组件熔化、熔毁及其时间）、按本地配置计算的爆炸，以及燃料时长。不是 SI 组件的单元格会在物品存在时显示，并在页面上说明该设计无法模拟。标题键默认为 `reactor_layout.<命名空间>.<路径>`；说明键可选。

```java
ReactorLayoutRegistry.register(ReactorLayout.of(ResourceLocation.fromNamespaceAndPath("mymod", "starter"),
    "_,vent,_/vent,uranium_simple,vent/_,vent,_", null, "reactor_layout.mymod.starter.note"));
```

* 0.1.10.37：`ReactorLayout.steam(id, preset, titleKey, noteKey)` 创建蒸汽反应堆布局（`steam()` 为 true）。SI 按蒸汽反应堆运行它（水与蒸汽空间不限），显示每秒蒸汽量、可供蒸汽涡轮发电机产生的 EU/t（每 2 mB 蒸汽 1 EU）以及每次装填的蒸汽量，而不是 EU/t。0.1.10.19 的四参数记录构造器仍创建发电布局。SI 注册了建造图 `mio_icif:steam_reactor`（反应堆、蒸汽反应仓、涡轮发电机）与布局 `mio_icif:steam_starter`、`mio_icif:steam_quad`。

* `core.api.multiblock.StructureBlueprint` / `StructureBlueprintRegistry`：建造图。层自下而上；每层是由北向南的行列表；每行由西向东，每个方块一个符号。每个符号有一个键：允许的方块（`BlockRef`：方块 ID 加按名称指定的方块状态属性，因此可在注册表完成前引用方块）与可选的说明键。空格或 `.` 表示结构不使用的位置。`controller(char)` 标记控制器，它必须在图中恰好出现一次。`build()` 会拒绝大小不同的层或行、超过 32 的尺寸，以及没有键的符号。标题键默认为 `structure.<命名空间>.<路径>`。
* JEI：3D 视图（拖动：旋转；滚轮：缩放；点击层标签：逐层查看）、作为输入槽并带数量的材料（查看某方块的用途即可找到包含它的建造图）、槽位提示中的键说明，以及视图下方的建造图说明。方块按模型绘制，不使用方块实体渲染器；所属模组缺失的方块不显示。
* 手册（GuideME）：在 `<GameScene>` 中使用 `<SiStructure id="mymod:plan" />`，会在每个位置放置第一个允许的方块（可选 `x`、`y`、`z` 偏移）；`<SiStructureInfo id="mymod:plan" />` 列出材料及其规则和说明。SI 只为自己的手册（`mio_icif:manual`）注册这两个标签；建造图本身来自注册表，因此附属的建造图无论如何都会显示在 JEI 分类中。
* 建造图只描述结构。控制器仍用其验证器（`core.api.machine.IMultiblockValidator`）在世界中检查结构；请保持两者一致。

```java
StructureBlueprintRegistry.register(StructureBlueprint.builder(ResourceLocation.fromNamespaceAndPath("mymod", "boiler"))
    .layer("CCC", "CCC", "CCC")
    .layer("CCC", "CMC", "CCC")
    .key('C', "structure.mymod.boiler.casing", BlockRef.of("mymod:casing"), BlockRef.of("mymod:port"))
    .key('M', BlockRef.of("mymod:boiler_controller").with("facing", "north"))
    .controller('M')
    .note("structure.mymod.boiler.note")
    .build());
```

## 21. 经济次序、负荷优先级与电网保护（0.1.10.22）

* `core.api.energy.grid.DispatchClass` / `IGridDispatch`：发电机方块实体声明 `MUST_RUN`（无人取用时其输出损失：太阳能、风力、水力、核能）或 `DISPATCHABLE`（只在能量被取用时消耗燃料）。公平分配每一轮读取该类别。次序由通用配置 `EnergyNet.dispatchMode` 决定：`merit`（默认：必须运行的电源与变压器 → 可调度发电机 → 储能，燃料为储能充电，所以储能只补必须运行的电源和燃料加起来都供不上的部分）、`economic`（必须运行 → 储能 → 燃料，燃料不为储能充电）或 `rotation`（0.1.10.22 之前）。未实现该接口的发电机视为必须运行，附属的行为不变。
* `core.api.energy.grid.LoadPriority` / `ILoadPriority`：用电器或储能的 `CRITICAL`、`NORMAL`（默认）或 `DEFERRABLE`。按优先级逐级分配，重要的先，每一级各走完第 6 节的四个阶段（0.1.11.276 起）：电力不足时先停可延后的负荷。`AbstractEnergyBlockEntity` 实现该接口并保存该值（`load_priority`）；玩家在能源管理终端的监控面板中设置。修改是下一轮的输入，不是拓扑变化。
* 断路器导线与保险丝导线是引擎的特殊导线（带保护继电器的 `IndependentSpecialCableBlockEntity`），属于内部实现；对附属而言，它们只是导通或不导通的导线。

```java
public final class MyBoilerGenerator extends AbstractGeneratorBlockEntity implements IGridDispatch {
    @Override public DispatchClass dispatchClass() { return DispatchClass.DISPATCHABLE; }
}
```

## 22. 交易所 API、悬赏与事件（0.1.10.26）

`core.api.exchange` 是面向整合包作者与附属模组的 SI 交易所。请在服务器线程调用（其他线程会抛出异常）；奇点迭代安装服务之前
`ExchangeApi.isAvailable()` 为 false，所有方法返回空结果。数据包部分（悬赏表、奖励池、初始上市品、`economy.json`）见
`docs/datapacks/si_exchange.md`。

* 读取：`commodities(server)`、`quoteSell(server, player, item, quantity)`（此刻立即卖出：卖出深度、卖压、玩家额度）、`quoteBuy(...)`
  （先国库，再加价进口；每日购买上限）、`treasury(server)`、`vault(server)`、`ledger(server, days)`（每个交易日发行与销毁的货币，其中悬赏的货币、
  悬赏制作的物品与 UU 物质，以及本 API 按原因代码的货币）、`mailboxCoins(server, player)`、`bounties(server)`（`BountyInfo`）。报价不改变任何状态。
* 写入：`deposit(server, player, coins, reason)` 向玩家的交易所邮箱存入货币（可在任意期货交易机领取），计为发行；`withdraw(...)` 全额取出或不取，
  计为销毁。原因代码须匹配 `[a-z0-9_.:/-]{1,64}`。`postBounty(server, tableId)` 立即发布数据包表（不检查权重、冷却与条件）；
  `postBounty(server, BountySpec)` 发布自定义悬赏（奖励为空时从该等级的奖励池抽取）；两者返回编号或 -1。`cancelBounty(server, id)` 取消悬赏，
  未支付的预留奖励退回。
* 悬赏遵循与市场自己的悬赏相同的规则：来自国库与宝库的奖励必须有库存，并在发布时预留；为其制作的物品与 UU 物质在发布时计入该等级的每周上限；
  无法支付的奖励项被去掉；没有任何奖励的普通或高级悬赏改为支付货币（价值 × 倍率），特别悬赏不发布。交付的商品进入国库，其他物品进入宝库。
* 自 0.1.10.34 起，价值为 0 的要求按市场卖价与买价的中间值计价（之前按卖价）。API 发布的悬赏使用 `BountySpec` 的天数（或该等级的天数），没有加急奖励，稀有度按等级决定。玩家可以接取普通与高级悬赏，之后只有接取者与其队伍可以交付。API 类型不变。
* 自 0.1.10.35 起，交易所的手续费进入国库储备，悬赏的货币先从储备支付。`ledger(server, days)` 仍按进入与退出流通报告：`minted` = 新发行 + 储备支出，`burned` = 销毁 + 存入储备的手续费（与设立储备之前的含义相同）。`quoteSell` 使用新的收购价：带 `made_from` 的货品的收购价不超过当天其原料的买入价；`sell_only` 货品（粗铁、粗铜、粗金）在 `quoteBuy` 中没有库存。API 类型不变。
* 自 0.1.10.43 起，投入国债与国库基金的货币在偿还前冻结、离开流通：`ledger(server, days)` 在冻结时计入 `burned`，回到流通时（到期本金、提前解约、赎回与撤回申购，在扣除违约金或手续费之前）计入 `minted`。国债利息与基金分红计入 `minted`（国债利息先由储备支付）。API 类型不变。
* 事件（`NeoForge.EVENT_BUS`，服务器线程）：
  * `BountyPostingEvent`（可取消）：悬赏发布之前。可以修改要求、奖励、天数与分配方式；之后会再次检查。
  * `BountyCompletedEvent`：悬赏完成并支付之后；`getBounty().contribution()` 为每名玩家交付的价值。
  * `ExchangeTradeEvent`：成交之后（从市场买入或卖给市场、玩家之间的成交、集中清算中的出售），在操作完成后发布；`getSeller()` / `getBuyer()`
    为 UUID 或 `"system"`。
  * `MarketDayEvent`：新交易日的处理完成之后。

```java
// 任务奖励：向交易所邮箱存入 2,000 货币，原因记为 "mypack:quest"
ExchangeApi.deposit(server, player.getUUID(), 2000, "mypack:quest");

// 服务器活动悬赏：64 颗钻石，奖励为特别悬赏每周预算内制作的两块终极混合太阳能板
long id = ExchangeApi.postBounty(server, new BountySpec(BountyTier.SPECIAL,
    List.of(new BountyNeed("minecraft:diamond", 64, 0)),
    List.of(BountyReward.item("mio_icif:generator/block_ultimate_hybrid_solar_panel", 2, BountyReward.Source.ISSUE)),
    7, BountySplit.CONTRIBUTION, 0));

@SubscribeEvent
public static void onPosting(BountyPostingEvent event) {
    if (event.getTier() == BountyTier.NORMAL) event.getRewards().add(BountyReward.uu(100));   // 额外加一点 UU 物质
}
```

## 23. 反应堆元件的转变（0.1.10.37）

`core.api.reactor.ReactorTransformation` / `ReactorTransformationRegistry` 为 JEI 分类“核燃料增殖与衰变”提供数据。每个条目是反应堆元件的一次转变：输入物品变为输出物品。

* 过程：`DEPLETION`（燃料棒燃尽；`amount` = 新燃料棒的反应堆周期数）、`BREEDING`（元件吸收中子；`amount` = 发生转变时的进度）、`DECAY`（元件衰变；`amount` = 衰变周期数）。`amount` 为 0 时只显示过程、不显示数字。`notes` 是条目下方的说明行（可翻译组件）。
* 物品以 ID（`ResourceLocation`）指定，因此可以在物品注册表完成前、在模组构造函数中创建条目。JEI 显示 `ReactorTransformationRegistry.available()`：输入与输出物品都存在的条目。未安装的模组的条目会被略去，不会破坏该分类。
* 请在模组构造函数或初始化事件中注册。同一 ID 的第二次注册会替换第一次；拒绝命名空间 `minecraft` 与负数的 `amount`。JEI 在加载配方时（进入世界时）读取注册表。
* SI 按其反应堆运行所用的表注册自己的条目（`ReactorInventory.transformations()`）：铀、MOX、质子燃料棒燃尽，锂单元与近衰变同位素棒增殖，氚燃料棒衰变。因此该分类显示反应堆的实际行为；SI 的数值改变时，分类随之改变。
* 注册表只保存数据，不会让反应堆运行附属的元件：拥有自己的反应堆或元件的附属在这里注册其转变，使玩家能在 JEI 中找到。

```java
ReactorTransformationRegistry.register(ReactorTransformation.of(
    ResourceLocation.fromNamespaceAndPath("mymod", "decay/plutonium_rod"), ReactorTransformation.Process.DECAY,
    ResourceLocation.fromNamespaceAndPath("mymod", "plutonium_rod"), ResourceLocation.fromNamespaceAndPath("mymod", "spent_rod"),
    50_000, Component.translatable("jei.mymod.plutonium_rod.note")));
```

## 24. 电网性能与 FE 互通（0.1.10.44）

0.1.10.44 是电网性能与互通提案的阶段 0：让电网更快，规则不变，只有一个例外：输入额度（24.1）。本节说明附属作者需要知道的改动。

### 24.1 原生 EU 与 FE 共用一个输入额度

* 机器每 tick 有一个额定输入（`maxReceive`）。0.1.10.44 之前原生 EU 与 FE 各有一个 `maxReceive`，从两侧同时供电的机器每 tick 最多收到额定输入的两倍。
* 引擎现在把每次原生入账报告给机器的 FE 账本（`FeLedger.countNativeInput`）。本 tick 的 FE 额度减去这部分能量（向上取整到整 FE；4 FE = 1 EU）。公平分配模式下，原生额度减去本 tick 已收到的 FE、整 EU 物品输入与焦耳输入（`FeLedger.inputThisTick()`）。
* 适用于 `AbstractEnergyBlockEntity` 机器（`FeMachineBridge.ledger()`）与 `EnergyComponentHost` 方块（`internalLedger()`）。变压器与按需发电源保持各自的上限。
* 引擎会取得每个原生接收端的 FE 桥，因此原来没有 FE 桥的机器此后保存 `scex_fe_uncertain_output: 0`。请勿用这个标签判断 FE 机器。

### 24.2 FE 适配器：`FECompatTile.retain()`

* `FECompatTile` 实时读取方块的能力。保留适配器时（例如放在方块实体的映射中）请调用 `retain()`；保留的适配器通过 `BlockCapabilityCache` 读取能力。
* 只用一次的适配器请勿调用 `retain()`：每个缓存都在世界中注册一个能力监听器。0.1.10.44 之前每次发现探测创建三个缓存：4,000 根线缆时世界中累积了 523,000 个监听引用。
* `IFECompatAPI.getStorage` 返回保留的适配器，因为调用方通常会保留它。

### 24.3 外部 FE 方块的发现

* 电网旁边的位置在方块改变或收到邻居更新时立即探测（下一次结算），每 tick 最多 128 个位置；等待的位置超过 16,384 个时改为执行一次完整扫描。
* 电网改变后，一次完整扫描检查所有锚点的邻居（每 tick 128 个锚点）；之后为慢速扫描，每 tick 检查 8 个锚点。
* 没有方块改变就出现的能力只能由慢速扫描发现，例如在界面操作后才开放能量能力的方块实体。4,000 个锚点的电网最多需要 500 tick（25 秒）。要让 SI 立即探测，请在能力出现时通知邻居（`Level.updateNeighborsAt`）。

### 24.4 供引擎代码使用的路径数据

`ConductorRegistry.Path` 新增三个成员，使引擎包内的代码不用哈希表即可按导体保存数据：

* `visitIndexed(ObjIntConsumer<Position>)` 与 `visit` 一样遍历路径，同时给出每个位置在其连通分量中的索引。
* `component()` 返回连通分量的标识令牌；分量重建时改变。
* `componentSize()` 返回分量中的位置数，所有索引都小于这个数。

引擎按分量用一个数组保存路径档案的导体数据（以 `component()` 为键）。缓存容量不变（`PATH_PROFILE_LIMIT` 8192）：16,000 根线缆的梳状电网有 462,240 条路径，因此引擎降低了未命中时重建档案的成本。

### 24.5 Mekanism

* `MekanismStrictEnergyBridge.joulesPerEu()` 在服务器线程上每个服务器 tick 只读取一次 Mekanism 的比率；配置重载从下一 tick 生效。其他线程每次读取。
* 机器的每个 FE 端口复用一个严格能量视图（弱引用）。0.1.10.44 之前每次查询能力都新建一个 `Proxy`。
* 未在安装 Mekanism 的环境中测试。

## 25. 岛局部更新与单一导线索引（0.1.11.0）

0.1.11.0 是电网性能与互通提案的阶段 1：一个电网的编辑不再让同一维度的其他电网重新规划，引擎与平台拓扑共用一个导线索引。能量规则不变，只有一项修正：编辑后的补结算（25.4）。

### 25.1 `ConductorRegistry` 的岛

导线的连通分量称为“岛”。引擎包内的代码可以按岛保存数据，其他岛的编辑不影响这些数据：

* `Snapshot.island(Position)` 返回某位置所在岛的标识（用 `==` 比较），没有导线时返回 `null`。`Path.component()` 返回同一个对象。
* 没有编辑触及该岛时，`ConductorRegistry.isCurrentIsland(Object island)` 为 true。编辑会立即结束该岛，而不是等到下一个快照。仍有效的岛在之后的每个快照中保持相同的标识、顶点 ID、面掩码与路径搜索。
* `ConductorRegistry.islandAt(Position)` 不构建快照，直接返回某位置所在的岛；返回的岛可能已被编辑结束。
* `Snapshot.islandPositions(Position)` 按升序返回该岛的导线（只读视图）。
* `Path` 与 `RouteIndex` 检查的是所属的岛而不是快照：岛仍有效时可以继续使用。

顶点 ID：

* 新岛使用目前已分配的最大 ID 之后的 ID，并在岛有效期间保持不变。因此 ID 之间有空隙：`Snapshot.size()` 是导线数，不是 ID 范围。`Snapshot.componentOf` 仍是岛的最小 ID。
* ID 范围用尽时，所有岛重新构建并从 0 开始编号，`renumberings()` 统计次数。新构造函数 `ConductorRegistry(maximumNodes, maximumCachedSources, maximumCachedRouteVertices, vertexLimit)` 设定该范围（不小于 `maximumNodes`）；较小的 `vertexLimit` 只用于测试。

`ReceiverContacts.rebase(Snapshot)` 返回绑定到之后快照的相同接触索引。只在读取“索引自身快照中已存在且仍有效的岛”的接触时使用：已结束的岛的条目已过期，索引之后构建的岛没有条目。

### 25.2 单一导线索引：`PlatformTopology.Observer`

* 新增 `Observer.keepsConductorIndex()`（默认 `false`）与 `Observer.conductorIndex(ServerLevel)`（默认 `null`）。观察者若按维度自行维护 `ConductorRegistry`（应用 `position` 与 `chunkRemoved` 的导线条目），则返回 `true` 与其索引。此时拓扑只按区块保存导线位置（用于容量检查），`snapshot(level)` / `isCurrent(level, snapshot)` 读取观察者的索引。拓扑只在创建时读取一次 `keepsConductorIndex()`。此时快照反映观察者的状态：SI 的引擎在发布该 tick 时才应用采样的条目，因此其索引可能比采样晚一个 tick。
* SI 的引擎就是这样的观察者。0.1.11.0 之前它的拓扑还保存一个没有任何代码读取的第二个索引，其已编辑位置的集合从不清空：放置并移除 100,000 根线缆后占 43 MB。16,000 根导线时拓扑现在占 234 KB（原来 7,378 KB）。
* 保持默认值的观察者行为不变。

### 25.3 局部更新

* 编辑只结束它触及的岛。其他岛的路由视图、缓存的路由计划与空闲记忆保持有效（每个计划保存其起点所在岛的印记）。路由代数只在端点出现、消失或改变面时变化，导线编辑不改变它。
* 编辑后暂停的端点只是被触及的岛的导线旁边的端点，而不是该维度的所有端点。
* 添加或移除锚点不再启动外部 FE 方块的完整发现扫描（24.3）：新锚点的六个邻居在下一次结算中探测。排队的位置超过 16,384 个（例如区块加载）时仍执行一次完整扫描。

### 25.4 修正：补结算保留暂停那一 tick 的输送

编辑附近的端点在 tick 结束时暂停，在下一 tick 开始时补结算。0.1.11.0 之前补结算使用下一 tick 的每 tick 额度，因此每次暂停损失一个 tick 的输送。引擎现在在暂停那一 tick 的帧内进行补结算：

* `FeLedger.inFrame(long tick, Runnable settlement)` 在当前线程上以服务器 tick `tick` 的额度运行一次结算；不允许嵌套。已经计入更晚 tick 的账本在较早的帧内没有额度。
* 引擎的搜索与路由额度仍然限制一个服务器 tick 的工作量：补结算与同一服务器 tick 的结算共用这些额度。

## 26. 公平轮次中的外部方块与并网接口（0.1.11.1）

0.1.11.1 是电网性能与互通提案的阶段 2：其他模组的方块与 SI 的端点参加同一个公平分配轮次，SI 线缆不再接收 FE，能量转换器成为并网接口。这些是行为变化；附属模组可能需要修改的内容见 26.2。

### 26.1 外部方块是公平轮次的端口

* SI 电网旁每个带有能量能力的其他模组方块都是原生结算中的一个端口：与 SI 端点使用相同的窗口、路由与公平分配轮次。一个电源每 tick 只有一个输出额度，SI 接收端与外部接收端共用。0.1.11.0 之前，原生结算之后的两次传递按对（先输出，后输入）以原生结算剩下的能量移动 FE。
* 只接收的方块是负载（0.1.11.276 起；之前属于蓄电类，在 SI 负载之后接收余量）。引擎每帧每个面询问一次（`receiveEnergy(max, true)`）。入账先进入引擎的暂存单元，然后引擎把单元中的全部 FE 交给方块。方块拒收的部分留在单元中等到下一 tick（端口的空间扣除这部分）。tick 之间单元中只留下不到 1 FE。
* 只输出的方块是发电机。引擎只为已规划、可路由的输送从它提取 FE。
* 端口列表把外部端口均匀地插在 SI 端口之间（每 n 个 SI 端口之后一个），所以原生结算的每个窗口（最多 128 个接收端）中SI 负载与外部接收端的比例与整个电网相同。若接在全部 SI 端口之后，只有外部接收端的窗口会拿走其电源的全部额度，而其他窗口中的负载仍然不足。
* 既接收又输出的方块是电池（26.3）。
* FE 没有电压包：来自外部方块的输送电压为 0，外部接收端不会爆炸。线损使用与原生相同的模型与设置（`LOSSLESS` 时 FE 也无损耗）。
* `FairShareDistributor.Receiver` 新增最后一个分量 `fromStorage`。为 `false` 时该接收端不从第 1 类（蓄电）电源接收能量。原有构造函数保持 `true`。
* 诊断（仅服务器线程）：`IndependentSiEnergy.foreignTotals(ServerLevel)` 返回 `ForeignTotals(handedFe, takenFe, dropped, ports)`：引擎启动以来交给外部方块与从外部方块取得的 FE、方块消失时（区块卸载、新的方块实体）暂存单元中留下而被丢弃的 EU，以及该维度的外部端口数。`foreignPortState(ServerLevel, BlockPos)` 返回端口的角色（`CHARGE`、`DISCHARGE`、`RECEIVER`、`SOURCE` 或 `NONE`）与暂存的 EU，不是端口时返回 `null`。
* `PerfCounters.Kind`：删除 `FE_INTO_CABLES`；`FE_GRID_TIE` 统计并网接口移动的 FE（两个方向）；`FE_EXPORTED` 与 `FE_IMPORTED` 统计交给外部方块与从外部方块取得的 FE。`/mio_icif perf` 的 FE 行显示这些计数。

### 26.2 线缆不再接收 FE

* `AbstractWireBlockEntity.scexFeCapability(side)` 返回 `null`。0.1.10.39 至 0.1.11.0 期间，线缆的每个面都接收相邻方块推入的 FE（每个接触一个收件箱，不保存）。
* 随收件箱删除：`IndependentSiEnergy.offerFe` 与 `feInputTotal`、`FECompatTile.INBOX_FE`、`offerInbox` 与 `inbox`。随两次 FE 传递删除：`RoutedFeTarget` 与 `FeMachineBridge.pushRouted` / `pullRouted`。它们都在 `core.runtime` 中，不是公共 API。
* 只推送 FE（不提供提取）的方块现在不能向 SI 线缆供电。请把它连接到 SI 机器（机器仍把 FE 收入自己的储能）或输入模式的并网接口。

### 26.3 电池的角色

其他模组的电池每 tick 只有一个角色：`CHARGE`（接收余量，不供电）或 `DISCHARGE`（为 SI 负载供电，蓄电顺位；它的能量不会给蓄电充电）。因此电池不会在同一 tick 内既充电又放电，两个电池之间也不会来回传递能量。

0.1.11.276 起，角色按实际情况切换：充电时连续 3 帧（`FOREIGN_IDLE_FRAMES`）什么都没收到且有存电，就改为供电；供电时连续 3 帧什么都没给出且未满，就改为充电。所以电池一直充到满、一直放到空。第一个角色仍由 `StorageHysteresis.initial` 决定（半满及以上为 `DISCHARGE`）。0.1.11.276 之前是 90% / 10% 的死区（`StorageHysteresis` 的另外两个边沿已不再使用）。

### 26.4 并网接口：`GridExchangePort`

* 能量转换器（`mio_icif:energy_converter/energy_converter`，ID 不变）现在是并网接口，重新可以合成并列入创造模式物品栏。正面朝向另一个电网，其余五个面接入 SI 电网。缓存 200,000 EU；4 FE = 1 EU，无损耗。
* 模式（潜行 + 右键）：输出（SI → 正面）、输入（正面 → SI）、双向（死区为缓存的 10%、25% 或 50%，以半满为中心）。上限（右键）：32、128、512 或 2,048 EU/t，两侧相同。
* 输出：在 SI 一侧是蓄电类接收端，它在公平轮次中的空间不超过上限；每 tick 把缓存交给正面的方块（最多上限 × 4 FE）。
* 输入：每 tick 从正面的方块取得 FE 存入缓存；在 SI 一侧是电压包等于上限的发电机。
* 双向：在 SI 一侧只接收发电机的余量（不从蓄电接收），只为负载供电（不为蓄电充电）。正面把缓存高于上沿的部分交出，把低于下沿所缺的部分取入；在死区内正面不动作。
* 其他模组只在正面看到 `IEnergyStorage`：输入与双向模式下接收（双向：到下沿为止），输出与双向模式下提供（双向：高于上沿的部分）。
* 旧存档：`Mode` 为 true（FE → EU）变为输入模式；FE 缓存以整 EU 并入 EU 缓存，不超过容量。新标签：`GridTieMode`、`GridTieBand`、`GridTieLimit`。
* `GridExchangePort`（位于 `core.runtime.energy`，不是公共 API）向引擎提供这种端点的 SI 面与调度规则：`exchangeFace()`、`exchangeInputs()`、`exchangeOutputs()`（面位）、`exchangeLoadsOnly()` 与 `exchangeSurplusOnly()`。

### 26.5 Mekanism 焦耳：`JouleSavings`

* SI 机器的焦耳视图在两次传输之间保留不足 1 EU 的焦耳（`FeMachineBridge.joules()`）。以前不足 1 EU 的输入被拒绝，每次输入中不足 1 EU 的部分被退回，因此小而持续的能量流永远到不了。现在按 10 J/EU 输入 200 次 3 J 得到 60 EU。
* 提取先从积存中支付，其余以整 EU 从储能取出；该 EU 超出请求的焦耳继续积存。
* 换算率改变时积存被丢弃（`dropped()` 统计）。积存不随世界保存：每台机器卸载时损失不到 1 EU。
* 只用模拟的 strict-energy 视图测试过，未在安装 Mekanism 的环境中测试。

## 27. 工作周期升级与套装核心花费（0.1.11.2）

0.1.11.2 新增两处通用扩展点。没有附属使用它们的世界不受影响：未安装工作周期升级且没有事件监听器时，每台机器的耗时、耗电与产物与 0.1.11.1 相同，每件套装的花费也相同。

### 27.1 工作周期升级：`IWorkCycleUpgrade`

实现 `IWorkCycleUpgrade`（`core.api.upgrade.tile`，继承 `IUpgradeItem`）的升级物品，在加工机器（预制基类 `AbstractProcessingMachineBlockEntity`，包括 `AbstractStandardMachineBlockEntity`）每个工作周期的开始与结束时得到回调。像其他升级一样放进升级槽即可。

| 类型 | 作用 |
|---|---|
| `IWorkCycleUpgrade` | `onCycleStart(upgrade, ctx)` 返回 `CycleDecision`；`onCycleComplete(upgrade, ctx, out)`。两者都有默认实现（不改动）。另为 `onTick`（假）与 `onProcessEnd`（不改动）提供默认实现，机器不调用它们。 |
| `CycleDecision` | `proceed()`、`hold()`、`proceed(durationFactor, energyFactor)`。每个系数钳制在 0.25..4（`MIN_FACTOR`、`MAX_FACTOR`、`clamp`），非有限数视为 1。`isHold()`、`durationFactor()`、`energyFactor()`。 |
| `WorkCycleContext` | `level`、`pos`、`recipeId`（可为空）、`baseTicks`、`baseEnergyPerTick`、`machine`（`IUpgradableBlock`）。 |
| `BonusOutputs` | `add(ItemStack)`：在本次操作结束时追加一个产物。 |

规则：

* 只在服务端调用。回调中不得破坏或替换机器的方块。
* 开始：周期进度从 0 开始之前，机器按升级槽顺序对每个 `IWorkCycleUpgrade` 物品堆调用一次 `onCycleStart`。任一返回 `hold()` 则本刻不开工：不耗电、不推进进度、不进入空闲休眠，下一刻再问（与等电相同）。
* 系数：各升级的系数相乘，乘积钳制到 0.25..4。耗时系数乘周期刻数，耗电系数乘每刻 EU，叠加在超频等升级之上；只作用于当前周期，下一周期重新询问。存档保留进行中周期的系数（标签 `scex_work_cycle`，只在系数不为 1 时写入）。
* `baseTicks` 与 `baseEnergyPerTick` 计入已装升级、不含周期系数。
* `recipeId`：预制基类新增 `protected @Nullable ResourceLocation currentRecipeId()`（默认空）。打粉机、压缩机、提取机、电炉返回所用配方的标识。周期结束时上下文中是周期开始时取得的标识（周期中途重新加载、或升级在周期中途装入时：结束时机器报告的标识，可能为空）。
* 结束：每次经 `finishWork()`（0.1.11.3 起也包括 `countFinishedOperation()`，见 28.1）完成的操作之后，对每个物品堆调用 `onCycleComplete`。超频机器一个周期产出多次时，每次产出各调用一次。（0.1.11.2 写的是“奇点迭代所有配方机器”；机器构建器的通用机器、高炉、炼油厂、分子重组仪、电解机、采矿机并不经 `finishWork()` 完成，周期从不结束。0.1.11.3 修正，见 28.1。）
* 追加产物在正常产物之后放进输出槽：先叠到相同物品上，再放进空的输出槽。放不下的部分丢弃，追加产物不会让机器等待。若唯一的输出槽被另一种追加物品占据，下一次正常产出会像遇到其他任何物品一样受阻（弹出升级可以把它移走）。
* 限制：替换了 `tickProduction` 的机器（如泵、复制机、扫描仪）不回调，除非自己调用新增的 `beginWorkCycle()` / `completeWorkCycles(n)`。周期中途重新设定 `maxProgress` 的机器不受耗时系数影响；覆盖 `getEffectiveEnergyPerTick` 且不使用预制值的机器不受耗电系数影响。
* `IUpgradeItem.onProcessEnd` 标为弃用：没有机器调用它，请改用 `onCycleComplete`。`IUpgradeItem.onTick` 仍没有机器调用。

示例：`src/addonExample/java/example/sicore/ExampleCycleUpgrade.java`。

```java
public final class SlowCleanUpgrade extends Item implements IWorkCycleUpgrade {
    @Override public boolean isSuitableFor(ItemStack stack, Set<UpgradableProperty> properties) { return true; }
    @Override public CycleDecision onCycleStart(ItemStack upgrade, WorkCycleContext ctx) {
        return CycleDecision.proceed(2.0F, 0.5F);          // 半速，每刻 EU 减半
    }
    @Override public void onCycleComplete(ItemStack upgrade, WorkCycleContext ctx, BonusOutputs out) {
        if (ctx.level().random.nextInt(10) == 0) out.add(new ItemStack(Items.CLAY_BALL));
    }
}
```

### 27.2 机器工作事件

预制机器现在投递此前只有声明、没有投递的两个事件：

* `MachineWorkStartEvent`：周期开始时、在工作周期升级之后（没有升级 hold 时）投递。取消它即让机器暂缓（等同 `hold()`）；持续取消期间每刻都会投递。
* `MachineWorkCompleteEvent`：每次操作完成后、在 `onCycleComplete` 之后投递。在预制机器中 `getOutput()` 为空堆，`setOutput` 无效果，产物此时已在槽中；追加产物请用 `IWorkCycleUpgrade`。
* `MachineUpgradeInsertEvent` 与 `MachineUpgradeRemoveEvent` 仍未投递。

### 27.3 套装核心花费

门面 `SuitQuantumCore` 与 `SuitNanoCore`（`core.api.suit`）现在可以在服务端修改核心：

| 方法 | 作用 |
|---|---|
| `SuitQuantumCore.trySpendCoherence(ServerPlayer, float amount)` | 玩家穿戴量子部件、核心未退相干且相干度不少于 `amount` 时扣除并返回真；回复像行动之后一样推迟，相干度降到 0 时退相干。否则不改动，返回假。 |
| `SuitNanoCore.trySpendReserve(ServerPlayer, float amount)` | 纳米核心在线（穿戴的纳米部件装有单元）且储备不少于 `amount` 时扣除并返回真。否则不改动，返回假。 |
| `SuitNanoCore.addHeat(ServerPlayer, float amount)` | 纳米核心在线时增加热量，不超过热量上限；达到上限时按原有的过热规则处理（爆发锁定、伪装结束）。 |

* `amount` 必须是有限的非负数，否则不做任何改动（返回假）。`amount` 为 0 时，核心能支付则返回真且不改动。
* 只在服务端有效。在客户端，或只有 API JAR（未装入实现）时，返回假且不改动。
* 没穿套装的玩家不会因这些调用而产生核心状态。
* 客户端经常规的核心同步得到变化。
* 奇点迭代自身单元、行动、爆发的花费与行为不变。
* 实现经现有的 `View` 挂钩装入：`View.trySpendCoherence`、`View.trySpendReserve` 与 `View.addHeat` 是新增的默认方法（不改动、返回假），`View` 的其他实现仍可编译。

## 28. 工作周期修正与奇点迭代实际提供的 API（0.1.11.3）

### 28.1 每台机器的工作周期都会结束

0.1.11.2 中周期只经 `finishWork()` 结束。自己把进度设回 0 来结束一次操作的机器（`GenericMachineBlockEntity`，即 `IMachineBuilderAPI` 的所有机器、高炉与炼油厂，以及分子重组仪、电解机、采矿机）第一个周期永远不关：第一次 `onCycleStart` 的系数作用于之后每次操作并随存档保存，`onCycleComplete` 与 `MachineWorkCompleteEvent` 从不到来，`hold()` 也不会再被询问。

* `AbstractProcessingMachineBlockEntity` 新增 `protected final void countFinishedOperation()`：不调用 `finishWork()` 的机器用它记一次产出了物品的完成。默认调度随后以 `onCycleComplete` 与 `MachineWorkCompleteEvent` 结束周期。`finishWork()` 也调用它。上面列出的奇点迭代机器现在都会调用。
* 兜底：一次 `doWork()` 中打开的周期进度从大于 0 回到 0、却没有记到完成时，周期结束但不发完成回调（无法确定是否有产出）。基于预制类的附属机器因此不会永远保留系数；要得到完成回调请调用 `countFinishedOperation()`。
* 机器停止工作（无输入、无配方）以及周期结束时，hold 状态一并结束，空闲机器重新进入休眠（以前 hold 之后一直醒着，直到下一个周期开始）。
* `IMachineAPI` 的强制启停：强制启动像普通启动一样打开周期（询问升级并投递 `MachineWorkStartEvent`，hold 时机器保持停止）；强制停止结束当前周期。
* 新增 `protected final void refreshCycleRecipe()`：为当前周期重新取 `currentRecipeId()`。标准机器（`AbstractStandardMachineBlockEntity`）在输入换成另一个有效配方时保留进度；它们在完成前调用此方法，使 `onCycleComplete` 报告实际产出的配方。周期系数不变。

### 28.2 `MachineWorkCompleteEvent`

类文档改为与 27.2 一致：在预制机器中 `getOutput()` 为空，`setOutput` 无效果。原来那个“增加产物数量”的示例实际不起作用，已删除。

### 28.3 已声明但未提供

以下部分只有声明，奇点迭代并不提供。为兼容而保留：查询返回空，监听器永远不会被调用。附属可以为自己的内容注册或投递它们。

* 奇点迭代没有注册提供者的 `IMioIcifCapabilities` 能力：`EU_STORAGE_BLOCK`、`MACHINE_BLOCK`、`GENERATOR_BLOCK`、`EU_STORAGE_ITEM`、`ELECTRIC_ITEM`、`UPGRADE_ITEM`、`REACTOR_COMPONENT`、`TRANSFORMER_BLOCK`、`PIPE_BLOCK`、`ENERGY_CONVERTER_BLOCK`、`WEAPON_ITEM`、`SOLAR_HELMET_ITEM`、`JETPACK_ITEM`、`FLUID_CELL_ITEM`。奇点迭代注册的是 `HEAT_STORAGE_BLOCK` 与 `KINETIC_STORAGE_BLOCK`。替代做法：方块的 EU 用 `EUApi.SIDED`，EU 物品用 `core.api.item` 的物品接口，机器与发电机用 `MioIcifAPI.getMachineAPI()`；机器按 `instanceof IUpgradeItem` 识别升级，不用 `UPGRADE_ITEM`。
* 从不投递的事件：`GeneratorStartEvent`、`GeneratorStopEvent`、`EnergyGenerationEvent`、`EnergyTransferEvent`，以及（如 27.2 所述）`MachineUpgradeInsertEvent`、`MachineUpgradeRemoveEvent`。
* `HUCapabilities`、`KUCapabilities`、`HURegisterCapabilitiesEvent`、`KURegisterCapabilitiesEvent`：奇点迭代从不注册也从不读取这些能力。请用 `IMioIcifCapabilities.HEAT_STORAGE_BLOCK` 与 `KINETIC_STORAGE_BLOCK`。

0.1.11.365：以上各项（`ELECTRIC_ITEM` 除外，奇点迭代的电池充放电会读取它）都标为 `@Deprecated(forRemoval = true)`，替代做法写在 Javadoc 里。它们保留到下一个 API 主版本。

## 29. 机器查询与构建器的修正（0.1.11.423）

没有改动任何签名，旧版本编译的附属可以直接运行。变的是一些调用的返回值和行为。

### 29.1 查询

* `getMachineInfo(...).getMachineType()` 能说出奇点迭代自己机器的类型。以前大多数都是 `CUSTOM`。枚举里没有对应类型的机器仍是 `CUSTOM`。
* 发电机的信息会给出 EU/t、燃料、燃烧时间和累计发电量。热能和动能发生器也有信息了。
* 没有红石模式的方块，`getRedstoneMode` 返回 -1。以前返回 0，而 0 是一种模式。
* `IMioIcifRegistries.getItemsByCategory` 和 `getBlocksByCategory`：每个物品和方块只在一个分类里，没有空的分类。

### 29.2 要么全部，要么不变

`installUpgrade`、`setMachineSlotItem` 和 `setGeneratorFuelSlot` 要么放进整叠物品，要么什么都不改并返回 `false`。以前可能只放进去一部分，剩下的就丢了。

### 29.3 构建器

* 没有 `withEntityType` 也能 `build()`。把类型交给 `registerMachine(modId, definition, type)`，它会接上回调。
* `useDefaultsForTier` 同时设置 `supportsUpgrades`。
* `ISlotLayout`：普通类型的特殊槽位会出现在该类型的槽位列表里。`getCount`、`getSlotsOfType` 和 `isType` 也接受 `IMachineAPI.SlotType` 的常量。
* 发电机、热能和动能构建器里有 29 个设置从来没有作用，现在标为 `@Deprecated`，保留到下一个 API 主版本。请在自己的方块实体里实现。`IEnergyContainerBuilder.buildAndRegister` 和 `build()` 一样，也标为废弃。

### 29.4 流体

* `createFluidCell`：单元会保留流体的数据组件，数据不同的流体不会混在一起。`getFluid()` 返回副本。
* `drainFluid` 的罐体编号不存在、或数量不大于 0 时，什么都不抽。
