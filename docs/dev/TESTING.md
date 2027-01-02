# 测试放在哪里（0.1.11.370 起）

推送前在本机跑一条：

```bash
./gradlew verifyAll
```

它包含 `check`（架构检查 + 公开接口签名检查 + JUnit）、`checkResourceText`、`docLint`、`checkGeneratedResources` 和全部 GameTest，大约 1 分钟。没有云端 CI。

`checkGeneratedResources`（0.1.11.380）报错时，说明 `src/generated/resources` 过期了，通常是改了合成类配方，或者加了新方块、新物品。运行 `./gradlew runData`，看一下差异，再一起提交。生成器在 `common/datagen`；不要手改生成的文件。

## 三个地方

| 位置 | 编译时能看到 | 什么时候用 | 怎么跑 |
|---|---|---|---|
| `src/test/java`（JUnit 5） | 主代码 + core | 纯逻辑：数字格式、能量数值、分配算法、定价，不需要世界、方块或注册表（NBT、文本、ResourceLocation 这类数据类可以用） | `./gradlew test`，约 1 秒，`check` 自动包含 |
| `src/contentTest/java`（模组 `si_content_test`） | 主代码 + core | 需要世界的模组内容测试：机器、界面、交易所、僚机等 | `./gradlew runAddonGameTestServer` |
| `src/addonExample/java`（模组 `si_core_example`） | 只有 core JAR | 附属示例，以及只走 core 公开入口的测试 | 同上 |

**新测试默认写进 `contentTest`**，直接调用模组的类和方法。类或方法改名时，编译阶段就会报错，不会等到运行测试才发现。纯逻辑能写成 JUnit 的就写成 JUnit。

`addonExample` 只能看到 core JAR，访问模组内容只能靠反射和字符串类名。这是它作为"附属示例"的意义，不要在这里新增内容测试。

## 能源引擎的规模测试（0.1.11.479 起）

`./gradlew --offline gridBench` 不启动游戏，用模组自己的结算代码跑 12 种规模，打印 [grid/performance.md](grid/performance.md) 里的表。`GridBenchTest` 在 `check` 里跑同样 12 种规模的短版，逐 tick 核对账目。

## 按功能组织

`contentTest` 里的测试类按功能命名（`ExchangeGameTests`、`MarketAndConfigGameTests`），不按版本号命名。改哪个功能，就加到哪个类里；类太大再按子功能拆。版本号写在测试方法的注释里。

老的 `Round<版本>GameTests` 改到哪个功能时，顺手搬进对应的功能类，同时把反射调用改成直接调用。测试数量要保持不变。

## 写法

```java
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ExampleGameTests {
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void somethingHolds(GameTestHelper h) { ... h.succeed(); }
}
```

- 可用模板：`empty`、`cave`、`reactor`、`reactor_loop`（在 `si_content_test` 命名空间下）。
- 测试默认无线损；需要线损的测试要自己设 `scex.independent.lineLoss`。
- 只有非 public 的成员才用反射，而且只为那一个成员写反射，不要用通用的 `call(obj, "name")`。

## 存档样本（0.1.11.387 起）

`SaveFormatGameTests` 用 `src/contentTest/resources/golden/saves.snbt` 检查每个带方块实体的方块：
`in` 是改过数值的存档，`out` 是读入后再保存的结果，`item` 是扳手拆下后写进物品的数据；0.1.11.388 起还有 `sync`（发给客户端的数据）、`client`（客户端收到后与 `out` 的差别）和 `empty`（读入一份没有任何键的存档后的结果，相当于旧存档缺键）。

测试失败说明存档格式或拆机规则变了：

- 不是有意的：改代码，不要改样本。
- 是有意的：先确认旧存档仍能读（旧键要继续读取），看清差异，再重新生成样本，把样本和代码一起提交：

```bash
SI_GOLDEN=write ./gradlew runAddonGameTestServer
```

生成那一次测试会故意失败，再跑一次就应该通过。

界面也有样本（0.1.11.391 起）：`ScreenFormatGameTests` 用 `golden/menus.snbt` 检查每个带界面的方块：格子的位置和能放什么、Shift 点击会进哪个格子、客户端菜单告诉界面的每个读数、每个按钮改了存档里的什么。重新生成的方法和存档样本一样。新菜单继承 `MachineMenu`（用电的机器用 `ElectricMenu`，加工机器用 `ProcessingMenu`），格子按用途写，读数一行一个字段。

注册内容也有样本（0.1.11.406 起）：`RegistryFormatGameTests` 用 `golden/registries.snbt` 检查每个方块、物品、方块实体类型和菜单的 ID，以及硬度、爆炸抗性、声音、地图颜色、亮度、堆叠数量这些属性。还有每个方块每个面给出的能力，和创造栏的内容与顺序（0.1.11.407 起）。新增或改动内容后，用同样的方法重新生成，再看差异是不是自己想要的。

0.1.11.390 起还有两条规则测试：`noBlockWritesItsSaveByHand` 要求字段写在 `state(StateIO)` 里，不再手写 `saveAdditional` 和 `loadAdditional`；`aRemovedBlockDropsItsOverflow` 要求方块拆除时掉出所有没有格子的物品。

样本只有不依赖具体机器就能填出来的值（数字、开关、物品栏、液体槽）。加工中的账本、采矿路线这类要真正运行才有的数据，仍由各机器自己的测试负责。
