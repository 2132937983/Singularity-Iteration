---
navigation:
  title: "能量武器"
  icon: mio_icif:item_tool_tactical_laser_rifle
  parent: tools.md
  position: 5
item_ids:
  - mio_icif:item_tool_electric_rifle
  - mio_icif:item_tool_advanced_electric_rifle
  - mio_icif:item_tool_tactical_laser_rifle
  - mio_icif:item_tool_electric_plasma_gun
  - mio_icif:item_tool_tachyon_disruptor
  - mio_icif:item_tool_nano_bow
---

# 能量武器

右键开火。同一个目标被击中后约 0.5 秒内不再受伤，所以单目标每秒最多受两次伤害；电力激光步枪和进阶电力激光步枪的小弹不受这个限制。下表的“每秒伤害”按单目标计。

| 武器 | 等级 | 每发伤害 | 按住开火 | 每发耗电 | 每秒伤害 |
|---|---|---|---|---|---|
| <ItemLink id="mio_icif:item_tool_electric_rifle" /> | 2 | 1.2 | 全自动，每秒 10 发 | 20 EU | 12 |
| <ItemLink id="mio_icif:item_tool_nano_bow" /> | 3 | 满弓 15（暴击约 20） | 拉弓约 0.25 秒 | 500 EU | 约 30 |
| <ItemLink id="mio_icif:item_tool_advanced_electric_rifle" /> | 4 | 12 | 三连发，每秒 5 发 | 1,200 EU | 60 |
| <ItemLink id="mio_icif:item_tool_tactical_laser_rifle" /> | 5 | 60 | 单发重击，0.4 秒一发 | 12,000 EU | 120 |
| <ItemLink id="mio_icif:item_tool_tachyon_disruptor" /> | 5 | 120 起 | 点击后预热 0.2 秒射出，0.4 秒一发 | 50,000 EU 起 | 240 起 |

- <ItemLink id="mio_icif:item_tool_electric_plasma_gun" />（3 级）：弹体慢。直击 15；打中方块时对半径 3 格造成 15，并有小爆炸。每发 3,000 EU。
- **速子干扰器。**弹体穿透多个目标和方块，并施加虚弱。在调校界面提高输出、多段、穿透、真实伤害，每发耗电随之大幅上升。
- **纳米弓。**用普通箭，箭无重力，飞行 10 秒后消失；插在方块上的箭会一直留到你捡起。普通射击扣一支箭，箭可捡回；无限附魔或创造模式不扣箭。没有箭或没电时拉不开弓，会响一声空响并提示原因。
- **射击。**各种能量枪、等离子发射器和火箭筒都沿视线笔直射出，飞行或横移时也一样。枪口闪光、镜头后坐和枪声在你自己的画面上立即出现；其他玩家能看到你举枪和每一枪的后坐。没电（或没有火箭弹）时会空响一声，并在动作栏提示原因。
- **近战。**战术激光步枪和速子干扰器有电时近战加成 +20 / +30，每击 1,000 / 1,500 EU，攻速同剑。
- **命中提示。**你的枪弹或纳米弓的箭打中目标时，准星旁闪一个白色小 × 并“叮”一声；打死时换成更大的红 × 和低沉的一声。
- **命中。**开枪时镜头只轻轻上抬，力量在命中点：被打中的怪停住一瞬（重武器更久）再爆开，白芯、枪色冲击环、火花和碎屑，然后顺着弹道踉跄一下；击杀时被甩出去化成枪色光点。速子干扰器、等离子发射器和电力火箭筒算重武器：开枪后侧面喷一股蒸汽，命中方块留焦痕，附近的玩家画面会按远近震一下；自己用重武器击杀时画面停一帧。客户端选项 recoil_camera 调这些震动的强弱（0 为关）。
- **预热。**速子干扰器和等离子发射器点一下先预热 0.2 秒（光点向枪口收拢），然后自动射出。
- **力量附魔。**纳米弓每级力量 +10% 伤害（力量 V 为 1.5 倍）。
- 子弹不打射手的盟友。僚机的子弹穿过主人和主人的其他僚机。
