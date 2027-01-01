# 2026-12-31 辅助候选栏高度与圆角

> 后续复核见 [2027-01-01 外置 EVO 与辅助候选回归](./2027-01-01-external-evo-panel)。本页保留拆分前的提交和验证范围。

代码分支以 `5ef68472b1b89468a94c3d4996ce472b5a143065` 为本轮功能基线，沿 `ccaea144b889399a81becba6b014b5fc75f300ef` 增加修复提交 `f1c999cb7c614a619648835217a25df078a64213`。文档分支在 `d81479205c2d017afd6015ca7062a82dffb07b86` 上追加本页及配套说明。[逐提交对照](./commit-map-2026-12-31-auxiliary-panel-geometry.json) · [PR #148](https://github.com/SandyYuR/Zhongzhou-Goose/pull/148) · [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions)

## 改动

- `AuxiliaryStrip` 移除固定的最小高度，箭头、滚动容器、候选行和候选项接受预编辑容器提供的高度。
- `PreeditUi` 先测量编码区。编码文字存在时，辅助候选栏使用编码区高度的精确测量规格，辅助栏出现或清除不会改变编码区胶囊高度。没有编码文字而只有只读提示时，提示保持自然高度。
- 辅助栏绘制时复用预编辑背景的连续圆角路径，编码一侧保持直边，外侧跟随右侧圆角，并兼容尾部紧凑、RTL 与主题半径。

## 回归与验证

- `PreeditLayoutTest.auxiliaryChoicesFollowEncodingHeightAndTrailingCorners` 检查各层高度、候选主体像素、外侧圆角裁剪、编码侧接缝和清除辅助项后的高度恢复。
- 本机定向门禁已通过，包含候选分发、候选渲染状态、预编辑 AndroidTest、x86_64 Debug APK 构建和 AndroidTest Kotlin 编译。Gradle 报告为 0 失败、0 错误、0 跳过。
- 远端 PR CI 将在推送的 `f1c999cb7c614a619648835217a25df078a64213` 上执行，设备结果以该运行的 JUnit 产物为准。
- 远端 [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/52792529517) 在提交 `f1c999cb7c614a619648835217a25df078a64213` 上成功完成。自动执行的 13 个任务全部成功，API 34、35、36、37 的 Material 页面和导航任务、Direct Rime 原型、引擎 smoke、完整前端、Debug APK 与 JVM 均通过，手动 ARM64 任务按条件跳过。
- 配套 [Docs CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/52794168319) 已成功完成，文档站链接、历史、目录、搜索、证据索引和覆盖检查均通过。

## 影响范围

辅助候选仍由 EVO 引擎的面板修订和触摸目标校验控制。只读提示没有编码文字时仍可独立显示，主候选、音节栏、浮动候选窗和工具栏候选栏的原有交互不改变。
