# 2026-12-26 布局助手辅助栏编辑与会话输出额度

本轮把布局助手的修改范围扩展到普通辅助选择栏，并调整两处配置助手的会话历史与输出额度。改动尚未提交：代码基于 `Zhongzhou-Goose` 的 `34a7ad9b4dc85d1a52721045cc6a64ae0c9a8477`（内容树 `0c9a76d130c8e9273a3f17ec620bb37fa2165e07`），文档基线为 `doc/builtin-evo-engine` 的 `e159f3a68f0934238491fa8cd9895f0d2ed9a54a`。因此本轮没有提交映射，验证结果只对应本机未提交的工作区修改，不代表已在远端发布。

## 布局助手与普通辅助栏

- `LayoutAssistantPatch` 新增 `set_aux_bar`、`set_aux_keys`、`insert_aux_key`、`delete_aux_key` 四项操作，全部作用于 `LayoutJsonUtils.auxBarOwnerKey(entryKey)` 归一的 owner，与 `set_height` 共用同一 owner 语义。
- `set_aux_bar` 可改 `position`、`sizePercent`、`tabVisibleCount`、`pinLastKey`，省略的字段沿用当前值；`above_preedit` 的尺寸按 0 处理，尺寸收敛到 5..95，显示数量按 3..9、步进 0.5 归一。`clear:true` 清除该 owner 的配置并同时删除普通辅助键，顶层 owner 直接移除条目、子布局写 `null`，与 `setLayoutAuxBarConfig` 的清除语义一致。
- `set_aux_keys`、`insert_aux_key`、`delete_aux_key` 只写普通 `aux_bar.keys` 一维数组，上限 64 键；每键复用主键盘的行内按键校验（键型字段白名单、动作、宏、颜色、`rowHeightPercent`）。写入要求该 owner 已有辅助栏配置，否则提案失败并要求先 `set_aux_bar`：保存序列化只在 `aux_bar` 存在时写 `keys`，隐式创建配置会改变该布局的辅助栏回退行为。
- `set_aux_bar` 保留既有 `t9`、`code_choices`、`fixed_symbols` 与过滤方式；T9 符号、配色与 `t9.keys` 仍不在操作集内，`filterMode` 与各 owner 的 `t9` 内容继续只参与源指纹。
- 布局助手的上下文与 diff 现在同时给出 `metadata.auxConfig`、`metadata.auxKeys` 和 `reviewDocument` 输出的 `auxConfig`／`auxKeys`，位置名按磁盘写法小写输出，辅助栏修改因此也能看到带上下文的 JSON diff 与原生预览。
- 随包 `assistants/layout/` 的 `system.md`、`SKILL.md`、`references/configuration.md`、`references/format.md` 同步改写操作清单与边界说明，`skill-manifest.json` 更新为对应哈希；源 skill 与随包副本经 `tools/sync-layout-assistant-skill.py --check --source` 校验一致。

## 会话历史与输出额度

- Chat Completions 请求此前不发送 `max_tokens`，实际使用的输出上限由服务端决定。三种协议现在统一以 `AssistantProtocol.MAX_OUTPUT_TOKENS = 8192` 发起：Chat 显式发送 `max_tokens`，Responses 的 `max_output_tokens` 与 Anthropic 的 `max_tokens` 改为引用同一常量。
- 历史条数由 24 条提高到 40 条，单条 32,768 个 UTF-16 码元与总计 65,536 个码元的预算不变；超出预算仍从头部淘汰，不改变请求体积上限。
- 模型报告输出上限时，`AssistantClient` 用流式阶段已累积的文本重建失败结果，页面保留本轮已收到的可读片段，并把状态提示改为要求拆分修改，而不是清空内容只报错。

## 验证记录

| 检查 | 本轮结果 |
| --- | --- |
| 应用 JVM 测试 | `:app:testFxDebugUnitTest` 实际执行 551 份 XML、4,601 项，失败、错误与跳过均为 0；x86_64 Debug 使用本机开发 SDK，构建成功（12 分 02 秒） |
| 随包技能一致性 | `tools/sync-layout-assistant-skill.py --check --source .dsh/skills` 通过，14 个随包文件 SHA-256 一致 |
| 本机设备 | 在唯一 AVD `rime` 上用 Debug 包（`adb install -r` 保留数据）冒烟：进入键盘布局自定义 → 修改键盘定义 → AI 助手，助手面板正常渲染，`logcat` 崩溃缓冲无记录。未在设备上提交真实模型提案，辅助栏提案的预览与保存仍须联网配置后确认 |

以上 JVM 结果覆盖 `assistant/` 与 `assistant/layout/` 的单元与视图测试，不等于设备行为已验证。