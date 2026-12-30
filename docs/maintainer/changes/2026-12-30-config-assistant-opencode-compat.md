# 2026-12-30 配置助手 OpenCode 兼容

本轮为布局助手与 Rime AI 助手共用的模型连接增加 **OpenCode 兼容** 选项，按 Foxy 的 `opencode-cli.js` 请求脚本与中州鹅 JS 文本助手已有的同类开关实现。代码提交为 `Zhongzhou-Goose` 的 `1a1bea39f9378dbe5f19143d3851dea497a100f6`（父提交 `6c94bec8d6fe67c3ca0b3cc8e33fa8665bbf914f`，内容树 `aa55c2071d9568495652bddafe824364acaab5ff`），已推送到 `origin/Zhongzhou-Goose`。逐提交路径与页面见[提交映射](./commit-map-2026-12-30-config-assistant-opencode-compat.json)。

## 配置与请求

- `AssistantConnection` 与 `AssistantProfile` 各增 `openCodeCompat: Boolean = false`，按连接独立保存并默认关闭；旧 `profiles` JSON 缺该字段时解码为关闭。`AssistantProtocol.openCodeEnabled` 与 `profile.connection(revision)` 都把它归一为 `openCodeCompat && supportsOpenCode(protocol)`（只接受 Chat 与 Responses），保存 Anthropic 连接或从启用连接切换协议时清除。
- 仅 Chat Completions 与 Responses 启用。开启后 `AssistantClient` 随请求发送 `User-Agent: opencode/2.3.2`、`x-opencode-client: cli`、`x-opencode-session`、`x-opencode-request`，并把 `Accept` 改为 `application/json, text/event-stream`；关闭时仍为 `text/event-stream`。Anthropic 仍带 `anthropic-version`，不受开关影响。
- 会话与消息 ID 沿用参考实现的位布局：`(毫秒时间 << 12) + 1` 取 48 位，会话按位取反后零填充 12 位十六进制，再拼 14 位随机十六进制；前缀为 `ses_` 与 `msg_`。同一 `AssistantClient` 实例（同一助手页面）的会话 ID 只在首次请求生成并复用，每个请求的消息 ID 单独生成。
- `AssistantProtocol.request` 在开启时为 Chat 附加 `[{"type":"function","function":{"name":"bash"|"read","description":…,"parameters":…}}]`，为 Responses 附加扁平形态 `{"type":"function","name":…}`；`description` 为「Unavailable in this client. Never call this tool. Return only text.」，`parameters` 为 `{"type":"object","properties":{}}`。`stream` 仍为 `true`，`max_tokens`／`max_output_tokens` 仍为 8,192。工具只是兼容描述，回复解析器依旧只接受文本 `message`，不会调用工具。Responses 流一旦收到工具调用事件（`response.output_item.added`／`done` 中类型为 `function_call` 或 `custom_tool_call` 的条目，以及 `function_call_arguments`／`custom_tool_call_input` 的 `delta`／`done`）立即以 `response_incomplete` 拒绝，避免仅含元数据的完成事件把先前的说明文字当作可应用回复。
- `AssistantPendingStore` 仅在开启时写入 `openCodeCompat: true`；解码允许原四键或四键加该字段，缺省视为关闭，存在时必须为非字符串布尔值，其他取值使记录无效。
- JS 文本助手 `assets/bundled/js-apps/llm-assistant.js` 的按服务 `OpenCodeCompat` 开关未改动。

## 配置面板

- `AssistantPanel` 配置区在协议选择器之后新增 `MaterialCheckBox`「OpenCode 兼容」及说明文本（`assistant_strings.xml` 的 `assistant_opencode_compat`、`assistant_opencode_compat_description`），并纳入 `configActions`，请求进行中或面板关闭时与其他配置控件一起禁用。
- 选中 Anthropic 时复选框禁用；`openConfiguration` 按当前连接的回填 `isChecked`（新建为关闭），`saveConfiguration` 写入勾选值，由请求层与配置存储按协议归一（Anthropic 保存为关闭），`saveUiState`／`restoreUiState` 用 Bundle 键 `openCodeCompat` 往返，随配置区一起恢复。

## 验证记录

| 检查 | 本轮结果 |
| --- | --- |
| 应用 JVM 测试 | `build-debug.ps1 -Test -Abi x86_64` 使用本地开发 SDK（`-PlocalRimeSdkDir=D:/GitHub/fx2-rime/.build/rime/sdk`）运行 `:app:testFxDebugUnitTest`：568 个测试类、4,843 个测试，failures 0、errors 0、skipped 0；其中 `AssistantClientTest`（13，含 3 个新增）、`AssistantConfigStoreTest`（10，含 1 个新增）、`AssistantPendingStoreTest`（17，含 1 个新增）、`AssistantPanelViewportTest`（9，含 1 个新增）、`AssistantProtocolTest`（25，含 3 个新增）全部通过 |
| 文档门禁 | `npm --prefix docs run build`（构建通过，814 个当前文档、3,203 个下载项）、`check-links.py`（424 页、62,530 链接、6,261 资源链接，0 错）、`check-legacy-docs.py`（64 恢复页、83 原始文件）、`check-doc-catalog.mjs`（371 文档、248 维护文档、465 后续提交映射、0 错）、`check-doc-search.mjs`（8 查询、0 错）、`git diff --check` 全部通过 |
| 本机设备 | 未安装、未做设备验证；仅静态核对与 JVM 测试 |

以上 JVM 结果覆盖 `assistant/` 的请求构造、配置往返、待应用记录与面板视图测试；本机使用 x86_64 开发 SDK 运行 Debug 单元测试，未在锁定的发布 SDK 或真实设备上验证 OpenCode 端点的行为。

本页随本次文档提交写入 `docs` 分支（父提交 `b762ee3e8ed170eb502434a96eb583091553213b`），已推送到 `origin/docs`；本页不记录自身的提交哈希。代码提交与文档提交是两条独立历史，没有一对一的提交映射。
