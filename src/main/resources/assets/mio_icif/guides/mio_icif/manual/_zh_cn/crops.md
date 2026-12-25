---
navigation:
  title: "作物与杂交"
  icon: mio_icif:crop/stick
  parent: index.md
  position: 14
item_ids:
  - mio_icif:crop/stick
  - mio_icif:crop/stick_upgraded
  - mio_icif:normal/item_crop_analyzer
  - mio_icif:normal/item_crop_seed
  - mio_icif:crop/iron_rich_seed
  - mio_icif:crop/iron_rich_crop
  - mio_icif:crop/copper_rich_seed
  - mio_icif:crop/copper_rich_crop
  - mio_icif:crop/tin_rich_seed
  - mio_icif:crop/tin_rich_crop
  - mio_icif:crop/lead_rich_seed
  - mio_icif:crop/lead_rich_crop
  - mio_icif:crop/titanium_rich_seed
  - mio_icif:crop/titanium_rich_crop
  - mio_icif:crop/uranium_rich_seed
  - mio_icif:crop/uranium_rich_crop
  - mio_icif:crop/weed
  - mio_icif:normal/item_weed
  - mio_icif:normal/item_weedex
  - mio_icif:normal/item_herbicide_matron
  - mio_icif:resource/item_fertilizer
  - mio_icif:resource/item_fertilizer_matron
  - mio_icif:resource/item_grin_dust
  - mio_icif:resource/item_plant_extract
  - mio_icif:normal/item_hops
  - mio_icif:resource/item_terra_wart
  - mio_icif:resource/item_milk_wart
  - mio_icif:resource/item_oil_berry
  - mio_icif:resource/item_bobs_yer_uncle_ranks_berry
---

# 作物与杂交

作物生长在放在耕地上的 <ItemLink id="mio_icif:crop/stick" /> 上。
本页列出代码实际使用的规则。所有数值都来自本版本的作物方块实体。

## 作物周期

- 作物架每 256 tick（12.8 秒）运行一个周期。
- 每个周期中，作物读取环境、获得生长点，并各失去 1 点水分和 1 点营养。
- 生长点达到该阶段的生长时间后，作物进入下一阶段。

## 品质与需求

作物在每个周期比较**品质**与**需求**。

| 数值 | 公式 |
|---|---|
| 需求 | （等级 - 1）× 4 ＋ 生长 ＋ 产量 － 抗性 |
| 品质 | 5 ×（湿度 ＋ 营养 ＋ 空气质量） |
| 生长点 | 3 ＋ 随机 0~6 ＋ 生长 |

- 品质高于需求时，每多 1 点，生长点 +1%。
- 品质低于需求时，每缺 1 点，生长点减少 2.5%（复合计算：缺 10 点剩 78%，缺 30 点剩 47%）。每缺 1 点记惩罚 2。
- 惩罚超过 100（缺 50 点以上）时作物可能死亡：随机值 0~31 大于抗性时死亡。
- 因此在同一块田里，提高生长、产量或抗性都不会降低每小时产量。
- 服务器选项 `strictIc2Rules`（SI 配置的 `Crops` 部分）：采用 IC2 Experimental 规则。抗性提高需求，每缺 1 点减少 4%（缺 25 点以上致命），生长 24 以上的作物是杂草，除草剂不保护空作物架。
- 部分作物对三个数值的权重不同（湿度 / 营养 / 空气质量）：咖啡 0.4 / 1.4 / 1.2，可可 0.8 / 1.3 / 0.9，甘蔗 1.2 / 1.0 / 0.8，南瓜和西瓜 1.1 / 0.9 / 1.0。
- 由 <ItemLink id="mio_icif:producer/block_matron_elc" /> 照料的作物，品质至少为需求 ＋ 50。

## 湿度

湿度 ＝ 生物群系数值 ＋ 湿润耕地 2 ＋ 储水不少于 5 时 2 ＋ 每 25 储水（向上取整）1。

- 耕地湿度为 7 时为湿润状态。在耕地 4 格以内放置水。
- 作物架最多储水 200。对作物架使用水单元，最多注入 200 mB（桶不行，桶一次只能给出 1000 mB）。储满时 +8。
- 生物群系数值由生物群系的降水量和温度决定。y = 80 以上温度下降，所以山上的数值会变化。

| 生物群系 | 生物群系湿度 | 营养加成 |
|---|---|---|
| 丛林、竹林 | +19 | +10 |
| 沼泽、红树林沼泽 | +19 | +10 |
| 蘑菇岛 | +19 | +5 |
| 森林、黑森林 | +12 | +5 |
| 桦木森林 | +3 | +5 |
| 草甸、樱花树林 | +10 | 0 |
| 针叶林 | +7 | 0 |
| minecraft:is_forest 标签中的其他森林 | 取决于生物群系 | +5 |
| 河流 | 0 | +2 |
| 平原 | -1 | 0 |
| 沙漠、热带草原、恶地 | -20 | 0 |

## 土壤营养

营养 ＝ 生物群系加成 ＋ 耕地下方每个泥土方块 1 ＋ 每 20 储存营养（向上取整）1。

- 泥土方块指耕地正下方的 3 个方块，需连续：泥土、泥土、泥土得 +3；中间有石头则在此停止计数。
- 作物架最多储存 199 营养。营养低于 100 时，肥料加 100。储满时 +10。
- 生物群系加成：丛林和沼泽 +10，森林和蘑菇岛 +5，河流 +2。

## 空气质量

空气质量 ＝ 高度值 ＋ 空闲格数的一半 ＋ 能看到天空时 4。

- 高度值：y = 55 以下为 0，从 y = 55 起为 1，从 y = 70 起为 2。
- 空闲格：从 9 开始计。作物自身所在格，以及西、北、西北三格中每个是实心方块或其他作物的格，各减 1。最佳为 8，得 +4；作物种得很密的田只有 +2。
- 天空：作物上方没有挡住天空光的方块。玻璃没有影响。
- 空气质量最高为 10：y = 70 以上、西/北/西北三格空出、能看到天空。

## 光照

光照取作物位置的天空光与方块光中较高者。

| 作物 | 生长所需光照 |
|---|---|
| 小麦、胡萝卜、马铃薯、甜菜根、咖啡、啤酒花、亚麻、南瓜、西瓜 | 9 以上 |
| 花、奇妙花 | 12 以上 |
| 红麦 | 5~10 |
| 食人花 | 大于 10，且阶段 3 起耕地下方需要熔岩 |
| 蘑菇 | 无光照要求，需要水分 |
| 可可 | 无光照要求，需要 3 以上营养 |
| 金属作物 | 最后一个阶段需要耕地下方有该金属的矿石或存储方块 |

夜间天空光降到 4。火把在 5 格外给出光照 9，荧石或灯在 6 格外给出光照 9。

## 杂交

1. 在耕地上放作物架，再对它使用第二根作物架：成为杂交作物架。
2. 在水平方向相邻的 2~4 格（北、南、东、西）种上成熟的作物。
3. 让杂交作物架保持明亮，并为新作物提供良好环境。

- 每 3 个周期尝试 1 次。每个相邻作物在达到收获阶段、新作物能在杂交作物架处生长、并通过随机检定时参与。
- 参与几率：（4 ＋ 生长 16 以上加 1 ＋ 生长 30 以上加 1 ＋ 1）/ 16。抗性 28 以上会降低，抗性 31 时为 1/16。
- 至少需要 2 个参与者。新作物按权重选择：与亲本同种最常见，数值越接近、共同属性越多越容易出现。
- 新作物的每项属性为亲本平均值加上最多为亲本数的随机变化。4 个亲本变化最大（±4）。
- 只有 1 个相邻作物时，杂交作物架会复制该作物，属性相同。
- 环境不改变杂交几率。环境影响的是亲本成熟的速度，以及新作物能否在杂交作物架处生长。

## 富金属种子

富金属种子能种出金属。用 4 个<ItemLink id="mio_icif:resource/item_plant_extract" />、4 个该金属的粉碎矿石和小麦种子合成。共有六种：<ItemLink id="mio_icif:crop/iron_rich_seed" />、<ItemLink id="mio_icif:crop/copper_rich_seed" />、<ItemLink id="mio_icif:crop/tin_rich_seed" />、<ItemLink id="mio_icif:crop/lead_rich_seed" />、<ItemLink id="mio_icif:crop/titanium_rich_seed" />、<ItemLink id="mio_icif:crop/uranium_rich_seed" />。

- 种在耕地上时像小麦一样生长，共 8 个阶段，骨粉有效。成熟后收获该金属的粒和种子。
- 铀作物收获<ItemLink id="mio_icif:resource/item_uran_238_small" />，偶尔有<ItemLink id="mio_icif:resource/item_uran_235_small" />或<ItemLink id="mio_icif:resource/item_plutonium_small" />。
- 种在空的<ItemLink id="mio_icif:crop/stick" />上时，变成该金属的金属作物，各项属性为 0，可用来开始杂交。

## 肥料与杂草

- <ItemLink id="mio_icif:resource/item_fertilizer" />：1 个<ItemLink id="mio_icif:normal/item_scrap" />加 1 个骨粉得到 2 个，<ItemLink id="mio_icif:producer/block_fermenter_elc" />也会产出。给作物架增加 100 养分。
- <ItemLink id="mio_icif:normal/item_weedex" />防止杂草入侵，用红石、<ItemLink id="mio_icif:resource/item_grin_dust" />和空单元合成，可用 64 次。<ItemLink id="mio_icif:producer/block_matron_elc" />也能使用。
- <ItemLink id="mio_icif:resource/item_grin_dust" />：用打粉机处理毒马铃薯（1 个）或蜘蛛眼（2 个）。
- 清除杂草得到<ItemLink id="mio_icif:normal/item_weed" />。<ItemLink id="mio_icif:producer/block_powder_elc" />把 32 个磨成 1 个<ItemLink id="mio_icif:normal/item_biochaff" />。
- 拆掉作物时有机会得到装有该作物的种子袋，属性保留。空的叫<ItemLink id="mio_icif:normal/item_crop_seed" />。

## 牛奶疣

- <ItemLink id="mio_icif:resource/item_milk_wart" /> 是牛奶疣作物的收获物。可以像牛奶一样食用：清除牛奶能解除的状态效果，并恢复少量饱食度。饱食时也能食用。
- 按标签要求牛奶的配方都接受它（c:buckets/milk、c:drinks/milk、c:milks、forge:milk）。蛋糕可以用牛奶疣代替牛奶桶，也可以混用。

## 基因编辑用 UU 物质

- <ItemLink id="mio_icif:normal/item_crop_analyzer" /> 的基因页在催化剂槽下方有一个 UU 储罐（4,000 mB）。
- 把 UU 物质单元、UU 物质桶或其他 UU 容器放入催化剂槽，即会倒入储罐，空容器回到你的物品栏。桶要等储罐能装下 1,000 mB 时才会倒入。
- 1 mB UU 物质等于 1 个催化剂，与 1 个 UU 物质物品相同。先从储罐扣除，不足部分再由槽中的物品支付。

## 技巧

- 种在丛林或沼泽：湿度 +19、营养 +10。
- 在耕地下方放 3 个泥土方块。
- 保持水分和营养满值：使用 <ItemLink id="mio_icif:producer/block_matron_elc" />。
- 让每个作物的西、北、西北格空出（例如中间留走道的行种），不要遮盖田地。
- 在 y = 70 以上建田。
- 布置光源，让每个作物在夜间也有 9 以上的光照。
- 生长 24 以上会扩散杂草：生长 24 时每周期 4%，每多 1 点再加 4%，再减去抗性（31/31/31：1%）。
- 没有植物也没有除草剂的作物架可能变成杂草（每周期 1/100）。空作物架上的除草剂也能挡住扩散过来的杂草（每次消耗 5 点）。
