# 2026-12-04 点九主题审阅与跟进更新

> **后续复核（2026-12-08）：** PR #71 已再次变基，并继续接入双模皮肤、批量管理、资源绑定与字体入口修复。现行基线、提交映射、重新验证结果及兼容边界见[12 月 8 日记录](./2026-12-08-theme-bundles)。下文保留上一轮的来源与验证事实。

本轮记录 PR #71 的点九图键帽、工具栏审阅修复及后续 6 项独立按键/图标/空格配色、悬浮候选窗点九外框与主题预览更新，配套用户说明与维护实现说明随文档 PR #72 更新。代码事实源为 [PR #71](https://github.com/SandyYuR/Zhongzhou-Goose/pull/71) 作者分支 `viui798/fcitx5-android:feat/ninepatch-theme-key-preview`。2026-12-06 已将代码分支变基到 `Zhongzhou-Goose@5914302f3a32929cf5ebd91bf52a80a09d05d965`，当前代码终点为 [`64ca1e83278a22af57dba18ff02ca8c8ee67aec5`](https://github.com/viui798/fcitx5-android/commit/64ca1e83278a22af57dba18ff02ca8c8ee67aec5)；文档 PR #72 基线为 `docs@727a30cae198df4e53e567fe02dc89f2190f2f98`。两条 PR 仍是独立分支；本记录不代表它们已合并或发布。逐提交、文件和文档映射见[提交映射](./commit-map-2026-12-04.json)。

## 审阅修复与新增功能

- 点九键帽里的上下滑副标签现在按图像内容区布局。源 `.9.png` 的内容标记和编译图 `npTc` 中的边距按拉伸段映射到键帽实际尺寸。没有内容标记时，以键面中心边缘的透明度估算安全区。文字键和图标键共用此边界，窄空间仍使用现有副标签缩放。触摸区域与滑动方向沿用键盘布局定义。
- 点九图主题也覆盖粘滞键时，副标签布局会随着主题表面边距清除和恢复而同步更新，避免复用过期图像边界。
- 工具按钮使用 `TOOL` 与 `TOOL_PRESSED` 图片时，文字样式的悬浮键盘、单手键盘按钮继续叠加强调色激活底；图标按钮仍更新图标颜色。
- 新增 6 项可选独立配色字段（`keyAltTextColor`、`keyIconColor`、`altKeyIconColor`、`accentKeyIconColor`、`spaceKeyTextColor`、`spaceKeyIconColor`）及缺省 `resolved*` 回退，贯通 `Theme`、`LayoutKeyColorResolver`、`CustomThemeActivity`、`KeyFaceIconLayer` 与 `KeyView`；普通贴图键遇到旧布局 `theme:altKeyTextColor` 时改用 `resolvedKeyAltTextColor`，避免浅底字母键与深底功能键主题撞色。
- `ThemeSurfaceImage.keyLabelPadding` 支持 `useVisibleEdges = true` 测量可见边缘投影留白；`CandidateSurfaceDrawable` 新增 `floatingWindowNinePatch()`（按 `PREEDIT` → `CANDIDATE` → `TOOL` → `FUNCTION` 选取）与 `applyFloatingCandidateWindowStyle()`，接入 `CandidatesView` 悬浮候选窗、`ThemeFragment` 顶部预览与 `CustomThemeActivity` 编辑预览；`PreeditUi` 文字与光标改用 `theme.candidateTextColor`。
- 同步将 `ThemeImportSafetyTest` 导入条目上限阈值更新为 `513`（匹配 `ThemeFilesManager.MAX_IMPORT_ENTRIES = 512`），修复 PR #71 先前的 CI 失败。
- 用户侧说明位于[主题编辑器](../../features/theme/theme-editor)，边界和回归入口位于[界面设计与共用组件](../implementation/design-system)。

## 本轮验证

| 检查 | 实际结果 |
| --- | --- |
| 变基与提交通行 | 代码分支已变基至 `5914302f`，并在最新终点 `64ca1e83` 包含逐键贴图、矮键帽保留方向副字、单测阈值修正及本次新增功能，共计 8 笔代码提交。文档分支基于 `727a30ca` 同步更新。 |
| 本机全量 JVM 回归 | 本机（macOS 指定 `java.io.tmpdir=/private/tmp`）在终点同树运行 `./gradlew :app:testFxDebugUnitTest`：`424` 个测试类共 `3503` 项用例全部通过（`failures=0`、`errors=0`、`skipped=0`）；包含 `ThemeImportSafetyTest`、`ThemeSerializationTest` 与 `NinePatchThemeTest` 的最新覆盖用例。 |
| 本机资源与 Debug 构建 | `./gradlew :app:verifyAssistantAssets`（14 布局文件、25 Rime 助手文件）、`./gradlew :app:assembleFxDebug -PbuildABI=arm64-v8a` 及 `git diff --check` 均在终点同树通过。 |
| 历史 PR CI 与设备验证说明 | 早期提交 `fc01c648` / `765e1ba5` 的旧远端 CI 与历史测试记录已归档；新终点 `64ca1e83` 已推送 PR #71，远端 PR CI 状态以 GitHub Actions 运行结果为准。本轮新增 6 项独立色与悬浮窗点九外框已完成 JVM/Robolectric 渲染与属性回归，尚未在中州鹅真机/模拟器安装目视验收。 |

## 文档对应

- 点九主题导入、贴图键帽副标签、工具栏激活外观、6 项独立配色与悬浮候选预览：[主题编辑器](../../features/theme/theme-editor#点九图主题)。
- 点九图内容区投影、可见边缘测量、悬浮窗点九样式、`PreeditUi` 配色、独立配色解析与回归入口：[界面设计与共用组件](../implementation/design-system#键帽与按压高亮)。
- 八笔代码提交的完整 SHA 与文件、文档路径：[提交映射](./commit-map-2026-12-04.json)。
