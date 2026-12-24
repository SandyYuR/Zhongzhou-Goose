# JS 插件宿主与开发接口

本页描述中州鹅当前宿主。安装与账号配置请先看[JS 插件使用指南](/features/voice-input-js)；Foxy 英文原文只作接口来源参考，差异以本页及源码为准。

[2026-12-14 JS 工具与键盘手势](../changes/2026-12-14-foxy-dialog-gestures)记录本轮工作树的接口变动和设备验证。服务、文字处理与执行预算见[12 月 12 日记录](../changes/2026-12-12-foxy-services-input-modes)。早期 Foxy API 对齐见[11 月 15 日配套 PR 审阅记录](../changes/2026-11-15-js-foxy-review)。

<span id="js-app-test-branch"></span>

## JS App 与 AI 助手

本节包含 2026-12-14 本地工作树的增量。已合入版本见 [JS 插件](/features/voice-input-js)。旧章节锚点保留，以兼容已有链接。

- `foxy.app.register` 注册 App；`features` 可以为空，App 不会加入语音服务列表。App 能力与网络主机分别授权，可在插件设置撤销；撤销当前 App 的能力或插件主机授权会关闭该插件正在运行的 App 会话，取消网络任务并恢复尚未确认的预览。
- “编辑按钮”中的“JS 工具”是添加模板：用户在配置阶段选择一个已注册 App，布局保存 `js_app:js:<plugin-id>/<app-id>` 形式的稳定动态动作 ID。运行时短按直接解析当前 `Spec` 与 App，不再弹选择器；长按进入对应插件设置。一个插件的多个 App 可分别绑定，纯语音插件不列出。目标缺失时不回退其他 App，重新安装相同 ID 后从当前目录恢复解析。
- AI 首选保存完整的插件 ID 与 App ID 组合，不依赖名称、用途标签或列表顺序。短按运行与长按配置使用同一解析结果；所选插件或 App 消失时清除失效选择并回退到 `js:llm-assistant`，之后重新安装该外部插件不会自动恢复旧选择。选择其他 App 不转移插件之间的设置、密钥或权限。
- App 回调收到 `event`、`values`、`appId`、`command`、`settings`、普通设置顶层别名及已配置的密钥字段 ID。按钮以控件 ID 触发事件。下拉框默认只更新值，对话框声明 `notifySelectChange: true` 时才以选择框 ID 通知脚本。
- 支持 `column`、`row`、`scroll`、`text`、`input`、`select`、`button`、`spacer`，并扩展 App 对话框里的 `app` 切换节点；没有 `layout` 时按 Foxy 的字段规则把 `title`、`fields`、`buttons` 转成声明式布局，按钮保留原事件 ID 并使用本宿主的 `actions` 完整换行组件。标签默认在左侧，`labelPlacement: "top"` 放上方；字段的 `height` 只计控件，不计标签。`input.readOnly: true` 允许选择、复制和滚动，但不接收键盘输入。
- 除标题行外的正文 `text` 由 `JsAppSelectableText` 渲染：它自绘选区、自行处理长按与短按，并在选中行下方用 `IME_PANEL_DROPDOWN_WINDOW_TYPE` 弹出「复制这段文字」「全选」，复制经 `plainTextClip` 写入系统剪贴板。面板是 `TYPE_APPLICATION_MEDIA` 非焦点窗口，不能使用系统文本 ActionMode，也不得改用会抢焦点或创建子窗口的方案。长按只在手指未越过 `scaledTouchSlop` 时触发，滑动仍交给 `BoundedScrollView`；`selectable: false`、标题行和 `textMenu` 在重绘、忙碌、权限提示、隐藏与关闭时必须清理。
- `scroll` 用 `children`、`gap` 和 `maxHeight`（dp，默认 420，限制 1–600）声明纵向滚动区。设置对话框 `scrollable: false` 后，宿主先为滚动区外的全部控件预留高度，再约束滚动区；标题可拖动，滚动区保留滑动手势。权限提示、空间过矮或固定控件已超出可用高度时恢复外层滚动，保持所有操作可达。单个 `text` 最多 8192 个 UTF-16 code units，布局最多 256 个节点、深度最多 12。
- `select` 使用不可聚焦的选项显示框与独立下拉箭头，点击整个选择框或箭头可打开列表。标题栏和底部操作区的留白由面板处理，编辑器保留焦点和选区。弹出列表沿用原输入连接，并按系统栏、刘海及键盘边界定位。
- `select` 节点的初始 `value` 匹配选项值。选项只给 `label` 或 `value` 时，同时用它作为显示文字和选项值。忽略空白值和无效选项。默认模式下 `values` 和 `setValue` 读写显示文字，可写入自定义文字。对话框设置 `selectValueMode: "value"` 后以稳定值读写，可区分同名选项，写入未知值时保留当前选择。重绘保留相同 ID 并省略 `value` 时，仍有效的选择会延续。显式 `value` 优先。
- 本地界面扩展 `header` 与 `actions`：根 `column` 首部的 `header` 和末尾的 `actions` 固定在滚动正文两侧；空间过矮时整块滚动，切换只移动现有视图。`actions` 只接收按钮，并按完整按钮换行；旧 `row` 表单仍按原结构显示。
- 宿主提供工具切换标题栏时，会去除布局首部与当前 App 同名的标题文字，包括第一行内列容器包装的标题。同一行的脚本按钮及正文状态继续按原布局显示。显式 `layout` 的 `maxHeight` 约束脚本区域，独立添加的切换栏按实测高度另计。切换按钮放入脚本自己的 `header` 时只计算一次高度。整体仍受键盘上方可用区域约束。
- 对话框的 `buttonStyle` 设置默认样式，单个按钮的 `style` 优先。普通样式可用 `outlined`（默认）、`filled` 和 `tonal`。紧凑的 `key`、`keyAccent` 和 `text` 适合数字键、运算符和短标签，最小高度 36 dp，水平内边距 6 dp，单行末尾省略。旧式 `buttons` 也可指定样式。
- 顶层 `buttonStyle` 指定 `key`、`keyAccent`、`text`、`outlined` 或 `filled` 时，正文 `row` 里 `weight` 大于 0 的纯文字描边键和实心键沿用键帽的 36 dp 最小高度、13 sp 字号和 6 dp 水平内边距。描边和实心标签仍可换行。
- 普通操作按钮、纯图标按钮和显式 `actions` 操作区保留至少 48 dp 的触摸高度。按钮 `label` 最多 80 个 UTF-16 单元。普通标签保留显式换行与空行，按完整文字测量并居中，2048 的三行数字键可撑高按钮。`icon` 接受内置 `assistant`、`close`、`send`、`check`，`iconOnly` 保留无障碍说明，未知图标回退文字。文本可用 `tone: "error"`、`maxLines`（1–8）与 `description`（长按说明，最多 600 字符）。
- 原生界面通过 `SettingsUiPreferences.themedContext` 复用主界面颜色角色，包含深浅色、Monet、手动色板和纯黑。图标来自受限应用资源，不接受脚本提供的外部图片路径；界面样式不改变原有事件 ID、能力权限或输入连接归属。
- 支持 `foxy.ui.dialog.show/update/setValue/setEnabled/setLoading/setError/close`。面板不抢原应用焦点、无背景遮罩，可拖动，键盘通过本地输入连接编辑助手文本框；`foxy.editor.*` 始终操作打开助手前捕获的应用编辑框。输入会话失效时拒绝后续写入并取消运行。
- `foxy.ui.dialog.show(spec)` 返回 `{dialog: spec}`。回调可直接返回布局或返回带 `dialog` 的对象。`close: true` 优先于同时返回的布局。首次打开只返回空对象且没有先发出 `update` 时结束会话，普通按钮返回 `{}` 会保留面板。`cancel`、`dismiss` 结束会话并清理临时预览。`setLoading` 的状态在回调完成后仍然有效，脚本可用 `setLoading(false)` 复位。
- 同一输入法服务中的 AI 动作再次点击会关闭当前 App 面板，取消未完成请求并恢复临时预览；重新点击才创建新会话。键盘内剪贴板等页面切换保留现有面板和本地输入，不改变原应用连接。
- 同一动态 App 动作再次点击会关闭当前面板；点击另一动态 App 动作会先取消旧会话、恢复临时预览，再打开精确目标。切换入口不改变原应用编辑器的归属，过期输入会话不能因按钮解析而复活。旧的通用 `js_tools` 占位只引导用户回“编辑按钮”重新绑定，不再提供运行时选择器。
- `foxy.editor.getSelection/getText/setComposition/clearComposition/commit` 分别核对相应能力。预览取消时恢复原选中文本；只有 `commit` 正式上屏。`credentials.list` 和 `context.configuredSecrets` 仅提供已配置的字段 ID，不提供密钥。
- `foxy.capabilities` 是按 Foxy 形状组织的白名单，不是原生桥对象的转储。设置声明／导入求值（describe）报告 App 与 voice 运行时能力的**发现并集**，使插件顶层按能力条件注册时不会漏掉 App 或语音入口；该临时环境仍不能实际调用网络或编辑器，也没有 `settings.set`。进入运行态后表才表示可调用性：App 会话报告编辑器、对话框、`http.request/stream`、WebSocket 及其回调和 `settings.set`，不报告语音事件、`http.post` 或 HMAC；语音会话报告语音事件、`http.post`、HMAC、音频与 WebSocket，不报告 App 的 request/stream、编辑器或设置写入。`__n_*`、`wsConnect`、`__native` 等内部入口永不进入公开表；插件应在运行会话按表降级，不依赖 `try/catch` 猜测能力。`foxy.service.register` 在 App、语音与设置声明环境都可用，`foxy.services.list` 提供发现目录。App 与语音调用会话报告 `services.call` 能力；App 的实际调用仍须 `services.invoke` 及具体服务授权，语音按 `serviceSelect` 的有效选择校验。服务提供方自己的运行会话不报告 `call`，也不允许嵌套调用。
- App 会话与语音会话共用同一份 `JsWebSocketTransport`（`JsWebSocketTransport.kt`）：App HTTP 只接受 `https://`，WebSocket 的实际连接只接受 `wss://`。HTTP 主机可来自静态 `hosts` 或普通设置中格式安全的 HTTPS 端点；App WebSocket 主机可来自静态 `hosts`，也可由普通设置中格式安全的 HTTPS 或 WSS 端点贡献。两者都只取精确主机，仍须按插件和主机单独批准。App 的 `connect` 是同步调用，必须先 `await foxy.websocket.authorize(...)`；未授权主机在连接时直接抛错。`onMessage/onBinary/onError/onClose` 按种类各存一个处理函数（与 Foxy 一致，不按 socket 区分），`onClose` 按关闭码是否为 1000 给出布尔值。App 入站队列最多缓存 8 个事件，满时关闭对应连接而不继续占用 IME 内存；单个回调抛错不掐断其他连接的后续帧，App 关闭时 `closeAll()` 并结束投递。
- App 的 SSE 由 `JsAppStreams`（`JsAppStreams.kt`）实现：`stream()` 校验 HTTPS、方法与 1 MiB 请求体上限后立刻返回流 ID，实际请求在 IO 协程里先过 `network.request` 权限与主机批准，被拒绝时以 `onError` 回调 `Network permission denied`。SSE 接受 LF、CRLF 和单独 CR 换行，忽略流首的一个 UTF-8 BOM，保留其他位置的 BOM。单行及单个事件分别以 2 MiB 为上限；事件预算包含 `event` 名称、每条 `data` 内容及多行连接时插入的换行，不只计算最终数据文本。空行处派发含 `data` 字段的事件，空的 `data:` 值也会交付；EOF 处仍会交付含 `data` 字段的尾事件。非 SSE 响应逐行投递，使用相同单行上限，没有末尾换行的合法尾行仍会交付。同一会话最多 4 条流。请求不设整体或读取超时；取消、关闭或授权撤销后不再投递已缓冲事件。
- 同一 QuickJS 会话一次只执行一个 JavaScript 求值。App 等待由 WebSocket／SSE 回调解决的纯 JavaScript Promise 时，`__run`／`__pump` 两次求值之间会释放会话锁，允许网络回调交错运行并解决原 Promise；单条流及单个连接的事件顺序仍保持。`QuickJs.evaluate` 会等待本次触发的宿主 `asyncFunction` 工作完成，例如 editor／UI、`http.request`、主机批准或 `waitOpen`；这些工作通过主线程或传输独立完成，当前求值返回前仍持有锁，不能据此认为等待任何宿主 API 都允许其他脚本回调进入。
- `foxy.settings.set(key, value)` 把值写回该插件的普通设置项，只接受 `configure()` 里声明过的非密钥字段（`ui.text/select/switch/number`）；密钥字段与未声明的键都抛错。单个值的 UTF-8 内容最多 64 KiB，同一会话全部普通设置合计最多 256 KiB；写入后同一会话后续 `event` 上下文立即反映新值。设置声明／导入求值环境没有持久化能力，那里 `foxy.settings` 不存在（`typeof` 为 `undefined`）。
- 普通 JS App 不能自动读取剪贴板。剪贴板同步提供方通过独立的 `clipboard.read` 授权接收本地条目。迁移其他宿主的文本插件时，可按声明读取选区，或让用户在 App 的 `input` 中输入、手动粘贴；网络、返回值及界面需分别适配本页接口。上屏前的明确确认与旧结果失效逻辑仍由脚本实现，动态按钮不会替插件添加这些步骤。
- `foxy.http.request` 支持 GET、POST、PUT、PATCH、DELETE，返回 JSON 字符串形式的状态、头和正文。`credential`、`authHeader`、`authPrefix` 让宿主注入密钥，JS 不持有明文。文本请求体上限 1 MiB，文本响应上限 2 MiB。`bodyBase64` 与 `body` 二选一，`responseBase64: true` 请求二进制响应，二进制请求和响应各限原始字节 20 MiB。禁止自动重定向和覆盖传输头。
- `foxy.capabilities.http.aiEventStream` 表示 `request` 支持 `aiEventStream: true`。开启后仅对成功的 `text/event-stream` 响应识别完整终止事件，包括 `data: [DONE]`、`event: response.completed` 或数据对象顶层的 `type: "response.completed"`。返回的正文包含终止事件的原始字节所对应的文本，无需等待服务器断开连接。请求仍受授权、取消和响应大小限制。逐事件回调使用 `foxy.http.stream`。
- App 可先检查 `foxy.capabilities.http.sessionCookies`，再为普通 HTTP 请求显式传入 `sessionCookies: true`。Cookie 只在当前 App 会话内由宿主按域名、路径、有效期和安全属性匹配，不暴露 `Set-Cookie` 给脚本，也不读取浏览器或其他插件的登录状态；默认请求、流式 HTTP 和 WebSocket 不使用这份 Cookie。每个会话最多保留 64 项、单项不超过 4096 字符；关闭或源码失效时清空，仍逐主机检查用户授权。
- App HTTP 的主机须为静态声明项或当前普通设置中有效 HTTPS 地址的精确主机；App WebSocket 可使用静态声明项，或普通设置中有效 HTTPS／WSS 地址的精确主机，但实际连接仍必须是 WSS。读取密钥与发送前还需该插件对目标主机的用户批准；旧批准不能让已从配置删除的非声明主机继续可访问。内置助手使用空 `hosts` 与空默认地址。
- 授权按插件及主机名记录；首次请求新主机再询问。URL 路径、端口、模型变化不另作域名授权，Host 和 HTTP/2 `:authority` 由 OkHttp 生成。撤销当前 App 能力或插件主机授权会关闭该插件的活动 App 会话。顶层初始化为 1.5 秒；App 回调及从 App／原生文字处理发起的服务调用另受 1.5 秒连续 JavaScript 预算和 180 秒异步总等待预算约束。宿主网络、授权等异步等待不占连续 JavaScript 时间，纯 JavaScript 循环或 Promise 微任务循环不能借调度续时。连续执行超限后该实例不可复用，App 会关闭并清理请求与未确认预览；普通 WebSocket／SSE 回调等待超时只结束本次调用，会话仍有效时可继续后续事件。取消流、关闭会话和撤销授权会停止相应投递。
- 中州鹅扩展 `await foxy.app.sleep(milliseconds)`：App 与服务运行上下文可调用，接受 0–10000 的整数毫秒，通过可取消协程等待，等待前后检查当前会话／服务来源。QuickJS 不提供浏览器 `setTimeout`，不能用立即返回的替代函数假装完成退避。
- App HTTP 可传 `timeoutMs`（1–60000 的整数，默认 60000），宿主限制整次网络调用；读取密钥后、真正发送前再次核对域名与授权。内置助手每次发送的生成、模型发现和模型纠正请求共享 60 秒预算及最多三次 HTTP 请求，不能在纠正模型后重新计时或重置次数。重试退避为 900/1800 ms；超过 20 秒的失败不自动重试。
- APK 内置 `llm-assistant`、`youdao-free-translate` 与 `bilibili-translate`。两个翻译 App 只在用户点击翻译后发送文本：有道先访问 `fanyi.youdao.com` 建立匿名临时会话，再向 `dict.youdao.com` 发送文本；哔哩哔哩使用 `index-translate.bilibili.com`。哔哩哔哩翻译使用 `foxy.http.request` 的 `{status, ok, headers, body}` 信封；将返回的译文置于只读多行字段并标记原目标语言。原应用拒绝组合预览时仍显示译文但不开放上屏；成功预览后也必须经明确确认才 commit。清空、失败和关闭不会提交旧结果。接口地址与模型是普通设置，更换主机仍需单独批准。公开服务的限流、语言范围与可用性不是宿主保证。这些工具都作为 App 而不是语音提供方加载。另随包提供用户原版 **汉典**（`zdic-foxy` / `zdic_lookup`）与 **百度百科**（`baidu-baike-foxy` / `baidu_baike`），分别只声明 `zdic.net`、`baike.baidu.com`，均仅申请 `editor.read_selection` 和 `network.request`。有效选区在默认开启的 `autoLookup` 下会于打开工具时发送；关闭后只预填，点击查询才联网。两者只展示查询结果，不写原应用。内置 **Today**（`today-foxy` / `today`）只声明 `api.ankio.net` 并申请 `network.request`。它显示今日热点与往年今日，每栏最多 8 条，以 JavaScript 解析有效缓存，默认缓存 3 小时且最长 12 小时，跨日失效。设置仅含可选称谓、缓存小时数和内部缓存分块；不访问编辑器或剪贴板。水彩图标主题用红色日历图形，默认工具图标用黑色单色版。
- 普通新增导入保留内置 ID；插件设置的定向“导入替换”只放行选定的 ID。内置替换还核对其原有 App／语音入口，由用户确认启用自定义来源；普通导入插件升级可调整 App 列表，但已有语音能力不得移除。内置覆盖标记随导入记录原子提交，旧记录默认不带标记，历史同 ID 文件不会自动抢占内置。明确启用的自定义版本持续优先，不比较版本号，APK 升级不自动切回内置。
- “恢复内置”取消自定义覆盖标记，保留设置、密钥和已导入脚本；后者不再参与实际运行，重新启用须再次明确导入替换。同 ID 源码更新保留设置和密钥，源码替换、恢复内置或移除会使同 ID 的活动 App 与语音 provider 失效，并撤销旧 App 与网络授权。导入脚本的静态主机经本次导入确认批准；APK 初次附带、尚未经过导入确认的静态主机（如内置翻译）在首次实际请求时询问。动态主机也在实际请求时单独询问。
- 目录重建后核对 `preferredVoiceInput`：仅当 `js:` 首选已不再注册语音 provider 时持久清除；外部 provider ID 不受此逻辑影响。这样 App-only 内置项的自定义语音覆盖在“恢复内置”后不会留下死首选，原本就是语音的内置项恢复后仍保留有效选择。
- “导出源码”读取当前有效 `Spec` 的实际来源，仅输出 `.js` 正文，不打包宿主保存的设置、授权或密钥。源码内自行硬编码的数据会原样导出；本功能不提供在线 JS 更新检查。

内置助手以 **发送 AI → 显示 AI 回复 → 确认上屏** 为主流程。无有效回复的旧 `confirm` 事件按生成处理；输入、用途、服务或配置变化使旧回复失效，不能提交旧结果。失败保持窗口与输入。按钮标签没有宿主内建语义，其他插件应自行实现完整状态处理。

命名服务使用 `custom1` 至 `custom20` 作为稳定 ID，显示名称只决定菜单文案和可见性，不决定密钥。每槽使用自己的端点、协议、模型和宿主密钥别名，失效或歧义的选择不能改投另一服务。`plainTextOutput` 默认关闭；开启后，面板、临时预览与确认使用同一份整理后的纯文本。内置助手同时提供 `text.assist` v1，服务使用保存的默认连接及其密钥；八个用途也作为文字处理模式列出。服务不打开助手面板，不读取调用方的设置或编辑器，网络主机仍须以提供方身份批准。

当前支持 Chat Completions、Anthropic Messages 和 OpenAI Responses 的文本请求，以及 App SSE 与 App WebSocket。旧式平铺 `fields/buttons` 由 `JsAppLegacyLayout` 按 Foxy 的字段规则转换成声明式布局（`title`、最多 12 个字段、最多 8 个按钮、缺省值取上一轮 `values`），按钮按本宿主界面约定完整换行，保持窄屏、大字号和 RTL 下可达。

### 键盘布局和 App 切换

在宏编辑器的 **应用动作 → JS 工具** 选择 App，写入 `js_app:js:<plugin-id>/<app-id>`。其中 `js:` 已经是宿主插件 ID 的一部分。运行时从当前来源重新解析。Foxy 键盘动作 `{"type":"app","command":"js.rewrite"}` 及中州鹅对话框的 `app` 切换节点都支持 `js.<appId>`，要求恰好一个匹配项。目标缺失或同名时请在编辑器重新选择。对话框节点另接受 `label` 和 `style`。

`LayoutJsonUtils` 读取单键的 `ref: "rime.KP_Enter"` 和 `override.swipe.up/down`，把 `label`、`actions` 转为对应方向的标签与宏。原生方向字段优先。导入动作组中的 `select_all` 对应全选，含未知命令的整组跳过。布局外层使用中州鹅结构，见[回车键上划示例](/features/keys/macro-key#_7-app-应用内动作)。

全选后紧接 JS 工具时，宿主先核对当前来源、权限和原编辑器，获准后才全选。全选失败即停止。密码框、失效的输入会话拒绝调用，读取超过 65,536 个 UTF-16 单元的选区会失败。宏异步启动 App，后续步骤不会等待脚本完成，宜把 JS 工具放在最后。

启动后、面板显示前，宿主也为当前工具保留输入连接。初始化或面板事件回调超时会结束该工具会话并释放连接。原编辑器结束输入时，宿主同时取消还在初始化的工具。流和 WebSocket 各次网络回调沿用独立的超时处理。

通过宏启动时，宿主只在需要授权或有界面内容时附窗。已授权的脚本可读取选区、复核原文、提交结果并返回 `{close: true}`。`popup: false` 不能跳过授权或隐藏脚本主动返回的预览。计算器 1.0.12 用同一个 `js.xingzhi_calculator` 入口，通过插件设置选择直接上屏、弹窗预览及结果格式。见[使用步骤](/features/voice-input-js#用键盘手势调用-js-工具)。

[Foxy 英文接口参考](/features/voice-input-js-en)和[中文参考](/features/voice-input-js-reference-zh-CN)记录插件接口。中州鹅宿主支持范围见本页和能力表。

### 与当前 Foxy 参考的主要差异

以下对照 2026-12-14 核对的 Foxy 接口参考和中州鹅工作树。汉典和百度百科使用的注册、设置、选区、HTTP 及滚动布局均有宿主实现。

| 项目 | Foxy 参考 | 中州鹅当前实现 |
| --- | --- | --- |
| App 调用服务 | App 声明 `services.invoke` 并调用服务 | 已接入；另按调用方 App、提供方、服务 ID／版本及双方源码核对具体服务授权，网络授权属于提供方 |
| 服务 schema | 调用前后校验输入、输出并拒绝未声明字段 | 已支持有界对象 schema；仅支持下文列出的顶层字段类型、`required` 和字符串 `maxLength`，不等同完整 JSON Schema |
| 服务 `inputModes` | 接入键盘“Text processing”捕获流程和模式菜单 | 已接入“文字处理”：捕获、处理、预览与确认；按钮按完整插件／服务／模式身份保存 |
| WebSocket 密钥帧 | `sendWithSecret` 在原生侧替换一个 JSON 字符串值 | App 与语音 WebSocket 已支持；唯一完整字符串占位、密钥声明、发送前授权及帧大小均由宿主核对 |
| 网络主机 | 仅静态 `hosts` 中的精确主机可授权 | App 还可为已保存的精确 HTTPS/WSS 端点主机申请授权；仍须 `network.request`，不允许任意动态主机 |
| 插件源码大小 | 2 MiB | 2 MiB |
| QuickJS 预算 | 内存 16 MiB，同步求值 1.5 秒 | 内存 16 MiB，顶层初始化 1.5 秒；App／原生文字服务连续 JavaScript 1.5 秒，异步总等待 180 秒；语音服务仍为 20 秒 |
| 面板与键盘入口 | 插件布局定义标题，键盘命令采用 `js.<appId>` | 可读取唯一匹配的短命令。工具栏和宏编辑器保存完整插件及 App ID。另有宿主标题、切换与关闭入口及 `header` / `actions` |
| 布局容错 | 未知子节点和无效交互 ID 跳过 | 普通容器跳过未知子节点及缺少 ID 的交互控件。保留既有 ID 字符范围，重复 ID 报错。根节点必须可渲染 |
| 条目管理 | 整页保存时应用修改 | 命名、改名、切换及确认删除时即时保存。删除等待正在写入的密钥完成 |
| 剪贴板同步提供方 | 插件注册同步后端，宿主负责运行 | 已接入：注册与选择分离、能力与主机逐项授权、由内置同步服务承载，未配置云同步也能运行 |

## 插件定义

一个插件就是一个 `foxy.plugin.register()` 调用：

```js
foxy.plugin.register({
  id: "example-asr",
  name: "Example ASR",
  version: "1.0.0",
  hosts: ["speech.example.com"],
  features: [{
    type: "voice.asr",
    id: "recognizer",
    label: "Example Speech Recognition",
    sampleRate: 16000
  }],
  configure(ui, locale) {},
  async start(context) {},
  async audio(context) {},
  async stop(context) {},
  onMessage(event) {}
});
```

- `id` 是稳定标识，须匹配 `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`。改 ID 等于换插件，已存设置不再对应。
- `hosts` 是精确域名清单，不带协议、路径、端口或通配符。语音插件至少有一个合法域名，语音传输只允许连接清单中已批准的主机；App HTTP 另有上述动态配置地址规则。
- 语音插件的 `features` 里要有一个 `type: "voice.asr"` 的条目。它的 `sampleRate` 决定宿主录音的采样率，会被夹到 8000–48000 Hz；不写按 16000 处理。宿主给的是单声道、16 位小端 PCM。
- 脚本要自包含：没有 `import`、`require`、浏览器 API，也没有任意网络访问，只能调用下面列出的宿主接口。

## 设置界面

`configure(ui, locale)` 在 QuickJS 里执行，用于声明设置项。中州鹅的设置页、插件导入和运行会话统一传入简体中文语言标签 `zh-CN`，插件可以用它选择界面文案。

也可导入仅在 `configure` 中声明有效设置项的插件。设置页为它提供配置入口，工具列表仅列出已注册的 App。

`ui.select` 可用 `{label, value, labelKey}` 声明可命名的选项。`labelKey` 指向唯一的普通 `ui.text` 字段，且该字段必须用 `visibleWhen: {key: 选择框键名, value: 该选项值}` 精确关联。选择框和选项值应唯一，选择框关闭 `allowCustom`。密钥、重复键、复杂显示条件和无效引用按普通选项处理。

空名称会隐藏该选项。**添加条目…** 使用第一个空位，输入名称后选中它。名称字段可改名。再次选择当前条目时保留手动填写的关联字段。**删除所选条目** 二次确认后清除同一个精确条件下的普通字段和密钥，并回到首个可用选项或空值。名称字段有默认值时，宿主保存空名称，使删除的条目在重新加载后仍然隐藏。宿主在每次确认时保存，选择、名称、关联默认值与清理通过同一次设置写入生效。内置 AI 助手继续按原来的名称留空规则管理已有连接。

```js
configure(ui) {
  ui.secret("apiKey", "API key", { description: "由宿主保存，不会传给脚本" });
  ui.select("mode", "模式", [
    { label: "流式", value: "streaming" },
    { label: "单次请求", value: "single" }
  ], "streaming");
  ui.text("endpoint", "端点", "wss://speech.example.com/v1", {
    visibleWhen: { key: "mode", value: "streaming" }
  });
  ui.switch("partials", "中间结果", true);
  ui.number("timeout", "超时", "30");
}
```

可用声明：

- `ui.text(key, label, defaultValue = "", settings = {})`
- `ui.secret(key, label, settings = {})`
- `ui.select(key, label, options, defaultValue = "", settings = {})`
- `ui.switch(key, label, defaultValue = false, settings = {})`
- `ui.number(key, label, defaultValue = "", settings = {})`
- `ui.serviceSelect(key, label, serviceId, version, defaultValue = "", settings = {})`

`settings.description` 追加说明文字。`settings.visibleWhen: {key, value}` 在另一个设置项取指定值时显示；`settings.visibleWhen: {all: [{key, value}, ...]}` 要求全部满足。`settings.defaultWhen: {key, values: {匹配值: 默认值}}` 可随另一字段变化选择联动默认值。`settings.allowCustom: true` 允许用户在下拉框里自填值。select 的选项可以是字符串或 `{label, value}` 对象。

`serviceSelect` 的下拉候选来自已安装插件声明的服务：宿主按 `(serviceId, version)` 遍历插件目录，排除调用方自己，值存被选提供方的插件 ID。用户留空时，候选恰好一个就自动选中；多于一个必须显式选择，避免多提供方环境静默选错。调用授权精确绑定提供方、服务 ID 和版本，选中 v1 不授予 v2 调用权。服务提供方被卸载或不再声明该服务后，原选择不再授予任何调用权。源码替换、恢复内置或移除使旧服务会话失效，并取消进行中的调用；旧会话不能借目录刷新继续调用。

设置键是存取用的稳定 ID，不是显示文本。回调里拿到的普通值都是字符串，开关是 `"true"`/`"false"`。密钥字段由宿主编排成密码输入框，**密钥值不会出现在任何回调的 context 里**，插件只能通过字段名引用它。


### 剪贴板同步设置

插件用 `foxy.clipboardSync.register` 声明提供方后，该插件的设置页出现「剪贴板同步」分组：「选择剪贴板同步提供方」列出当前目录里全部可用注册（同一 ID 多来源会整插件跳过），每个注册另有一项「同步权限」。

- 选择只保存「插件 ID + 注册 ID + 当前源码 SHA-256」，不授予任何能力；选择成功后由内置同步服务启动，清空选择且未开云同步时服务随之停止。
- 「同步权限」把声明的能力与端点主机合并成一个列表，逐项批准或撤销；主机授权不能替代 `network.request`，`network.lan` 也需单独批准。
- 替换源码、恢复内置或移除插件会清除该插件的同步选择与全部同步授权。撤销某项能力或主机时，宿主立即终止旧会话，保留其他有效授权。重新选择提供方可解除暂停。

## 生命周期

所有回调在同一个 QuickJS 会话里执行，同一时刻只有一个 JavaScript 片段求值。回调可以是 `async` 并返回 Promise。App 等待由 WebSocket／SSE 回调解决的纯 JavaScript Promise 时，宿主在 `__run`／`__pump` 两次求值之间释放会话锁，使网络回调可以交错执行。直接调用 editor／UI、`http.request`、授权或 `waitOpen` 等宿主异步 API 时，`QuickJs.evaluate` 仍会等待本次触发的宿主工作完成后才返回；主线程或传输负责独立完成该工作，等待期间不保证其他脚本回调可以进入。语音生命周期回调及每条连接、每条流内部的事件顺序仍保持。

1. `start(context)`：每次识别会话调用一次，必须返回一个字符串 handle，之后以 `context.socket` 传回。非 WebSocket 模式返回任意哨兵字符串即可，例如 `"single"`。
2. `audio(context)`：每段 PCM 调用一次，`context.pcm` 是 Base64 编码的 PCM，另有 `sampleRate`、`taskId`、`socket`。流式插件直接转发；单次请求插件可以缓冲，但必须自己限制时长或字节数。宿主会把分片对齐到 6 字节（16 位采样的偶数长度 + Base64 的 3 字节量子），因为火山引擎豆包流式识别收到奇数长度的音频包会直接回 55000000；插件自己遍历分片时也不要再切出奇数长度的包。
3. `onMessage({socket, message})`：文本帧到达时调用，`message` 是原始文本。二进制帧到达时改为 `onMessage({socket, binaryBase64})`，两个键不会同时出现。
4. `stop(context)`：用户结束识别、排队的音频都送完之后调用，`context` 含 `socket`、`sampleRate`、`taskId`。在这里发结束帧或提交缓冲音频。

所有回调的 `context` 还包含设置页里保存的全部普通设置值，以及数字形式的 `sampleRate` 和每次会话唯一的 `taskId`——`stop` 也能读到同一份设置，不用担心只在 `start` 里生效。

报告识别事件有两种等价写法：调用 `foxy.voice.ready()`、`partial(text)`、`final(text)`、`error(message)`、`ended()`，或者从回调返回动作对象：

```js
{ready: true}
{partial: "已识别的一段"}
{final: "完整结果"}
{error: "识别失败"}
{ended: true}
```

动作可以组合，例如 `{final: "你好", ended: true}`。回调返回的动作对象和 `foxy.voice.*` 汇总到同一批事件中处理；`audio` 返回的动作对象也会处理。返回 `error` 或调用 `foxy.voice.error()` 都会结束当前会话。`start` 的返回值仍应是句柄字符串，启动阶段报告状态时使用 `foxy.voice.*`。

## 宿主 API

插件只能调用宿主显式开放的接口，拿不到 `fetch`、原生 socket 或 Android API。

### WebSocket

- `foxy.websocket.connect(url, secretField, authHeader, authPrefix, headersJson)` 建立 `wss://` 连接，返回不透明 handle。密钥由宿主按 `secretField` 取出后注入请求头；`headersJson` 只放非敏感头。
- `await foxy.websocket.waitOpen(handle)` 等待连接就绪。
- `foxy.websocket.send(handle, text)` 发送文本帧。
- `foxy.websocket.sendWithSecret(handle, secretField, marker, jsonText)` 在原生侧把一个 JSON 字符串值替换为已声明密钥后发送，App 与语音会话均可用。
- `foxy.websocket.sendBinary(handle, base64)` 发送解码后的二进制帧。
- `foxy.websocket.sendGzipFrame(handle, prefixBase64, payloadBase64)` 把 payload 压缩后发送 `prefix + 4 字节大端压缩长度 + 压缩数据` 的二进制帧。
- `foxy.websocket.close(handle)` 关闭连接。

`sendWithSecret` 的 `marker` 必须非空，在原始 JSON 中恰好出现一次，并完整占据一个字符串值；对象键、值的子串、多处出现或无效 JSON 均拒绝。宿主先验证帧，再读取密钥并作 JSON 转义，发送前再次检查连接、来源与主机授权；替换前后均不超过 1 MiB。密钥不会返回 JavaScript，失败只报告 `WebSocket secret send failed`。例如：

```js
const marker = "__API_KEY__";
foxy.websocket.sendWithSecret(socket, "apiKey", marker,
  JSON.stringify({type: "auth", token: marker}));
```

认证头规则：

- 不传 `authHeader` 时用 `Authorization`，不传 `authPrefix` 时补 `Bearer `，即 `Authorization: Bearer <密钥>`。
- 传了头名时前缀就按传入值原样使用，空串表示**直接注入原始密钥**。火山引擎的 `X-Api-Key` 要的就是这种形式：`connect(url, "apiKey", "X-Api-Key", "")`。
- 密钥只按字段名从宿主取，不会进脚本；不要在 URL、脚本常量或普通设置项里写凭据。

### HTTPS JSON

`await foxy.http.post(url, secretField, jsonBody, headersJson)` 发一个 HTTPS POST，返回响应正文文本。认证固定为 `Authorization: Bearer <密钥>`，`jsonBody` 是请求体字符串，`headersJson` 是非敏感的附加头。重定向关闭，非 2xx 响应会抛错。

### HMAC 签名

`foxy.crypto.hmacSha1Base64(secretField, text)` 使用已声明的 `ui.secret` 字段在宿主执行 HMAC-SHA1，返回 Base64 签名。脚本只能得到签名，不能读取密钥。
内置腾讯云识别插件使用此接口；普通 AppID、SecretId 与作为密钥的 SecretKey 必须按对应字段保存。

### 插件间文字服务

服务由 `foxy.service.register` 注册，以提供方插件 ID、服务 ID 与正整数 `version` 定位。`foxy.services.list(serviceId?)` 返回其他插件的服务；条目包含 `pluginId`、`pluginLabel`、`serviceId`、`version`、`label`、`description`、`permissions`，以及已声明的 `input`、`output`、`inputModes`。声明和目录发现不执行 `handle`，也不允许顶层代码联网。

插件可只注册服务，无需声明语音入口或空白 App。导入检查从同一次实际初始化得到的注册表解析并校验服务，不相信元数据自报的能力标记；没有有效服务且没有语音或 App 的脚本仍会被拒绝。

- **语音调用方**在 `configure()` 声明 `ui.serviceSelect("translationProvider", "翻译服务", "text.translate", 1)`。可调用集合是目录候选与有效设置选择的交集；只有一个候选且尚未选择时可自动选中，多候选不能静默替选。单次调用总等待上限为 20 秒。
- **App 调用方**在 App 的 `permissions` 声明 `services.invoke`。获得 App 能力许可后，第一次调用具体服务还须确认提供方与服务；授权绑定调用方插件／App、提供方、服务 ID／版本及双方源码。目录可见不代表已获准调用。
- **原生文字处理**由用户选择提供方模式作为入口，不借用某个 App 的编辑器能力。App 与原生入口调用服务的异步总等待上限为 180 秒，连续 JavaScript 上限为 1.5 秒。
- 所有入口共用提供方自己的设置、密钥解析和主机授权，不继承调用方的密钥、网络批准或临时 Cookie。服务当前只可声明 `network.request` 网络权限；真正请求前核对提供方的静态主机或安全端点，App／原生入口可请求该提供方的精确主机批准。语音入口仍须预先在提供方设置中批准主机。
- 每次 `call` 使用提供方独立的 QuickJS，返回 JavaScript 对象；无编辑器写入或真实 App UI 能力。来源更新、恢复内置、移除或撤销相关授权会使旧调用失效。服务内部再次调用 `foxy.services.call` 会报 `Nested service calls are not supported`。

#### 输入与输出 schema

`input` 和 `output` 可分别省略；省略时仍要求实际值是 JSON 对象。声明时根必须为 `type: "object"`，顶层 `properties` 最多 64 项，字段 ID 匹配 `[a-zA-Z][a-zA-Z0-9_-]{0,63}`。

| 字段规则 | 当前校验 |
| --- | --- |
| `type` | `string`、`number`、`integer`、`boolean`、`object`、`array`；数字字符串不当作数字 |
| `required` | 名称须唯一且已在 `properties` 声明；调用值不能缺失或为 `null` |
| 字符串 `maxLength` | 0–65536 的整数，按 UTF-16 code units 计数 |
| 未声明字段／错误类型 | 调用输入与服务返回值均拒绝；可选字段若提供，也须类型正确 |
| 对象／数组内部 | 只校验容器类型，不递归校验内部字段或元素 |

这是一组有限规则，不实现 `enum`、`pattern`、数值范围、联合类型或 `$ref` 等完整 JSON Schema 语义。输入和输出序列化后的 UTF-8 JSON 各最多 256 KiB；schema 字符串长度与传输字节上限分别检查。

#### 作者示例：服务与精确调用

下面是无需网络的完整提供方示例；真实网络服务另声明 `permissions: ["network.request"]`，并通过 `foxy.http.request` 的密钥别名发请求。

```js
foxy.plugin.register({
  id: "example-text", name: "文字整理", version: "1.0.0",
  hosts: [], features: [], configure(ui, locale) {}
});
foxy.service.register({
  id: "text.trim", version: 1, label: "去除首尾空格",
  permissions: [],
  input: {
    type: "object",
    properties: {text: {type: "string", maxLength: 8192}},
    required: ["text"]
  },
  output: {
    type: "object",
    properties: {text: {type: "string", maxLength: 8192}},
    required: ["text"]
  },
  inputModes: [{id: "trim", label: "去除首尾空格"}],
  async handle(context) {
    const text = context.input.text.trim();
    if (!text) throw new Error("整理后没有可插入的文字");
    return {text};
  }
});
```

在已声明 `permissions: ["services.invoke"]` 的 App 回调里精确选择提供方后调用；不要依赖目录排序或显示名称：

```js
const provider = foxy.services.list("text.trim").find(item =>
  item.pluginId === "js:example-text" && item.version === 1);
if (!provider) throw new Error("请安装指定服务提供方");
const result = await foxy.services.call(provider.pluginId, provider.serviceId,
  provider.version, {text: "  你好  "});
// result.text 可显示在 App 中；调用服务本身不会替 App 上屏。
```

#### inputModes 与工具栏动作

每个服务最多声明 32 个模式。模式 `id` 须唯一并匹配小写 `[a-z0-9][a-z0-9._-]{0,63}`；`label` 缺省为 ID，长度 1–100。`inputField` 与 `outputField` 均缺省为 `text`；有 schema 时必须指向已声明的字符串字段。

模式的 `input` 是固定参数对象，不能预置被捕获的 `inputField`；固定参数须符合 schema，并提供除捕获字段外的全部必填项。调用时宿主加入捕获文本，再校验完整输入。输入必须非空，长度不超过该字段 `maxLength` 与 8192 的较小值；输出字段也须为非空字符串且最多 8192，另受输出 schema 约束。

显式 `inputModes: []` 关闭键盘模式暴露，但服务仍可被调用。只有旧式 `text.translate` v1 完全缺少此字段时，才从 `configure()` 的 `defaultTarget` 下拉项投影兼容模式；无有效选项时使用 English，固定参数为 `targetLanguage`，输出字段为 `translatedText`。其他服务不会自动猜测模式。

模式选择器只共享展示与选择回调：按稳定插件 ID 分组，保留目录与 `inputModes` 声明顺序，短标签横向换行；不以显示名重新排序或作为分组身份。当前项按完整插件／服务／模式目标判断，只有同名提供方或服务需要消歧时才附带技术 ID。工具栏编辑器选定只修改编辑草稿；输入法入口经现有 FIFO 切换，并在选择前后核对输入框、连接、源码修订和授权代次。取消不回调，已关闭或被替换窗口的旧按钮不能触发选择。空闲长按直接进入选择器，捕获、处理中与预览状态的其他操作菜单不合并。

通用工具栏动作是 `text_processing`，使用上次选择的模式；精确动作由 `JsServiceModeBinding` 编码为 `service.<encoded-pluginId>/<encoded-serviceId>/<encoded-modeId>`，每段分别使用规范百分号编码，插件 ID 保留 `js:` 前缀。例如 `service.js%3Ayoudao-free-translate/text.translate/english`。解码会回编码比对，拒绝非规范表示；名称或目录次序不参与定位，目标失效时提示重新选择。该 ID 走现有按钮动作通道，不新增布局语法。用户流程与取消、超限、输入会话失效边界见[文字处理](/features/voice-input-js#文字处理)。

#### 内置助手的 text.assist v1

提供方为 `js:llm-assistant`，输入对象必填 `text`（字符串，最多 8192）与 `purpose`（字符串，最多 100），输出对象必填 `text`（字符串，最多 8192）。模式的 `inputField` 和 `outputField` 均为 `text`；固定用途值如下，模式 ID 与用途参数须分别保留其大小写：

| 显示用途 | 模式 ID | 固定 `input.purpose` |
| --- | --- | --- |
| 简答 | `short` | `short` |
| 润色 | `polish` | `polish` |
| 纠正错别字 | `proofread` | `proofread` |
| 调整语气 | `tone` | `tone` |
| 成语接龙 | `idiom` | `idiom` |
| 白话转文言 | `classical` | `classical` |
| 中译英 | `toenglish` | `toEnglish` |
| 火星文 | `martian` | `martian` |

服务复用内置助手的请求逻辑与保存的默认服务连接；无效用途、文本、默认连接或密钥配置按失败处理，不改投其他槽位。服务不弹出助手面板，不写编辑器；App 调用方自行展示结果，原生文字处理按预览确认流程回填。

### 音频

`foxy.audio.wavBase64(pcmBase64, sampleRate)` 把 Base64 的单声道 16 位 PCM 包成 WAV，返回 Base64 WAV。它不重采样，也不校验服务商对格式的要求。

### 二进制工具

`foxy.binary` 提供 `concatBase64(chunks)`（先解码再拼接，不能直接连接带填充的 Base64 字符串）、`utf8Base64(text)`、`base64Utf8(base64)`、`byteLength(base64)`、`readUInt8(base64, offset)`、`readInt32BE(base64, offset)`、`sliceBase64(base64, offset, length)`、`gunzipUtf8(base64)`，用于解析带长度前缀或压缩的二进制协议。

> 与 Foxy 上游文档的差异：本宿主**支持**二进制 WebSocket 帧（经 `onMessage({binaryBase64})` 交给插件），Foxy 当前文档写的是拒绝；`foxy.http.post` 没有自定义认证头参数，固定用 Bearer。`foxy.capabilities` 见下面的能力表，它是白名单而不是 Foxy 的原生桥对象转储。

### 剪贴板同步提供方

在文件顶层调用 `foxy.plugin.register(...)` 和 `foxy.clipboardSync.register(...)`。下面的示例可直接保存为 `.js` 导入，只记录本地文本变化次数。

```js
foxy.plugin.register({ id: "local-sync-demo", name: "本地同步示例", version: "1" });
foxy.clipboardSync.register({
  id: "counter",
  label: "统计本地文本变化次数",
  permissions: ["clipboard.read"],
  onLocalEntry(entry) {
    if (entry.type === "text") {
      const count = foxy.storage.get("count") || 0;
      foxy.storage.set("count", count + 1);
    }
  }
});
```

- `id` 匹配 `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`，`label` 默认使用 ID。中州鹅允许同一插件注册至多 8 个不同 ID，用户一次选择一个。
- 回调直接写在注册对象上。`onLocalEntry` 是 Foxy 的常用入口，`onStart` 和 `onStop` 可省略。中州鹅还接受同时提供启动与停止回调的纯接收方。导入时只检查声明，宿主内部的 `callbacks` 布尔表由注册对象生成。
- 省略 `permissions` 时声明 `clipboard.read` 与 `clipboard.write`。还可声明 `network.request`、`network.lan`、`media.read`、`background.task`。选择提供方后，声明的能力及当前活动主机均需逐项批准。
- 注册对象声明了 `onTick` 却没有写 `background.task` 时，导入把定时回调视为对宿主调度后台工作的请求，有效权限补上 `background.task` 并记为推断权限。设置页的权限列表显示的是该有效集合，勾选后仍须按源码与注册 ID 逐项批准；未获批准时 `foxy.background.*` 与回调调度不生效。从声明中移除 `onTick` 即不再推断。
- `endpointSettings` 默认是空数组。可写 `["endpoint"]`、`[{key:"endpoint"}]` 或 `[{key:"endpoint",activeWhen:{key:"enabled",value:"true"}}]`。条件支持嵌套 `all` 和 `any`，引用的键必须已在 `configure` 中声明。宿主按普通设置的默认值、依赖条件和已保存值计算活动端点。旧导入记录可在打开插件设置时补齐默认值。
- 网络请求还要匹配活动端点的协议、主机和有效端口。HTTPS 请求用 `JSON.parse(await foxy.http.request(options))` 读取结果。WebSocket 使用 `wss://`，底层 OkHttp 的 HTTPS 表示只用于传输层复核。私网连接另需 `network.lan`。

内置 `MainService` 在亮屏时启动已选提供方。启动完成后派发首次 `onTick()`，随后每次回调完成后等 5 秒，与三种内置云服务的轮询和重连各自调度。熄屏、暂停、系统配额超时或撤权都会停止旧会话。暂停和配额超时后需要明确恢复。关闭云快速同步时，插件收到的剪贴板变化不会进入云上传队列。

- `onStart(context)` 和正常关闭时的 `onStop(context)` 收到 `pluginId`、`providerId`、`settings` 和 `configuredSecrets`（只有已配置的密钥字段名）。来源失效或强制取消时直接释放资源，插件不能依赖停止回调完成清理。
- `onLocalEntry(entry)` 收到 `type`、`timestamp`、`origin`，文本另有 `text`，图片或文件另有 `uri`、`name`、`mimeType`。文本上限 48 KiB，URI 上限 4096 字符。来源为 `system-clipboard` 或 `manual-capture`。宿主过滤敏感条目和远端回声。
- `onRemoteDeleted(id)` 预留字符串 ID 参数。目前内置云服务的本地删除抑制操作没有提供方专属的远端 ID，因此不会触发此回调。
- 生命周期回调按会话串行执行。WebSocket、LAN 与媒体到达时会唤醒会话，能在回调等待纯 JS Promise 期间处理事件。单次 QuickJS 求值仍串行，等待宿主异步调用时遵循上文的求值边界。
- `foxy.crypto.sha3_512(text)` 和 `sha3_512Secret(field)` 返回 128 个字符的小写十六进制字符串。后者由宿主读取已声明的密钥。`derivePbkdf2(secretField, saltBase64, rounds, keyLengthBits, username, saltText)` 用 PBKDF2WithHmacSHA256 派钥，盐依次为 username、密钥、saltText 的 UTF-8 字节加上 Base64 解码后的 saltBase64；`rounds` 与 `keyLengthBits` 不是数字时按 100000 与 256 处理，数字再分别夹取到 1–2000000 与 128–512，输出 Base64。`aesGcmEncrypt(key, payload, nonce, nonceLength)` 返回包含 `nonce`、`sealed`、`ciphertext` 和 `tag` 的 JSON 字符串，二进制字段使用 Base64。空 nonce 时生成 12 至 16 字节随机值，默认 12 字节，认证标签固定 16 字节。`aesGcmDecrypt` 接受 `(key, nonce, sealed)` 或 `(key, nonce, ciphertext, tag)`。

媒体写入：`foxy.clipboard.publishMedia(bytes, mimeType, name)` 与 `publishLocalMedia(...)` 用 Base64 传入字节，宿主暂存文件并将应用自有的 `content://` URI 写入历史与系统剪贴板，只接受 image/ 前缀的类型（含对端用作通用图片标记的字面量 `image/*`）或 `application/pdf`、`application/zip`、`application/gzip`、`application/x-gzip`、`application/octet-stream`；单条不超过 20 MiB，文件名先降为 `[A-Za-z0-9._-]` 再按类型补扩展名。`foxy.media.watchImages()` 与 `foxy.media.onEvents(handler)` 监听新截图，队列最多 64 条。也可以用 `foxy.media.drain()` 取出积压事件。

### 本地网络（foxy.lan）

`foxy.lan` 提供受权限约束的局域网 socket，只在 App 会话与已授权的剪贴板同步提供方里存在，两者都要求 `network.lan`：

- `await foxy.lan.identity()` 返回 `{id, certificate, publicKey, subject, fingerprint}`。身份按插件 ID 生成并持久保存在应用私有目录的 PKCS12 里，`id` 是公钥 DER 的 SHA-256 小写十六进制。`certificate` 为 Base64 编码的 DER，`fingerprint` 为证书 SHA-256 的 64 个小写十六进制字符。
- `listen(firstPort, lastPort)` 开 TCP 监听，返回 `{id, port}`，端口区间最宽 129 个；`connect(host, port)` 返回连接句柄。
- `startTls(id, client, expectedFingerprint)` 在已有连接上升级 TLS：`client` 为 `true` 时本端作客户端、`false` 时作服务端并要求客户端提供证书；`expectedFingerprint` 非空且与对端证书不符会直接关闭并报错。返回 `{id, fingerprint, certificate, publicKey, subject}`。
- `readLine`／`sendLine`／`watchLines` 按行通讯（行不超过 64 KiB，UTF-16 与 UTF-8 双限，发送拒绝 CR/LF）；`readBytes(id, length)` 与 `serveBytes(firstPort, lastPort, bytes, peerFingerprint)` 交换二进制载荷（不超过 20 MiB）。 `serveBytes` 必须提供对端指纹，每次只服务一个入站连接。
- `udpOpen(port)`／`udpSend(id, host, port, text)` 收发 UDP，报文不超过 8 KiB；`host` 传 `broadcast` 时发往 `255.255.255.255`。
- `onEvents(handler)` 接收事件数组，`drain()` 主动取出积压事件。事件类型有 `datagram`、`accept`、`line`、`closed` 和 `sent`。`accept.listener` 标识监听器，`accept.id` 标识连接。`watchLines` 监听时仍可发送，读到 EOF 时关闭连接并发出 `closed`。`close(id)` 关闭单个句柄，每会话最多 16 个活动句柄。

TCP 入站、UDP 来源和出站目标仅允许 RFC 1918（`10/8`、`172.16/12`、`192.168/16`）与 IPv6 ULA（`fc00::/7`）。主机名的每个解析结果都必须通过检查，连接和发送直接使用已核对的地址。UDP 发送额外支持显式 `broadcast`。超长 UDP 报文整包丢弃。

### 后台与计时（foxy.background）

- 同步提供方声明并获准 `background.task` 后，可调用 `foxy.background.sleep(ms)`（0 至 60 秒）、`every(ms)`（间隔夹取到 1 秒至 24 小时，越界不报错，每会话最多 4 个）、`cancel(handle)` 和 `wake()`。定时器与唤醒请求触发 `onTick`。回调本身仍受 30 秒预算约束。
- 前台 App 获准 `background.task` 后可用 `wake()` 请求唤醒当前选择。没有活动选择或已暂停时返回 `false`。唤醒请求仍受屏幕状态与提供方授权约束。
- `foxy.timing.now()` 和 `foxy.timing.sleep(ms)` 用于普通计时。App 的 `foxy.network.lanAllowed()` 表示已装载 LAN 桥，实际请求仍需授权。

## 网络与安全

- 语音连接和请求只允许 `wss://` 与 `https://`，且主机名必须同时满足「脚本声明」和「用户明确批准」。App HTTP 只用 HTTPS，App WebSocket 只用 WSS；普通设置中格式安全的对应端点可以贡献精确主机，仍需逐插件、逐主机授权。
- 授权按插件分别保存，不会因一个插件已获准就顺带批准其他插件。插件设置页可以查看并撤销授权；撤销当前 App 能力或插件主机授权会关闭该插件的活动 App 会话，取消网络任务并恢复未确认预览。
- 带 userinfo 的 URL（`https://user@host/`）一律拒绝，避免用凭据前缀伪造已批准域名。
- `headersJson` 里不能出现 `Host`、`Content-Length`、`Content-Type`、`Connection`、`Transfer-Encoding`、`Proxy-Authorization`、`Upgrade`、`Authorization` 这些由宿主或 OkHttp 管理的头；头值里的换行会被剔除，长度也有限制，防止请求头注入。
- `secretField` 必须是已声明的 `ui.secret` 字段。密钥由宿主在 Android Keystore 加密后保存，脚本只能给字段名，拿不到值。
- 语音会话开始前宿主会核对脚本声明的域名是否都在批准清单内；不一致就直接报错。App 的能力授权与每次 HTTP 目标校验分别执行。
- 剪贴板同步在 `js_clipboard_sync_permissions` 中单独保存授权，绑定插件 ID、注册 ID 和源码 SHA-256。每次使用都复核声明的能力、活动主机和来源。

完整数据备份会包含自行导入的插件、插件普通设置和授权记录。`ui.secret` 保存的密钥在备份中仍是密文；Android Keystore 的解密密钥不会随备份导出，因此换设备、卸载重装或清除应用数据后，需要重新填写密钥。不要把密钥写进脚本源码或声明成 `ui.text` 普通设置。

## 运行时限制

| 资源 | 当前上限 |
| --- | --- |
| 脚本源码 | 2 MiB |
| QuickJS 堆 | 16 MiB |
| 顶层初始化 | 1.5 秒 |
| App／原生文字服务连续 JavaScript | 1.5 秒；不以同步宿主调用或纯微任务循环续时 |
| App 回调／App 与原生文字服务异步总等待 | 180 秒；仍受每次 HTTP 等接口自身超时约束 |
| 二进制解码或音频拼接 | 4 MiB |
| HTTP 响应或解压结果 | 2 MiB |
| WebSocket 单条消息 | 1 MiB |
| App WebSocket 入站队列 | 最多 8 个事件；满时关闭对应连接 |
| 语音 HTTP 请求体 | 8 MiB |
| App 与同步 HTTP | 文本请求 1 MiB、文本响应 2 MiB、Base64 二进制请求与响应各 20 MiB（解码后） |
| 同一会话的 WebSocket | 最多 4 条 |
| SSE 单行／单个累计事件 | 各 2 MiB；事件含名称、各 `data` 行及连接换行 |
| 同一 App 会话的流 | 最多 4 条 |
| `settings.set` 普通设置 | 单值 64 KiB；会话合计 256 KiB |
| `foxy.storage` 持久值 | 键名最多 64 个 UTF-16 code unit；字符串值按内容最多 16,384 个 UTF-16 code unit（不含 JSON 引号与转义），非字符串值按编码后的 JSON 文本长度计；每个稳定插件 ID 合计 1 MiB UTF-8 且最多 256 个键。值必须是完整 JSON，GET 返回解析后的值 |
| 插件服务输入／输出 JSON | 各 256 KiB UTF-8 |
| 剪贴板同步 LAN | UDP 报文 8 KiB、行 64 KiB、字节载荷 20 MiB、端口区间 129 个、每会话 16 个句柄、事件队列 64 |
| 剪贴板同步计时器 | 每会话最多 4 个；间隔 1 秒–24 小时；`sleep` 上限 60 秒 |
| 剪贴板同步回调 | 同一会话最多 17 个在途；单次 30 秒（`onStop` 1 秒）；单条参数 64 KiB |
| 剪贴板同步媒体 | 单条 20 MiB；只接受清单内的 MIME；文件名先净化再补扩展名 |
| 文字处理输入／输出 | 各最多 8192 UTF-16 code units；输入另取字段 maxLength 较小值 |

这些预算分别约束脚本、宿主缓冲和传输，不能相互替代。

- 回调等待预算：`start` 10 秒、`audio` 3 秒、`onMessage` 30 秒、`stop` 35 秒。`onMessage` 比 `audio` 宽松得多，因为最终句可能要先经 `foxy.services.call` 等一次 HTTPS 翻译。
- 语音发起的单次服务调用仍为 20 秒，包含提供方求值及 HTTPS 请求。App／原生文字处理发起的服务调用为 180 秒异步总等待，并受 1.5 秒连续 JavaScript 限制；这不把 App HTTP 的 60 秒上限延长为 180 秒。
- 结束识别后，宿主最多等 40 秒让插件把最终结果交回来，超时按会话结束处理。这比 AIDL 提供方的 3 秒宽松，因为「单次请求」模式的插件要先把整段音频 POST 上去再取回文本。
- 回调抛异常即视为该操作失败。能自愈就自己捕获，否则返回 `{error: message}`。
- 音频由宿主按会话排队并限流；插件跟不上时不会无限积压。

## 最小示例

这是一段传输骨架，不是某家服务商的协议——把开始/结束帧和响应解析替换成目标服务文档里的格式：

```js
foxy.plugin.register({
  id: "skeleton-asr",
  name: "Skeleton ASR",
  version: "1.0.0",
  hosts: ["speech.example.com"],
  features: [{ type: "voice.asr", id: "asr", label: "Skeleton", sampleRate: 16000 }],
  configure(ui) {
    ui.secret("apiKey", "API key");
    ui.text("endpoint", "Endpoint", "wss://speech.example.com/v1");
  },
  async start(context) {
    const socket = foxy.websocket.connect(context.endpoint, "apiKey");
    await foxy.websocket.waitOpen(socket);
    await foxy.websocket.send(socket, JSON.stringify({
      type: "start", sample_rate: context.sampleRate, task_id: context.taskId
    }));
    return socket;
  },
  async audio(context) {
    await foxy.websocket.sendBinary(context.socket, context.pcm);
  },
  async stop(context) {
    await foxy.websocket.send(context.socket, JSON.stringify({
      type: "finish", task_id: context.taskId
    }));
  },
  onMessage(event) {
    const packet = JSON.parse(event.message);
    if (packet.type === "ready") return { ready: true };
    if (packet.type === "partial") return { partial: packet.text };
    if (packet.type === "final") return { final: packet.text, ended: true };
    if (packet.type === "error") return { error: packet.message };
    return {};
  }
});
```

真实插件的写法可以参考仓库里的 `app/src/main/assets/bundled/js-voice/qwen-asr.js`、`doubao-asr.js` 与 `tencent-asr.js`：一个走 JSON 文本帧并支持服务器改写端点，一个走二进制长度前缀 + gzip 帧，一个用 HMAC-SHA1 签名拼 WebSocket 查询串。服务提供方的最小示例是 `app/src/main/assets/bundled/js-apps/bilibili-translate.js` 的 `foxy.service.register` 段。

## 英文原文

本页对应的上游指南见 [Foxy JavaScript Plugin Guide（英文原文）](/features/voice-input-js-en)。


## 宿主维护与验证

生产实现位于 `input/voice/js/`。`JsVoicePrelude` 声明 JavaScript 全局接口，App 与语音会话分别安装自己实际支持的绑定；设置页与导入求值使用 `JsVoiceStubNatives`，不执行运行时网络或真实签名。`foxy.capabilities` 在 describe／import 阶段使用 App + voice 的发现并集，保证插件顶层条件注册不丢入口；App／voice 运行会话则必须按各自真实绑定精确报告。
新增 API 必须同步 prelude、对应真实实现、describe stub 与三类 capability 测试，再让 `JsVoiceBridgeContractTest` 加载真实 bundled 脚本验证。测试既要证明 discovery 并集能发现全部入口，也要证明临时环境不能实际调用网络／编辑器，并防止运行会话误报能力。

提供方以 `js:` 前缀注册到共用 `VoiceInputProviderRegistry`，复用 `VoiceInputProviderManager` 的会话、录音和回填。取消与旧会话回调必须失效，不能另造一套输入结果队列。

剪贴板同步由 `JsClipboardSync*` 一组类承担：`JsClipboardSyncMeta` 解析注册声明，`JsClipboardSyncProviders` 合并目录，`JsClipboardSyncSelection` 保存选择，`JsClipboardSyncPermissions` 管授权，`JsClipboardSyncOwner` 持有会话，`JsClipboardSyncSession` 派发回调，`JsClipboardSyncBindings` 装宿主桥，`JsClipboardSyncLanHost` 与 `JsClipboardSyncImageWatcher` 提供 LAN 与截图监听。`MainService` 的 `MainServiceJsSyncGate` 决定服务是否自动启动、是否跑 tick 与是否进前台。改动这些类时要同步 `JsClipboardSyncBindingAccess` 的真实实现、App 侧的 `__n_appLan*` 桥、prelude 的条件挂载，以及 `JsClipboardSync*Test` 与 `JsAppLanBridgeTest`。

运行目标 JVM 测试 `--tests 'org.fcitx.fcitx5.android.input.voice.*'`，再构建 Debug。测试通过不能替代真实云端服务联调；服务商鉴权与识别效果需在配置后单独确认。
