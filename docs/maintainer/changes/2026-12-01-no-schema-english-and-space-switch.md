# 空方案字面输入与空格语言切换 · 2026-12-01

本轮将 [PR #64](https://github.com/SandyYuR/Zhongzhou-Goose/pull/64) 的两项改动以 **Rebase and merge** 合入默认分支：空方案工作区可向普通文本框录入字面字符，空格长按增加可选的语言切换入口。用法分别见[中州韵引擎设置](/features/rime-enhancements#尚未导入方案时的字面输入)和[空格键](/features/keys/space-key)。

## 固定来源与线性合入

| 对象 | 固定来源 |
| --- | --- |
| 原 PR 基线 | `ab38ae67cca1032ac566ec4ed107840bac19d884` |
| 原 PR 两条提交 | `702764c564798ac8e2c791c608c715e2736ac6ef`、`f988adb28a7591d50b5d0a1f2057a553992ea7b4` |
| 合入前默认分支 | `b9d4763f105e3157773daa6bbe3233409a01614e` |
| 变基后的空格长按提交 | [`7b8c9d72b443f1db583b0fcbe045b7a0d33dfda1`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/7b8c9d72b443f1db583b0fcbe045b7a0d33dfda1) |
| 变基后的空方案直通提交 | [`0d56dac82df2bdf4ec9eb77d06db8e54720c7b1e`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0d56dac82df2bdf4ec9eb77d06db8e54720c7b1e) |
| 文档工作基线 | `docs@d234c1dbacc63c3894a7f22784d1c8c77dea2ab0` |

GitHub 于 2026-12-01 13:56:51（北京时间）完成变基合入。已核对单父链 `b9d4763f1 → 7b8c9d72b → 0d56dac82`，未创建合并提交；原补丁与变基补丁的 range-diff 均相等。原作者 @lihuichang 实现这两项功能并补测试；维护者 @SandyYuR 完成调用链审阅、独立边界探针、本机验证、变基合入和文档同步，没有额外修改这两项产品补丁。逐提交路径与文档映射见 [JSON](./commit-map-2026-12-01.json)，其中保留同日既有提交映射。

## 行为与文档

- **空方案字面输入**：引擎已启动、方案列表为空，且普通文本框仅因 `NoSession`（gate 2）没有 Rime 会话时，按键直送编辑器。此路径保留 ticket、绑定代次、有序事件队列和 DOWN/UP 配对；维护、过期绑定、部署失败等其他拒绝状态不会放行。有方案但会话不可用时同样不放行。
- **能力边界**：字母、数字及布局提供的字面符号可以提交，但不运行 Rime 组字、候选、标点或全半角转换。布局给出的半角逗号仍是半角；明确给出的全角符号可以按字面提交。缺方案提示继续保留，导入和部署方案后由正常 Rime 会话处理输入。
- **空格语言切换**：在「设置 → 键盘 → 按键行为 → 空格键长按行为」主动选择「语言切换」。默认仍为「无」，既有设置按枚举名称保存；此动作复用语言键的独立 Shift，效果遵循方案的 `ascii_composer` / `switch_key` 配置，不直接改写 `ascii_mode`，也不切换 Android 输入法。
- **现行说明**：同步[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN)、[常见问题](/troubleshooting/faq)、[输入契约](/maintainer/implementation/correctness-contracts)、[维护门禁](/maintainer/DIRECT_RIME_MAINTAINER_GUIDE_zh-CN#按改动选择验证门禁)与[功能覆盖表](./feature-coverage)。

## 验证结果与限制

下列本机测试固定于原 PR head `f988adb28a7591d50b5d0a1f2057a553992ea7b4`，使用当时的工具链；不作为后来工具链升级后或变基新 SHA 的重新验收。

| 对象 | 实际结果与覆盖 |
| --- | --- |
| 8 类目标 JVM 测试 | 76 项，失败 / 错误 / 跳过均为 0；覆盖绑定启动、按键门控、维护、发布状态、Unicode/X11 与空格长按入口。 |
| 无方案边界探针 | 3 项，失败 / 错误 / 跳过均为 0；只有 gate 2 放行、新绑定有方案后回到 native、旧 ticket 失效，以及 X11 keysym / Unicode 与 DOWN/UP 配对。 |
| 编辑器交付探针 | 4 项，失败 / 错误 / 跳过均为 0；真实 Kotlin 后端输出接真实服务消费函数与 Robolectric EditText InputConnection，核对全部 95 个可打印 ASCII、具名标点、ń/π/€/，/。/🙂、抬键不重复提交及缓存物理键事件交付。物理键一例仅核事件，不声称验证其最终文本。 |
| ARM64 Debug | 构建通过；APK SHA-256 为 `662327835ad80b9f09e8c105adf204b4f28b0fee868b9b6de862f8f9e0f93324`。 |
| APK 与 native 链接审计 | 同一 APK 的白名单、预期 3 个共享库、ARM64 16 KiB 对齐及链接来源审计通过。 |
| 原 PR 的远端检查 | 合入前核对 JVM、Debug、prototype、Full frontend touch and engine tests 与 android_smoke 成功；Full frontend ARM64 APK 为 skipped。此处记录原 PR 检查，不称变基后的提交另跑过同一检查。 |

三次 JVM 运行合计 **83 次测试执行**，不是同一目录内的一套 83 项报告。探针 JNI 使用现有 `NativeTestShadow`；没有运行真实 daemon 收集器、跨进程 IME 或本机设备。空格长按既有测试未创建 InputView，实际 Shift 派发由源码接线确认，不能代替设备模式切换验证。本轮没有安装 APK、操作 AVD，也没有补全新安装 → 英文输入 → 导入部署 → 中文输入的设备流程。

## 原始证据与清理

本轮独有的审阅报告、验证日志、两份探针和仍可取得的 JUnit XML 保存在[证据归档](../audit/2026-12-01-pr64-no-schema/validation-evidence.zip)，逐项摘要见[清单](../audit/2026-12-01-pr64-no-schema/manifest.json)。早先两轮 XML 已被后续 Gradle 运行替换，归档不伪造缺失报告；相应运行日志和当时实际读取的结果保留在验证记录中。

临时 worktree、本地变基检查分支与本轮临时文件的处理见[清理记录](../audit/2026-12-01-pr64-no-schema/cleanup.json)。作者 fork 分支、主代码和 docs 工作区、其他会话工作区、共享缓存与长期使用的 rime 手机均予以保留。本页、证据归档与相关现行文档以一个提交推送到 `docs` 分支。

[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
