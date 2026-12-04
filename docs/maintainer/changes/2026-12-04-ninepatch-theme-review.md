# 2026-12-04 点九主题审阅修复

本轮补充 PR #71 的点九图键帽和工具栏审阅修复说明，配套用户说明与维护实现说明随文档 PR #72 更新。代码事实源为 [PR #71](https://github.com/SandyYuR/Zhongzhou-Goose/pull/71) 作者分支 `viui798/fcitx5-android:feat/ninepatch-theme-key-preview`，基线为 `7862636cae067b231f6854a8638e60c91a8f6d57`，本轮代码终点为 [`765e1ba5bd4a11b89e1e03d32c1f3a3907367227`](https://github.com/viui798/fcitx5-android/commit/765e1ba5bd4a11b89e1e03d32c1f3a3907367227)。文档基线为 `docs@cbcde91157f9e8e79b5d53a7f6e9f1a9f475a36e`。代码 PR 与文档 PR 当时均未合并；这份记录只说明相应 PR 分支，不代表已进入默认分支或发布。逐提交、文件和文档映射见[提交映射](./commit-map-2026-12-04.json)。

## 审阅修复

- 点九键帽里的上下滑副标签现在按图像内容区布局。源 `.9.png` 的内容标记和编译图 `npTc` 中的边距按拉伸段映射到键帽实际尺寸。没有内容标记时，以键面中心边缘的透明度估算安全区。文字键和图标键共用此边界，窄空间仍使用现有副标签缩放。触摸区域与滑动方向沿用键盘布局定义。
- 点九图主题也覆盖粘滞键时，副标签布局会随着主题表面边距清除和恢复而同步更新，避免复用过期图像边界。
- 复审发现工具按钮存在另一处状态问题。使用 `TOOL` 与 `TOOL_PRESSED` 图片时，主题绘制路径会提前返回，文字样式的悬浮键盘、单手键盘按钮因此看不出激活状态。修复后，现有强调色底叠在普通和按压表面上；图标按钮仍更新图标颜色。
- 用户侧说明位于[主题编辑器](../../features/theme/theme-editor)，边界和回归入口位于[界面设计与共用组件](../implementation/design-system)。

## 本轮验证

| 检查 | 实际结果 |
| --- | --- |
| 相关 JVM 回归 | 19 份报告、135 项测试，失败、错误、跳过均为 0；包含 `NinePatchThemeTest` 源图、编译图、透明边缘、大图缩放、主题切换、粘滞键恢复与工具按钮激活态用例。 |
| 本机 Debug 与 APK 门禁 | `arm64-v8a` Debug 构建、APK 白名单校验与 native 链接审计通过，均对应代码终点 `765e1ba5`。 |
| PR CI | [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47354962673) 的 JVM 与 Debug 任务通过；[Direct Rime CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47354962637) 的原生原型、前端触摸与引擎、Android 冒烟通过。其完整前端 ARM64 APK 任务被跳过。 |
| 外观验收 | Robolectric native graphics 回归测量了副标签相对键面图像边缘的位置。运行环境没有 KVM 加速且无连接设备，未对截图中的原主题做模拟器或真机目视验收。 |

## 文档对应

- 点九主题导入、贴图键帽副标签与工具栏激活外观：[主题编辑器](../../features/theme/theme-editor#点九图主题)。
- 点九图内容区投影、文字和图标键共同边界、主题工具按钮按压状态：[界面设计与共用组件](../implementation/design-system#键帽与按压高亮)。
- 两笔代码提交的完整 SHA 与文件、文档路径：[提交映射](./commit-map-2026-12-04.json)。
