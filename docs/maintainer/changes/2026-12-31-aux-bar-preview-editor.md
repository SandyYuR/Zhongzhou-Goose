# 2026-12-31 辅助选择栏预览直接编辑

> **后续复核（2026-12-31）** 代码已合入默认分支 `Zhongzhou-Goose`，手册已合入 `docs` 并部署到 GitHub Pages。ARM64 和 x86_64 签名构建、单元测试、设置页面测试以及 API 34、35、36 的导航测试均已通过。下文记录推送前的本地验证。 [代码提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/bf344edcc08876ca57f652b3463109c058160fe8) · [手册提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/7e2e4391966cca4f2904f66aef36a0d35ad68d83) · [Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/52866037401) · [Material settings UI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/52866037325) · [Docs](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/52866037414)

本轮代码提交于本地分支 `feat/aux-bar-preview-selection`，提交为 `bf344edcc08876ca57f652b3463109c058160fe8`，尚未推送。文档从 `docs` 分支 `6727ab90b3293e564494ddb86e70c700857d4ca1` 建立独立 worktree，并在该分支单独提交。本页记录当前本机工作区的实现与验证，不代表已合入默认分支或发布。

## 编辑器行为

- 预览管理器把真实辅助栏 View 的边界加入编辑命中区域。T9 符号区使用一个整体选择框，底部辅助功能键按实际 View 分别选择，普通键仍按原有行和键索引选择。
- 选中辅助栏后，编辑区先显示辅助选择栏属性。选中 T9 符号区时，符号文本、文字色、背景色和阴影色全部直接显示在属性区。选中辅助功能键时，下面继续显示该键的内容、动作与外观表单。
- 「键盘结构」单独列出辅助栏的符号区与功能键，标题旁的“+”添加当前模式的辅助功能键，更多按钮保留原辅助栏设置入口。辅助栏表单和按键表单共用完成、放弃、复制、删除与撤销草稿事务，继承的 owner 数据在首次编辑时冻结到当前 owner。
- 辅助栏边界可点击但不可拖动排序。连续点击相邻区域时，画布手势不会把第二次点击留在第一次选择上。

## 验证范围

| 检查 | 本轮结果 |
| --- | --- |
| Kotlin 主代码 | `:app:compileFxDebugKotlin` 通过 |
| JVM 定向测试 | `--tests "*AuxBar*" --tests "*LayoutKeyOperationsTest" --tests "*KeyboardEditorWorkspaceTest" --tests "*KeyEditorFormTest"` 共 237 项测试，失败 0、错误 0、跳过 0 |
| AndroidTest 编译 | `:app:compileFxDebugAndroidTestKotlin` 与 `:app:assembleFxDebugAndroidTest` 通过 |
| 设备辅助栏回归 | 唯一 AVD `rime`（`emulator-5574`）运行 `AuxBarT9SettingsUiTest` 与 `LayoutEditorResultTest`，15 项通过，失败 0、错误 0、跳过 0。覆盖符号区整体选择、功能键独立选择、栏属性顺序、文本和颜色编辑、T9 切换、取消与结构页入口 |
| Debug 构建与 APK 门禁 | `pwsh -File D:/GitHub/fx2-rime/build-debug.ps1 -Abi x86_64` 通过，`verify-direct-rime-apk.py` 与 `audit-direct-rime-link.py` 通过。APK SHA-256 为 `74bd5085bad422eac3dc375086eefeb83bab36250596b3fa967ca403b523efab` |
| 设备安装 | 已用 `adb -s emulator-5574 install -r` 覆盖安装 `io.github.sandyyur.zhongzhougoose.debug`，保留模拟器数据；设备 base.apk 摘要与本地包一致 |
| 文档门禁 | 运行站点构建、链接、历史、目录与搜索检查，并运行 `git diff --check` |

代码已在本地分支提交，未推送、未创建 PR、未发布。Debug 包已安装到 rime 模拟器供用户查看，用户视觉验收仍待完成。
