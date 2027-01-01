# LayoutSwitchKey 布局切换键

切换到指定的文本键盘布局。常用于在 QWERTY ↔ 数字符号 ↔ 符号面板之间跳转。

## 字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|:----:|------|
| `type` | string | ✓ | 固定为 `"LayoutSwitchKey"` |
| `label` | string | ✓ | 键面主标签，如 `"?123"`、`"ABC"` |
| `subLabel` | string |  | 目标键盘或面板。留空时打开上次记住的数字盘或面板，初始为符号面板 |
| `swipe` | object |  | 一个 [MacroAction](/features/keys/macro-key#macroaction-结构)，可用作滑动备用动作 |
| `swipeLabel` | string |  | 滑动时显示的提示文字 |
| `swipeUp` / `swipeDown` | object |  | 上滑 / 下滑分别执行的 MacroAction（方向只由字段决定） |
| `swipeUpLabel` / `swipeDownLabel` | string |  | 上滑 / 下滑标签：上滑在上、下滑在下，不受主题「标点位置」影响 |
| `weight` / `rowHeightPercent` / 颜色字段 | — |  | 与[共通字段](/features/keys/overview#几乎所有按键都通用的字段)相同 |

本键也接受共通字段里的 `iconSlot`：配置后键面底层显示图标并隐藏 `label`。`subLabel` 始终是切换目标，不会被当成可见副标签；数字层的 `ABC` 常用 `keys.numpad.layout`，见[图标主题](/features/theme/icon-themes#在布局里指定槽位)。

想让图标跟随主题自动切换，可把 `label` 写成「符号」并把 `subLabel` 写成 `Symbol`，或把 `label` 写成 `123`、`?123` 之一并把 `subLabel` 写成 `Number`。其他目标或自定义标签可以手动指定图标。[自动匹配范围](/features/theme/icon-themes#数字键盘与扩展窗口按钮)

## 切换数字盘与返回键盘

- `Number` 打开「数字键盘布局」指定的数字盘。选择自动时，优先使用当前布局可用的数字层，找不到时回退到内置数字盘。[层子布局与数字键盘](/features/editor/layout-editor#层子布局与数字键盘)
- `Text` 直接返回当前方案的主键盘，退出手动打开的数字盘和当前键盘层，清空切层历史。给数字盘上的「ABC」键填这个目标。
- 若要逐层返回，使用宏中的 `layer` 步骤，模式选 `back`。从自定义数字盘打开单次层后，第一次返回会先回到数字盘。[布局层切换](/features/keys/macro-key#_8-layer-布局层切换)

## 长按菜单

长按布局切换键可选符号面板（Symbols）或数字键盘（NumPad）。NumPad 和 `Number` 使用相同的数字盘设置。两项图标分别取图标主题的 `keys.symbols` 与 `keys.numpad` 槽位。

## 直达符号面板的目标（本版）

编辑器里 `subLabel` 目标列表新增了三个面板选择器目标，可放一枚「一键直达某类面板」的键：

| 目标 | 写入配置的值 |
|------|--------------|
| 符号选择器 | `Symbol` |
| 表情选择器 | `Emoji` |
| 颜文字选择器 | `Kaomoji` |

列表里显示为 `Symbol（符号面板）` 等带括号提示的形式，括号只是给人看的。颜文字面板早期叫 `Emoticon`，**旧配置仍能正常识别**，无需手动迁移。

## 示例

```json
{ "type": "LayoutSwitchKey", "label": "?123", "subLabel": "Symbol" }
```

```json
{
  "type": "LayoutSwitchKey",
  "label": "ABC",
  "subLabel": "Text",
  "swipe": { "macro": [ { "type": "text", "text": " " } ] }
}
```

## 相关页面

- [按键类型总览](/features/keys/overview)
- [MacroKey - layer step](/features/keys/macro-key#_8-layer-布局层切换)
