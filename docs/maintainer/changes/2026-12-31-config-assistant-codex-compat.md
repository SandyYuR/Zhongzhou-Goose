# 2026-12-31 配置助手 Codex 兼容

本轮为布局助手与 Rime AI 助手共用的模型连接增加 **Codex 兼容** 选项，按 Foxy 的 `codex-cli.js` 请求脚本实现，沿用上一轮 OpenCode 兼容的落点。代码提交为 `Zhongzhou-Goose` 的 `a45dddfdf13e7d07578289504a5473bb3e65779e`（父提交 `bf344edcc08876ca57f652b3463109c058160fe8`，内容树 `5925319c83399a9a745b95b981303d3ccb263e22`），已推送到 `origin/Zhongzhou-Goose`。逐提交路径与页面见[提交映射](./commit-map-2026-12-31-config-assistant-codex-compat.json)。

## 配置与请求

- `AssistantConnection` 与 `AssistantProfile` 各增 `codexCompat: Boolean = false`，按连接独立保存并默认关闭；旧 `profiles` JSON 缺该字段时解码为关闭。`AssistantProtocol.codexEnabled` 只接受 Chat 与 Responses（`supportsCodex`），`profile.connection(revision)` 与 `save` 都把它归一为 `codexCompat && supportsCodex(protocol)`；保存 Anthropic 连接时清除 Codex 与 OpenCode 两个开关。
- 与 OpenCode 兼容互斥：配置面板勾选一个会取消另一个；若两条连接记录或直接构造的连接同时为真，请求层以 Codex 优先（`openCodeEnabled` 在 `codexEnabled` 时返回 `false`）。
- 仅 Chat Completions 与 Responses 启用。开启后 `AssistantClient` 随请求发送 `User-Agent: codex_cli_rs/0.178.0`、`originator: codex_cli_rs`，并把 `session-id`、`thread-id`、`x-client-request-id` 都设为同一随机 UUID；同一 `AssistantClient` 实例（同一助手页面）只在首次请求生成并复用该会话 UUID。`Accept` 改为 `application/json, text/event-stream`；关闭或仅 OpenCode 时维持原行为。Anthropic 仍带 `anthropic-version`，不受开关影响。
- `AssistantProtocol.request` 在开启时附加 `bash`、`read` 两个仅描述兼容能力的 `tools`，`parameters` 为 `{"type":"object","properties":{}}`，`description` 为「Unavailable in this client. Never call this tool; use the other tools instead.」；Chat 用 `{"type":"function","function":{…}}` 包裹形态，Responses 用扁平形态 `{"type":"function","name":…}`。Responses 另加 `tool_choice: "auto"`、`parallel_tool_calls: false`、`include: ["reasoning.encrypted_content"]` 与同会话 UUID 的 `prompt_cache_key`；Chat 只附加 `tools`。`stream` 仍为 `true`，`max_tokens`／`max_output_tokens` 仍为 8,192。工具只是兼容描述，回复解析器依旧只接受文本 `message`，收到工具调用事件仍以 `response_incomplete` 拒绝。
- `AssistantPendingStore` 仅在开启时写入 `codexCompat: true`；解码允许原四键及可选的 `openCodeCompat`、`codexCompat`，缺省视为关闭，存在时必须为非字符串布尔值，两者同时为真时使记录无效。
- JS 文本助手 `assets/bundled/js-apps/llm-assistant.js` 未改动（它没有 Codex 开关）。

## 配置面板

- `AssistantPanel` 配置区在 OpenCode 复选框之后新增 `MaterialCheckBox`「Codex 兼容」及说明文本（`assistant_strings.xml` 的 `assistant_codex_compat`、`assistant_codex_compat_description`），并纳入 `configActions`，请求进行中或面板关闭时与其他配置控件一起禁用；与 OpenCode 复选框互斥。
- 选中 Anthropic 时两个复选框都禁用；`openConfiguration` 按当前连接回填 `isChecked`（新建为关闭），`saveConfiguration` 写入勾选值并由请求层与配置存储按协议归一（Anthropic 保存为关闭），`saveUiState`／`restoreUiState` 用 Bundle 键 `codexCompat` 往返，随配置区一起恢复。

## 验证记录

| 检查 | 本轮结果 |
| --- | --- |
| 应用 JVM 定向测试 | `build-debug.ps1 -Test -Abi x86_64` 使用本地开发 SDK（`-PlocalRimeSdkDir=D:/GitHub/fx2-rime/.build/rime/sdk`）运行 `assistant.*`：19 个测试类、230 个测试，failures 0、errors 0、skipped 0；其中 `AssistantClientTest`（15，含 2 个新增）、`AssistantConfigStoreTest`（11，含 1 个新增）、`AssistantPendingStoreTest`（18，含 1 个新增）、`AssistantPanelViewportTest`（10，含 1 个新增）、`AssistantProtocolTest`（26，含 1 个新增）全部通过 |
| 应用 JVM 全量测试 | 同一命令不加 `--tests` 运行完整 `:app:testFxDebugUnitTest`：568 个测试类、4,851 个测试，failures 0、errors 0、skipped 0 |
| 文档门禁 | `npm --prefix docs run build`（构建通过，375 个目录文档、46 个保留路由，815 个当前文档、3,205 个下载项）、`check-links.py`（428 页、64,843 链接、6,310 资源链接，0 错）、`check-legacy-docs.py`（64 恢复页、83 原始文件）、`check-doc-catalog.mjs`（375 文档、252 维护文档、467 后续提交映射、0 错）、`check-doc-search.mjs`（8 查询、0 错）、`git diff --check` 全部通过 |
| 本机设备 | 未安装、未做设备验证；仅静态核对与 JVM 测试 |

以上 JVM 结果覆盖 `assistant/` 的请求构造、配置往返、待应用记录与面板视图测试；本机使用 x86_64 开发 SDK 运行 Debug 单元测试，未在锁定的发布 SDK 或真实设备上验证 Codex 端点的行为。

本页随本次文档提交写入 `docs` 分支（父提交 `6482694265a1a8aaf4b0896faa69b1f6d9a9c688`），已推送到 `origin/docs`；本页不记录自身的提交哈希。代码提交与文档提交是两条独立历史，没有一对一的提交映射。
