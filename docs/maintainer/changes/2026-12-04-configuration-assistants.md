# 2026-12-04 应用内布局与 Rime AI 助手

本轮参照 Foxy 的两类配置助手，为中州鹅增加共用的原生会话底座、布局编辑器 AI 标签页和 Rime AI 助手。此页记录工作区实现与验证条件；不表示已经提交、合并或发布。具体操作以[应用内配置助手](/features/configuration-assistants)为准。

## 对照基线

| 对象 | 本轮起点 | 范围 |
| --- | --- | --- |
| 应用代码 | `ea4483e8f000c750c376439187e4953277fb19d6`，`Zhongzhou-Goose` | 本轮新增和修改尚在工作区，没有新增提交 SHA |
| 文档 | `054f158a065cc33439effc2b8ae0d1c9ba2191f7`，`docs` | 使用独立 docs worktree，不在代码仓新建 docs 目录 |
| 布局语法 | 中州鹅专用 `zhongzhou-goose-layout` skill | 随 APK 打包 skill 与引用资料，SHA-256 清单用于校验；构建不依赖维护者私有目录 |
| 参考实现 | 本机 Foxy `0.0.1-427fed0a` | 参考交互与能力，不沿用其布局 schema、桌面路径或仅限原 APK 分发的知识资产 |

本轮没有形成新的逐提交区间，因此不生成虚构的 commit-map 或把基线 SHA 当作新增类的来源链接。现行入口登记在[功能与源码覆盖表](./feature-coverage)。

## 实现边界

- 两个配置助手共用 HTTPS 端点、模型、协议和宿主加密保存的 API 密钥，布局与 Rime 历史分别保存。原生设置和授权与工具栏 JS 文本助手隔离，首次发送前确认精确主机及发送范围。
- 共用底座支持 Chat Completions、Responses 与 Anthropic Messages 的流式回复、有限读取轮次、取消和迟到结果拒绝。历史仅保存用户问题与助手正文，不恢复可执行提案。
- 布局入口与按键编辑、键盘结构并列。系统提示实际加载中州鹅 skill 本体和格式、键型、动作规则；有限结构化操作先在候选上整包校验，再预览并显式应用为可撤销草稿，继续沿用原保存流程。
- Rime 入口位于中州韵引擎设置，并可搜索直达。页面绑定当前 profile 与 canonical 目录，限制根部非词典 YAML；全文读取、原始字节哈希、文件清单与配额在提案及 owner 提交时复核。
- Rime 确认应用后仍由原 owner 的维护事务执行 stop、文件事务与 restart；失败沿既有回滚路径处理。读取保留 BOM 和原始换行，预览明确标记换行格式变化。
- 模型资料、配置注释和历史不构成工具授权。两类工作区不跨写，YAML 可解析不等于 Rime 语义、部署或实际输入已验证。

## 验证记录

| 检查 | 本轮实际结果 |
| --- | --- |
| 目标 JVM 回归 | 60 份 JUnit 报告、562 项测试，失败 0、错误 0、跳过 0；其中新增配置助手相关 11 类共 55 项 |
| ARM64 Debug | `testFxDebugUnitTest` 与 `assembleFxDebug` 统一执行，`BUILD SUCCESSFUL in 2m 19s` |
| APK 白名单与对齐 | `verify-direct-rime-apk.py` 通过；22 个 dex，仅包含现行三项 native 库，ARM64 16 KiB 对齐 |
| 原生链接审计 | `audit-direct-rime-link.py` 对照本次 Debug 构建目录和固定 SDK 通过；7 项静态依赖匹配，无退役 Fcitx 符号 |
| 专用 skill | 随包的 14 份文件与源目录 SHA-256 一致，`sync-layout-assistant-skill.py --check --source` 通过 |
| 文档站五项门禁 | 构建、链接、历史完整性、目录及真实搜索索引检查全部通过；357 页、35431 条链接、5326 项资源引用，错误 0 |
| 文档补充检查 | 证据目录、固定源码覆盖路径及两仓库 `git diff --check` 通过；本轮新增类仍标为工作区实现，不冒用旧 SHA |

JVM 范围包含两个助手的协议、设置、取消竞争、历史、布局补丁／预览／草稿状态／编辑网格／视口，以及相关布局编辑、文本编辑面板、Rime 维护事务、YAML 配额和设置搜索回归。它验证离线夹具与当前源码行为，不代表实际服务回答质量。

本次未提交工作区的 Debug APK SHA-256 为 `7de0288b0df9971d1330ad5594984165b0211b552c7e6f40bf88d824d0e3d290`。文件名所带基线提交号不是本轮新增实现的提交号。

提示词对照中，将原来分散的读／写互斥要求集中为解释、取证、提案三态，并补入选中键到行列操作的定位示例和完整读取、原始哈希、整文件提案之间的关系。原提示词已有的完整读取约束继续保留；没有实际模型 A/B 对照，因此不宣称回答正确率已提升。

## 尚未覆盖

本轮没有授权安装或改写唯一的 `rime` 模拟器，也未向实际模型服务发送配置。设备上的视觉、系统返回、旋转、真实模型回答质量和真实 native 部署仍需后续验证；离线网络夹具、源码审阅和构建结果不能替代这些检查。

## 相关页面

- [应用内配置助手](/features/configuration-assistants)
- [布局编辑器](/features/editor/layout-editor)
- [中州韵引擎设置](/features/rime-enhancements)
- [正确性契约](/maintainer/implementation/correctness-contracts#应用内配置助手)

## 后续设备复核（2026-12-04）

本节补记首轮交付后的设备复核，不改写上方首轮验证与当时“尚未覆盖”的状态。

| 检查 | 本次结果 |
| --- | --- |
| 目标设备 | 唯一 AVD rime（emulator-5574），Android 15 x86_64；未创建或切换模拟器 |
| 安装状态 | io.github.sandyyur.zhongzhougoose.debug 仍安装，versionCode 114、versionName nightly-0.1.3-907-gea4483e8f-20261201-100500-0-gea4483e8f |
| Android 设备回归 | :app:connectedFxDebugAndroidTest 最终 XML 为 2 tests、0 failures、0 errors、0 skipped；布局编辑器和 Rime 助手两用例均通过 |
| 布局助手 | 在第三标签选中按键后切走再点同一按键会回到按键编辑；离线提案生成实际改前／改后键盘预览，应用为草稿后一次撤销恢复，JSON 文件字节不变 |
| Rime 助手 | 显示当前目录与目标；连接配置可展开、触达后收起，密钥输入框为空，空闲时取消按钮禁用；用例无网络调用 |
| 实际截图 | 改前／改后预览图 1014×1590，SHA-256 c4f9a776d9168013bedf29d59500ccce2051999cbcf35dd62edfb72da316d2de；全屏图 1080×2280，SHA-256 94333219cfb8b64dcbaec1e44359cecf8b54bf2d7c4b15ec67262373b7192106，均位于本机 .verify/configuration-assistants-device-20261204-0248/device-evidence-after/configuration-assistants/assistant-device-6078df25-526a-4100-a623-6589ba717982/ |
| 屏幕设置 | 已恢复并复核：accelerometer_rotation=1、user_rotation=0、font_scale=1.0、secure.navigation_mode=0 |
| 真实模型／部署 | 未调用真实模型 API；未执行 native Rime 部署或真实配置写入，回答质量仍由用户手动复测 |

### 复核中修正

- 助手面板按实际测量的固定区域高度分配正文视口：空间足够时仅对话正文独立滚动，短窗口／大字号时改为整页单一滚动；Rime 目标与说明卡片也纳入此滚动区，避免横屏、输入法和字号放大时遮住配置与操作。
- 布局编辑器从结构页再次点当前按键时先切回按键编辑页；键盘分割高度读取同一个实际 owner，确保预览高度与编辑目标一致。
- Rime 提交在 stop 后恢复旧事务，再于任何新写入前重新核对目标、完整原始哈希与配额；这样旧 journal 的回滚结果不能被先前准备的 payload 覆盖。
- 旋转时仅保存连接草稿和问题文本，密钥、网络请求和提案不恢复。设备截图等待逻辑也从 onDraw 内移除监听改为绘制后清理；最终设备测试通过。

### 设备数据核对

测试前清单于本机时间 04:21 记录 10 个配置文件和 6 份 shared_prefs。随后 04:24 有一次失败的 connected AndroidTest 调用没有传入 -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true；这一运行会在测试后卸载 APK，和其后私有数据变化的时间吻合。后续测试均带保留参数。当前证据支持将此前卸载型运行视为数据损失的可能原因，但不能证明它是 conf/rime-data-dir.conf 与 ButtonsLayout.json 消失的唯一原因。

最终对照中，8 个仍存在的用户键盘布局哈希与测试前一致；conf/rime-data-dir.conf 和 ButtonsLayout.json 已不存在。失败运行残留的 TextKeyboardLayout.assistant-device-104652b4-e7b5-4760-94c5-cb54b12b381e.json 经确认只有测试用 a/b 按键，先以 SHA-256 0baef62ca4a32ba3cdb66a33fddfe91ecb9dcbfd82f5763a0cbf6ee0e487736b 保存副本，再只删除这个 UUID 夹具。旧归档中上述两份配置的哈希均与测试前不同，因此没有用旧内容覆盖；本机哈希清单和夹具副本保存在 .verify/configuration-assistants-device-20261204-0248/。

shared_prefs 从 6 份变为 3 份：bundled_presets.xml 哈希相同，应用主偏好与 js_voice_plugins.xml 哈希改变，icon_theme.xml、js_app_permissions.xml、js_voice_host_permissions.xml 不在当前目录。连接配置／权限相关私有偏好没有可验证的原字节备份，不从较旧且哈希不符的归档恢复；模型连接资料可能需要重新检查。当前模拟器保留安装状态，系统显示设置恢复到测试前值。preferences-final.sha256 与 layouts-final.sha256 保存本次对照结果。

上述数据差异是这次设备回归过程中的环境事故，不能归为助手功能的测试通过项。首轮设备回归已覆盖的行为仍以哈希与 JUnit 证据为准；真实模型和真实 native 部署保持未验证。BUILD SUCCESSFUL、源码审阅或离线 fixture 均不替代这两项验证。

## 布局助手主预览与标签滚动复核（2026-12-04）

后续按用户要求调整布局编辑器的页面结构：键盘预览仍固定在编辑器原位置，三个标签紧随其下并放入原属性滚动区；上滑时标签和当前页面内容一同移出视口，原键盘预览不随内容滚动。AI 标签使用同一份主键盘预览视图；离线提案应用到草稿或撤销后，预览管理器重建实时键盘。

| 检查 | 本次结果 |
| --- | --- |
| 单元测试 | `:app:testFxDebugUnitTest --tests org.fcitx.fcitx5.android.ui.main.settings.behavior.editor.KeyboardEditorWorkspaceTest` 通过；新增视图断言覆盖标签位于预览下方、AI页仍显示主预览、滚动标签离屏而预览固定及切回编辑页 |
| 唯一设备 | `rime`（`emulator-5574`，Android 15 x86_64）；Android Test 使用 `android.injected.androidTest.leaveApksInstalledAfterRun=true` |
| Android Test | 助手设备回归 XML：2 tests、0 failures、0 errors、0 skipped；离线夹具检查应用提案后实时键盘视图重建、撤销后恢复、布局 JSON 字节不变 |
| 主预览画面 | `layout-preview-after-apply.png` SHA-256 `1f95acb9d009c06c89b3d8d444f83e51a6f8277a1c1142889b595c4396f4d95f` 显示测试键的副标签为 C；`layout-preview-after-undo.png` SHA-256 `05cab3e783b0d9ad7ca0366f4a8c1af6c231ccb07d69dd3b7e0d0ad41fda027e` 恢复为 A |
| 标签与提案画面 | `layout-proposal-screen-latest.png` SHA-256 `b6b9616c73ed5a9b2556b4f3aa25ceaa7054ee5b779e0d93fa0cac6adaa15fee` 显示AI标签下方保留编辑器主键盘预览，并能继续浏览提案预览 |
| 限制与数据 | 全程未调用真实模型 API；仅操作UUID隔离的临时布局夹具，测试最终删除该文件；APK 保持安装，未清除设备数据；方向、字号和三键导航恢复至已记录基线（accelerometer_rotation=1、user_rotation=0、font_scale=1.0、navigation_mode=0） |
| 设备数据哈希 | 9个布局文件与本轮开始前的最终清单全部一致。3个现存shared_prefs文件中2个与最终清单一致，`io.github.sandyyur.zhongzhougoose.debug_preferences.xml`不同；其mtime为07:57:52（与connectedTest时段重合）。现存证据只包含哈希，没有该版本的内容副本，故保留现状并标记来源未确认，不宣称偏好未变化 |

截图、XML 与校验清单均保存在本机 `.verify/configuration-assistants-device-20261204-0248/`，不纳入应用资源。设备截图只证明本次离线测试页面状态，不证明真实模型服务输出。

## 下午界面与真实模型复核（2026-12-04）

本节补记下午的界面调整与复测，证据保存在本机 `.verify/assistant-ui-20261204-1521/`。上方各轮记录继续保留其当时条件；下表分别说明本次离线回归与真实模型调用的实际覆盖。

### 界面调整

- 助手正文支持原生 Markdown 显示，包括标题、列表、强调、引用、行内代码、代码块与表格；代码和表格可横向滚动，文字可选择复制。链接需用户点击，不自动加载远程媒体。
- 发送、保存与应用使用主操作样式，取消与清除使用文字操作；清空历史和清除共用密钥均需再次确认。
- 问题输入区保持 1–4 行稳定高度，长文本在输入区内部滚动，并禁止横屏全屏提取输入。输入、发送／取消、应用提案和草稿撤销留在底部操作区。
- 布局提案先应用为草稿，底部撤销沿用原编辑历史；有未保存草稿且可撤销时才显示，忙碌期间禁用。真正写入仍需编辑器顶部保存。
- 两个页面使用独立标题栏：向上滚动正文收起标题，向下滚动即可立即回显，无需先回到正文顶部。模型连接和清空历史跟随助手正文滚动。

### 本次实测

| 检查 | 实际结果与覆盖 |
| --- | --- |
| 目标 JVM 回归 | 14 份 JUnit 报告、80 项测试，失败 0、错误 0、跳过 0 |
| 唯一设备回归 | 唯一 `rime` AVD，API 35 x86_64；1 份 connected AndroidTest XML、2 项测试，失败 0、错误 0、跳过 0；运行保留 APK 安装状态 |
| 输入法下的操作区 | 输入、发送和底部草稿撤销完整可见；离线提案应用到草稿后撤销，布局文件字节不变 |
| Rime 标题与滚动 | 实际上滑时独立标题消失，正文尚未回顶时下滑立即回显；模型连接和清空历史随正文滚动 |
| 真实布局模型 | 请求将 `SpaceKey` 的 `label` 改为 `AI-Test`，收到通过提案校验的结果；没有应用到草稿或保存 |
| 真实 Rime 模型 | 只读 `wanxiang.custom.yaml` 并解释 `menu/page_size`；已核对最后两条历史为中文 Markdown 正文，无配置操作 |

这两次真实模型调用分别覆盖了布局提案生成与 Rime 只读解释；本次没有执行真实模型提案的保存或 native Rime 部署，不能由此推断实际输入效果或回答正确率。

针对本次回答暴露的语义边界，Rime 系统提示补充了两点：`menu/page_size` 控制引擎候选分页大小，手机候选栏的显示与交互仍受前端控制，布局 JSON 不负责候选栏；源文件存在也不证明当前部署已生效。这些是提示约束调整，没有进行模型 A/B 对照，不宣称调整效果已经验证。

### 草稿与收尾限制

用户原有的四行未保存布局草稿已保留完整安全副本，SHA-256 为 `4827ae1566c46fe0d36e8f8e48f139aee9436eef1155f7afa81105100e3e3ebc`。临时测试 helper 的恢复内容与原文件校验通过，但测试进程退出后编辑器未保活，不能视为恢复成功。随后通过正常界面恢复时观察到设备页面另有切换和滚动，为避免操作冲突停止点击；本轮收尾时没有将这份草稿恢复到当前编辑器，也没有替用户保存布局。临时 helper 源码已从仓库移除，安全副本继续保留在本机验证目录和设备应用缓存中。

最终数据清单对照为 9 个布局配置文件全部 SHA-256 不变。4 个偏好文件中，配置助手历史与应用主偏好文件变化，另 2 个不变；本轮包含真实问答与设置／编辑器操作，不宣称所有偏好保持不变，也不将未能确定来源的偏好变化归因为某个单一动作。显示设置回到本轮基线：自动旋转 `1`、旋转角度 `0`、字号 `1.0`、导航模式 `2`。

下午最终复核的 x86_64 Debug APK 的 SHA-256 为 `417a349a4b7f5155186712bcb96c9099d8b652c10b30b5e534b83214a7ab09b5`；构建基于代码 `30baed0cd671d3c0cee6fa47ef6b02572ea55411` 加本轮未提交界面修改。重新针对这份 APK 核验白名单、16 KiB 对齐与实际链接输入，22 个 DEX、3 个原生库和 7 项静态预构建依赖的审计均通过。它与上方早前轮次的 APK 是不同产物。

本轮代码与说明继续更新既有 [代码 PR #69](https://github.com/SandyYuR/Zhongzhou-Goose/pull/69) 和 [文档 PR #70](https://github.com/SandyYuR/Zhongzhou-Goose/pull/70)。真实模型仅覆盖本节列出的两个请求，未执行真实 Rime 写入／部署，也未作提示词效果对照。

## 晚间撤销与差异审阅复核（2026-12-04）

本节记录下午界面复核之后的新增修改；上文的产物、覆盖限制、失败与数据记录保持当时含义，不由本节覆盖。

### 最终交互与事务

- 两助手首次应用只保留底部入口，回复与 diff 上方不再重复放置应用按钮。状态最多两行，右侧为紧凑撤销；撤销回到提案完整原始状态后，只在最后一条回复末尾提供重新应用，底部不再重复。新请求、解释性回复、重开页面与失效目标均不能重放更早的修改。
- 布局仍先写草稿，撤销沿原编辑历史；提案保留不可变结果与完整原始状态，不重新执行位置型操作。历史恢复只有在文档与目标完整匹配时，才恢复由应用内部清掉的原选择。短窗口为主预览保留缩略区域，并保证正文仍有正高度。
- Rime 增加最近一次成功保存的内存撤销记录，保留原字节、原清单及该次新建文件；应用后完整清单与哈希必须一致，才能进入 stop → 旧事务恢复 → 重新验证 → 反向事务 → restart。仅能删除该次新建且未漂移的文件；撤销部署失败回到应用后状态，记录不从对话历史恢复。
- 两助手的差异采用红绿行底、增删标记及 JSON／YAML 语法前景；布局改为带 3 行上下文的多段统一 diff，保留前后原生预览。对象字段排序避免产生伪差异，数组顺序与实际改动保留；搜索有界，超出搜索预算使用完整保守差异，语法预算超限降为纯文本。

### CI 与独立审阅整改

完整 Lint 曾报 2,023 个错误：2,022 个 MissingTranslation 源自本次引入的不完整简体中文限定目录，与项目默认中文资源约定冲突；另 1 个 WrongConstant 源自换行策略常量。整改将助手中文资源放回默认 values，移除重复限定目录，并使用正确的 LineBreaker 常量；API 兼容改用 UserManagerCompat，未关闭检查、增加 baseline 或改变最低 API。

现有 PR 的层名审阅修复与运行时解析保持一致，覆盖裸层名、保留前缀及跨布局完整层名。独立复审另外发现 Rime 旧式 hunk 会使后续文件头被误染成增删行，以及 YAML 序列映射块文本会影响后续同级字段；两项均已修正，补充实际多文件提案到着色器的接线回归，以及普通 YAML／diff 的块标量回归。

整合全量 JVM 实际执行 417 份报告、3,389 项测试，失败／错误／跳过均为 0。上述最后两处小修后，再执行所有受影响的 4 个测试类，共 42 项，失败／错误／跳过均为 0；两批结果分开记录，不将定向回归称作另一轮全量运行。

最终完整 `:app:lintFxDebug` 于 18:21 刷新 XML 报告，11 分 12 秒执行成功：错误 0、警告 639；没有将警告计为零或跳过任何检查。代码在设备出包前固定为 `1ae76177ff948c7168902bfc8fd66e2ea4d4efcd`，后续产物与设备记录以实际摘要核对。

### 唯一设备、产物与数据

设备仍为唯一的 rime／emulator-5574（AOSP API 35，x86_64）。本轮 connected 任务同时构建 Debug 与测试 APK，3 分 27 秒成功；实际 JUnit 为 1 份报告、3 项测试，失败／错误／跳过均为 0，明确启用 leaveApksInstalledAfterRun，应用保留安装。

- 布局用例通过真正的面板按钮执行应用 → 撤销 → 最后回复重新应用 → 再撤销，保留选中键的原始状态；主预览由 A 更新为 C 并可恢复，布局文件字节始终不写入。IME 长问题下输入、发送与撤销均检查完整可见区域。
- Rime 只读用例覆盖当前目标、连接折叠、密钥不回填及 IME 发送区。新增原生用例在当前活动 profile 的同一目录创建唯一 UUID、非 schema 的 YAML，经 Activity → Workspace → owner → 原事务保存与部署，撤销移除该次创建文件，最后回复重新应用并再次撤销；每次核对目标、成功凭据和完整配置清单／哈希，最终与原始清单一致。未切换用户 profile、修改既有配置或调用模型。
- APK 与设备实际安装的 base APK 摘要相同：
  `e86044813f545261cdde378a8e36b801dff0af9dbcca608cf3a2b7518c0bfb57`。出包与原生链接门禁通过：22 个 dex，仅 3 个允许的 native 库、16 KiB 对齐，7 个静态引擎依赖完成链接审计。

本轮新基线与结束比对：9 份布局文件名称与哈希均相同；4 份偏好 XML 中 2 份相同，主偏好及 JS 宿主设置两份字节哈希变化，不能据此宣称所有设置字节不变或唯一归因。临时连接仅暂存并逐项恢复 5 个普通字段，测试不调用密钥写接口。显示与默认 IME 均保持本轮基线：自动旋转 1、方向 0、字号 1.0、手势导航 2、默认中州鹅 Debug IME。

### 可公开的界面证据

以下均来自本轮合成夹具。JSON／YAML 图为设备上的原生组件实际绘制；布局图显示撤销后的末条重新应用入口；Rime 图裁取真实保存后的底部区域，排除既有对话，未重绘操作控件。

- [浅色 JSON 局部差异与语法颜色](/images/configuration-assistants-json-light-20261204.png)，SHA-256 `43ac5604a91e48cc34b832bf11bbe51d4f672d9f2713d607fadee0b9ed1edcd2`。
- [深色 YAML 差异、键值与注释颜色](/images/configuration-assistants-yaml-dark-20261204.png)，SHA-256 `5eae72eccff63057f10139fcb351a8eb8965f3ca066569980677153a9c93d2d0`。
- [布局末条回复重新应用入口](/images/configuration-assistants-layout-redo-20261204.png)，SHA-256 `d9e3a270f9467d6ccdab0becd7faa23041b8124bb095d36d2420b7ffc9b61483`。
- [Rime 保存后的紧凑撤销区](/images/configuration-assistants-rime-undo-20261204.png)，SHA-256 `abeb89374f0adcdd77142b8886f3614abd551903046622533790947b4e2d84f0`。

本轮文档站构建成功。链接检查覆盖 359 页、36,054 个链接与 5,356 个资源；历史完整性核对 64 页、13 份报告、83 个原文件；目录 306 篇、46 条保留路由；搜索核对 8 个查询、5 个范围、3,017 个索引条目。证据清单 58 个附件根目录及代码覆盖 1,770 条路径检查均通过，各项错误为 0。

托管 CI 已完成：代码 head `1ae76177ff948c7168902bfc8fd66e2ea4d4efcd` 的 Debug 构建（含 Android Lint）、JVM、完整前端触摸与引擎测试、android_smoke 和 prototype 均成功，ARM64 前端出包按条件跳过。文档 head `7f408829e72c853d3523cfcca4e49a0b25306740` 的 build 成功，deploy 按 PR 规则跳过。GitHub 的 Codex 新轮自动复审因账号审阅额度上限未完成，不能记为复审通过；既有层名意见已修正，本轮另有独立只读复审与对应回归。此前真实模型仅覆盖上节记载的两个请求，本轮新增撤销／差异验证没有新增真实模型调用，也不据此宣称提示词效果提高。
