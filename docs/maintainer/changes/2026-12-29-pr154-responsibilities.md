# 2026-12-29 PR #154 布局、外观与资源职责复核

> 后续更正：本页为前轮核对与机械检查的历史结果，不代表配套语义已完整。后续责任链重审发现原生复制／改名／传输兼容、网页资源及入口、现行说明漏项，见[PR #154 配套责任修正](./2026-12-29-pr154-responsibility-fixes)。不将本页当时通过的构建或路径登记作为这些问题已关闭的证据。

本轮只在本地 `docs` 工作区修订用户功能页、手册和来源映射；不代表站点已发布或产品已验收。

## 固定来源与范围

- 文档基线：`docs@4f127a584c6476cf8fe038fd4111a6366507875d`。
- 中性上游行为基线：`Zhongzhou-Goose@a3d9822dac279b66bfc97f58fc2913915de63ba8`（PR #154），父提交 `6c2b47cf46b2456f2bc86fb513ff4f507b1fe9d1`，内容树 `630a915889d350350fd7d9802677471108700886`。逐提交路径与页面见[提交映射](./commit-map-2026-12-29-pr154-responsibilities.json)。
- 只读参考：本地 FX 工作区的固定 `eecd56e4` 基线；不把该工作区尚未合入的修改、专属身份或额外开关写为上游能力，也不继承其他代理本轮测试结果。
- 当前功能的固定源码链接集中在[覆盖表](./feature-coverage)；本页保留本轮核对边界。历史日期页、冻结原站和既有验证原件不改写。

## 文档覆盖与核验结论

| 主题 | 核验后的文档行为 | 源码证据入口（固定提交见覆盖表） |
| --- | --- | --- |
| 职责分离 | 布局负责键位、元数据与切层；外观负责配色、背景、键帽；主题只单向绑定字体／图标，不切换布局或音效 | `ThemeResource`、`ThemeManager`、`ThemeFragment`、`CurrentLayoutSource` |
| 方案与子布局 | 套装绑定按方案 ID 保存；子布局优先 ID、兼容名称再回退默认，数字／编辑选项取当前方案实际生效的套装 | `SchemaKeyboardBindings`、`TextKeyboard`、`CurrentLayoutSource` |
| 对象操作 | 文件内重命名、复制、粘贴携带普通／分体、元数据和依赖；同名不静默覆盖，循环、缺依赖与引用冲突阻断 | `LayoutObjects`、`LayoutClipboard`、编辑器结构操作 |
| 用途模板 | `数字`、`editor`、`text_editor` 经布局管理／编辑器原生入口主动新建为草稿，保存才落盘；读选项不建文件，不改变套装选择 | `LayoutPurposeTemplates`、`TextKeyboardLayoutProfileManagerActivity`、`TextKeyboardLayoutEditorActivity` |
| 通用 T9 与筛选 | T9 是布局形态，普通／T9 按键分开保存；候选筛选按 owner 继承，独立于辅助栏开关，笔画仍为首字筛选 | `LayoutDataManager`、`CandidateFilterSource`、`TextKeyboard` |
| 图标 | 大写沿用旧槽，小写专槽缺图回退旧槽；`dark_icons` 为基础非空槽提供内联 SVG 深色覆盖，原生编辑器保留覆盖但无独立深色编辑入口 | `IconTheme`、`IconThemeManager`、`IconThemeEditorActivity` |
| 资源回退 | 图标主题与字体集分别按绑定／全局解析，不把「按项」扩成槽位或字体用途逐字段叠加；全局选择不被临时绑定覆盖 | `ThemeResourceBindingTest`、`FontSets`、`DefaultFontProvider` |
| 默认与预设 | 新装 Pixel 浅深外观、默认内置键盘；社区布局安装不按首项自动选用。万象IME 替换已核实原版旧预设，用户改件保留 | `ThemePrefs`、`BundledPresets`、万象IME JSON |
| 水彩与普蓝 | 水彩只新增 `key_main_font` 专用字体，`key_alt_font` 仍用图标字体；普蓝保留原浅色并新增深色 | 两个 `.tgskin` 内的 `fonts/fontset.json`、manifest 与主题定义 |
| 导入、备份与快照 | 输入布局整体校验后导入；保存校验、原文件备份、原子写入。WebDAV 手动布局快照独立确认、保留同名不同内容原件，不加入词库自动同步 | `LayoutTransferValidation`、`LayoutDataManager`、`LayoutSnapshot`、`WebDavSyncActivity` |
| 助手 | 模板由原生创建后再选当前 entry；不新增跨条目操作。Rime 知识依据实际 EVO 家族，不按普通／EVO 方案名或内置／外部来源简单推断 | `LayoutAssistantPatch`、`RimeAssistantActivity`、`DirectRimeEngineOperations`、`RimeEngineStore` |

## 清理的过期描述

- 移除仍把「万象数字盘」写为现行独立选择的说明；旧 `@wanxiang-number` 偏好按自动解释。
- 移除主题卡片「使用配套布局」及选主题自动换键位、自动改 Gboard 键形的说明。
- 移除文本编辑设置页旧「编辑文本编辑布局」快捷入口；改为布局管理里选实际套装／条目，缺项主动创建模板。
- 不再称字母同一槽只能同时覆盖大小写；补充小写专槽和深色覆盖的实际边界。
- 不把水彩主字体扩大为候选、注释或预编辑字体，不把绑定解释为全局字段混合。
- 布局缺失资源在该固定主线仍会由安装器补装；未把字体集删除／重命名的防重装标记扩写成布局也有同样能力。

## 本轮本地验证

| 检查 | 本轮结果 |
| --- | --- |
| `npm --prefix docs ci` | 安装成功；沿用锁文件，未升级依赖。安装器报告既有 8 项漏洞（2 moderate、5 high、1 critical），未执行自动修复 |
| `npm --prefix docs run build` | 通过：367 篇目录正文、46 条保留路由；仅有大于 500 kB 的 chunk 提示 |
| `python3 docs/scripts/check-links.py` | 通过：420 页、60,227 个链接、6,205 个附件链接，0 错误 |
| `python3 docs/scripts/check-legacy-docs.py` | 通过：64 个恢复页面、13 篇维护报告、83 个原文件及原始归档校验 |
| `node docs/scripts/check-doc-catalog.mjs` | 通过：367 篇文档、244 篇维护文档、50 个现行功能页；205 个原页面完整登记 |
| `node docs/scripts/check-doc-search.mjs` | 通过：8 组查询、5 组范围检查；805 个现行索引文档，0 错误 |
| `python3 docs/scripts/check-evidence-index.py` | 首次检查发现本轮 JSON 未列入逐文件证据节；补登记后通过，0 未登记目录、0 错误 |
| `python3 docs/scripts/check-coverage-sources.py --code-dir /tmp/zz-main-baseline29` | 通过：2,202 个源码路径、194 个链接路径、0 个现行问题；保留 1 条历史缺失路径警告 `tools/resolve_evo_sources.py`，未改旧记录 |
| `git diff --check` | 通过 |

真实构建页面在本机预览：412 px 手机宽度查看布局页，发现新增粗体标记需空格，已修正；1440 px 桌面宽度可读取主题页 DOM 与新章节锚点，但当前 WebView 截图为白屏，未据此宣称桌面视觉验收通过。未验证完整搜索键盘交互。最终小幅文字与证据登记修订后再次执行全部门禁，结果以本轮报告的最终复跑为准。

## 未验证与不承诺

未构建 APK、未运行 JVM／Android 仪器测试、未在真机执行模型提案、资源切换、升级迁移或 WebDAV 上传下载；不声称这些已验收。未验证线上网页部署与本轮并行网页工作区的最终功能；网页兼容提示只约束当前上游协议，不宣布网页新能力已发布。未改搜索实现，浏览器检索键盘交互仍需发布前人工回归。

宏笔画动作、普通数字盘跨行网格、独立深色图标编辑及新增背景编辑能力不在本轮现行功能承诺内。原有文本编辑网格和外观背景编辑仅按其既有适用对象说明。
