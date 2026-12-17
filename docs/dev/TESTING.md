# 测试放在哪里（0.1.11.370 起）

推送前在本机跑一条：

```bash
./gradlew verifyAll
```

它包含 `check`（架构检查 + JUnit）、`checkResourceText`、`docLint`、`checkGeneratedResources` 和全部 GameTest，大约 1 分钟。没有云端 CI。

`checkGeneratedResources`（0.1.11.380）报错时，说明 `src/generated/resources` 过期了，通常是改了合成类配方，或者加了新方块、新物品。运行 `./gradlew runData`，看一下差异，再一起提交。生成器在 `common/datagen`；不要手改生成的文件。

## 三个地方

| 位置 | 编译时能看到 | 什么时候用 | 怎么跑 |
|---|---|---|---|
| `src/test/java`（JUnit 5） | 主代码 + core | 纯逻辑：数字格式、能量数值、分配算法、定价，不需要世界、方块或注册表 | `./gradlew test`，约 1 秒，`check` 自动包含 |
| `src/contentTest/java`（模组 `si_content_test`） | 主代码 + core | 需要世界的模组内容测试：机器、界面、交易所、僚机等 | `./gradlew runAddonGameTestServer` |
| `src/addonExample/java`（模组 `si_core_example`） | 只有 core JAR | 附属示例，以及只走 core 公开入口的测试 | 同上 |

**新测试默认写进 `contentTest`**，直接调用模组的类和方法。类或方法改名时，编译阶段就会报错，不会等到运行测试才发现。纯逻辑能写成 JUnit 的就写成 JUnit。

`addonExample` 只能看到 core JAR，访问模组内容只能靠反射和字符串类名。这是它作为"附属示例"的意义，不要在这里新增内容测试。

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
