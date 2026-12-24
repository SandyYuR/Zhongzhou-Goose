# 设置重排、关于页与 EVO 助手 skill · 2026-12-22

本轮在 PR #95 完成设置首页分组重排、关于页视觉优化、EVO 专用方案 skill 集成，并修复大型辅助码数据阻断助手加载的问题。代码以默认分支 `3f613198af3d6a969596c76b581c3485dcdb8c1f` 为基线，最终代码头为 `364533cafca71935d59fddf90d7e041b44c45728`；文档基线为 `a1ae8ea3efcfce7a5d4d8d68a1669ab1fb51f7cf`。

## 设置首页重排

- 中州韵引擎内部按「输入方案 → 词库管理 → 用户词管理 → 方案、资源与部署 → 中州韵引擎变体」的工作流排列。
- 「方案、资源与部署」直接分组显示两个子菜单中的项目。万象更新与自定义更新，以及用户数据目录、目录管理、方案导入、Rime AI 助手、重新部署、同步和干净部署均在同一个页面，不再经过两个中间入口。
- 输入、键盘、外观、工具归入「输入与功能」区；低频备份、高级设置和关于归入「数据与系统」区。
- 「键盘布局与操作」直接显示键盘布局管理、修改键盘定义、数字键盘布局、长按弹出菜单和在线编辑器，并保留「键盘布局自定义」分组标题。
- 「输入、预编辑与候选」的预编辑和会话开关移至页首。
- 旧名称保留为搜索别名，导航顺序与面包屑同步更新。

## 关于页优化

- 顶部应用介绍、版本更新和输入引擎合并为应用区；指南、FAQ、源码、隐私政策、许可证和致谢归入来源区。
- 更新、指南、FAQ、源码、隐私、许可证等条目补齐对应图标，方便快速扫描。
- JVM 导航测试直接核对应用、版本、来源三个 `PreferenceCategory`；Material 设备测试在浅色和深色模式下检查品牌图标，并新增「方案、资源与部署」「键盘布局与操作」两张展开页截图。六张明暗截图已实际检查，分组卡片、图标、标题和文字均完整显示。

## EVO 助手 skill

- 随包引入 `amzxyz/librime-evo@b73b55774d7fb79d3cdf8cfbd28fe093e51a7b2e` 的 `.agents/skills/rime-evo`：23 个上游文件及 BSD-3-Clause 许可，索引保留 22 份知识资源，覆盖方案与词典、引擎组件、拼写运算、词条与组句、UserDB、EVO Lua、部署接入、配方安装、Windows 前端和 EVO 演进。
- Rime AI 助手在内置 EVO 引擎下加载 EVO 专用知识，任何外部引擎变体继续使用通用 Rime 知识。`rime` 与 `rime-evo` 使用分开的历史和待应用记录。
- 引擎种类通过 `StateFlow` 发布；助手观察到内置／外部身份变化后会重新加载工作区并失效旧提案，避免沿用错误知识或 YAML 以外的差异渲染。
- `verifyAssistantAssets` 对 layout、rime、rime-evo 三套 manifest 做精确文件集合、路径和 SHA-256 校验；EVO `SKILL.md`、许可与 knowledge 白名单均有独立测试。
- 万象 EVO 的 `aux_code.yaml` 是 TSV 辅助码数据表，本机样本为 1,309,570 字节，现从助手工作区排除；其余根目录配置合计 423,879 字节。此前该文件被当作普通 YAML，触发 256 KiB 单文件上限并使整个方案快照无法创建；回归同时确认其他超大普通 YAML 仍被拒绝。

## 提交

| 提交 | 内容 |
| --- | --- |
| [bc1a328c4](https://github.com/SandyYuR/Zhongzhou-Goose/commit/bc1a328c433f236b8216a02acc52dbcb710a7c81) | 设置首页分组与子项目按使用流程重排，导航、搜索和测试同步。 |
| [d0e47c931](https://github.com/SandyYuR/Zhongzhou-Goose/commit/d0e47c931c1b6ab9de2a9c74a3aeb4bec670b19b) | 关于页按应用、版本、来源三层整理并补齐图标。 |
| [0db3747ed](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0db3747ed2a068e65a673666aca13ca7111bd422) | 内置 EVO 引擎使用 EVO 专用方案 skill，外部引擎继续使用通用 Rime 知识。 |
| [799ab1981](https://github.com/SandyYuR/Zhongzhou-Goose/commit/799ab19811e61e4140341fa96e73d4c8c94db979) | 把方案更新、Rime 数据与部署合并为一个首页入口，并补齐关于页明暗主题截图断言。 |
| [539190b7b](https://github.com/SandyYuR/Zhongzhou-Goose/commit/539190b7b2b80affd43300dbc3b447665f821ed7) | 固定 EVO skill 来源与许可，发布引擎身份流，切换时重载工作区，并把两套知识历史分开。 |
| [3432ad30b](https://github.com/SandyYuR/Zhongzhou-Goose/commit/3432ad30bb7216d4c208fb0eb1cee86c23f69554) | 把生成式 `aux_code.yaml` 排除出助手配置范围，修复真实万象 EVO 方案无法打开助手的问题。 |
| [526e4b1be](https://github.com/SandyYuR/Zhongzhou-Goose/commit/526e4b1be66e7c43d572903f8c7337f38e7917e4) | 在偏好树中核对关于页分组，并保留明暗主题设备截图。 |
| [ebde09879](https://github.com/SandyYuR/Zhongzhou-Goose/commit/ebde0987990e4ed0fd6e8812a7c9e6348afac7ea) | CI 强制收集关于页浅色和深色截图，缺少证据时失败。 |
| [f921eb658](https://github.com/SandyYuR/Zhongzhou-Goose/commit/f921eb658d781c8fe75661b89c913f837556624b) | 合并页和键盘布局工具展开一级，直接显示各子项并保留旧路由兼容。 |
| [a28827a4d](https://github.com/SandyYuR/Zhongzhou-Goose/commit/a28827a4d94e6e4e25eb6e5b32a877ba03f9c095) | 在浅色和深色设备主题下验证两个展开页，并保存无遮挡截图。 |
| [364533caf](https://github.com/SandyYuR/Zhongzhou-Goose/commit/364533cafca71935d59fddf90d7e041b44c45728) | 补回用户数据目录行的标题并加入回归断言。 |

## 验证

| 范围 | 结果 |
| --- | --- |
| 设置与助手定向 JVM | 38 项通过，零失败、零错误、零跳过。覆盖两个合并页、键盘布局工具、`aux_code.yaml` 排除和旧路由兼容。 |
| 本机全量 JVM | 519 份报告、4,313 项通过，零失败、零错误、零跳过。 |
| 远端 JVM | 523 份报告、4,342 项通过，零失败、零错误、零跳过。 |
| EVO 资产验证 | layout 14、通用 Rime 25、EVO 24 个文件；三套 manifest 的集合、路径和 SHA-256 全部一致。 |
| 构建与链接 | Debug APK、AndroidTest Kotlin 编译、APK 原生库白名单和链接审计通过；x86_64 页面大小 16384。 |
| Android 设备 | Material 页面 16 项、四档返回导航 32 项、完整前端 99 项、引擎 smoke 13 项，共 160 项通过。 |
| 最终 CI | [PR CI 50952431014](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50952431014) 的成功任务全部通过；仅条件不满足的手动／源码任务跳过。 |
| 文档站 | VitePress 构建、8 项门禁测试、411 页与 53,870 条链接、6,085 条资源链接、历史、目录、搜索、证据和源码覆盖全部通过。 |

用户说明见[中州韵引擎设置](../../features/rime-enhancements)、[用户词管理](../../features/rime-user-dictionaries)、[WebDAV 用户词库同步](../../features/webdav-sync)和[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN)。行为边界同步到[正确性约束](../../maintainer/implementation/correctness-contracts)。
