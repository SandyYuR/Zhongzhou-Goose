# 2026-12-15 内置符号表核对

本轮核对代码提交 `8af65c230379e1ed32832a0e9b70a40279330317`，文档基线为 `2af3b7f9346c794d04f24c0840f0a8da62d3178f`。符号表来源为 `app/src/main/assets/bundled/symbols/symbols.json`。[输入中文标点](/features/symbol-panel#输入中文标点) · [逐提交对照](./commit-map-2026-12-15.json)

## 键位与字符

原「中文标点」第 36 键是 `〝`（U+301D）。`DefaultPickerPolicy` 按原文显示条目，`SymbolPanelUi.commit` 将同一段文字交给 `CommitAction`。修正后，常用弯引号 `“ ” ‘ ’` 位于第二行，第三行提供完整的 `……` 和 `——`。特殊引号 `〝 〞 〟` 仍可单独输入。[中文排版需求 · 引文](https://www.w3.org/TR/clreq/#h_quotations)

核对覆盖全部 63 组。调整了 31 组，条目从 4,941 个增至 5,079 个。货币组的 `र₹` 改为单个 `₹`，西里尔字母 `Ұ` 移入特殊字母。日文组去掉未分配的 U+3097 和 U+3098，保留组合浊点和半浊点。音标组改用长音符 `ː`。补齐了带圈字母、部分数学符号、制表符号和方块等序列。按 Unicode 18.0 核对全部码位，并逐组检查空项、重复和 NFC 规范化后的重复。[Unicode 18.0 字符数据](https://www.unicode.org/Public/18.0.0/ucd/UnicodeData.txt)

## 首轮符号表验证

首轮在代码基线 `7e6e87c8776edab716d4005e06ef292bd56deed0` 上验证符号表补丁，当时的文档基线为 `e1b6c6d2c280641998dbafe258183850db69e9ed`。

- `SymbolCatalogParseTest` 读取随包源文件，检查常用字符、容易混淆的码位及成套序列。`SymbolPanelStyleTest` 在 Robolectric 中打开「中文标点」，逐个点击前三行 18 个键，核对显示与提交动作。面板、目录文件名和预设升级测试共 9 份报告、82 项，失败、错误和跳过均为 0。
- ARM64 与 x86_64 Debug 构建、原生库白名单和链接审计均通过。两个 APK 中的符号表与 Windows 工作区原文件逐字节一致，SHA-256 为 `106730f3466f67d587ff9be4380b24b68ca89d988dec10fd735201377c5e1ad9`。
- `SymbolCatalogs` 直接读取 APK 内置列表。自定义列表通过用户选择的文件加载。设备上的字体显示、实际触摸及编辑器上屏待验证。

| Debug APK | SHA-256 |
| --- | --- |
| ARM64 | `d471bdd8be9c309d723f8ebf72e616511e4c5bda2ef561873231d36a00dc38f0` |
| x86_64 | `304aa70c76f521ce21c0f0cae8796be15b29470390f96f4ba5c25aefb1af8cfd` |

## 表情与颜文字复核

在代码基线 `edb2ce570565c3e1d7c451e632523225c4e9210d` 上验证内置列表与面板补丁。三个列表共 94 组，按原文、NFC 和 NFD 核对，每组内均无重复键。

- 表情 10 组共 1,940 键。按 Unicode Emoji 18.0 补入陨石（U+1FA8B）。列表含 9 个表情组件和 9 个心形装饰字符。肤色变体通过长按选择。[Unicode Emoji 18.0 测试表](https://www.unicode.org/Public/18.0.0/emoji/emoji-test.txt)
- `emoji-search.json` 补齐 14 个键的搜索词和 20 个表情的中英文名称。搜索「女行人」「男生跑步」也能找到面向右边的对应人物。「金发」只匹配三个金发表情。目录与索引的键集合一致，共 21,147 条搜索词。[CLDR 49 中文注释](https://github.com/unicode-org/cldr-json/tree/49.0.0/cldr-json/cldr-annotations-full/annotations/zh) · [CLDR 49 组合序列注释](https://github.com/unicode-org/cldr-json/tree/49.0.0/cldr-json/cldr-annotations-derived-full/annotationsDerived/zh)
- 颜文字 21 组内去掉 17 个重复键，清理「爱心」条目中的 U+200B 与「其他」条目的前导空格。共 1,234 键，含 1,047 种独立内容。同一颜文字仍可出现在不同分组。
- 「最近」按实际提交内容显示和输入。清空搜索时重新绑定初始条目，旧按键的延迟点击会被忽略。长按已带肤色的表情时先还原基础序列与必要的 U+FE0F，再按键面文字排除当前项。`EmojiModifierTest` 和 `SymbolPanelStyleTest` 覆盖手势、双人牵手、最近记录、长按选项与清空搜索。[表情设置](/features/symbol-panel#长按条目与表情设置)

### 验证结果

面板、浮层、目录文件名和预设升级共 14 份 JUnit 报告、106 项，失败、错误和跳过均为 0。两种 ABI 的 Debug 构建、签名校验、原生库白名单及链接审计通过。两个包使用提交前的工作区构建，版本名保留基线提交号。包中的四份 JSON 与 Windows 工作区逐字节一致。

| 文件 | SHA-256 |
| --- | --- |
| ARM64 Debug APK | `ef940e38a89da9679d3b56f3760b4bdf0bc07358754fb8669f0e6a62a9cca832` |
| x86_64 Debug APK | `3ba5e82244edd2dbbc07064e1676077ae5aadb0aa75f8217c86f4487a1ce91ee` |
| `symbols.json` | `106730f3466f67d587ff9be4380b24b68ca89d988dec10fd735201377c5e1ad9` |
| `emoji.json` | `5ce291ddcef9e74501e9a4be49323e483fbc99713df84d85e0190da86db49683` |
| `emoji-search.json` | `58e22ea3059f8a295fdd37422f58c0f57de873b37e7e6978b729aee698c4a43c` |
| `kaomoji.json` | `90489dbc7748ca7df6f29d24e697c1c6cd18e2740aaa3aa87abefcbef57f5e0f` |

在 `rime` 模拟器（AOSP API 35 x86_64、ICU 75.1）上以独立进程加载本轮 x86_64 APK 的资源与 `EmojiModifier`，使用 `/system/etc/fonts.xml` 中的预装字体。通过 `TextRunShaper` 检查整串排版，100 个中文标点和 1,234 个颜文字均未出现缺字。其余符号中有 16 键缺字形，涉及数学、货币、箭头、手势、角标、技术、字母变体与图腾组。

设备的表情过滤通过 1,906 键。系统 ICU 的 RGI 集合外有 34 键，包括较新的表情和 9 个装饰字符。323 个可选肤色的表情共 1,615 个变体，逐个核对默认肤色、重新选色和恢复原文均通过。键面点击及提交动作由 Robolectric 覆盖，设备上的实际触摸和编辑器上屏待验证。

## 自定义数据源切换与删除修复（2026-12-16）

从 PR #120 拆出符号面板提交，直接推进至默认分支 `Zhongzhou-Goose`（基线 `6acaefe24dcd5f9c5907332680c54231eeddc417`，提交 `f95b7687a` 与 `e49adc127`）。修复 `SymbolSettingsFragment` 弹窗同时调用 `setSingleChoiceItems` 与 `setMessage` 导致单选列表被隐藏的问题，将目录提示移至 `listView` 不可选页脚，并在选择列表中为自定义文件补充带二次确认的删除按钮（删除当前选用项自动切回内置数据）与一键 **恢复默认** 按钮。

运行 `SymbolSettingsFragmentTest`、`SymbolCatalogParseTest` 与 `SymbolCatalogNameTest`，3 份 JUnit 报告共 25 个用例全部通过（0 失败、0 错误、0 跳过）。
