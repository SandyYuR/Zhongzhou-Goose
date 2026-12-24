# 2026-12-23 空格划动移动输入框光标

本页记录 2026-12-23 交付的空格划动功能，并在 2026-12-24 随[代码 PR #95](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95) 变基后更新提交与基线引用。对应提交 [`b145d472b`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/b145d472b1f98807580901eb76daed547e233376)。代码基线为 [`eede72024`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/eede72024cdfe20ca4d31a3f1754d0397dbb7852)，文档基线为 [`de187f774`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/de187f774ea27b568f9d96868e2f1bd20935eb00)。改动文件见[提交映射](./commit-map-2026-12-23-space-swipe-editor-caret.json)。

## 现象与原因

上屏字词后，预测插件还会继续给出候选。这时编码区已经空了，但 Rime 仍处在组句状态，空格划动转发出去的方向键会被 navigator 消费并回报已处理：既没有编码区光标可移，也没有落到编辑器里，用户看到的是划过去完全没有反应。

`KeyboardWindow` 过去只发布合并后的“是否在组句”，`BaseKeyboard` 无法区分“纯预测候选”和“编码区有内容”两种情况，只能一律转发方向键。

## 使用方式

在 **设置 → 键盘 → 按键行为** 里新增「编码区为空时划动空格键移动输入框光标」，默认开启。编码区有内容时仍按原路径移动编码区光标；只有编码区已空、候选栏还有预测候选时才改为移动输入框里的文字光标。关掉「划动空格键以移动光标」后，该开关置灰，不改变它的保存值，重新打开光标模式即恢复可点。

用户说明见[滑动操作](/features/keyboard/swipe-actions#空格键的滑动-本版扩充)、[SpaceKey](/features/keys/space-key) 和[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN)。

## 实现范围

- [KeyboardWindow](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/input/keyboard/KeyboardWindow.kt) 在合并状态提前返回之前把编码区与候选栏的明细状态交给当前键盘，避免“状态没变就不下发”丢掉两者差异。[SpaceSwipeMode](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/input/keyboard/SpaceSwipeMode.kt) 里的 `resolveSpaceCursorTarget` 用开关、编码区状态和候选状态判定该走编码区还是输入框，纯函数便于单测。
- [BaseKeyboard](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/input/keyboard/BaseKeyboard.kt) 判定为输入框时改派新增的 `MoveEditorCaretAction`，按累计格数触发振动；编码区有内容、开关关闭或没有候选时仍发送原来的左右 / 上下方向键。[KeyAction](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/input/keyboard/KeyAction.kt) 与 [CommonKeyActionListener](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/input/keyboard/CommonKeyActionListener.kt) 只做分发，不参与判定。
- [FcitxInputMethodService](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/input/FcitxInputMethodService.kt) 的 `moveEditorCaret` 横纵按剩余格数取大者先走，逐格调用既有的 `handleArrowKey`，复用水平移动器与边界处理，不新增键码路径。
- [AppPrefs](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/data/prefs/AppPrefs.kt) 新增默认开启的开关，并用 `enableUiOn` 跟随光标模式置灰；[KeyboardGroupFragment](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/ui/main/settings/KeyboardGroupFragment.kt) 把它归入按键行为组，[SettingsSearchIndex](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b145d472b1f98807580901eb76daed547e233376/app/src/main/java/org/fcitx/fcitx5/android/ui/main/settings/SettingsSearchIndex.kt) 补上分组与关键词，设置页搜索能找到。

## 本地验证

- 使用 Java 17 构建 x86_64 的 `:app:assembleFxDebug`（2 分 28 秒）。定向执行 `:app:testFxDebugUnitTest`：`SpaceSwipeModeTest` 9 项、`CustomGestureViewSwipeTest` 10 项、`SpaceSwipeEditorCaretPreferenceTest` 3 项、`SettingsSearchIndexCoverageTest` 3 项，失败、错误和跳过均为 0。
- 新增 `SpaceSwipeEditorCaretPreferenceTest` 覆盖置灰：光标模式默认开启时该开关可点；关掉光标模式后置灰且保存值仍为 `true`；恢复光标模式后再变回可点。`SettingsSearchIndexCoverageTest` 确认新条目参与分组索引。
- 设备验证尚未执行。模拟器 `emulator-5574` 装的仍是上一版安装包，需要用户授权后再用 `adb install -r` 覆盖安装验证「光标模式关闭时置灰、重开恢复」与「预测候选下划动移编辑器光标」。

## 文档验证

2026-12-24 在合并后的分类历史上本地构建生成 365 篇目录正文、46 条保留路由和 3,199 个下载附件。链接检查覆盖 418 页、58,835 条站内链接与 6,183 条资源链接，错误为 0；历史完整性、目录（316 个提交映射）、搜索（8 个查询与 5 项范围检查）、证据索引与源码入口检查均通过。源码入口分别对照本页所列代码提交 `b145d472b` 和代码基线 `eede72024` 检查。