# 2027-01-02 内置 EVO 与按应用输入、方案导入

代码 #148 在 `59516618f` 上重放内置 EVO，得到 `0e0e7d206`。文档 #149 基于已发布的 `b5a705d28`，包括按应用输入、方案管理和辅助方式联动两笔更新。完整提交号、代码树和 42 个变更路径见映射。[代码提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0e0e7d2068c79305a7ad4638dfdf2588b9f5f048) · [文档基线](https://github.com/SandyYuR/Zhongzhou-Goose/commit/b5a705d28de03f16c0e3d15ab1a13a3a8ed1e69f) · [提交映射](./commit-map-2027-01-02-builtin-evo-mobile-sync.json)

## 变基复核

- 按应用指定初始值和按包名开启编辑器上下文沿用默认分支的实现。内置 EVO 与外置变体均可应用初始值。读取编辑器上下文还要求按应用启用、当前引擎提供完整接口且输入框允许读取。[按应用设置](./2027-01-02-mobile-input-editor)
- 测试导入缺词典的方案时，`translator/dictionary` 和 `build` 下的 `$missing_probe_dictionary` 同时指向缺失的词典。这样可以检验 EVO 实际编译失败后是否清除本次新增的文件、保留原方案的输入能力并允许再次预览。正常导入测试继续复用已有词典。[补充导入](../../manual/DIRECT_RIME_USER_GUIDE_zh-CN.md#从方案-zip-导入)
- 内置与外置 EVO 均使用专用知识库。方案卡片按引擎回读更新辅助方式和相关选项。外置 EVO 的固定测试库继续验证关闭、直接辅助、间接辅助之间的切换。[联动与助手来源](./2027-01-02-evo-auxiliary-settings)

## 本轮源码与核验

本轮 PR CI 解析到的 EVO 核心与随包 Skill 的来源相同。构建时仍由各自的来源清单记录版本。Android 依赖归档使用 `android-sdk-20270101-1`。[构建与复建](../engine-update#内置-evo-与发布来源)

| 组件 | 本轮源码 |
| --- | --- |
| EVO 核心 | [`a3c648249e71d29595b06c21307db2b45783b10f`](https://github.com/amzxyz/librime-evo/commit/a3c648249e71d29595b06c21307db2b45783b10f) |
| EVO Lua | [`a763b84e73c853c65a83ba4ab715cc2dfc7f1b3c`](https://github.com/amzxyz/librime-evo-lua/commit/a763b84e73c853c65a83ba4ab715cc2dfc7f1b3c) |
| EVO Octagram | [`92ecea510ddf80db8aa12ccf667edaef7e10ffe3`](https://github.com/amzxyz/librime-evo-octagram/commit/92ecea510ddf80db8aa12ccf667edaef7e10ffe3) |

本机重新运行 29 项构建逻辑测试，全部通过。仓库工具 38 项、输入性能工具 226 项、容器入口 14 项、笔画工具 15 项均通过。随包 EVO Skill 的 26 份原件与本地副本及本轮登记的上游文件逐字节一致。

分别核对两种 ABI 的构建输入和链接探针结果，并按各自的 SDK 清单验证 120 个文件的摘要。两份源码清单逐字节一致，SHA-256 为 `13614ead1367c4936856b6ff94019540e360f1ef96243fa8f2a35efedee7958b`。两套 SDK 均在 Windows 上通过导入与离线复用校验。

使用本轮 ARM64 SDK 离线构建 Debug APK 并编译 AndroidTest。原生契约 3 项和应用定向 JVM 测试 108 项全部通过。APK 的 SHA-256 为 `50360d1d22eb42949ad1a0e2d5fa5e5b5641ca118b4643cea0efeed2f9a3bccd`。APK 来源清单、原生库白名单、16 KiB 对齐和链接审计通过，包内 EVO 助手的 29 个文件与工作树逐字节一致。

PR CI 的 13 个执行任务全部通过，另有 5 个按条件跳过。应用 JVM 5,141 项、构建逻辑 29 项、诊断模块 JVM 16 项、原生契约 3 项均通过。逐份读取设备 JUnit 报告，按系统 API、测试类和方法去重，共 176 项通过，失败、错误、跳过均为零。输入连接测试同时出现在诊断归档和最终输出中，计一次。[代码检查与设备报告](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53290954272)

| 设备范围 | 通过项数 | 核对内容 |
| --- | ---: | --- |
| API 35 引擎冒烟 | 12 | 引擎与输入连接 |
| API 35 完整前端及外置 EVO | 116 | 115 项前端测试涵盖按应用初始值、单手触摸、方案补充导入、缺词典回滚、内置 EVO 方案卡片和辅助候选。另 1 项外置 EVO 测试核对辅助方式联动、辅助候选上屏与编码筛选。 |
| API 37 设置页 | 16 | 设置页显示和交互 |
| API 34 至 37 导航 | 32 | 每个版本 8 项，包含返回手势的取消与完成 |
