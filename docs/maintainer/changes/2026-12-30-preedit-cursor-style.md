# 2026-12-30 编码区光标样式

本次功能对应代码提交 `f45ea714c0de11fe8fc1d91ad12fac1dd637029c`。验证基于代码 `2997f4790ee466f65698fcdba103b49757e65dfb` 和文档 `17c33fce2ded6b88f31894cb1e08021c8a8e3830` 上的本次改动。此前的分段着色与下划线来自[预编辑选区绘制](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0dabdbb703fdd3ead9f529b791f33c08fd7b659d)。

## 设置与显示

「输入、预编辑与候选」和完整引擎设置页共用 `preedit_cursor_style` 偏好。设置搜索支持「下划线」「下游标」和「隐藏光标」。键盘和浮动候选窗共用 `PreeditUi`，按插入点处理方案自带的 `‸`，笔画和辅助提示独立显示。[使用说明](/features/rime-enhancements#编码区光标样式) · [绘制契约](../implementation/correctness-contracts#候选目标、坐标与展示快照)

## 验证范围

- JVM 定向测试共 9 份报告、96 项通过，失败、错误、跳过均为零。覆盖预编辑显示和位置映射、笔画后缀、设置导航与搜索、主题、候选分发和渲染状态。Robolectric API 30 和 35 上逐项点选设置对话框，核对选中项、偏好存储、摘要和编辑器预编辑模式。
- 另用 Robolectric API 35 原生绘制检查明暗主题下的三种样式，覆盖编码中间、末尾和等宽字体换行。
- ARM64 Debug 构建、AndroidTest Kotlin 编译、APK 白名单与原生链接审计通过。Debug APK 的 SHA-256 为 `bedb914e6262b9159470d3808eb5a15266bd40d3425339968a3bdbbf22603c70`。
- 设备安装待授权。设置页、导航、前端设备测试和实际输入验收待执行。
