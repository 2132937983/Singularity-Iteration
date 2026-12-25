# 开发指南：让一台机器说清楚自己

读者：给本模组或附属模组写机器和界面的人。0.1.11.446 起适用。
做完下面四个方法，窗口、Jade、终端、物品提示、手册和设置卡就都有了内容，不需要再为它们各写一份。

## 1. 方块实体的四个方法

基类已经处理了供电、红石、远程关闭、超频、红石模式等共有部分，所以每个方法都先调用 `super`。

```java
/** 为什么停机。只读，不改状态。顺序不用管：结果按 Cause 的先后排序。 */
@Override
protected void explain(List<MachineProblem> out) {
    super.explain(out);                                   // 远程关闭、红石、供电
    if (items.getStackInSlot(INPUT).isEmpty()) { out.add(MachineProblem.of(Cause.NO_INPUT).at(INPUT)); return; }
    if (recipe() == null) out.add(Explain.item(Cause.NO_RECIPE, items, INPUT));
    else if (!fits()) out.add(Explain.outputFull(items, OUTPUT));
    else if (heat < START) out.add(MachineProblem.of(Cause.WARMING).amount(heat, START, MachineProblem.Unit.CELSIUS));
}

/** 规格。物品提示和手册的 <SiSpecs> 都读它，数值来自常量，不手抄。 */
@Override
protected void specs(SpecSheet out) {
    super.specs(out);
    out.redstone("heats");                                // 红石信号的作用，见 spec.mio_icif.redstone.*
    out.main("spec.mio_icif.use", USE, SpecSheet.Unit.EU_PER_TICK);          // 一直显示
    out.detail("spec.mio_icif.start_temperature", START, SpecSheet.Unit.CELSIUS);   // 按住 Shift 才显示
}

/** 可以复制的设置。写入走机器自己的 setter，由它检查范围。 */
@Override
protected void settings(SettingSheet out) {
    super.settings(out);
    out.flag("setting.mio_icif.heat_hold", hold, false, this::setHold);
}

/** 除了领地权限之外，谁可以改这台机器（默认所有人）。 */
@Override
public boolean maySet(Player player) { return owner == null || owner.equals(player.getUUID()); }
```

规则：

* `explain` 按需调用（有人看着时每秒几次），机器休眠时也会调用。不要依赖上一拍的缓存。
* 原因只能从 `MachineProblem.Cause` 里选。没有合适的就用 `.about(文字)` 补充，不新造一种说法。
* 原因与某个方块的位置有关时加 `.where(pos)`：玩家点状态条，世界里会标出那个方块。
* 库存、能量、流体、热量、进度、所有者、权限、订单、绑定的位置**不是**设置，不能写进 `settings`。
* 新键要同时写进四个语言文件。

物品（不是方块）实现 `core.api.item.TechnicalItem` 的 `specs(stack, out)`。一句用途写成语言键 `use.<命名空间>.<路径，斜杠换成点>`，不用写代码。

## 2. 界面

有容器的界面继承 `mio_icif_screen`；没有贴图、由槽位和仪表组成的机器继承 `CalmScreen`，构造函数里列出仪表即可。

| 需要 | 用 |
|---|---|
| 大字状态 | `headline(产量, 自己的状态词, 颜色)`；停机时它自动换成服务端的原因 |
| 判断是否停机 | `halted()`，没有停机时为 null |
| 数字 | `NumberBox`（输入框）、`dial(x, y, w, h, 菜单设置号, 单位, 是否可用)`（滚轮） |
| 选项 | `choice(x, y, w, h, 设置号)` 或 `SiButton.choice` |
| 危险操作 | `SiButton.asks(twice)` |
| 灰掉的按钮 | `because(原因)`，原因为 null 时按钮可用 |
| 自己画的控件 | 覆盖 `spots`，先 `super.spots(out)`，再 `out.add(x, y, w, h)`；列表用 `out.scan(...)`。方向键从这里知道能去哪里 |
| 进度箭头通向配方 | `recipeArea()` 返回箭头的位置 |
| 记住页签 | `Recall.keep`，读回用 `Recall.number` / `Recall.text` |
| 写数字 | `Quantity`，不写 `String.format` |

菜单里的操作编号由 `MachineMenu.step` / `stepped` 处理，服务端检查步长与范围。客户端发来的任何值都要再检查一次。

## 3. 手册

页面里写 `<SiSpecs id="mio_icif:producer/block_powder_elc"/>`，显示的规格与物品提示相同。
手写的只留代码说不出的内容：怎么用、为什么、注意什么。每个物品的 id 放进一页的 `item_ids`，这样 `?`、F1 和 JEI/EMI 才能找到它。

## 4. 检查

```
gradlew test                                     单元测试（Quantity、控件规则、设置卡、语言、主题）
gradlew runUiPreview -Ppreview="check=only"      每台机器的规格、设置、诊断和手册页，不画图
gradlew runUiPreview -Ppreview="only=macerator lang=all size=640x480@2,854x480@2,1280x720@3"
python tools/nexus/audit.py build/ui-preview/now
```

`runUiPreview` 用真实的界面类画图，不打开游戏、服务器或世界，见 `tools/nexus/README.md`。图上的数值是假设的，不能当作游戏截图。

## 5. 附属模组

`MachineProblem`、`SettingSheet`、`SpecSheet`、`TechnicalItem` 都在 `core.api`；四个方法在 `core.prefab.blockentity.StatefulBlockEntity`。
继承 `core.prefab` 里任何一个机器基类的附属机器，不写一行代码就有供电、红石、出口满等通用原因，也能用设置卡复制红石模式和超频。
没有继承基类的方块仍然可用，只是没有原因可说。`common` 包里的类（`Explain`、`mio_icif_screen`、`Pointer`…）不是公开接口，会改变。
