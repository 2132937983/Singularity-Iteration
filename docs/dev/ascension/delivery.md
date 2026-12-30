# 交付对照（0.1.11.447）

委托书列出的 30 项各在哪里。“未验证”指没有在游戏里看过，清单见 [verify.md](verify.md)。

| # | 交付项 | 在哪里 | 状态 |
|---|---|---|---|
| 1 | 装备科技体系设计 | `docs/design/ascension.md` | 完成 |
| 2 | 全部旧模块去向与迁移 | 同上第三节；`rule/UnitLineage`、`SuitModules.migrate` | 完成；旧配置穷举测试通过 |
| 3 | 纳米模块体系 | `rule/Blueprint`、`rule/Figure`、`suit/nano/` | 完成，未验证 |
| 4 | 量子模块体系 | 同上、`suit/quantum/` | 完成，未验证 |
| 5 | 日蚀运行体系 | `rule/Totality`、`QuantumCore.overdraw`、`FrameCores.eclipse` | 完成，未验证 |
| 6 | 核心与功能组件 | `suit/core/`，新增 `GravityWell` | 完成，未验证 |
| 7 | 资源 | 纳米热量、量子相干；`CriticalHeat`、`Overdraft`、`PowerRules` | 完成 |
| 8 | 主动与被动能力 | `NanoBursts`、`QuantumActions`、`SuitModuleType` | 完成，未验证 |
| 9 | 协同与构筑 | `Coupling`、`Couplings`（13 组） | 完成，未验证 |
| 10 | 自动控制与智能辅助 | `SuitReflex`、`SuitSense`、`rule/Reflex`、`rule/AutoScheme` | 完成，未验证 |
| 11 | 运行方案与配置 | `SuitSchemes`、`SchemeBook`、`SuitProfile` | 完成，未验证 |
| 12 | 模块实体资源 | 沿用上游 446 的 33 种模块外观；`ModulePanels` 按新单元带出 | 完成，未验证 |
| 13 | 模块动画与动态机构 | `PanelMotion`、`ModulePanels` | 离线看过，未验证 |
| 14 | 能力特效与相干场 | `client/field/ActionField`、着色器 | 离线看过，未验证 |
| 15 | 第一人称、第三人称、远端 | 特效包按距离广播；`ModulePanels` 的第一人称分支 | 未验证 |
| 16 | 工作台与装备管理界面 | `SuitPage`、`FitPanel`、武装库“改装”页 | 四语离线预览通过 |
| 17 | HUD 与输入 | `CoreHud`、`NanoClient`、`SuitWheel` | 能力环离线预览通过，按键未验证 |
| 18 | 武器工具联动 | 握持供电（`SuitReflex.feed`、`BlockBreakResetMixin`）、命中排热、带电工具加速 | 完成，未验证 |
| 19 | 僚机适配 | `WingmanSkills`、`WingmanModules` 使用同一套规则 | 完成，未验证 |
| 20 | 武装库、谐振腔、展示柜 | `mio_icif_armory`、`BakedArmorModel` | 武装库离线预览通过 |
| 21 | 配方与成长 | `tools/recipes_111447.py` 生成的配方、换新、解锁 | 静态检查通过 |
| 22 | 旧版迁移与兼容 | `UnitLineage`、`SuitSchemes.adopt`、`NanoPart`（旧的服务器开关）、`core/api/suit` 签名不变 | 规则层测试通过，存档未验证 |
| 23 | 四语言与手册 | `tools/lang_111447.py`、`tools/suit_manual.py` | 检查通过 |
| 24 | 离线装备实验室 | `tools/suit_lab/` | 完成 |
| 25 | 资产与界面离线预览 | `gradlew runUiPreview`、`tools/field_preview/` | 完成 |
| 26 | 源码与美术源文件 | 本分支；模型源文件沿用 `docs/art`、`tools/atelier` | 完成；本版没有新贴图和新录音 |
| 27 | 自动化测试与组合验证 | `SuitRulesTest`、`tools/suit_lab`、`Round111447GameTests` | 前两项通过，GameTest 没有运行 |
| 28 | 构建产物 | `build/libs/mio_icif-0.1.11.447.jar`、core 与 API 两个 JAR | `check assemble` 通过 |
| 29 | 设计决策与技术说明 | `ascension.md`、`docs/dev/SUIT_MODULES.md`、`docs/core_addon_guide.md` 7.3 | 完成 |
| 30 | 验证结果与实机验收 | `progress.md`、`verify.md` | 完成 |
