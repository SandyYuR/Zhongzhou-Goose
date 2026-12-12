# 插件服务、文字处理模式与运行预算

本轮在代码分支 `Zhongzhou-Goose` 的 `015f4e413f21e2abecc23821b978731a0e0f972f` 和文档分支 `fix/docs-theme-library-preview-caramel` 的 `992c6862365f9f9ddbfd8701aa7b2ded6089fb48` 基线上修改本地工作树；两边均已有未提交内容，以上 SHA 不包含本轮实现。本文记录源码契约、本轮验证及覆盖限制，不表示已提交或发布。

> 后续提交补录（2026-12-12）：运行预算、密钥帧、服务契约、输入模式和内置助手已分为五笔代码提交，范围为 `faecf02309f9d82ef4f4f230dc38515c0bf6907c` → `c01188c6d1c771a90edf4cbf31e6c47ef340a4f5`，并线性整合远端字母宏及皮肤库改动。此前“未提交”和首次 497 项测试、旧 APK 记录保留原始事实；提交后的复核另见文末及[对照数据](./commit-map-2026-12-12-foxy-services-input-modes.json)。
>
> 最终整合提交 `c01188c6d1c771a90edf4cbf31e6c47ef340a4f5` 已实际执行 78 份 JVM 报告、630 项测试，失败、错误、跳过均为 0；ARM64 Debug 及同一 APK 的白名单、链接审计通过。新 APK 为 `io.github.sandyyur.zhongzhougoose-nightly-0.1.3-929-gb65bdfcda-20261208-014956-49-gc01188c6d-fx-arm64-v8a-debug.apk`，26,713,634 字节，SHA-256 为 `659382171f7ad5e294a1637063d0e21251f751ab71b58ec06c7a041cb5755dc1`。Node 29／29 的脚本源码摘要在最终版本保持一致；未运行设备及真实在线服务。
>
> CI 更正（2026-12-12）：上段 630 项测试和 APK 反映当时的本机工作树；不能据此认定 `c01188c6d1c771a90edf4cbf31e6c47ef340a4f5` 的完整检出通过。该提交的助手脚本已是 `1.25.0-fx`，清单和两处版本断言仍为 `1.24.0-fx`；本机同长度修改保留了旧时间戳，Git 的 stat 检查漏检，导致[原 CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48891803503) 的 3,942 项测试中有两项版本比较失败。
>
> [修复提交 `fd9393a5dbe4ca880bfd4b2c8c0066b4138f52fd`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/fd9393a5dbe4ca880bfd4b2c8c0066b4138f52fd) 补齐清单及两项契约的版本同步，并将万象目录测试资源先规范为 LF，再生成原有 LF／CRLF 两种样本，避免 Windows 检出生成 `CR CR LF`。所有原断言保留；修复树为 `b9fb936c5b4dd4881a85a81a28fd0142da85be8d`，提交对象与受测文件的正文逐一核对。
>
> 修复后本机运行完整 `:app:testFxDebugUnitTest`，实际产生 472 份报告、3,942 项测试，失败、错误、跳过均为 0，并通过严格 JUnit 汇总门禁。助手导入契约 5 项、内置提供方 7 项、万象目录及安装保护 12 项均通过；未操作设备或真实在线服务。此处是完整本机结果，远端 CI 以对应提交的 Actions 记录为准。

## 修订内容

- App 可声明 `services.invoke` 并调用已发现服务；首次使用具体提供方、服务 ID／版本时另行确认。授权绑定调用方 App、提供方及双方源码，服务网络使用提供方自己的设置、密钥与精确主机批准，不继承调用方的 Cookie 或凭据。
- 服务声明 `input`、`output` 有界对象 schema，校验顶层字段类型、必填项、未声明字段和字符串 `maxLength`。不实现递归或完整 JSON Schema；输入、输出 UTF-8 JSON 各最多 256 KiB。导入时可接受实际注册且有效的纯服务插件。
- `inputModes` 将服务投影为工具栏文字处理模式：首次运行捕获后续输入，再次运行先确认候选并处理；成功后预览，明确确认或继续输入时提交。继续编辑会取消在途请求，保留原文可放弃结果；失败、超限和输入会话失效保留相应边界，迟到结果不得写入下一输入框。
- 通用动作 `text_processing` 使用上次模式，精确动作按规范编码保存插件／服务／模式三段身份。保持既有输入 owner、FIFO 和输入代次；候选确认到捕获状态切换之间使用实际事件交付屏障，不以时间或候选缓存猜测事件已经送达。
- App 与语音 WebSocket 新增 `sendWithSecret`。占位符须唯一并完整占据一个 JSON 字符串值；宿主验证 JSON 后读取已声明密钥、转义替换，发送前再核对来源与授权。失败不回传密钥或底层异常，替换前后帧各最多 1 MiB。
- App 回调及 App／原生文字处理发起的服务采用 1.5 秒连续 JavaScript 预算和 180 秒异步总等待预算。真正的宿主异步等待可释放连续预算，同步宿主调用与纯微任务循环不能续时；语音服务调用保持 20 秒。HTTP 自身的最多 60 秒上限不随之延长。
- 内置助手更新为 `1.25.0-fx`，提供 `text.assist` v1 及简答、润色、纠正错别字、调整语气、成语接龙、白话转文言、中译英、火星文八个模式，复用明确保存的默认连接和请求逻辑。模式 ID `toenglish` 对应固定用途参数 `toEnglish`；无效默认服务不自动改投其他密钥槽位。

用户操作见[文字处理](/features/voice-input-js#文字处理)，完整字段、授权、作者示例与预算见[JS 宿主协议](/maintainer/implementation/js-voice-plugins#插件间文字服务)。Foxy 参考正文保持来源版本，两份参考页首只补中州鹅的兼容说明。

## 源码依据

本次说明核对了 `JsAppServiceBinding` 的调用授权、`JsServiceHost` 的提供方执行环境、`JsServiceSchema`／`JsServiceInputMode`／`JsServiceModeBinding` 的字段与动作规则，以及 `JsVoiceImporter` 对实际服务注册表的导入校验。

捕获边界对应 `JsTextProcessingController`、`JsTextProcessingState` 与 `FcitxInputMethodService` 的输入连接和事件屏障；密钥帧对应 `JsWebSocketTransport`，运行预算对应 `JsExecutionBudget` 与 `JsVoiceRuntime`。八用途映射核对内置助手实际 `foxy.service.register` 声明。以上为源码审查，不代替执行验证。

## 验证记录

本轮于 2026-12-12（Asia/Shanghai）完成下列本地验证；对应上述未提交工作树，不沿用 2026-12-11 查询插件记录的 108 项 JVM 或旧 APK 结果。固定基线、产物与覆盖范围另见[本轮对照数据](./commit-map-2026-12-12-foxy-services-input-modes.json)。

| 检查范围 | 本轮状态 |
| --- | --- |
| 服务授权、schema、模式、纯服务导入与真实 bundled 脚本 JVM 契约 | 本轮实际执行 64 份报告、497 项测试；失败、错误、跳过均为 0，`check-junit-results.py` 返回 0 |
| 捕获顺序、候选确认、溢出、取消和失效输入会话 | JVM 覆盖状态、`BaseInputConnection` 投影、稳定模式绑定、既有 FIFO 与光标退出；含自身 `onUpdateSelection` ACK 不得撤销已排队原生清理的回归。真实设备与原生 Rime 交互仍未验证 |
| 内置助手八用途的脚本检查与真实服务发现 | Node 29／29 通过，失败／取消／跳过均为 0；真实 QuickJS 的助手 App、服务与目录契约随上述 JVM 通过。纯文本代码围栏中的注释及编号保持原样，预览与确认内容一致 |
| Debug、APK 白名单、链接审计与本轮产物摘要 | ARM64 `fxDebug` 构建通过；包装脚本对同一 APK 执行 `verify-direct-rime-apk.py` 与 `audit-direct-rime-link.py` 均返回 0，链接输入使用本工作树 `app/.cxx` 与 `native/rime-sdk` 绝对路径 |
| docs build、链接、旧文档、目录、搜索及 diff 检查 | 补录后构建通过；链接检查 383 页、43,858 个链接、5,694 个附件链接，错误 0；旧文档 83 份原件校验通过；目录 330 篇、保留路由 46；搜索 8 个查询、5 个范围检查，错误 0；两边 `git diff --check` 返回 0 |
| 真实在线服务、设备安装和输入框操作 | 未执行；本轮没有安装授权，不宣称真实服务可用性、识别效果、设备交互或视觉验收通过 |

本轮 APK 为 `io.github.sandyyur.zhongzhougoose-nightly-0.1.3-929-gb65bdfcda-20261208-014956-37-g015f4e413-fx-arm64-v8a-debug.apk`，26,689,238 字节，SHA-256 为 `09b0db7f0d76bd8098636e153628cd2e14412350a608198d94fae76d94e89a74`。包名为 `io.github.sandyyur.zhongzhougoose.debug`。包内助手与本轮测试源码逐字节一致：62,405 字节，SHA-256 为 `44a21d1a5f8ee1f755544a722d16d940ca0f505291a7e75e03cb5fa76b584f8a`。

首次整合运行 496 项、21 项失败，保留本机原始日志。其中 19 项来自旧语音测试夹具漏注册新的 native 入口，1 项来自新预算测试误把根 Promise 当作返回字符串，1 项发现了助手纯文本转换重复剥离 `text` 围栏正文的实际回归。修复后完整重跑为上述 497 项全通过；未删除失败样本或放宽旧脚本预期。

独立复核确认光标退出后旧 Rime 组合写入资格会沿既有 FIFO 清理，普通 ACK 不能跳过清理；源码与 JVM 支持本轮修复收益。该证据使用原生 API 替身，不能代替实际设备验证。交互检查中稳定绑定已满足，当前输入框确认写入及授权失效边界的设备证据仍未提供。

本机原始日志保存在工作区 `.verify/foxy-services-input-modes-jvm-first.log`、`.verify/foxy-services-input-modes-jvm-final.log` 与 `.verify/foxy-services-input-modes-debug.log`；不作为已发布附件。以上结果只对应本轮工作树、测试夹具及构建输入，两边均未提交或推送。

## 后续审阅与提交

提交前审阅修复了两处输入顺序问题：候选单字在既有 FIFO 作业中等待 reset 事件屏障后原位捕获，不再次入队；空的非 final 语音清理只移除临时语音，不取消 Processing 请求或确认 Preview。新增四项回归使用实际控制器、`BaseInputConnection` 和服务作业队列，原生 API 与输入 ticket 使用测试替身。

服务目录只隔离发现过程中自身的局部 `TimeoutCancellationException`；父会话、外部超时和普通取消继续传播。定向五项回归已通过，包含真实 QuickJS 坏脚本隔离及确定性协程取消边界。最初使用裸永不完成 Promise 的夹具在约 0.14 秒内返回，没有触发假定的两秒初始化超时；这一运行时触发没有复现，不能列为已确认产品缺陷。

## 模式选择界面后续整理（未提交工作树）

本节仅记录后续 UI 工作树，不修改上文各轮验证结果。代码基于 `cd8318a462fcd15839d9b3f09c793a097d6222d2`，文档基于 `07b57e66c12a75592bbabbb832d5c542484f4b19`；本轮没有提交、推送或触发远端 CI。

- 工具栏添加文字处理按钮与键盘长按共用分组选择器：按稳定插件 ID 分组，保留目录和模式声明顺序；插件名只出现一次，模式以短标签横向换行。多个服务才显示服务子标题，同名提供方／服务按需消歧，完整插件／服务／模式目标不变。
- 当前目标以强调色标示；正文可滚动，取消位于固定底部，保留至少 48dp 的触摸区域。选择器取消不回调，重复点击或已关闭窗口的旧按钮不能再选择。
- 空闲长按直接选择模式，不再出现只有“选择模式”的前置菜单。捕获、处理中和预览的保留原文与确认结果操作保持各自原路径。设置入口只修改编辑草稿，仍由保存配置入口持久化；输入法入口继续校验当前编辑器、输入连接、源码版本和授权代次，并走原 FIFO。
- Foxy 对照来自本机反编译源码的 View／Flexbox 分组和声明顺序；它是实现参考，不是像素一致或实际设备验收证据。

本轮未安装或操作设备，未调用真实在线服务；组件渲染、JVM 与出包验证须单独记录，不能代替实际 IME 窗口、返回手势或设备视觉验收。

### 本轮实现的验证

- 使用 `build-debug.ps1 -Test` 和共享 `local-tests.init.gradle.kts` 运行文字处理相关回归：66 份 JUnit 报告共 515 项，失败、错误、跳过均为 0。范围包含 JS 宿主与选择器、按钮编辑器、`TextProcessingAction` 长按以及 `WrappingActionRow` 布局测试；其中实际设置入口 6 项、实际长按入口 7 项、选择器 7 项。
- ARM64 Debug 构建成功。APK 为 `io.github.sandyyur.zhongzhougoose-nightly-0.1.3-929-gb65bdfcda-20261208-014956-51-gcd8318a46-fx-arm64-v8a-debug.apk`，SHA-256 `529507c0f5c8c18302c55ef34b2cb3e795828a742d58b2910e651ff9c40b1dad`；APK 原生库白名单和静态链接输入审计均针对该构建产物通过。
- JVM 原生组件绘制确认内置助手八种模式以短标签分组换行、当前“润色”保持强调色，工具栏入口另外显示通用入口。预览图为 `.verify/text-mode-picker-20261212-ime-eight-modes.png`（786×460）和 `.verify/text-mode-picker-20261212-toolbar-eight-modes.png`（786×588）；它们是 Robolectric 组件截图，不是设备截图。
- 文档站点构建成功；链接检查 44,576 个文内链接和 5,725 个资源链接，错误为 0；旧文档、目录与搜索索引门禁全部通过。
