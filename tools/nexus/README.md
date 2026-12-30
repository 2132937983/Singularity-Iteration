# 界面的离线预览

用模组真实的界面类画出每个窗口，不打开游戏、服务器或世界。它是一次数据生成器运行（`runUiPreview`）：载入注册表和模组，在隐藏的窗口里画图，写完就退出。
图上的数值是假设的。它们能说明版式、文字和颜色，不能说明游戏里的表现，也不能当作游戏截图。

```
gradlew runUiPreview -Ppreview="only=macerator"
gradlew runUiPreview -Ppreview="lang=all size=640x480@2,854x480@2,1280x720@3 out=after"
gradlew runUiPreview -Ppreview="check=only"
python tools/nexus/audit.py build/ui-preview/after
python tools/nexus/compare.py build/ui-preview/before build/ui-preview/after --sheet diff.png
python tools/nexus/sheet.py sheet.png 4 build/ui-preview/after/zh_cn/854x480@2
```

| 选项 | 作用 | 默认 |
|---|---|---|
| `only` | 画哪些：对 `菜单.状态` 的正则 | 全部 |
| `lang` | `zh_cn`、`en_us`、`ja_jp`、`ru_ru`，用逗号分开，或 `all` | `zh_cn` |
| `size` | 窗口像素 `宽x高@GUI 倍数`，用逗号分开 | `854x480@2` |
| `out` | `build/ui-preview/` 下的文件夹 | `now` |
| `hover` | 鼠标位置 `x,y`（GUI 单位，从画面左上角算起） | 不在窗口上 |
| `problem` | 让每台机器都报告这个原因，如 `NO_POWER`、`OUTPUT_FULL` | 无 |
| `pictures` | `no`：只检查不存图 | `yes` |
| `check` | `yes` 或 `only`：另外检查数据，写 `specs.tsv`、`tooltips.tsv`、`settings.tsv`、`wrong.txt` | 无 |

`report.json` 里是每张图的检查结果，`audit.py` 按类别列出：文字出界、截断、互相重叠、压住槽位、对比度不足、漏翻译的键、没有分组的长数字、方向键到不了的控件。

`scenes.json` 给菜单写状态：键是读数的名字，`_problems` 是停机原因，`_settings` 是可复制的设置数，`_note` 是状态条上的临时消息。没有写的菜单只画 `auto`，每个读数取中间值。槽位里写 `mio_icif:armor/…+1` 会得到一件装满 Mk.I 单元的甲片（`+2` 为 Mk.II，见 `Suits.java`）；武装库的 `_page` 打开“改装”页。没有菜单的界面（战甲控制台、轮盘、能力环）写在 `Plain.java`。
