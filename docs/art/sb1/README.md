# SB1 · 联动拔刀

这里是三把刀现在的外形（0.1.11.245 至 0.1.11.247 重做），预览图在 0.1.11.248 重新生成。出鞘、入鞘和物品栏使用同一机位对照，出入鞘共用握位与画面比例。[三刀同尺度总览](../previews/SB1-lineup.png)

第一版（0.1.11.232）的批次说明在 [SB1.md](../batches/SB1.md)，里面的外形要求和评审记录不再对应现在的模型。骨架、对象名和预算这些规则没有变，仍由 `check_sb1.py` 检查。

## 纳米刃 · 打刀：一根丝

真正的刃是从刀尖抽出来的单分子丝，所以刀身最窄、最黑，只留一条细亮线。刀尖是出丝口，刀鞘贴着刀身收窄，鞘尾收成细针，中段有一道断开的斜切口，鞘口有四圈绕丝槽。[出鞘、入鞘、物品栏与局部近景](../previews/SB1-nano_views.png) · [模板轮廓与五个截面](../previews/SB1-nano_skeleton.png)

| 游戏资源 | 物品栏与部件 | 材质预览 |
| --- | --- | --- |
| [OBJ 与三张 PNG](../../../src/main/resources/assets/mio_icif/model/slashblade/nano) | [四档物品栏、展示框、掉落](../previews/SB1-nano_inventory.png) · [主要的 15 个对象](../previews/SB1-nano_parts.png) | [断刀与碎片](../previews/SB1-nano_broken.png) · [蓄力](../previews/SB1-nano_charge.png) · [UV](../previews/SB1-nano_uv.png) |

## 量子刃 · 浅弯太刀：双缝

刀根两道发光短槽与刀鞘两道镂空对齐，入鞘时透光，拔刀后变空。刀镡分三层，从侧面也能看到双缝。刃纹按双缝的光强曲线起伏。[出鞘、入鞘、物品栏与局部近景](../previews/SB1-quantum_views.png) · [模板轮廓与五个截面](../previews/SB1-quantum_skeleton.png)

| 游戏资源 | 物品栏与部件 | 材质预览 |
| --- | --- | --- |
| [OBJ 与三张 PNG](../../../src/main/resources/assets/mio_icif/model/slashblade/quantum) | [四档物品栏、展示框、掉落](../previews/SB1-quantum_inventory.png) · [主要的 15 个对象](../previews/SB1-quantum_parts.png) | [断刀与碎片](../previews/SB1-quantum_broken.png) · [蓄力](../previews/SB1-quantum_charge.png) · [UV](../previews/SB1-quantum_uv.png) |

## 奇点刃 · 大太刀：看得见的黑洞

三把中最长。小黑洞装在刀背一侧的月牙形环里，刀身接近纯黑，只从刀根的裂缝漏光。刀鞘是带两把弯爪的约束架，五格灯显示电量。[出鞘、入鞘、物品栏与局部近景](../previews/SB1-singularity_views.png) · [模板轮廓与五个截面](../previews/SB1-singularity_skeleton.png)

| 游戏资源 | 物品栏与部件 | 材质预览 |
| --- | --- | --- |
| [OBJ 与三张 PNG](../../../src/main/resources/assets/mio_icif/model/slashblade/singularity) | [四档物品栏、展示框、掉落](../previews/SB1-singularity_inventory.png) · [主要的 15 个对象](../previews/SB1-singularity_parts.png) | [断刀与碎片](../previews/SB1-singularity_broken.png) · [蓄力](../previews/SB1-singularity_charge.png) · [UV](../previews/SB1-singularity_uv.png) |

## 几何

| 刀种 | 长度／模板 | 中线落差／拱高 | 总顶点 | 三态物品栏（含发光） | 流光壳顶点 | 总三角面 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 纳米刃 · 打刀 | 102.1% | 21.06／3.19 | 1,724 | 642 | 56 | 3,724 |
| 量子刃 · 浅弯太刀 | 105.1% | 16.08／2.26 | 2,294 | 890 | 56 | 4,956 |
| 奇点刃 · 大太刀 | 112.0% | 25.78／4.16 | 2,742 | 1,124 | 56 | 5,761 |

长度从柄头量至刀尖，中线落差与拱高按检查脚本的截面位置计算。每把刀最多 3,000 个顶点，物品栏对象合计最多 1,200 个，流光壳最多 60 个。量子刃的 `blade` 与 `sheath` 合计最多 1,500 面，这样全路径斩才能画满 8 道残影。

## 游戏里怎么画

- 模型使用模板的握位原点，刀尖沿 −X，刃口沿 +Y。每个文件含 8 个主体和 7 个对应的 `_luminous` 对象。奇点刃另有 15 个电量格（`sheath`、`item_blade`、`item_damaged` 各五格，名为 `_cell0` 至 `_cell4`），由客户端按电量点亮。
- 普通对象只画正面，镂空处要补内侧的面。`_luminous` 对象会叠加到后面的颜色上，所以它下面的贴图要画暗。
- 放专属拔刀技时，发光对象使用 `texture.png`，平时使用较暗的 `idle.png`。蓄力时在鞘上叠画 `effect`，滚动 `charge.png` 的 U 坐标。
- 奇点刃的小黑洞中心在 (−36.4, −13.5, 0)，半径 2.55。生成脚本的 `HOLE`、`HOLE_SIZE` 要与 `BladeHoleFx` 一致。

预览是离线渲染。**奇点刃的吸积盘只是示意**，游戏里由着色器计算；纳米刃刀尖的丝只在放拔刀技时出现，预览里没有画。发光的实际亮度以游戏为准。骨架页只绘制用户自备模板的二维轮廓和截面，用于比对。

## 重建

模型、`texture.png` 和 `idle.png` 由一个脚本生成，需要 Pillow。`charge.png` 不由脚本生成，直接使用资源里的文件。预览还需要 NumPy 和中文字体。骨架图需要传入自备模板 ZIP 或 OBJ 的路径。

```sh
python3 tools/models/collab_blades.py
python3 tools/art/check_sb1.py
python3 tools/art/sb1_preview.py nano          # quantum、singularity 同理
python3 tools/art/sb1_skeleton.py "/path/to/默认拔刀剑模型.zip" nano quantum singularity
python3 tools/art/sb1_lineup.py
```

在 macOS 上，NumPy 2.0.2 做矩阵乘法时可能提示 `divide by zero`、`overflow`、`invalid value`。换成普通随机数也会出现，计算结果是正确的。

第一版的六个生成脚本 `sb1_{nano,quantum,singularity}_{model,texture}.py` 会写入同样的模型和贴图文件，运行后会换回旧外形，所以在 0.1.11.248 删除，可以从 Git 历史找回。[`blender/`](blender) 里的三个工程仍是第一版外形。`sb1_blender.py` 没有随新外形更新，不会导入奇点刃的电量格，重新生成前要先修改。
