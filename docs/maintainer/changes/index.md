# 代码与文档对照索引

本目录登记代码默认分支 `Zhongzhou-Goose`（原名 `fx-rime-only`）及明确标注的修复分支与文档的对应关系；本地分支记录不代表已经合入默认分支或发布。现行功能页与源码入口只在[覆盖表](./feature-coverage)维护；各轮对照页固定当时的来源提交、文档基线与验证条件，不随现行代码改写，后续变化在该页页首以“后续复核”或“后续更正”引用块说明。

## 从哪里开始

| 想确认 | 打开 |
| --- | --- |
| 某个现行功能的源码入口 | [现行功能文档与源码入口](./feature-coverage) |
| PR #95 的引擎、资源、部署与万象移植 | [EVO 引擎、万象资源与构建](./2026-12-17-pr95-evo-wanxiang) · [提交映射](./commit-map-2026-12-17-pr95.json) |
| PR #95 的预编辑、外观、更新页与 CI 验证 | [预编辑、外观、更新页与 CI](./2026-12-17-pr95-input-ci) · [提交映射](./commit-map-2026-12-17-pr95.json) |
| 代码或文档 PR 会触发哪些检查 | [2026-12-10 CI 验证范围与运行记录](./2026-12-10-ci-workflows) · [提交映射](./commit-map-2026-12-10-ci-workflows.json) |
| 键盘样式分组、光效调色盘与工具栏动画默认值 | [2026-12-10 键盘样式分组与光效调色盘](./2026-12-10-keyboard-style-follow-up) · [提交映射](./commit-map-2026-12-10-keyboard-style-follow-up.json) |
| 笔画筛选、主题与输入动效的合入范围 | [2026-12-10 笔画筛选、主题与输入动效](./2026-12-10-stroke-themes-and-effects) · [提交映射](./commit-map-2026-12-10.json) |
| 输入控制面堆栈 #96 的合入、改动与验收 | [12 月 13 日合入记录](./2026-12-13-input-stack-merge) · [12 月 12 日变基复核](./2026-12-12-input-stack-rebase) · [12 月 11 日七层验收](./2026-12-11-input-stack) · [12 月 8 日分支对照](./2026-12-08-input-control-plane) |
| 待合入的主题、图标与字体同步 | [2026-12-08 Tigcitr 主题、图标与字体模块同步](./2026-12-08-icon-font-ui) |
| PR #72 配套代码的最新对照 | [2026-12-08 双模皮肤与绑定字体](./2026-12-08-theme-bundles) |
| 直连接入到 2026-10-30 的全部提交 | [2026-10-30 核对基线](./2026-10-30) · [直连版逐提交表](./direct-rime) · [继承与历史表](./inherited) |
| 2026-10-30 当时的功能覆盖 | [当时的功能与源码覆盖](./feature-coverage-2026-10-30) |
| 新版 SDK 怎样处理密码框学习与原生日志 | [2026-12-10 敏感输入学习与原生日志](./2026-12-10-rime-private-logging) · [提交映射](./commit-map-2026-12-10-rime-private-logging.json) |
| 万象下载、WebDAV 与表情动作 | [2026-12-30 核对记录](./2026-12-30-wanxiang-tools) · [提交映射](./commit-map-2026-12-30-wanxiang-tools.json) |
| EVO 运行时设置与输入修正 | [2026-12-29 核对记录](./2026-12-29-evo-runtime-and-input) · [提交映射](./commit-map-2026-12-29-evo-runtime-and-input.json) |
| 网格键盘布局与键盘结构 | [2026-12-31 核对记录](./2026-12-31-grid-keyboard) · [提交映射](./commit-map-2026-12-31-grid-keyboard.json) |
| 辅助选择栏预览直接编辑 | [2026-12-31 核对记录](./2026-12-31-aux-bar-preview-editor) |
| 配置助手 Codex 兼容 | [2026-12-31 核对记录](./2026-12-31-config-assistant-codex-compat) |
| Foxy LLM 助手适配与 Codex 兼容 | [2026-12-31 核对记录](./2026-12-31-foxy-llm-assistant-codex-adaptation) |
| 剪贴板文字与媒体 URI 的区分 | [2027-01-01 核对记录](./2027-01-01-clipboard-uri-source) |
| 外置 EVO 与辅助候选回归 | [2027-01-01 核对记录](./2027-01-01-external-evo-panel) · [提交映射](./commit-map-2027-01-01-external-evo-panel.json) |
| 内置 EVO 与源码快照 | [2027-01-01 核对记录](./2027-01-01-builtin-evo-snapshot) · [提交映射](./commit-map-2027-01-01-builtin-evo-snapshot.json) |
| librime 1.19.2 与 Android SDK 发布 | [2027-01-01 核对记录](./2027-01-01-librime-sdk) · [引擎提交映射](./commit-map-2027-01-01-librime-sdk.json) |
| 内置 EVO 变基与双架构源码快照 | [2027-01-02 核对记录](./2027-01-02-builtin-evo-rebase) · [提交映射](./commit-map-2027-01-02-builtin-evo-rebase.json) |
| 退格与键盘层、候选显示、词典及剪贴板同步 | [2027-01-02 核对记录](./2027-01-02-input-and-sync) · [提交映射](./commit-map-2027-01-02-input-and-sync.json) |
| 候选空窗与短版本识别 | [2027-01-02 核对记录](./2027-01-02-candidate-window-update-version) · [提交映射](./commit-map-2027-01-02-candidate-window-update-version.json) |
| EVO 助手输入面板与辅助候选示例 | [2027-01-02 核对记录](./2027-01-02-evo-skill-panel) · [提交映射](./commit-map-2027-01-02-evo-skill-panel.json) |
| 万象更新的 GitHub 前缀代理 | [2027-01-02 核对记录](./2027-01-02-wanxiang-github-proxy) · [提交映射](./commit-map-2027-01-02-wanxiang-github-proxy.json) |
| 按应用输入、方案管理与网页互导 | [2027-01-02 核对记录](./2027-01-02-mobile-input-editor) · [提交映射](./commit-map-2027-01-02-mobile-input-editor.json) |
| 辅助方式联动与 EVO 助手 | [2027-01-02 核对记录](./2027-01-02-evo-auxiliary-settings) · [提交映射](./commit-map-2027-01-02-evo-auxiliary-settings.json) |
| 内置 EVO 与按应用输入、方案导入 | [2027-01-02 核对记录](./2027-01-02-builtin-evo-mobile-sync) · [提交映射](./commit-map-2027-01-02-builtin-evo-mobile-sync.json) |

## 各轮对照与核对记录

### 2027-01

- [2027-01-02 内置 EVO 与按应用输入、方案导入](./2027-01-02-builtin-evo-mobile-sync) 记录 #148 重放后的引擎来源、按应用规则与缺词典回滚测试。

- [2027-01-02 辅助方式联动与 EVO 助手](./2027-01-02-evo-auxiliary-settings) 记录辅助方式与子设置的顺序、方案回读、外置 EVO 设备回归及助手知识来源。

- [2027-01-02 按应用输入、方案管理与网页互导](./2027-01-02-mobile-input-editor) 记录应用规则与编辑器上下文、辅助候选、单手键盘、补充导入、定时同步恢复和网页图标往返。

- [2027-01-02 万象更新的 GitHub 前缀代理](./2027-01-02-wanxiang-github-proxy) 记录应用更新镜像的复用条件、下载范围和后台续传验证。

- [2027-01-02 EVO 助手输入面板与辅助候选示例](./2027-01-02-evo-skill-panel) 记录随包资料来源、独立面板专题、简码示例和分页验证。

- [2027-01-02 内置 EVO 变基复核](./2027-01-02-builtin-evo-rebase) 记录内置引擎变更范围、两种架构使用的源码及验证结果。

- [2027-01-02 键盘输入、候选显示与同步](./2027-01-02-input-and-sync) 记录滑删取消、键盘层恢复、共键热力图、候选样式和同步冲突处理。

- [2027-01-02 候选空窗与短版本识别](./2027-01-02-candidate-window-update-version) 记录主题重建后的候选窗显隐、空分页处理、短提交号与更新时间的比较及验证范围。

- [2027-01-01 librime 1.19.2 与 Android SDK 发布](./2027-01-01-librime-sdk) 记录源码基线、正式包校验和双架构接入结果。

- [2027-01-01 内置 EVO 与源码快照](./2027-01-01-builtin-evo-snapshot) 记录内置引擎安装、构建快照与发行核验。

- [2027-01-01 外置 EVO 与辅助候选回归](./2027-01-01-external-evo-panel) 记录默认分支接入范围、引擎能力要求和固定样本的验证方法。

- [2027-01-01 剪贴板文字与媒体 URI 的区分](./2027-01-01-clipboard-uri-source)说明复制时的类型标记、旧记录迁移、同步分流和验证范围。

### 2026-12

- [2026-12-31 Foxy LLM 助手适配与 Codex 兼容](./2026-12-31-foxy-llm-assistant-codex-adaptation)记录宿主把 Foxy 尾部普通按钮行固定为操作区，以及随包 LLM 助手移植 Codex 兼容请求形态、保留面板内只读回复框；附验证范围与未提交说明。

- [2026-12-31 配置助手 Codex 兼容](./2026-12-31-config-assistant-codex-compat)为布局与 Rime 助手共用的连接增加按连接保存、默认关闭且与 OpenCode 互斥的 Codex 兼容开关：仅 Chat／Responses 附加 Codex CLI 请求头、同一会话 UUID 与 Responses 流式扩展字段；记录验证范围。

- [2026-12-31 辅助候选栏高度与圆角](./2026-12-31-auxiliary-panel-geometry)记录编码区高度约束、外侧圆角裁剪和布局回归测试。[提交映射](./commit-map-2026-12-31-auxiliary-panel-geometry.json)

- [2026-12-31 辅助选择栏预览直接编辑](./2026-12-31-aux-bar-preview-editor)记录预览点选辅助栏、符号和配色编辑、结构页添加按键，以及合入后的构建、设备回归和手册部署结果。

- [2026-12-31 网格键盘布局与键盘结构](./2026-12-31-grid-keyboard)记录混排、跨格按键、普通行权重、预览拖动和随包布局 skill 示例的验证。附[提交映射](./commit-map-2026-12-31-grid-keyboard.json)。

- [2026-12-30 编码区光标样式](./2026-12-30-preedit-cursor-style)记录键盘与浮动候选窗的三种样式、方案下游标兼容和验证范围。

- [2026-12-30 EVO 辅助候选与万象方案](./2026-12-30-evo-auxiliary-panel)记录辅助候选与提示、位置设置、混装方案、资源引用和 NAS 路径验证。[提交映射](./commit-map-2026-12-30-evo-auxiliary-panel.json)

- [2026-12-30 librime 1.19.1 与 Android SDK 发布](./2026-12-30-librime-sdk)记录正式 ZIP、源码基线、清单字段与输入法双 ABI 接入验证。[提交映射](./commit-map-2026-12-30-librime-sdk.json)

- [2026-12-30 配置助手 OpenCode 兼容](./2026-12-30-config-assistant-opencode-compat)为布局与 Rime 助手共用的连接增加按连接保存、默认关闭的 OpenCode 兼容开关：仅 Chat／Responses 附加 OpenCode 请求头、会话与消息 ID 及仅描述兼容的 `bash`／`read` 工具，Anthropic 禁用并清除；附[提交映射](./commit-map-2026-12-30-config-assistant-opencode-compat.json)。

- [2026-12-29 PR #154 配套责任修正](./2026-12-29-pr154-responsibility-fixes)逐项追原生契约、网页用户入口、资源完整性及助手／文档说明；记录本地未提交修复与证据边界，纠正此前路径登记／构建通过被当作语义闭环的问题，不代表已经合入或发布。

- [2026-12-29 PR #154 布局、外观与资源职责复核](./2026-12-29-pr154-responsibilities)固定合并后的中性上游基线，覆盖对象依赖、主动模板、通用 T9、大小写与深色图标、单向资源绑定及手动布局快照；仅为本地文档修订，不代表发布或设备验收。附[提交映射](./commit-map-2026-12-29-pr154-responsibilities.json)。

- [2026-12-26 布局助手辅助栏编辑与会话输出额度](./2026-12-26-layout-assistant-aux-bar-tokens)记录普通辅助栏配置与按键的四个新操作、写入辅助键的 owner 配置前提、T9 仍不可操作，以及三种协议统一 8,192 输出 Token、历史条数 24→40 和截断时保留可读片段；本轮为未提交的工作区修改，未附提交映射。

- [2026-12-24 区分资源移除挂载与永久删除](./2026-12-24-resource-import-semantics)记录下载附加包标记、解除挂载保留文件、显式永久删除及仅清单变更时的原子保存条件，附[提交映射](./commit-map-2026-12-24-resource-import-semantics.json)。

- [2026-12-24 Direct Boot 锁屏键盘默认回退](./2026-12-24-direct-boot-keyboard-rollback)记录回退自定义布局与弹出预设的设备保护快照读取，保留锁屏阶段的存储隔离、内置资源回退和无方案密码输入；来源与验证范围见[提交映射](./commit-map-2026-12-24-direct-boot-keyboard-rollback.json)。

- [2026-12-23 空格划动移动输入框光标](./2026-12-23-space-swipe-editor-caret)记录预测候选下方向键被组句状态消费的现象、编码区明细快照、新开关与置灰，附[提交映射](./commit-map-2026-12-23-space-swipe-editor-caret.json)。

- [2026-12-23 剪贴板字串提取、反向拖选与地址栏网址建议](./2026-12-23-clipboard-keywords-url-suggestion)记录网址／电邮／IP／数字提取与关键词分类、分词面板反向拖选、浏览器地址栏 15 秒网址建议以及前台服务改用 `remoteMessaging`，附[提交映射](./commit-map-2026-12-23-clipboard-keywords-url-suggestion.json)。

- [2026-12-23 图标大小与一键重置](./2026-12-23-icon-scale)记录缩放范围、按键与共键的尺寸限制及验证结果，附[提交映射](./commit-map-2026-12-23-icon-scale.json)。

- [2026-12-22 EVO 单次编码筛选与主题图标恢复](./2026-12-22-evo-single-choice-theme-icon)记录万象 IME 最终拼写单次点选、二级筛选删除、主题按钮原图恢复及本地门禁。

- [2026-12-22 PR #95 设置重排、关于页与 EVO 助手 skill](./2026-12-22-settings-reorganization-evo-skill)记录首页分组重排、方案更新与数据部署合并入口、关于页视觉优化、EVO 专用方案 skill 集成及提交映射。

- [2026-12-21 Foxy 剪贴板同步提供方与局域网宿主](./2026-12-21-foxy-clipboard-sync-provider)记录剪贴板同步提供方注册与逐项授权、内置服务复用、媒体发布边界、`foxy.lan` 私网与指纹 pinning、自带 Keccak-512 以及 App 侧 `network.lan`/`background.task`；来源与门禁见[提交映射](./commit-map-2026-12-21-foxy-clipboard-sync-provider.json)。

- [2026-12-21 PR #95 用户词管理与 WebDAV 同步](./2026-12-21-user-dictionaries-webdav)记录用户词典单项管理、同步 ID 事务、WebDAV 完整快照筛选、输入空闲后自动合并及提交映射。
- [2026-12-20 PR #132 外部 URI 剪贴板标签异常兜底](./2026-12-20-pr132-clipboard-uri)记录外部 provider 查询失败时的文件名回退、图片条目快速路径与 `ClipboardAdapterUriLabelTest` 覆盖；来源与门禁见[提交映射](./commit-map-2026-12-20-pr132-clipboard-uri.json)。

- [2026-12-19 Android 11 与 64 位 ABI](./2026-12-19-android11-64bit)记录最低版本提升到 API 30，并从应用、EVO SDK、PR CI、Commit CI 和 Release 中移除两种 32 位 ABI。[提交映射](./commit-map-2026-12-19-android11-64bit.json)

- [2026-12-19 PR #95 自动挂载修复与 API 37 适配](./2026-12-19-pr95-evo-automount-api37)记录万象 EVO 自动挂载事务策略修复、中州分支日志回调槽位兼容与 `compileSdk`/`targetSdk` 37 升级。[提交映射](./commit-map-2026-12-19-pr95-evo-automount-api37.json)

- [2026-12-18 PR #95 设置反馈与返回手势](./2026-12-18-pr95-settings-feedback)记录万象高级设置入口、方案选项行内保存与预测性返回调速。[提交映射](./commit-map-2026-12-18-pr95-settings-feedback.json)

- [2026-12-17 PR #95 方案设置与万象更新](./2026-12-17-pr95-scheme-settings)记录 EVO 选项、键盘套装绑定、数据管理入口与首次更新选择。[提交映射](./commit-map-2026-12-17-pr95-scheme-settings.json)

- [2026-12-17 PR #95：EVO 引擎、万象资源与构建](./2026-12-17-pr95-evo-wanxiang)归并内置 EVO、三仓库来源、资源部署、九键数字盘、提交整理与四项万象移植。[合并提交映射](./commit-map-2026-12-17-pr95.json)

- [2026-12-17 PR #95：预编辑、外观、更新页与 CI](./2026-12-17-pr95-input-ci)归并选区下划线、森林系图标、更新页筛选恢复、工作流选择与设备验证。[合并提交映射](./commit-map-2026-12-17-pr95.json)

- [2026-12-17 每次打开键盘默认中文](./2026-12-17-start-in-chinese-mode)记录中州韵引擎设置新增默认关闭的启动中文开关、会话重置与 `user.yaml` 写回边界；来源与门禁见[提交映射](./commit-map-2026-12-17-start-in-chinese-mode.json)。

- [2026-12-16 内置资源与布局 skill 收尾](./2026-12-16-bundled-presets-layout-skill)记录 Braun Minimal、WeChat 双模包、新装布局与图标调整、旧文件选择保留及应用内置 skill 同步；来源与门禁见[提交映射](./commit-map-2026-12-16-bundled-presets-layout-skill.json)。

- [2026-12-16 PR #119 T9 辅助栏配置与助手边界](./2026-12-16-pr119-t9-aux-bar)记录独立符号与功能键配置、万象输入行为、布局导入兼容和助手元数据范围；来源与门禁见[提交映射](./commit-map-2026-12-16-pr119-t9-aux-bar.json)。

- [2026-12-16 设置页转场与返回手势](./2026-12-16-settings-motion)记录 MD3 共享轴默认样式、可选全屏视差推拉和预测返回的设备回归。

- [2026-12-15 内置符号表核对](./2026-12-15-symbol-catalog)记录中文标点、表情搜索、最近使用的肤色和颜文字修正，以及面板点击和打包验证。[逐提交对照](./commit-map-2026-12-15.json)

- [2026-12-14 JS 工具与键盘手势](./2026-12-14-foxy-dialog-gestures)记录 Foxy 新版面板、设置与网络接口，回车上划计算、便签、工具栏文件夹和按钮编辑的本地验证。[逐提交对照](./commit-map-2026-12-14.json)

- [2026-12-13 PR #117 输入热路径、并发与数据正确性、设置与布局编辑交互](./2026-12-13-pr117-input-perf-and-editor-hardening)登记已压缩合入 `Zhongzhou-Goose`（`6f753ab9f`，内容树等同分支 `ee7491e`）的 37 个来源提交、自查修复、完整 CI 与四 ABI Release 验证结果、六组回归场景及待同步的文档缺口。[提交映射与验证摘要](./commit-map-2026-12-13-pr117-input-perf-and-editor-hardening.json)

- [2026-12-13 输入控制面堆栈 #96 合入记录](./2026-12-13-input-stack-merge)登记六个压缩提交、与合入前验证一致的内容树，以及默认分支 Commit CI。[合入提交映射](./commit-map-2026-12-13-input-stack-merge.json)

- [2026-12-13 浮动键盘底栏与四角缩放](./2026-12-13-floating-keyboard-controls)记录上游参考与署名、现有位置记忆的适配与性能约束，以及验证范围。[提交映射与验证摘要](./commit-map-2026-12-13-floating-keyboard-controls.json)

- [2026-12-13 JS 面板多行按钮与 2048 显示](./2026-12-13-js-button-labels)记录三行标签截断原因、原版脚本回归及本地验证范围。[来源与验证摘要](./commit-map-2026-12-13-js-button-labels.json)

- [2026-12-12 输入控制面堆栈 #96 变基复核](./2026-12-12-input-stack-rebase)记录六个活跃 PR 的直接依赖、23 笔提交、接口适配和新 CI，主题目录修复已进入默认分支。[新旧提交映射](./commit-map-2026-12-12-input-stack-rebase.json)

- [2026-12-12 Today 内置工具与插件面板下拉框](./2026-12-12-today-and-panel-select)记录脚本和图标来源、手机误展开复现及用户真机验收。[提交映射](./commit-map-2026-12-12-today-and-panel-select.json)

- [2026-12-12 已选图标槽位缩略图](./2026-12-12-selected-icon-slot-preview)记录输入框缩略图、图标主题切换和清空输入的验证。[提交映射](./commit-map-2026-12-12-selected-icon-slot-preview.json)


- [2026-12-12 插件服务、文字处理模式与运行预算](./2026-12-12-foxy-services-input-modes)记录 App 服务授权、schema、输入模式、密钥帧与双预算的本地修订。

- [2026-12-12 字母宏与皮肤库](./2026-12-12-letter-macros-and-theme-library)记录 PR #112–#115 的压缩合入、大小写派发、配对编辑、随机选主题和改名恢复。[提交映射](./commit-map-2026-12-12-letter-macros-and-theme-library.json)

- [2026-12-11 Foxy 查询插件、滚动布局与水彩图标](./2026-12-11-foxy-lookup-compat)记录汉典、百度百科原样内置、固定正文滚动与指定图标的本地修订。[来源与验证摘要](./commit-map-2026-12-11-foxy-lookup-compat.json)

- [2026-12-11 图标槽位预览、水彩 Shift 与笔画灵敏度](./2026-12-11-slot-previews-and-strokes)记录三枚原图、已安装资源的升级，以及 PR #116 的三档距离。[来源与校验](./commit-map-2026-12-11-slot-previews-and-strokes.json)

- [2026-12-11 手机布局编辑器的图标槽位与配对配色](./2026-12-11-layout-icons-and-counterparts)记录逐键图标、自动命名与草稿保存的本地验证。[来源与产物摘要](./commit-map-2026-12-11-layout-icons-and-counterparts.json)

- [2026-12-11 主题库预览与内置皮肤包](./2026-12-11-theme-library-bundles)记录焦糖升级、水彩和普蓝的绑定与导入验证。[来源与产物摘要](./commit-map-2026-12-11-theme-library-bundles.json)

- [2026-12-11 划动笔画灵敏度与慢划识别](./2026-12-11-stroke-sensitivity)记录三档划动距离、慢划与长按的判定，以及恢复旧设置后的页面回归。[提交映射](./commit-map-2026-12-11-stroke-sensitivity.json)

- [2026-12-11 输入控制面堆栈 #96](./2026-12-11-input-stack)列出 P0–P4、诊断开销和主题目录七层改动，链接各层设备回归及整栈验收记录。[提交映射](./commit-map-2026-12-11-input-stack.json)
- [2026-12-11 键盘特效绘制与设置联动](./2026-12-11-keyboard-effects)记录帧调度、实际像素透明度、连续位移及键盘设置的七笔分类提交。[提交映射](./commit-map-2026-12-11-keyboard-effects.json)

- [2026-12-11 键盘样式测试隔离与 CI 复验](./2026-12-11-theme-settings-ci)记录 JVM 失败原因、测试偏好隔离和默认分支提交更正。[提交映射](./commit-map-2026-12-11.json)

- [2026-12-10 键盘样式分组与光效调色盘](./2026-12-10-keyboard-style-follow-up)记录主题设置分组、取色与预览，以及工具栏切换动画的默认值修订。[提交映射](./commit-map-2026-12-10-keyboard-style-follow-up.json)


- [2026-12-10 笔画筛选、主题与输入动效](./2026-12-10-stroke-themes-and-effects)核对 #93、#101–#104 和 #106 的主线提交、行为及验证结果。[提交映射](./commit-map-2026-12-10.json)
- [2026-12-08 输入与控制面分支对照](./2026-12-08-input-control-plane)登记 P0–P4 历史分支关系及各次设备和 CI 验证所用提交；未测结构指标与性能结论边界单独列明。[提交映射](./commit-map-2026-12-08-input-control-plane.json)

- [2026-12-08 虎鹅内联 PNG 图标兼容](./2026-12-08-inline-png-icons)记录 PR #83 的解析、着色、预览与专项验证。 [提交映射](./commit-map-2026-12-08-inline-png-icons.json)

- 万象附加词库目录兼容、文件下拉触摸回归与 GitHub 模型地址迁移见[2026-12-08 万象更新修复记录](./2026-12-08-wanxiang-update-fixes)及[提交映射](./commit-map-2026-12-08.json)。

- [2026-12-08 Tigcitr 主题、图标与字体模块同步](./2026-12-08-icon-font-ui)记录代码 PR #80 的字体集、图标编辑器和三处设置页布局移植；固定提交映射及本轮验证见报告。 [提交映射](./commit-map-2026-12-08-icon-font-ui.json)

- [2026-12-08 双模皮肤与绑定字体](./2026-12-08-theme-bundles)记录 PR #71／#72 的最新变基、批量导入与删除、原字体入口修复、图标分类和兼容边界。 [提交映射](./commit-map-2026-12-08-theme-bundles.json)

- [2026-12-07 剪贴板主线程通知与过期建议](./2026-12-07-clipboard-notifications)记录 PR #77 的发布身份、真实 Room 复制／删除交错及验证边界。 [提交映射](./commit-map-2026-12-07-pr77.json)

- [2026-12-07 字母宏路径和候选交付复测](./2026-12-07-letter-macro-tradeoffs)记录四组万象对照、独立 CPU 采样、字母宏快路径的派发边界和 CI 结果。新增代码提交见 [JSON](./commit-map-2026-12-07.json)。

- [2026-12-06 应用侧性能复核与取舍](./2026-12-06-app-perf-review)记录针对不利帧样本的拆分对照、撤回未证实收益的候选交付试验，以及宏键、绘制、JNI 与测试的分类提交和验证限制。

- [2026-12-06 应用侧候选交付、绘制与 JNI 分配复测](./2026-12-06-app-pipeline-perf)记录候选视图后台合并、文字段宽缓存、JNI 数组复用，以及中文／英文实际收益、不利样本与失败边界；没有将局部优化称为引擎或 SurfaceView 提速。

- [2026-12-06 宏按键与候选高亮的本机对照](./2026-12-06-macro-candidate-perf)保存前阶段本地优化、APK 身份、真实触摸基线、Shift 串键修复和候选组件收益，区分重启边界失败与有效延迟样本；最终分类提交见本次复核页。

- [2026-12-06 共键字母图标与统一缩放](./2026-12-06-shared-letter-key-icons)记录连写标签、九键字母组、主键区的统一尺寸与验证范围。 [提交映射](./commit-map-2026-12-06.json)

- [2026-12-04 有道翻译（网页版）恢复](./2026-12-04-youdao-translate)记录免密钥网页接口、临时匿名会话及本地验证。

- [2026-12-04 点九主题审阅修复](./2026-12-04-ninepatch-theme-review)记录 PR #71 的点九图键帽副标签可见边界、工具栏文字按钮激活态、6 项独立按键/图标/空格配色、悬浮候选点九外框与主题预览更新，以及对照 PR #72 的最新全量验证范围。 [提交映射](./commit-map-2026-12-04.json)

- [2026-12-03 天鹅风格面板](./2026-12-03-swan-picker)记录顶部分类、离线搜索和浮动键盘布局的实现与审阅验证。 [提交映射](./commit-map-2026-12-03.json)

- [2026-12-03 简体中文界面](./2026-12-03-simplified-chinese-ui)记录应用默认资源、中州韵引擎设置、键盘窗口、符号目录与 JS 插件的语言来源，以及验证结果。 [提交映射](./commit-map-2026-12-03.json)

- [2026-12-04 应用内布局与 Rime AI 助手](./2026-12-04-configuration-assistants)记录原生共用会话底座、中州鹅布局 skill、有限配置提案、事务边界和本轮验证限制。

- [2026-12-01 空方案字面输入与空格语言切换](./2026-12-01-no-schema-english-and-space-switch)记录 PR #64 的两条线性提交、直通的门控边界、长按设置入口与 Rime Shift 语义，以及审阅验证和设备限制；完整映射见 [JSON](./commit-map-2026-12-01.json)。

- [2026-12-01 工具链升级与本机验证](./2026-12-01-toolchain-upgrade)记录上游依赖映射、本机 JDK 与 Wrapper 校验、四 ABI/签名/CI 验证及旧工具清理边界。

- [2026-12-01 字母音节标签与单字优先 SDK](./2026-12-01-letter-tabs-single-first-sdk)记录 librime PR #4 压缩合入后的字母音节标签、字面拼写与回退边界、默认关闭且组字结束复位的 `_single_first`，以及 SDK 交付和本轮验证范围。

- [2026-12-01 WebDAV 用户词库同步](./2026-12-01-webdav-sync)记录 PR #62 压缩合入后的设置入口、实际 `sync_dir`、全设备 ID 子目录镜像、冲突/删除规则和安全信任边界；完整提交映射见 [JSON](./commit-map-2026-12-01.json)。

- [2026-12-01 单顶层目录导入兼容](./2026-12-01-single-top-level-import)记录备份与方案 ZIP 的解包规则、恢复交接和暂存事务修正、76 项回归及最终模拟器预检边界。

### 2026-11

- [2026-11-29 内置插件与网页编辑器对齐](./2026-11-29-plugin-web-alignment)登记豆包、LLM 助手、翻译面板和网页编辑器的源码、测试与模拟器安装；区分前轮回归、最终目标测试和用户手动验收。

- [2026-11-29 键面图标、布局编辑器与按键波纹](./2026-11-29-keyboard-editor-ripples)核对 6 笔提交、56 个改动路径及 API 35 模拟器的窗口与像素结果；完整提交映射见 [JSON](./commit-map-2026-11-29.json)。

- [2026-11-29 仓库更名、独立包名与手动发布](./2026-11-29-project-identity)登记 GitHub 与 Pages 地址、应用手动迁移、发布条件和验证边界。

- [2026-11-28 审阅修复分支与文档覆盖](./2026-11-28-review-hardening)逐组核对 21 笔本地修复提交、149 个代码路径与现行说明，补齐使用、协议及本机验证边界；完整提交映射见 [JSON](./commit-map-2026-11-28.json)。该分支尚未合入默认分支或发布。

- [2026-11-27 空格长按、剪贴板收藏与句号键](./2026-11-27-keyboard-clipboard)记录系统输入法与方案选单的区别、收藏过滤的范围、布局键型名称及验证结果；代码提交 `393f5b593` 的文档映射见 [JSON](./commit-map-2026-11-27.json)。

- [2026-11-27 粘滞修饰键编辑与点亮交互](./2026-11-27-sticky-modifier-polish)记录 PR #59 压缩为单提交、抬手确认、点亮配色、方向 / 长按附加动作、键型顺序与 CI 适配，以及本机验证边界；单提交映射见 [JSON](./commit-map-2026-11-27.json)。

- [2026-11-26 EVO 候选排序与两类重置](./2026-11-26-evo-candidate-ordering)记录按方案显式绑定提供前移、后移、重置手动排序与重置自动调频，加载身份与目标保护、真实 EVO 设备回归及本地提交交付边界；代码提交 `2cd8d0f55` 的文档映射见 [JSON](./commit-map-2026-11-26.json)。

- [2026-11-26 水彩／普蓝与常规编辑布局](./2026-11-26-foxy-themes-editor)记录 foxy 新资源、工具栏与按键图标、可选择的常规跨行编辑布局、预览保存及本轮验证边界；功能提交 `b73552da2` 的对应文档见 [JSON](./commit-map-2026-11-26.json)。

- [2026-11-26 粘滞修饰键压缩合入](./2026-11-26-sticky-modifier-key)记录 PR #57 以一个提交合入默认分支、原作者与维护者的贡献、符号/Caps 与文本编辑布局边界、验证证据及临时资源清理；本次单提交映射见 [JSON](./commit-map-2026-11-26.json)。

- [2026-11-25 九键音节栏排序与模糊保留](./2026-11-25-t9-tab-fuzzy-order)记录九键音节标签按跨度降序、同跨度字母序排列，选中 `shen` 后保留模糊派生的 `sheng` 音节，以及 `android-sdk-20261125-3` 的发布、输入法锁更新与设备回归。
- [2026-11-22 提交对照登记](./2026-11-22-code-doc-gap-review)逐条列出 11-16 至 11-22 的 41 个代码提交、对应文档与仍需补写的现行页面；机器可校验的映射见 [JSON](./commit-map-2026-11-22.json)。
- [2026-11-21 MacroKey 应用动作](./2026-11-21-macrokey-app-actions)与[网页编辑器源码对齐](./2026-11-21-web-editor-parity)分别记录 `8bb9fe7a` 的宏选择器新增项，以及网页编辑器按 `899eedbf` 对齐后的验证与未验证范围。
- [2026-11-20 默认分支三 ABI 发布](./2026-11-20-ci-three-abi-release)记录 Commit CI 同时构建 `arm64-v8a`、`armeabi-v7a`、`x86_64` 三种签名包、按 ABI 命名资产与精简 Release 描述，以及本地脚本和校验边界。该页对应的 `c037dc143` 已不在默认分支；现行 [`5fb2acd0`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/5fb2acd0e3d93bf713a8ad68236a1017b9069cdb) 的 Commit CI 为四 ABI，另含 `x86`，差异见[2026-11-22 对照登记](./2026-11-22-code-doc-gap-review#需要更新的现行页面)。
- [2026-11-19 工具栏内嵌建议退出](./2026-11-19-inline-suggestion-exit)记录内嵌自动填充建议态的最左侧按钮改为返回箭头、单次编辑会话内的退出语义，以及本机缺少自动填充提供方时的设备验证边界。
- [2026-11-18 空格标签与键盘状态修复](./2026-11-18-space-label-deferred-rebuild)记录直接进入 `fx-rime-only` 的五项 review 修复、测试与 APK 门禁，并明确本次未重新宣称真实按住空格设备回归。
- [2026-11-17 按键图标主题与成套主题](./2026-11-17-key-svg-icons)记录 `feat/key-svg-icons` 分支的六个提交；同名提交已于 11-19 以 `8e6749c9`…`577872dd` 进入默认分支。
- [2026-11-16 音节筛选与模糊拼写修复](./2026-11-16-syllable-fuzzy-filter-fix)记录 `android-sdk-20261116-2` 的源码、SDK 交付与默认分支重写为 `f340e09a`；现行 SDK 锁已再更新为 `android-sdk-20261120-1`。
- [2026-11-15 Foxy API 配套 PR 二次审阅](./2026-11-15-js-foxy-review)记录代码 PR #39 与文档 PR #40 的审阅修改、JVM 与 APK 门禁，以及未运行的设备回归。
- [2026-11-15 引擎 SDK 换版与日志开关](./2026-11-15-engine-sdk-spdlog)。
- [2026-11-14 后端职责分批拆分](./2026-11-14-direct-rime-responsibility-splits)与[发布状态拆分](./2026-11-14-direct-rime-publication-state)。
- [2026-11-13 后端展示与维护重构](./2026-11-13-direct-rime-backend-seams)；同日[JS 插件工具整合](./2026-11-13-js-plugin-tools)。
- PR #32 系列：[2026-11-12 首次输入延迟研究](./2026-11-12-pr32-latency-study) → [审阅修复与范围调整](./2026-11-12-pr32-review-repair) → [2026-11-14 分支与指引对齐](./2026-11-14-pr32-alignment) → [候选修复与文档压缩合入](./2026-11-14-pr32-squash-merge)。
- [2026-11-12 万象 EVO 方案排查](./2026-11-12-evo-profile-diagnosis)。
- [2026-11-07 提交分类整理](./2026-11-07-history-squash)记录从 AI 助手接入开始的 28 条提交如何归并为 7 组，提供完整旧新 SHA 与说明对照，并解释版本计数变化。此前报告继续按原提交保留验证证据。
- [2026-11-06 设备反馈修复](./2026-11-06-device-fixes)记录临时用户库导致的同步失败、键盘取色、剪贴板浮动编辑、布局折叠、主题卡片及下载前清理的处理与验证边界。
- 2026-11-06 另有[引擎同步与输入修复](./2026-11-06-engine-input-fixes)、[远端重放与功能复核](./2026-11-06-remote-review)与[界面一致性复核](./2026-11-06-ui-consistency)。
- [2026-11-05 远端核对](./2026-11-05)：后续 21 个提交与现行手册校准，原始映射见 [JSON](./commit-map-2026-11-05.json)；同日[本地复核与构建](./2026-11-05-local-review)。

### 2026-10

- [2026-10-30 核对基线](./2026-10-30)：以 `fx-rime-only@81ce9357` 为事实源，覆盖直连接入后的 55 个提交与此前 261 个继承提交，原始映射见 [JSON](./commit-map-2026-10-30.json)。

## 记录约定

- 每轮核对新增一篇 `YYYY-MM-DD-*.md`，写明代码事实源、文档基线和查证边界；在本页与维护侧栏“代码与文档对照”登记。
- 逐提交核对同时提交 `commit-map-YYYY-MM-DD.json`，同日多份可用 `commit-map-YYYY-MM-DD-主题.json`。`base`、`head` 为完整 SHA，`commits` 按时间顺序到 `head` 结束，每行含 `sha`、`subject`、`files` 与 `documentation`（文档源文件路径）。`docs/scripts/check-doc-catalog.mjs` 会校验 SHA 格式、去重、末行等于 `head`，并要求每条提交至少对应一个目录正文页。历史映射附列的导航源码、本份 JSON 和 JS 插件公开参考文件也会检查是否存在。
- 对照页记录的提交后来被改写或未留在默认分支时，在页首加引用块：`> **后续更正：** 现行代码为 <sha>，差异……`；已合入的分支记录用“后续复核”。原文与验证结论不改。
- 新增或改名现行功能页时同步[覆盖表](./feature-coverage)；文档迁移规则见[维护约定](/maintainer/documentation)。
