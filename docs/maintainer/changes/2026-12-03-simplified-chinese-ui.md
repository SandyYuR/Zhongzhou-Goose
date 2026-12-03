# 2026-12-03 简体中文界面

> **后续更正（2026-12-03）** 默认分支的本轮提交重写为 `739213c0`。Commit CI 的内置 SDK 来源信息用例仍在比对英文文案，现已验证英文系统下的简体中文显示，并按资源核对正式版提交号、开发版基线及源码树和无效元数据的显示。下方的 APK 摘要对应初次验证的构建。 [重写后的代码](https://github.com/SandyYuR/Zhongzhou-Goose/commit/739213c0690cca74877a5538f432a2f4c73f538b) · [原 CI 记录](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47007223189)

代码基线为 `Zhongzhou-Goose@e93ee0fb76d76d4e4dc0a91e00b954f091cefa40`，文档基线为 `docs@6773a074e9330073a41fcd262a29d200e83c0ab3`。 [代码提交 257de12b](https://github.com/SandyYuR/Zhongzhou-Goose/commit/257de12b6f86b8291c74fbf95eba902060bdfb41) · [提交映射](./commit-map-2026-12-03.json)

## 语言来源

- 将原先带地区限定的简体文案移到默认 `res/values`，同时将 APK 应用语言配置收敛到 `zh-CN`。复查保留了 2037 个原有文本资源、资源类型、数组长度及此前简体中文文案的格式参数。
- 框架绑定或更新输入法窗口时可以重新应用系统配置。IME 在初始化窗口和配置变化时恢复简体中文及从左到右的布局方向，同时保留存储上下文和显示参数。仅切换系统语言时保留输入会话。
- 「中州韵引擎设置」使用资源中的标题和预编辑选项。设置页和导入页共用「导入中州韵方案 ZIP」文案，内置引擎显示为「内置中州韵」。方案名称、文件名以及配置中的键和值保留原文。 [中州韵引擎设置](/features/rime-enhancements)
- 无方案时键盘工具菜单显示「中州韵」，表情与符号目录和 JS 插件宿主统一使用 `zh-CN`。日志级别、布局编辑器、主题和输入统计中可见的英文标签也改用简体中文。 [正确性约束](/maintainer/implementation/correctness-contracts#设置与主题) · [JS 插件宿主](/maintainer/implementation/js-voice-plugins#设置界面)

## 实际验证

JVM 回归覆盖 API 23 和 35 的英文系统配置、输入法窗口初始化、阿拉伯语配置变化、中州韵设置、表情分类和内置 JS 脚本。键盘测试采用标准的 `PIN` 缩写，在 320 dp、1.6 倍字号下保留四个等宽的单行按钮。

`arm64-v8a` Debug 构建、APK 白名单与原生链接审计通过。APK 的两份语言配置均只登记 `zh-CN`。反查默认资源，确认中州韵引擎设置、导入页、内置引擎和键盘工具名称为简体中文。包内版本为 `257de12b`，SHA-256 为 `430d0d7f869c70e6bacf0e3e4fc79bab6944bc8f773fe172779787f7c928199b`。

环境未连接 Android 设备，也没有 KVM 加速。本轮验证覆盖 JVM 配置回归和 APK 资源，设备外观与系统语言切换待实测。
