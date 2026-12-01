# 高级采矿机 · 双叉（MN2 结果）

Gemini 在 `art/mn2` 分支交了三种造型：a 四爪、b 双叉、c 聚能底座。用户选定 **b**，Gemini 再做完三个环和正面面板，0.1.11.257 接入。a、c 没有并入，原稿和生成脚本（`tools/art/mn2_build.py`、`mn2_stage2_b.py`）留在 `art/mn2` 分支（提交 `fe4f0092`）。

[整机预览](../previews/MN2-b.png)

## 文件

| 内容 | 位置 |
| --- | --- |
| 机身（待机、工作） | `models/block/producer/block_advanced_miner_elc.json`、`_on.json` |
| 支架、灯和三个环 | `models/block/producer/advanced_miner/` |
| 贴图 | `textures/block/producer/advanced_miner/`；`lights_item.png` 是物品用的青色灯 |
| 物品模型 | 机身、收起的支架和青色的灯组合而成（`neoforge:composite`） |
| Blockbench 工程 | `tools/models/advanced_miner/`，贴图内嵌 |
| 部件尺寸和核心位置 | [`spec.json`](spec.json)、[`variant.json`](variant.json) |
| 检查和预览 | `python3 tools/art/check_mn2.py`、`python3 tools/art/preview_mn2.py`，读取游戏里的正式文件 |

[批次说明](../batches/MN2.md)保留第一阶段时的写法，其中的交付路径和命令参数现在以本页为准。第二阶段改了三条要求：环不画发光线，正面的灯要在露出的 8×8 像素内，面板只有灯发光。

## 接入时的改动

- 机身底座 `base_plinth` 补上朝上的面。原来正面前沿缺这一面，能看到下面的方块。
- 机身模型继承 `minecraft:block/block`，物品拿在手里时角度才正确；机身不再遮挡相邻方块的面。
- 没有用到的 `chassis_on.png` 没有并入。
- 删除旧的 192×16 横条贴图 `block/producer/block_adv_miner_elc.png`。

## 动画

机身是普通方块模型，其余部件由 `AdvancedMinerRenderer` 绘制，动作规则在 `MinerCore`，不依赖客户端类。

- **支架**：上方两格都是空气时升起，否则收起，变化约 0.9 秒。先升起双臂，核心再升到中间；收起时核心先缩小，再收双臂，所以环和双臂不会相碰。只有外观，不占方块，也没有碰撞。
- **核心**：上方有两格空间时，中心在 (8, 29.6, 8)；只有一格时在 (8, 24, 8)，缩小到 0.75 倍；没有空间时不显示。单位是 1/16 格。
- **灯**：支架灯的贴图是白色到浅灰，颜色由代码决定：工作时青色，被阻停时红色并闪动，没有可挖的方块时变暗。
- **环**：厚度是 1.6、1.4、1.2，发光线由代码画在正反两面，颜色和灯一样。换环的模型时，同时修改 `RING_MIDDLE` 和 `RING_HALF`。
- **距离**：支架、核心和环 128 格内可见。
