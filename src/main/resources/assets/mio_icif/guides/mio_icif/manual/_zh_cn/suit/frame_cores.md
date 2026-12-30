---
navigation:
  title: "框架核心"
  icon: mio_icif:module/item_core_propulsion
  parent: suit/index.md
  position: 2
item_ids:
  - mio_icif:module/item_core_solar_array_1
  - mio_icif:module/item_core_solar_array_2
  - mio_icif:module/item_core_solar_array_3
  - mio_icif:module/item_core_graviton
  - mio_icif:module/item_core_propulsion
  - mio_icif:normal/item_solar_helmet
  - mio_icif:armor/item_armor_advanced_solar_helmet
  - mio_icif:armor/item_armor_hybrid_solar_helmet
  - mio_icif:armor/item_armor_ultimate_solar_helmet
  - mio_icif:armor/item_armor_heavy_quantum_chestplate
  - mio_icif:armor/item_armor_advanced_quantum_chestplate
---

# 框架核心

框架核心装在套装头盔或胸甲的**核心插槽**中。插槽独立于单元槽（量子）与晶格（纳米），核心不会占用单元的位置。

| 核心 | 插槽 | 效果 |
|---|---|---|
| <ItemLink id="mio_icif:module/item_core_solar_array_1" /> | 纳米 / 量子头盔 | 白天 8 EU/t，夜间 1 EU/t（露天） |
| <ItemLink id="mio_icif:module/item_core_solar_array_2" /> | 纳米 / 量子头盔 | 白天 64 EU/t，夜间 8 EU/t |
| <ItemLink id="mio_icif:module/item_core_solar_array_3" /> | 量子头盔 | 白天 512 EU/t，夜间 64 EU/t |
| <ItemLink id="mio_icif:module/item_core_graviton" /> | 量子胸甲 | 重力锚（免疫摔落伤害、不受击退、不被爆炸冲飞），护甲 +1，生命低于 20% 时紧急修复，核心行动“引力井”，学科：壁垒 |
| <ItemLink id="mio_icif:module/item_core_propulsion" /> | 量子胸甲 | +90,000,000 EU，无飞行高度上限，推力 +15%，特殊机动矢量加速增强，护甲 +1，击退抗性 +0.5，修复 2.0 生命/秒，核心行动“电弧放电”，学科：动势 |

## 安装、更换、取出

把部件放入 <ItemLink id="mio_icif:producer/block_armory" />，打开“改装”页，再把核心放入下方槽位。安装消耗 EU。
向已有核心的部件放入另一个核心即为更换：旧核心回到槽位里。
核心那一行显示这件部件装了哪个核心。点击 × 取出核心。
装有核心的部件在图标角落显示核心颜色的小菱形。

## 外装

核心会为穿戴的部件添加外装：桅杆上的太阳能板、带翼面板、带扇的太阳冠、重力环与陀螺仪及肩垫，或双推进器与胸前反应堆。
太阳能翼在露天白天展开，黑暗时收起；套装有电时重力环与陀螺仪旋转；推进喷口随推力发光。
可在奇点管理面板中用每个部件的"核心外装（3D）"开关关闭，或在**外观**（客户端选项 core_attachments）中全部关闭。

## 核心行动

核心行动与其他行动用法相同：放在 **V** 或 **B** 上，在按住 **B** 的圆环里，或在指挥轮盘上。在“战甲”页把它放到按键上。

- **电弧放电**（高级推进）：电弧击中 7 格内的所有生物，冲击波将其击退。消耗 1,500,000 EU，冷却 8 秒。
- **引力井**（重力子壁垒）：在准星处张开一口井，最远 12 格，持续 3 秒。它把 7 格内的敌对生物、掉落物与经验球拉到一起。首领只受一半的拉力。消耗 1,000,000 EU，冷却 12 秒。

核心与自己的学科谐振：该学科的单元都高一级工作。太阳能阵列在日照下对工程学科如此。
各项数值在服务器配置的 FrameCores 一节。

## 退役物品

0.1.9.0 退役了太阳能头盔系列、高级量子胸甲与重型量子胸甲。旧物品不会丢失：携带时、放入改装台、由僚机穿戴或单独合成时，会变为装有对应核心的标准部件。

| 旧物品 | 转换为 |
|---|---|
| 太阳能头盔 | 微能晶格单元 |
| 高级太阳能头盔 | 纳米头盔 + 太阳能阵列 I |
| 混合太阳能头盔 | 量子头盔 + 太阳能阵列 II |
| 终极混合太阳能头盔 | 量子头盔 + 太阳能阵列 III |
| 重型量子胸甲 | 量子胸甲 + 重力子壁垒 |
| 高级量子胸甲 | 量子胸甲 + 高级推进 |

储存的能量、单元、开关、附魔与名称都会保留。高级量子胸甲原先每秒 10 点的修复，在高级推进核心上为每秒 2.0 点。
