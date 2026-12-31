# 2026-12-31 Foxy LLM 助手适配与 Codex 兼容

本轮处理把 Foxy 更新的 `llm-assistant.js`（v1.8，31694 字节）直接导入中州鹅后出现的两个问题：紧凑对话框底部按钮被裁切，以及回复只作为原应用编辑框的临时预编辑、被浮动面板遮住。代码提交为 `Zhongzhou-Goose` 的 `28b47b4758fd9ff18c072268c84260d9b8566d9c`（父提交 `a45dddfdf13e7d07578289504a5473bb3e65779e`，内容树 `9cf8c241c62baa55100df2db761f18854568e86d`），已推送到 `origin/Zhongzhou-Goose`。首次推送后 CI 失败于 `JsAppContractTest` 与 `JsAppBundledProviderTest` 仍断言旧版本 `1.25.0-fx`，已同步为 `1.26.0-fx` 并重写该提交。逐提交路径与页面见[提交映射](./commit-map-2026-12-31-foxy-llm-assistant-codex-adaptation.json)。

## 根因与取舍

- 上游插件按 Foxy 宿主约定书写：对话框 `maxHeight: 208`、自绘标题文本，并把四个按钮放在普通 `row`（不是 `actions`）。中州鹅 `JsAppDialog` 只把末尾的 `JsAppActionRow` 固定到底部操作区，且会为没有 `header` 的脚本补宿主标题栏（额外占用高度），Material 按钮最小高度 48 dp，中间内容超出可用高度后按钮随内容滚动而被卡片下沿裁切。
- 上游插件生成后只调用 `foxy.editor.setComposition(reply)`，依赖 Foxy 对话框内输入框显示该临时预览；中州鹅的 `JsAppEditor` 把预编辑写入原应用输入连接，浮动面板覆盖原应用编辑框时看不到。随包适配版把结果放进面板内只读回复框并使用固定 `actions`，不依赖被遮挡的原应用预编辑，因此继续以随包适配版为主。

## 宿主兼容

- `JsAppDialog.render` 在末尾不是 `JsAppActionRow` 时，尝试把最后一个子 View 识别为「尾部普通按钮行」：必须是水平 `LinearLayout`、不是标题栏、子节点全部是 `MaterialButton` 且都不带权重（避免误伤带权重的键盘式按钮网格）。识别后沿用既有操作区流程移入 `footer`，参与固定高度与「窗口过矮时整体滚动」计算。
- 新增 `JsAppButtonLabelTest.foxyDialogWithTrailingPlainButtonRowPinsActionsInsideCompactHeight`，用上游 `maxWidth: 320`、`maxHeight: 208`、四个普通按钮的布局验证按钮位于滚动区域之外、完整落在卡片内并保持 48 dp 触控高度。
- 随包脚本版本升至 `1.26.0-fx` 后，`JsAppContractTest` 与 `JsAppBundledProviderTest` 中原先写死 `1.25.0-fx` 的版本断言同步更新。

## 随包 LLM 助手

- `app/src/main/assets/bundled/js-apps/llm-assistant.js` 与清单版本升至 `1.26.0-fx`。新增 `CodexCompat` 按服务开关（三语文案沿用上游「Codex 兼容模式」及说明），与既有 OpenCode 兼容并存；同一服务同时开启时以 Codex 优先，Anthropic 忽略两者。
- 开启 Codex 兼容后：`User-Agent: codex_cli_rs/0.178.0`、`originator: codex_cli_rs`，`session-id`、`thread-id`、`x-client-request-id` 共用本次脚本运行生成并复用的一个 UUID；`Accept: application/json, text/event-stream`，请求体 `stream: true`，宿主缓冲后由既有 SSE 解析器一次性解析。Chat 只加 `tools`；Responses 另加 `tool_choice: "auto"`、`parallel_tool_calls: false`、`include: ["reasoning.encrypted_content"]` 与同会话 UUID 的 `prompt_cache_key`。`tools` 为 `bash`、`read` 两个占位描述，Responses 用扁平形态，Chat 用 `function` 包裹，描述为「Unavailable in this client. Never call this tool; use the other tools instead.」。
- 面板结构、只读结果框、确认后提交和预览恢复保持原适配版行为。`docs/features/ai-assistant.md` 补充 Codex 兼容说明、随包版与上游版的差异；`docs/maintainer/implementation/correctness-contracts.md` 补充宿主按钮行与脚本约定。

## 验证记录

| 检查 | 本轮结果 |
| --- | --- |
| JS 契约测试 | `node --test app/src/test/java/org/fcitx/fcitx5/android/input/voice/js/LlmAssistantContracts.test.mjs`（Node 26）：32 个测试，31 通过后修正清单版本，最终 32 通过、0 失败 |
| 应用 JVM 定向测试 | `build-debug.ps1 -Test -Abi x86_64` 使用本地开发 SDK（`-PlocalRimeSdkDir=D:/GitHub/fx2-rime/.build/rime/sdk`）运行 `JsAppContractTest`、`JsAppBundledProviderTest`、`JsAppButtonLabelTest`、`LlmAssistantServicesTest`、`JsAppDialogTest`：5 个测试类共 46 个测试（5／10／10／8／13），failures 0、errors 0、skipped 0，`BUILD SUCCESSFUL`（修复版本断言后复跑） |
| 文档门禁 | `npm --prefix docs run build`（通过；376 个目录文档、46 个保留路由，816 个当前文档，3,205 个下载项）、`check-links.py`（429 页、65,565 链接、6,321 资源链接，0 错）、`check-legacy-docs.py`（64 恢复页、13 份维护报告、83 原始文件校验通过）、`check-doc-catalog.mjs`（376 文档、253 维护文档、467 后续提交映射、0 错）、`check-doc-search.mjs`（8 查询、0 错）、`check-evidence-index.py`（59 个附件根、60 个按文件小节、26 个表格行、0 错）、`test_docs_gates.py`（8 项通过）、`check-coverage-sources.py --require`（2,217 个代码路径、0 错）、`git diff --check` 全部通过 |
| 本机设备 | 未安装、未做设备验证；未连接真实 Codex 中转端点 |

以上结果只覆盖脚本契约与 JVM 测试；上游 Foxy 原版脚本在中州鹅上的最终显示、真实设备触控与 Codex 端点兼容性仍需设备验证。

本页随本次文档提交写入 `docs` 分支（父提交 `129e88fc0bc8f335f05f76718c201e1cc0cd20c7`），已推送到 `origin/docs`；本页不记录自身的提交哈希。代码提交与文档提交是两条独立历史。