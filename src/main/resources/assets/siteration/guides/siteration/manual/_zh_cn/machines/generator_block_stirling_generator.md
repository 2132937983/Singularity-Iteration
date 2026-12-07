---
navigation:
  title: "斯特林发电机"
  icon: siteration:generator/block_stirling_generator
  parent: generators.md
  position: 30
item_ids:
  - siteration:generator/block_stirling_generator
---

# 斯特林发电机

<Row>
  <BlockImage id="siteration:generator/block_stirling_generator" scale="3" />
</Row>

## 功能

机器把热能（HU）转换为 EU。
机器从背面和正面（铜板那一面，即放置时朝向你的那一面）接收热能。两面都有热源时先从背面接收。
下表的比例是设计工况：加热头 650 °C、冷却端 40 °C。发动机的效率随加热头与冷却端之间的卡诺效率变化，在设计比例的 40% 到 110% 之间。热流越大加热头越热（额定热流时 650 °C，四分之一热流时约 530 °C）；冷机要暖机几秒。冷却端是所在群系的空气（沙漠比雪原差）；机器旁边接触到水时，冷却端降到约 15 °C。
界面是电厂模拟屏：热量输入、显示加热头和冷却端温度的发动机、飞轮、发电机与 EU 输出。
额定热流：256 HU/t。

## 电力数据

| 项目 | 数值 |
|---|---|
| 输出电压等级 | MV (128 EU) |
| 储能 | 200,000 EU |
| 转换 | 2 HU → 1 EU |

发电倍率（配置 GeneratorOutput）不为 1.0 时，EU 数值会改变。

## 使用步骤

1. 放置加热机，使其正面对着斯特林发电机的背面或正面。例如热交换机与斯特林发电机可以铜板对铜板摆放。
2. 把 MV 导线连接到斯特林发电机的其他面（正面也输出 EU，背面不输出）。
3. 为加热机供应燃料或 EU。

## 配方

<RecipesFor id="siteration:generator/block_stirling_generator" fallbackText="-" />
