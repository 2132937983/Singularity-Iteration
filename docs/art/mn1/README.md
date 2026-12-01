# 采矿机 · 桁架钻架（MN1 结果）

Gemini 在 `art/mn1` 分支交了三种造型：a 桁架钻架、b 液压导轨、c 龙门框架，并做完了 a 的第二阶段部件。用户选定 **a**，0.1.11.254 接入。b、c 没有并入，原稿和生成脚本（`tools/art/mn1_build.py`、`mn1_stage2_a.py`）留在 `art/mn1` 分支（提交 `98af9241`）。

[整机预览](../previews/MN1-a.png) · [第二阶段部件](../previews/MN1-a-stage2-parts.png)（Gemini 交付时的预览，铱标记还是旧颜色）

## 文件

| 内容 | 位置 |
| --- | --- |
| 机身（待机、工作） | `models/block/producer/block_miner_elc.json`、`_on.json` |
| 其余部件 | `models/block/producer/miner/`；钻石、铱的顶驱和钻头是只换贴图的子模型 |
| 贴图 | `textures/block/producer/miner/` |
| 物品模型 | 机身、收起的钻架和飞轮组合而成（`neoforge:composite`） |
| 管道最下面的方块 | `models/block/produce/block_mining_tip.json` 只有管道末端，钻头由采矿机画；物品模型另外加上铁钻头 |
| Blockbench 工程 | `tools/models/miner/`，贴图内嵌 |
| 部件尺寸、接管口和进料口 | [`spec.json`](spec.json)、[`variant.json`](variant.json) |
| 检查和预览 | `python3 tools/art/check_mn1.py`、`python3 tools/art/preview_mn1.py`，读取游戏里的正式文件 |

[批次说明](../batches/MN1.md)保留当时的写法。里面 `docs/art/mn1/<v>/` 等路径和命令参数是交付时用的，现在以本页为准。

## 接入时的改动

- 进料口的落点从 `(14, 12, 2.5)` 移到 `(13, 12, 3)`，原来的位置被钻架底梁挡住一半。
- 铱钻头的顶驱标记从淡紫灰改为紫色（`#9A6CE8`、`#D2B8FF`），和铁钻头分得开。
- 机身模型继承 `minecraft:block/block`，物品拿在手里时角度才正确。
- 机身和管道最下面的方块不再遮挡相邻方块的面。
- 删除旧的 192×16 横条贴图 `block/producer/block_miner_elc.png`。

## 动画

机身是普通方块模型，其余部件由 `MinerRigRenderer` 绘制。动作规则在 `MinerRig`，不依赖客户端类。服务器只在内容变化时发送 `MinerRig.View`，最多每 10 tick 一次，不写入存档。

- **钻架**：上方两格都是空气时升起，否则收起，变化约 0.9 秒。只有外观，不占方块，也没有碰撞。
- **接管**：顶驱从 36 降到 20（单位 1/16 格），用时约为挖一层的时间。每下一根管道，顶驱升到 38，新管道从背面的接管口升起，再移到中间，顶驱降下来接住。接管用一层的三分之一时间，限制在 0.3–1.8 秒。
- **转动**：卡盘、管道和钻头每秒转 `120 + 90 × √(步/秒)` 度，最快 900 度。飞轮收起后也会转。
- **镭射枪**：换成激光头，工作时向下发射激光，接管时暂停。
- **距离**：钻架 96 格内可见，火花和出矿 32 格，地下钻头 48 格。画质设为“流畅”时，火花从 16 颗减到 7 颗。
