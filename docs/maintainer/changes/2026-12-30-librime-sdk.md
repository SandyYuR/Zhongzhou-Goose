# 2026-12-30 librime 1.19.1 与 Android SDK 发布

`android-sdk-20261230-1` 对应中州鹅定制提交 `3438522472fe6d47c62ad37f411ba476cece1bf0`。正式发布的 `rime-android-sdk.zip` 共 22,729,813 字节，SHA-256 为 `b85c90fd88ff0429fcb54b6ba8fadfe03a1fc226bf991518bd8f0c2f3186e0c3`。[正式 SDK](https://github.com/SandyYuR/librime/releases/tag/android-sdk-20261230-1) · [标签构建](https://github.com/SandyYuR/librime/actions/runs/52720512648)

## 源码与清单

从 12 月 24 日的 `538880cc58e5f88c3d1fac96c5531c5f322ab59a` 升级到本版，官方基线从 `d7292702` 前移到 librime 1.19.1 的 `5365634b5c127be7eff693669de5c6973df2e575`。`git range-diff` 确认九条下游补丁逐项等价。本版修复按键处理期间切换方案导致的组件失效，让切换器处理合成按键，并将用户词典合并计数初始化为零。[官方提交](https://github.com/rime/librime/commit/5365634b5c127be7eff693669de5c6973df2e575) · [定制源码](https://github.com/SandyYuR/librime/tree/3438522472fe6d47c62ad37f411ba476cece1bf0)

标签注释记录了上述 Git 基线。打包器从 `downstream/manifest.json` 读取的 `upstream_commit` 仍是 `7dc0efbcd7b920affda3f922822dd46cdbdc6b03`。输入法锁沿用发布清单中的这个值，供 Gradle 校验。追溯本版实际包含的上游改动时，按 `5365634b` 核对。[来源清单](https://github.com/SandyYuR/librime/blob/3438522472fe6d47c62ad37f411ba476cece1bf0/downstream/manifest.json)

## 发布验证

Android SDK 标签工作流的主机回归、四种 ABI 编译与最终链接、打包和发布均通过。独立的源码 CI 中，macOS 任务取消。引擎 Android 构建脚本的 22 项本地单元测试通过。

本地经 GitHub 代理下载正式 ZIP，用 GitHub 发布资产摘要和 `SHA256SUMS` 核对包摘要。包内 `sdk-manifest.json` 与单独发布的清单摘要一致，清单列出的 881 个文件逐一通过 SHA-256 校验。

用标签对应的 `downstream/android/package.py` 复核归档架构、公共接口、工具链、依赖锁和 OpenCC 数据。`armeabi-v7a`、`arm64-v8a`、`x86` 和 `x86_64` 的来源清单均记载 librime 1.19.1，源码树均为 `0b92effbbad9ad49cfbf549a81e18bec797dcba1`，与标签所指提交的 Git 树一致。

## 输入法接入与验证

中州鹅默认分支提交 `2997f4790ee466f65698fcdba103b49757e65dfb` 将 `native/rime-sdk.lock.json` 从 `android-sdk-20261224-1` 更新至 `android-sdk-20261230-1`。该提交更新了标签、ZIP 摘要和 `librime_commit`，应用提取 `arm64-v8a` 和 `x86_64`。[应用提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2997f4790ee466f65698fcdba103b49757e65dfb) · [版本锁](https://github.com/SandyYuR/Zhongzhou-Goose/blob/2997f4790ee466f65698fcdba103b49757e65dfb/native/rime-sdk.lock.json) · [提交映射](./commit-map-2026-12-30-librime-sdk.json)

本地构建与测试基于父提交 `1a1bea39f9378dbe5f19143d3851dea497a100f6` 和本次版本锁，代码树对应 `34b7ad3f94eaa9f150397b01d16200e30d2ae651`。文档基线为 `fbf4c30de78e77ac66facd7cc4ec663fbecf0700`。

- `RimeSdkArchiveTest` 实际执行 11 项，失败、错误和跳过均为零。原生契约测试 `engine-contract`、`input-statistics-contract` 和 `stroke-filter-contract` 全部通过。
- 共享工作区首次运行 4,843 项应用 JVM 测试时，2 项 OpenCode 响应处理测试失败，分别涉及工具调用后复用文本和收到工具事件时拒绝响应。独立检出 `1a1bea39f` 并仅应用新版锁后，全量复验的 568 份 JUnit 报告共 4,843 项，失败、错误和跳过均为零。上述两项与 `BundledRimeSdkMetadataTest` 的 14 项均通过。
- 主工作区与独立检出目录各自通过 `prepareRimeSdk` 提取 465 个文件，逐项摘要与正式包一致。两种 ABI 的 Debug APK 均通过原生库白名单、16 KiB 对齐与链接审计。两包内置的 `assets/bundled/rime-sdk-manifest.json` 均与提取的清单逐字节一致，SHA-256 为 `71240f457eb2efe3b0c0df2117f46271e9ab5f9928e6749f801d1d10020abc04`。
- `direct-rime` 诊断模块的 16 项 JVM 测试全部通过，Debug 和 AndroidTest 包构建成功。本地模拟器离线，本轮未在设备上运行 `PluginSdkSmokeTest` 或输入回归。

| 应用 Debug APK | SHA-256 |
| --- | --- |
| `arm64-v8a` | `e4e723935584f0c9f340cbafd9f5bd64650ed1fd0e840c3fe6234799d76ebef1` |
| `x86_64` | `fec6ee6306f989adfa5e8be8f956108f0eb76919753a677def285ff0d8ae800d` |
