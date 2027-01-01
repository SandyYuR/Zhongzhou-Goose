# 按键类型总览

键盘布局通过 `TextKeyboardLayout.json` 的 JSON 数据结构定义 —— 某个布局或方案子布局的键盘排列是二维数组：外层数组的每个元素代表一行，每行又是按顺序排列的按键对象数组。完整文件还包含布局名称、方案子布局等结构，不能把一组键盘行直接当成完整配置文件。文件里的换行只是排版便利，**真正划分行的是数组嵌套结构而不是文本换行**。每个按键都有一个 `type` 字段决定其行为类型，再配合该类型支持的具体字段。

::: tip 编辑入口
所有按键的字段都可以在 [键盘布局编辑器](/features/editor/layout-editor) 中可视化修改，也可以直接手改 JSON。
:::

## 类型一览

| `type` 值 | 用途 | 必填字段 | 详细页 |
|----------|------|----------|--------|
| `AlphabetKey` | 字母 / 字符键，支持 swipe 替代字符 | `main`, `alt` | [详情](/features/keys/alphabet-key) |
| `MacroKey` | **宏键** —— 单键执行多步动作 | `label`, `tap.macro` | [详情](/features/keys/macro-key) |
| `LayoutSwitchKey` | 切换到指定文本布局 | `label` | [详情](/features/keys/layout-switch-key) |
| `SymbolKey` | 句号键（默认发 `.`，由方案处理） | `label` | [详情](/features/keys/symbol-key) |
| `CapsKey` | 大小写切换键 | — | [详情](/features/keys/caps-key) |
| `StickyModifierKey` | 抬手点亮 Ctrl / Shift / Alt，与下一次单键组合；可附加方向 / 长按动作与点亮配色 | `modifier` | [详情](/features/keys/sticky-modifier-key) |
| `BackspaceKey` | 退格键，支持左右滑动选择删除范围 | — | [详情](/features/keys/backspace-key) |
| `ReturnKey` | 回车键 | — | [详情](/features/keys/return-key) |
| `SpaceKey` | 空格键，含切换/光标移动等隐含行为 | — | [详情](/features/keys/space-key) |
| `CommaKey` | 逗号键（含表情符号快捷菜单） | — | [详情](/features/keys/comma-key) |
| `LanguageKey` | 语言键：短按发 Shift 切中英文，长按弹 Rime 方案选单 | — | [详情](/features/keys/language-key) |
| `PlaceholderKey` | **空白占位键**（本版新增）——只占位、完全不接收触摸 | —（`weight` 常用） | 见下方[说明](#空白占位键-placeholderkey-本版新增) |

## 几乎所有按键都通用的字段

下表列出多数按键类型都接受的"共通字段"，各类型详情页只会列出 **该类型独有** 的字段。

| 字段 | 类型 | 范围 / 说明 |
|------|------|-------------|
| `weight` | 数值或 `"auto"` | 普通数组行用 0 到 1 的比例，对象行用正数份额或 `"auto"`。网格键宽由列跨度决定。[宽度规则](#宽度-weight-规则) |
| `rowHeightPercent` | float | 范围为 1 到 100。同一普通行或整个网格取各键的最大有效值。[行高规则](#行高-rowheightpercent-规则) |
| `splitAfter` | boolean | 在本键之后设置该行的分体断点；见[分体键盘](/features/keyboard/split-keyboard) |
| `splitRowDisabled` | boolean | 行首按键上的行设置；`true` 使分体排列的这一行保持连贯，同时关闭该行中间键复制；其他位置不作为行设置读取 |
| `textColor` | int / hex | `0xAARRGGBB` 形式或十进制；按键主标签颜色 |
| `textColorMonet` | string | Material You 色 token 名（Android 12+），可替代 `textColor` |
| `altTextColor` | int / hex | swipe 出现的副标签颜色 |
| `altTextColorMonet` | string | 同上的 Monet 版 |
| `backgroundColor` | int / hex | 按键背景色 |
| `backgroundColorMonet` | string | 同上的 Monet 版 |
| `shadowColor` | int / hex | 阴影颜色（按键浮雕） |
| `shadowColorMonet` | string | 同上的 Monet 版 |
| `activeBackgroundColor` / `activeBackgroundColorMonet` | int / hex 或 string | 点亮或激活时的键面底色（目前仅 `StickyModifierKey`；未设置时沿用主题选中项背景色） |
| `activeTextColor` / `activeTextColorMonet` | int / hex 或 string | 点亮或激活时的文字颜色（同上；未设置时沿用主题选中项文字色） |
| `swipe` | object | 一个 [MacroAction](/features/keys/macro-key#step-类型清单) 对象（部分按键支持）。**无方向**，方向由「符号划动方向（符号隐藏时）」决定；填了 `swipeLabel` 时按方向解析一次（见[滑动操作](/features/keyboard/swipe-actions#单个划动槽位-swipe-swipelabel)） |
| `swipeLabel` | string | 在键面上显示的滑动提示文字 |
| `swipeUp` / `swipeDown` | object | 上滑 / 下滑分别执行的 MacroAction（方向**只由字段决定**，不受全局划动方向影响） |
| `swipeUpLabel` / `swipeDownLabel` | string | 上滑 / 下滑标签：上滑画在键上方、下滑画在键下方，**不受主题「标点位置」影响** |
| `composeOverride` | object | 输入过程中（IME composing 状态）的样式覆盖 |
| `iconSlot` | string | 图标主题槽位名，如 `keys.letter.q`；具体视图的支持范围见[图标主题](/features/theme/icon-themes#在布局里指定槽位) |
| `column` / `columnSpan` / `rowSpan` | integer | 常规文本编辑网格的起始列、跨列和跨行数；行号取外层数组位置，字段规则见[文本编辑网格](/features/editor/layout-editor#文本编辑网格) |

## 宽度 weight 规则

主键盘和数字盘的按键宽度取决于所在区段。

- **普通数组行**用 `weight` 表示占整行的比例，取值为 0 到 1。下方的类型默认值和百分比输入适用于这种行。
- **带 `keys` 的普通对象行**按份数分配宽度。固定权重为正数，省略时按 1 份计算，包括空格键。使用 `"auto"` 时，`totalWeight` 须大于固定份数之和，自动键平分剩余份数。[混排中的普通行权重](/features/editor/layout-editor#混排中的普通行权重)
- **网格**中每键宽度为 `columnSpan / columns`。例如 `cc_grid_4` 英文层的 Q 占 48 列中的 3 列，右侧的小键各占 1 列。[网格键盘布局](/features/editor/layout-editor#网格键盘布局)

### 留空时按"类型默认值"处理

普通数组行中，省略 `weight` 或显式写 `"weight": null` 都使用该按键类型的内置默认值。

| 按键类型 | 默认 weight | 直观感受 |
|---------|:----------:|---------|
| `AlphabetKey` | `0.1` | 标准字母键宽 |
| `MacroKey` | `0.1` | 与字母键同宽 |
| `StickyModifierKey` | `0.1` | 与字母键同宽 |
| `SymbolKey` | `0.1` | 与字母键同宽 |
| `CommaKey` | `0.1` | 与字母键同宽 |
| `LanguageKey` | `0.1` | 与字母键同宽 |
| `CapsKey` | `0.15` | 略宽（功能键） |
| `BackspaceKey` | `0.15` | 略宽（功能键） |
| `ReturnKey` | `0.15` | 略宽（功能键） |
| `LayoutSwitchKey` | `0.15` | 略宽（功能键） |
| `SpaceKey` | `0`（剩余空间） | 占据该行剩余全部空间 |

::: tip
所以 SpaceKey 默认不需要写 `weight`，自然就铺满行内剩下的位置 —— 这也是为什么"空格行"通常只在两侧放少量功能键、中间留给空格的写法能直接工作。
:::

### 显式写值

普通数组行的「宽度（占整行百分比）」填写 0 到 100，保存时换算为 JSON 里的 0 到 1。例如填 `15` 会写入 `0.15`，留空使用类型默认值。

- 权重为 `0` 的键平分行内剩余宽度，省略权重的 `SpaceKey` 也参与平分。
- 正数表示该键占整行的比例。固定比例合计为 1 时正好填满整行。若有权重为 `0` 的键，固定比例合计应小于 1，给这些键留出空间。

### 修改默认按键的宽度

如果你要让一个 `ReturnKey` 比内置默认更窄（比如 0.1），直接写：

```json
{ "type": "ReturnKey", "weight": 0.1 }
```

这会覆盖该类型的内置默认。

## 行高 rowHeightPercent 规则

主键盘和数字盘按区段分配高度。每个普通行算一个区段，整个网格也算一个区段。

### 取值与含义

- `rowHeightPercent` 表示区段的相对高度百分比，取值为 1 到 100，可填小数。
- 未指定高度的区段按物理行数分配剩余高度，普通行计 1 行，网格计 `rows` 行。若指定的高度合计达到或超过 100%，其余区段高度为 0。最后将所有区段的高度合计归一到 100%。
- 网格内部默认各行等高，可用 `rowHeights` 分配比例。例如在两行网格中写 `"rowHeights":[1,2]`，第二行高度就是第一行的两倍。[混排示例](/features/editor/layout-editor#混排示例)

### 同行多键时的合并规则

在区段中任意一个按键上填写 `rowHeightPercent` 即可。多个键都填了时，取其中的**最大有效值**。网格中位于不同物理行的按键也参与同一次比较。

### 典型用法

- 顶部"功能行"（数字行）写一个较小的 `rowHeightPercent`，让它比主键盘行更紧凑
- 底部"空格行"放高一点，方便误触

::: details 例：第一行（数字键）矮一些
该行的 `0` 键声明 `rowHeightPercent: 8`，其余键不写 —— 这一行会先按 8 参与行高分配，再与其他行一起归一化。

```json
[
  { "type": "AlphabetKey", "main": "1", "alt": "!" },
  { "type": "AlphabetKey", "main": "2", "alt": "@" },
  { "type": "AlphabetKey", "main": "3", "alt": "#" },
  { "type": "AlphabetKey", "main": "0", "alt": ")", "rowHeightPercent": 8 }
]
```
:::

::: details 例：撑起的反例（容易踩坑）
若想让整行变矮，但只有一个键留了 `rowHeightPercent: 18`，这一行仍会按 18 参与分配。要让整行更矮，需要 **去掉那个 18 的声明**（或把它改小）。
:::

## 颜色字段约定

- `textColor` 等数值字段：接受 `0xAARRGGBB` 形式（如 `0xFFFFFFFF`）或十进制等价值
- `textColorMonet` 等 Monet 字段：接受 Material You 色 token（如 `primary` / `onSurface` / `surfaceContainer`）。系统切换主题色时按键颜色会跟随
- **两者同时配置时，Monet 优先**（Android 12+）

## 显示文本 displayText 的多模式格式

`AlphabetKey` / `MacroKey` 等支持的 `displayText` 字段，可以是：

- 普通字符串：`"displayText": "A"` —— 永远显示这个文字
- 模式 → 文本映射：`{"倉頡五代": "手"}` —— 当前方案 ID、Rime 子模式 label 或 name（按此顺序）匹配 key 时显示对应值；未匹配时视为「未设置」，回退到该按键的基础文本

**显式设置的显示文本按原样渲染**：不参与 Shift / Caps 大小写改写，也不做标点映射——这是「是否显式设置」以 JSON 里字段**存不存在**为准（未设置时字段完全不写出）。未设置时键面显示 `main` / `label`，照常参与 Shift 变换。

## 空白占位键 PlaceholderKey（本版新增）

`"type": "PlaceholderKey"` 是**不可交互的重量占位**：`behaviors` 与 `popup` 都为空，触摸事件根本不会落在它上面——不震动、无按压高亮、不吃掉落在其上的滚动，也永不参与长按、候选或宏。

- 主/副字符都可留空：默认形态是键盘上一块**完全看不见的空白**；填了字符或打开「自定义颜色」（写 `"transparent": false`）则画成**纯装饰键**（有底色、可单独配色，但仍点不动）
- 字符按原样显示，不参与 Shift/Caps 与标点映射。宽高规则与其他键一致，普通行用 `weight` 调整占位宽度，网格用 `columnSpan`。
- 典型用途：调位置（空出一段或把按键挤到一侧）、**分体时把按键往中缝方向推**（见[分体键盘](/features/keyboard/split-keyboard)）、拇指休息区、纯装饰图例键
- 编辑器的键列表里占位键显示为 `·` 记号；它不参与「分体时复制中间字母键」，也不会进入合成态（composeOverride 不适用）

```json
{ "type": "PlaceholderKey", "weight": 0.5 }
```

## 真实 JSON 片段

::: details 一个简单字母行
```json
[
  { "type": "AlphabetKey", "main": "Q", "alt": "1" },
  { "type": "AlphabetKey", "main": "W", "alt": "2" },
  { "type": "AlphabetKey", "main": "E", "alt": "3" },
  { "type": "BackspaceKey", "weight": 0.15 }
]
```
:::

::: details 包含 MacroKey 的混合行
```json
[
  {
    "type": "MacroKey",
    "label": "@",
    "altLabel": ".com",
    "tap":   { "macro": [ { "type": "text", "text": "@" } ] },
    "swipe": { "macro": [ { "type": "text", "text": ".com" } ] }
  },
  { "type": "SpaceKey", "weight": 0.5 },
  { "type": "LayoutSwitchKey", "label": "ABC", "subLabel": "Text" }
]
```
:::

## 相关页面

- [键盘布局编辑器](/features/editor/layout-editor) —— 可视化编辑这些字段
- [MacroKey 细化](/features/keys/macro-key) —— 全部 step 类型与字段
- [Fcitx 键名速查](/features/keys/fcitx-keys) —— `fcitx` 形式 KeyRef 的可用键名
- [滑动操作](/features/keyboard/swipe-actions) —— swipe 行为的整体设计
- [Compose Override](/features/keyboard/compose-override) —— `composeOverride` 字段的用法
