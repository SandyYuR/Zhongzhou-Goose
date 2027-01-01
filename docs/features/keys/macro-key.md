# MacroKey 宏键

`MacroKey` 是 fx 引入的最具表现力的按键类型 —— **一个键可以绑定点击 / 滑动 / 长按三个独立的"宏序列"**，每个序列由若干 **step** 组成，可依次发送按键、提交文本、执行编辑命令、切换布局层、触发应用动作等。

::: tip 如何编辑
推荐通过 [MacroKey 编辑器](/features/editor/macrokey-editor) 可视化创建，避免手写 JSON 出错。如果你想手改，本页列出全部字段与 step 类型作为参考。
:::

## 字段一览

| 字段 | 类型 | 必填 | 说明 |
|------|------|:----:|------|
| `type` | string | ✓ | 固定为 `"MacroKey"` |
| `label` | string | 普通宏键必填 | 键面主标签，共键可由成员生成。[网格键](/features/editor/layout-editor#网格键盘布局)设置了点击宏后可写 `"label":""` 保持键面空白 |
| `altLabel` | string |  | 旧式单槽滑动副标签（按[旧字段规则](/features/keyboard/swipe-actions#单个划动槽位-swipe-swipelabel)解析） |
| `longPressLabel` | string |  | 长按弹出菜单中的提示标签 |
| `displayText` | string \| map |  | 与 [overview](/features/keys/overview#显示文本-displaytext-的多模式格式) 一致的多模式显示文本；**填了就按原样显示**，见下文「显示文本优先」 |
| **`tap`** | object | 普通宏键必填 | 点击时执行的 [MacroAction](#macroaction-结构)，共键省略时使用第一成员 |
| `sharedLetters` | string[] |  | 依次列出共键字母，决定默认点按、左右划和长按成员 |
| `swipe` | object |  | 旧式单槽滑动 MacroAction（无方向，见[滑动操作](/features/keyboard/swipe-actions#单个划动槽位-swipe-swipelabel)） |
| `swipeUp` / `swipeDown` | object |  | 上滑 / 下滑分别执行的 MacroAction（方向只由字段决定） |
| `swipeUpLabel` / `swipeDownLabel` | string |  | 上滑 / 下滑标签（上滑在上、下滑在下，不受主题「标点位置」影响） |
| `longPress` | object |  | 长按时执行的 MacroAction |
| `weight` / `rowHeightPercent` / 颜色字段 | — |  | 与[共通字段](/features/keys/overview#几乎所有按键都通用的字段)相同 |

## 共键字母

在布局编辑器的 MacroKey 中，按顺序填写「共键字母」，用空格分隔。布局 JSON 用 `sharedLetters` 保存成员，例如 `{"type":"MacroKey","label":"q/w","sharedLetters":["q","w"]}`。未另设点按动作时，点按使用第一成员。只有两个成员时，左划发出第一个，右划发出第二个。默认长按会展开全部成员，按住滑到目标再松手即可输入。已设置的长按宏或显式弹出预设优先。

## MacroAction 结构

`tap` / `swipe` / `longPress` 三者的值都是一个 **MacroAction**：

```json
{ "macro": [ <step 1>, <step 2>, ... ] }
```

其中 `macro` 数组中的每个元素是一个 **step** 对象，按顺序执行。step 类型由对象内的 `type` 字段决定。

与[粘滞修饰键](/features/keys/sticky-modifier-key#哪些动作会消费状态)配合时，只有一个 `tap` 步骤、且 `keys` 中只有一个 `fcitx` 键的宏，可在点击、直接长按或上下滑触发时按单键消费修饰键。多步宏、重复、双击、左右滑以及弹出菜单中的动作不会消费；长按打开菜单也不会消费。

## Step 类型清单

| `type` | 用途 | 关键字段 |
|--------|------|---------|
| [`tap`](#_1-tap-点击键) | 按下并立即释放一个或多个键 | `keys: KeyRef[]` |
| [`down`](#_2-down-按下) | 按下键（不释放，常与 up 配对） | `keys: KeyRef[]` |
| [`up`](#_3-up-释放) | 释放之前按下的键 | `keys: KeyRef[]` |
| [`text`](#_4-text-直接提交文本) | 直接 commit 一段文本 | `text: string` |
| [`edit`](#_5-edit-编辑命令) | 复制 / 粘贴 / 全选等系统编辑命令 | `action: string` |
| [`shortcut`](#_6-shortcut-快捷键组合) | modifier + 主键的组合键 | `modifiers: KeyRef[]`, `key: KeyRef` |
| [`app`](#_7-app-应用内动作) | 触发应用内预定义动作 | `id: string` |
| [`layer`](#_8-layer-布局层切换) | 切换 / 单次切换 / 返回 文本布局层 | `mode: "to"\|"osl"\|"back"`, `target: string` |

### KeyRef 引用按键的两种方式

任何接受 `keys` / `key` 字段的 step，里面的元素都是 KeyRef 对象：

| 形式 | 含义 | 示例 |
|------|------|------|
| `{"fcitx": "<sym>"}` | Fcitx 虚拟键名（**推荐**） | `{"fcitx": "Return"}`, `{"fcitx": "Shift_L"}`, `{"fcitx": "a"}`, `{"fcitx": "space"}` |
| `{"android": <code>}` | Android 键码（整数，*高级用法*） | `{"android": 29}`（即字母 A） |

> 常用 Fcitx 键名包括 `Return` / `BackSpace` / `Tab` / `space` / `Escape` / `Shift_L` / `Ctrl_L` / `Alt_L` / `Up` / `Down` / `Left` / `Right` / `Home` / `End` / `Delete` / 字母数字 / `F1`–`F12`。`shortcut` 的修饰键使用 `Ctrl_L` 这类键名。编辑器列表里的 `Enter`／`Space` 与手写的 `Return`／`space` 发送方式不同。[编辑器键名与手写键名](/features/keys/fcitx-keys#编辑器键名与手写键名) · [Fcitx 键名速查](/features/keys/fcitx-keys)

::: warning 应用内宏编辑器的 Android KeyRef 限制
应用内 [MacroKey 编辑器](/features/editor/macrokey-editor) 的新增按键入口使用 `fcitx` 引用，类型切换与 Android 整数输入不公开；已有有效 Android 引用保留原类型，并能在对应 Android 键列表中改值。网页编辑器提供 Fcitx／Android 类型和整数键码输入，见[在线编辑器](/features/online-editor)。

使用 `{"android": <code>}` 前应确认对应的 Android `KeyEvent` 常量：

- 不同 Android 版本 / 厂商 ROM 下，部分键码语义可能不一致
- 同一个键大多在 Fcitx 键名表里都有对应（且语义更稳定），优先用 `fcitx`
- 应用内编辑已有 Android 引用时，确认后保留 Android 类型和所选键码；键名按系统常量显示，修改后可核对导出的 JSON
:::

---

### 1. `tap` 点击键

`tap` 表示敲一次键。普通物理宏依次发送按下和释放。

普通文本框中的字母宏可以和 `AlphabetKey` 一样输入。主键轻点只有一个 `tap` 步骤、只引用一个 ASCII 字母，且 `label` 与实际显示用的 `displayText` 都指向同一字母时，可以走单个虚拟字母事件的派发路径。未设置显示文本时使用 `label`。这条路径要求当前无生效的修饰键、大小写锁定或宏按住的键。

单字母点击需要应用大小写时，例如写入 `{"fcitx":"A"}` 或使用一次 Shift、CapsLock，宏通过字母事件传递大小写，避免另发一个 Shift 让 Rime 切换中英文。普通文本框中的独立字母 `tap` 可成对发送虚拟字母的按下与释放。需要走物理键时，隐式 Shift 随字母发送。显式配置的 `Shift_L` 仍是独立键。数字、电话、密码、邮件地址及关闭建议等专用输入框按各自的规则派发。

走物理 DOWN/UP 的孤立 Fcitx 点击保留约 50ms 持键。下一次输入到来时先释放仍在等待的瞬时 Tap，避免单次 Shift 影响后一个字母。显式 `down` 由后续 `up` 或会话取消释放。下一个宏步骤需要的间隔仍然保留，宏结束后随即退出。

```json
{ "type": "tap", "keys": [ { "fcitx": "Return" } ] }
```

多键一次性"敲下"（顺序）：

```json
{ "type": "tap", "keys": [ { "fcitx": "BackSpace" }, { "fcitx": "BackSpace" } ] }
```

### 2. `down` 按下

按下键但不释放，需要后续用 `up` 释放。常用于自定义 modifier 组合（如果 `shortcut` 不够用）。

```json
{ "type": "down", "keys": [ { "fcitx": "Shift_L" } ] }
```

### 3. `up` 释放

释放之前 `down` 过的键。

```json
{ "type": "up", "keys": [ { "fcitx": "Shift_L" } ] }
```

### 4. `text` 直接提交文本

绕过按键模拟，直接 commit 一段字符串到输入框。常用于插入符号、常用片段。

```json
{ "type": "text", "text": ".com" }
```

```json
{ "type": "text", "text": "https://" }
```

### 5. `edit` 编辑命令

触发系统级编辑动作，避免手写 `Ctrl+C` 之类的组合（也避开了不同系统/输入框的兼容差异）。

| `action` 值 | 含义 |
|-------------|------|
| `copy` | 复制 |
| `cut` | 剪切 |
| `paste` | 粘贴 |
| `selectAll` | 全选 |
| `undo` | 撤销 |
| `redo` | 重做 |

```json
{ "type": "edit", "action": "paste" }
```

### 6. `shortcut` 快捷键组合

modifier 键 + 主键的组合，比手写 `down`/`up` 简单且自动处理释放顺序。

需要 `Ctrl+Shift+Z` 时，请在 `modifiers` 中显式加入 `Shift_L`。快捷键字母的大小写拼写只用于识别主键。

```json
{
  "type": "shortcut",
  "modifiers": [ { "fcitx": "Ctrl_L" } ],
  "key": { "fcitx": "c" }
}
```

```json
{
  "type": "shortcut",
  "modifiers": [ { "fcitx": "Ctrl_L" }, { "fcitx": "Shift_L" } ],
  "key": { "fcitx": "z" }
}
```

### 7. `app` 应用内动作

触发中州鹅内置的应用级动作，`id` 为动作标识。常见用法：打开特定设置页、切换主题、触发字体集等。具体 id 列表以 [MacroKey 编辑器](/features/editor/macrokey-editor) 中可选项为准。

要在键盘底行增加收起键，可以写 `{"type":"MacroKey","label":"⌵","tap":{"macro":[{"type":"app","id":"hide_keyboard"}]}}`。点击时会退出键盘调整模式并收起输入法，和工具栏的收起按钮作用相同。

要用回车键上划计算整个输入框，可在布局的一行中放入这个按键对象。先[导入计算器并选择上屏方式](/features/voice-input-js#用键盘手势调用-js-工具)。

```json
{
  "type": "ReturnKey",
  "swipeUpLabel": "计算",
  "swipeUp": {
    "macro": [
      {"type": "edit", "action": "selectAll"},
      {"type": "app", "id": "js_app:js:xingzhi-calculator/xingzhi_calculator"}
    ]
  }
}
```

编辑器和键盘都会检查宏中的 `app` 步骤。目标 `id` 缺失、空白或类型有误且没有可识别的 `command` 时，整条动作失效，避免单独执行前面的全选。

也可读取 Foxy 回车键示例中的 `ref` 和 `override.swipe`。`up`、`down` 的 `label` 和 `actions` 分别对应中州鹅的方向标签与宏。已有中州鹅方向字段优先。这部分兼容范围是单键手势，布局外层仍采用中州鹅结构。

```json
{
  "ref": "rime.KP_Enter",
  "override": {
    "swipe": {
      "up": {
        "label": "计算",
        "actions": [
          {"type": "app", "command": "select_all"},
          {"type": "app", "command": "js.xingzhi_calculator"}
        ]
      }
    }
  }
}
```

短命令 `js.<appId>` 需要当前目录中恰好一个匹配项。同名时，在 **应用动作 → JS 工具** 重新选择完整身份。布局可以省略 `popup: false`，是否显示面板取决于授权和脚本返回值。密码框会阻止调用。宏异步启动插件，后续步骤不会等待插件完成，宜把 JS 工具放在最后。

本版给「应用操作」新增了两个动作，可把方案切换挂到任意按键上：

- **切换系统输入法**：弹出 Android 输入法选择器（与工具栏语言按钮长按同效果）；
- **弹出 Rime 方案选单**：与长按语言键同一入口。

包含统计快捷入口的构建支持 `settings_input_stats`，直接打开[输入统计与字词云](/features/input-statistics)页面，不自动开启记录：

```json
{ "type": "app", "id": "settings_input_stats" }
```

```json
{ "type": "app", "id": "settings_global_options" }
```

## 显示文本优先于标签（本版）

宏按键有两个文字字段，取值规则如下：

| 情况 | 键面显示 |
|------|----------|
| **填了显示文本** | 按**原样**显示——填 `A` 就是大写 `A`，不会因没按 Shift 被改写成小写；填多字符（如 `全选`、`Ctrl`）完全不受 Shift 影响 |
| 留空显示文本 | 回落到 `label`，此时像字母键一样随 Shift 变换大小写 |
| 例外：单个**小写**字母 | 即使填了显示文本，按住 Shift 时仍会**临时**显示为大写、松开恢复（保留字母键习惯） |

- 子模式专用布局里可以按方案分别设置显示文本；某方案没有对应取值时视为「未填写」，回落到标签；
- 内置 26 键字母布局中宏键的冗余显示文本已统一清除（取值与标签相同的不再写出）。

### 8. `layer` 布局层切换

用 `layer` 在同一套键盘布局的多个层之间切换。例如，平时停留在字母层，需要输入一个符号时临时打开符号层。

| `mode` 值 | 含义 |
| --- | --- |
| `to` | 切换并停留在目标层。切换到不同层时记住先前的层，最多保留 8 条返回记录 |
| `osl` | 临时显示单次层。输入一次后回到原来的键盘，进入单次层本身不增加返回记录 |
| `back` | 优先退出当前单次层。没有单次层时，按历史记录返回上一层。`target` 可省略 |

例如，先用 `to` 从 A 层切到 B 层，再用 `osl` 打开 C 层。在 C 层输入一个字符或按一次 `back` 都会回到 B 层，再按 `back` 才会回到 A 层。滑动退格时，调整选区和取消滑动都会保留当前单次层。

手动切到自定义数字盘后，再打开单次层，输入一次或按 `back` 会回到数字盘。如果是从常驻层切到数字盘，再按一次 `back` 可以回到那个常驻层。直接返回主键盘可用目标为 `Text` 的布局切换键。[布局切换键](/features/keys/layout-switch-key)

使用 `to` 打开 `Symbol`、`Emoji` 或 `Kaomoji` 时会进入对应面板。若要在文本布局内切层，请填写实际存在的层名。

```json
{ "type": "layer", "mode": "to", "target": "字母" }
```

```json
{ "type": "layer", "mode": "osl", "target": "符号层" }
```

```json
{ "type": "layer", "mode": "back" }
```

## 完整示例

::: details 邮箱键 @ / .com
点击发 `@`，滑动发 `.com`：

```json
{
  "type": "MacroKey",
  "label": "@",
  "altLabel": ".com",
  "tap":   { "macro": [ { "type": "text", "text": "@" } ] },
  "swipe": { "macro": [ { "type": "text", "text": ".com" } ] }
}
```
:::

::: details 上滑 / 下滑分别配置（各自带标签）
上滑撤销、下滑重做，标签分别画在键的上方与下方：

```json
{
  "type": "MacroKey",
  "label": "✎",
  "tap":       { "macro": [ { "type": "edit", "action": "undo" } ] },
  "swipeUp":   { "macro": [ { "type": "edit", "action": "redo" } ] },
  "swipeDown": { "macro": [ { "type": "edit", "action": "selectAll" } ] },
  "swipeUpLabel": "重做",
  "swipeDownLabel": "全选"
}
```

方向由字段本身决定（上滑只认上滑、下滑只认下滑），两个标签也都按各自方向摆放——改主题的「标点位置」不会让它们互换。
:::

::: details 复制 / 剪切 / 粘贴一键三态
点击复制，滑动剪切，长按粘贴：

```json
{
  "type": "MacroKey",
  "label": "📋",
  "altLabel": "✂",
  "longPressLabel": "粘贴",
  "tap":       { "macro": [ { "type": "edit", "action": "copy"  } ] },
  "swipe":     { "macro": [ { "type": "edit", "action": "cut"   } ] },
  "longPress": { "macro": [ { "type": "edit", "action": "paste" } ] }
}
```
:::

::: details 字符串模板序列
点击输出 `<div></div>` 并把光标移到中间：

```json
{
  "type": "MacroKey",
  "label": "<div>",
  "tap": {
    "macro": [
      { "type": "text", "text": "<div></div>" },
      { "type": "tap",  "keys": [ { "fcitx": "Left" }, { "fcitx": "Left" },
                                  { "fcitx": "Left" }, { "fcitx": "Left" },
                                  { "fcitx": "Left" }, { "fcitx": "Left" } ] }
    ]
  }
}
```
:::

::: details 符号层 OSL（一次性切换）
先在布局中建立名为「符号层」的层。点击进入该层，输入一个符号后自动返回。

```json
{
  "type": "MacroKey",
  "label": "Sym",
  "tap": {
    "macro": [ { "type": "layer", "mode": "osl", "target": "符号层" } ]
  }
}
```
:::

::: details 带 modifier 的混合宏
按 Home → Shift+End → 复制（选中整行复制）：

```json
{
  "type": "MacroKey",
  "label": "拷贝行",
  "tap": {
    "macro": [
      { "type": "tap", "keys": [ { "fcitx": "Home" } ] },
      { "type": "shortcut", "modifiers": [ { "fcitx": "Shift_L" } ], "key": { "fcitx": "End" } },
      { "type": "edit", "action": "copy" }
    ]
  }
}
```
:::

## 常见问题

**Q: 为什么我的 `down` / `up` 不成对生效？**
A: 推荐用 `shortcut` 代替手写 down/up；若必须用 down/up，请确保最终 step 中释放所有按下的键，否则 modifier 会"卡住"。

**Q: `text` 与 `tap` 的字母键有什么区别？**
A: `text` 是直接提交字符串（IME commit），不经过按键事件，不会触发输入法的候选 / 联想。`tap` 字母键会被输入法处理（如拼音可能产生候选）。

**Q: app action 的 id 列表去哪查？**
A: 应用内 [MacroKey 编辑器](/features/editor/macrokey-editor) 选择 step 类型为 app 时会列出当前版本所有可用动作。id 集合会随版本迭代。

## 相关页面

- [MacroKey 编辑器](/features/editor/macrokey-editor) —— 可视化编辑入口
- [Fcitx 键名速查](/features/keys/fcitx-keys) —— `{"fcitx": "<sym>"}` 可用的 sym 列表
- [按键类型总览](/features/keys/overview) —— 共通字段
- [Compose Override](/features/keyboard/compose-override)
- [滑动操作](/features/keyboard/swipe-actions)
