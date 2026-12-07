---
navigation:
  title: "区块加载器"
  icon: siteration:producer/block_chunk_loader
  parent: machines.md
  position: 16
item_ids:
  - siteration:producer/block_chunk_loader
---

# 区块加载器

<Row>
  <BlockImage id="siteration:producer/block_chunk_loader" scale="3" />
</Row>

## 功能

区块加载器使选定的区块保持加载。机器在周围9×9区块范围内最多加载25个区块。
每个加载的区块消耗EU。EU耗尽时，加载器在宽限期内（默认 10 分钟）只免费保持自身区块，来电后立即恢复全部区块；宽限期过后才停止，附近没有玩家时其区块随之卸载。

## 电力数据

| 项目 | 数值 |
|---|---|
| 输入电压等级 | MV (128 EU) |
| 每 tick 优先输入 | 128 EU/t |
| 储能 | 2,500 EU |

这些数值由本版本的方块实体实测得出。

## 使用步骤

1. 将MV导线连接到机器。
2. 打开界面，单击或拖动选择要加载的区块。
3. 为机器保持稳定的EU供应。

## 地图

- 绿色：正在加载。橙色：已选中但当前未加载（受区块上限限制或没电），鼠标提示说明原因。浅绿：未选中，但因为相邻区块在加载而一起运转。暗色：未选中。黄框：加载器所在区块，总是选中。
- 一个加载中的区块会让周围一圈区块也运转（与 `/forceload` 相同）：选中中间 5 × 5 时，实际运转 7 × 7。只有选中的区块耗电。
- 单击区块选中或取消；拖动框选；右键单击或拖动取消。**+** 全选（由近到远，至上限）；**−** 清空（保留自身区块）。

## 注意

- 区块加载器所在的区块也在选择网格中。

> **警告：** 电压高于MV时，机器因过压爆炸。安装变压升级可提高电压等级。

## 服务器规则

放置加载器的玩家即为所有者。服务器可在配置的 `ChunkLoaders` 节中限制加载器：

| 设置 | 默认值 | 效果 |
|---|---|---|
| `enabled` | true | false：所有加载器释放区块 |
| `maxChunksPerLoader` | 25 | 每个加载器的区块数 |
| `maxChunksPerPlayer` | 0（不限） | 同一玩家所有加载器合计的区块数 |
| `maxLoadersPerPlayer` | 0（不限） | 每名玩家同时工作的加载器数 |
| `offlineOwnerMinutes` | -1（一直工作） | 所有者下线后加载器继续工作的分钟数 |
| `euPerChunkPerTick` | 1.0 | 每个区块每 tick 的 EU |
| `randomTicks` | true | false：已加载区块不进行随机刻和自然生成，机器照常运行 |
| `ownerOnlyEdit` | false | 仅所有者和管理员可修改选择 |
| `noEnergyGraceMinutes` | 10 | 没电时保持自身区块的分钟数；0：立即停止 |

- 超出区块上限时，优先保留自身区块，其次是最近的已选区块。
- 地图上方的红色横条说明加载器为何没有加载（全部）区块。将鼠标移到区块数上可查看详情。
- 因规则停止的加载器会在原因消除后自动恢复，例如所有者上线。
- 管理员：`/siteration chunkloaders` 列出所有加载器；`disable` 与 `enable` 停用或恢复单个加载器；`disable_all` 停止全部。


## 配方

<RecipesFor id="siteration:producer/block_chunk_loader" fallbackText="-" />
