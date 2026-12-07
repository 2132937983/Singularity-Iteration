---
navigation:
  title: "武装机库"
  icon: siteration:producer/block_armory_hangar
  parent: machines.md
  position: 9
item_ids:
  - siteration:producer/block_armory_hangar
  - siteration:producer/block_armory_hangar_deck
  - siteration:producer/block_armory_hangar_post
---

# 武装机库

<GameScene zoom="4" interactive={true}>
  <SiStructure id="siteration:armory_hangar" />
</GameScene>

<SiStructureInfo id="siteration:armory_hangar" />

## 功能

武装机库是武装库旁边的 3 × 3 × 3 多方块结构：六个架子围着一个发射台，武装库里的每套装备挂在自己的架子上。架上的套装维修和充电快 8 倍，召唤时从自己的架子起飞，僚机从发射台出发也降落在那里。机库自己不存东西：套装仍在武装库里，机库只是展示它们、给它们一个起飞的地方。

## 电力数据

机库自己不用电：维修和发射的电都由武装库出。架上的套装每 tick 最多可用武装库维修预算（输入的 4 倍）的 8 倍，从武装库的缓存里出。

## 搭建步骤

1. 放下武装机库发射台；正面朝向你，架子在它后面和两侧。
2. 在发射台周围 8 格（同一高度）各放一个武装机库甲板。
3. 在四个角的甲板上各叠两个武装机库立柱。
4. 发射台上方的十字（每边中间，2 格高）要空着：架子站在那里。火把、地毯不算挡住，完整方块算。
5. 拿链接了武装库的武装库遥控器右键发射台：武装库在同一维度 16 格内、且你能使用它时，机库就链接上了。

空手右键发射台查看状态：缺几个部件、几处被挡住、没有链接，或架上有几套。

## 注意

- 每个武装库一个机库：链接另一个机库后，旧的在一秒内自动解除。潜行拿遥控器对发射台使用即可解除；拆掉发射台也会解除。
- 在展示舱里的那套留在舱里：从舱里起飞，不加速。其他套装都挂在架子上，空的也一样。
- 架子灯：青色在库里，绿色维修充电中，琥珀色当僚机出勤，暗色空架。
- 架上挂的是真实装备，0.55 大小，按世界光照；召唤时部件从那套的架子飞出。
- 僚机出发时打开发射台的光圈，回来时降落到发射台上入库。

## 配方

<RecipesFor id="siteration:producer/block_armory_hangar" fallbackText="-" />
<RecipesFor id="siteration:producer/block_armory_hangar_deck" fallbackText="-" />
<RecipesFor id="siteration:producer/block_armory_hangar_post" fallbackText="-" />
