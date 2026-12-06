# 2026-12-06 共键字母图标与统一缩放

本轮核对代码提交 `1eb7da625aa2595b5104e2bf4ceed39c11a52f4e`，其父提交 `474d482bf535a0f1b8797e021fa4dc6bca931d60` 已更新 Sandy 布局和水彩主题。文档基线为 `727a30cae198df4e53e567fe02dc89f2190f2f98`。 [代码 PR #73](https://github.com/SandyYuR/Zhongzhou-Goose/pull/73) · [代码提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/1eb7da625aa2595b5104e2bf4ceed39c11a52f4e) · [提交映射](./commit-map-2026-12-06.json)

## 显示规则

- `WE` 和 `W E` 都可显示两枚字母图标。九键按实际点击的数字匹配标准字母组，例如 `ABC`、`PQRS` 和 `WXYZ`。
- 三、四字母组压紧透明留白后仍放不下时，主键区的字母图标采用同一尺寸。键宽充足时恢复常规尺寸，缺图时显示完整键面文字。

[图标主题](../../features/theme/icon-themes#字母键图标) · [键盘形态与渲染约束](../implementation/correctness-contracts#键盘形态与渲染)

## 验证范围

- 8 个 JVM 测试类的 82 个用例通过，覆盖标签与点击键值的匹配、浅色图标像素、缺图回退、边缘键帽内缩、跨行缩放和恢复。失败、错误和跳过均为 0。
- `x86_64` Debug 应用与 AndroidTest APK 构建成功。应用通过 APK 内容检查和原生链接审计，SHA-256 为 `0bf7786ebe393d49759f2d79e68d720868fc6f6cd0eb4a74ddde99657a3ac3d0`。构建元数据记录了提交署名调整前的本地提交 `df226a0`，两个提交的源码树均为 `9aab28eb1adb06573cc1b13335e0a1cb007d65ec`。
- 在 800×1920 的 Android 10 模拟器上，`ThemeLabelsDeviceTest#bundledKeyFaceIconsInTheRealIme` 通过。实际输入法窗口核对了大同无空格双字母、Sandy 九键统一缩放、数字行和数字盘的键面像素。
