# 正确性约束与代码定位

本页保存中州鹅现行的输入、前端、配置和数据约束，以及从工作区 `AGENTS.md` 移出的详细定位表。修改对应区域前先核对生产调用与测试，不能只确认文件存在。历史报告用于解释来源，不替代当前实现。

下文简写的 Kotlin 路径相对主仓库 `app/src/main/java/org/fcitx/fcitx5/android/`；测试类在 `app/src/test/` 或 `app/src/androidTest/` 中查找。

## 输入链路与事件队列

`input/FcitxInputMethodService.kt` 的 `postFcitxKeyJob` 在入队前取得 ticket，再复用 `postFcitxJob` 的串行队列。`core/DirectRimeBackend.kt` 在单一 owner 线程操作 librime，并校验输入会话代次。

自 [PR #50](https://github.com/SandyYuR/Zhongzhou-Goose/pull/50) 起，`startFcitxJobQueue` 在 `fcitx.interactiveDispatcher` 上逐项 `join` 服务任务；`DirectRimeBackend.interactiveDispatcher` 就是 `rime-main` owner。经 `postFcitxKeyJob` 的按键、候选点选与音节标签任务也在该调度器上启动，`postFcitxJob` 的普通任务仍在连接的生命周期作用域执行。等待 Ready 的任务经 owner 队列恢复，使 Ready 回调与 ReadyEvent 先完成。这一调整不改变单一 FIFO、ticket、代次与 `canDeliverInputKey` 校验；不得为此新增第二条按键队列或在 owner 内等待 UI 消费。

当前事件载体是 `core/InputEventQueue.kt`，不是早期报告中的 `Channel(UNLIMITED)`：

- `ArrayDeque` 保存有序事件批次，真实提交、删除、按键转发、Ready 等生命周期事件形成不可跨越的合并边界。
- 只有相邻展示批次可以合并，保留对应状态的最新值；启用输入统计时，它们可以附带有界的统计键记录，但不能把展示合并或统计丢弃策略扩展到输入副作用。
- `available` 的 `Channel.CONFLATED` 只用于唤醒消费者，不承载正文。看到这个常量不能据此断言正在丢键。
- `awaitCapacity` 在进入 native owner 前等待；独立消费者仍可请求候选，不能让 owner 阻塞等待 UI 消费造成死锁。

`InputEventQueueTest` 检查慢 UI 状态合并、提交/Ready 顺序和背压时 owner 仍可读取；`InputKeyGateTest` 检查按键接收门控。检查工作流是否仍执行这些测试，并核对测试行为，而不是只看名称。

服务和 `BaseInputView` 继续独立订阅同一个完整 `eventFlow`，不得竞争消费 `InputEventQueue`。2026-12-06 曾试验在视图订阅处另加批次流及后台合并队列，因真实中文场景尚未证明稳定收益，最终提交范围撤回该试验；原 owner 前的队列合并与背压不变。取舍与对照见[应用侧性能复核](../changes/2026-12-06-app-perf-review)。

`MacroInputController` 区分 `tap` 的瞬时按住与显式 `down` 持有。下一次输入前可提前释放尚在等待 UP 的瞬时 Fcitx Tap，释放回调必须幂等；不得释放显式 Down、清掉其修饰键或改变取消时的兜底释放。孤立 Tap 保留 50ms DOWN/UP 间隔，只移除宏最后一步之后无后续步骤的额外步间等待。`MacroInputControllerTest` 检查释放顺序、重复释放、跨执行持有及取消边界；不把该改动描述为消除首字固定 50ms 延迟。宏键焦点清理保留即时动作，同一 InputView 的待执行延后回调只排一次，并在 detach 时取消。

键盘与编辑工具面板执行宏时，全选紧接 JS 工具的组合由 `JsApps` 在当前来源、授权和原编辑器检查通过后执行全选。目标缺失、短命令重名、密码框、取消授权或输入会话失效时跳过该组合。宏启动的会话按需附窗，输入视图结束时要取消仍在等待的无窗会话。读取过长选区时拒绝截断，防止以局部结果覆盖完整选区。见[键盘布局和 App 切换](./js-voice-plugins#键盘布局和-app-切换)。

键位主点击在当前 `TextKeyboard` 实际绑定的 `MacroKey` 上判断资格。匹配键名和键面的单字母 Fcitx Tap 可在普通文本会话走 `AlphabetKey` 的 `FcitxKeyAction`。在检查显式持有、粘滞修饰键与大小写状态前先释放旧瞬时 Tap。虚拟事件仍使用既有 `InputKeyGate` ticket、队列和 owner，`KeyboardWindow` 按普通字母路径只消费一次单次层。物理宏继续由 `MacroConsumedAction` 处理层消费。条件、对照实验及回归见[字母宏路径和候选交付复测](../changes/2026-12-07-letter-macro-tradeoffs)。

服务队列中的工作是挂在共享引擎作用域下的惰性 `Job`，但由当前输入法服务负责启动。服务退出会先关闭自己的队列：尚未被消费者取走、或向已关闭队列发送失败的工作必须取消并结算 ticket／完成回调；已经取走并开始运行的工作不能随缓冲区一起中断。候选分页模式请求在未交付工作取消后不得向同一条关闭队列递归重排。`FcitxServiceJobQueueTest` 覆盖缓冲、拒收、运行中工作和另一个客户端仍持有共享引擎的情况。

细粒度输入诊断只在 `inputDiagnostics` 构建中启用；关闭时不创建 `ServiceTask`，也不为诊断登记逐任务完成回调。`rime.service.waiting/running` 描述已接收工作的生命周期，`rime.service.wait_ns` 从服务入队算到工作开始；`rime.events.pending_batches` 是 `InputEventQueue` 的真实批次数，`rime.events.presentation_replaced` 只计算相邻展示替换；`rime.events.result_wait_ns` 从事件批次产生算到服务开始处理，另以 `rime.events.flow_wait_ns` 区分 Flow 交付。它们不是丢键计数，也不能将不同阶段的分位数相加成端到端分位数。

`DirectRimeBackend.maintain` 薄委托 `DirectRimeMaintenanceCoordinator.run`。协调器保存本次 previous metadata，仅在维护 token 仍为当前代次、started 且尚无 usable binding 时恢复。恢复前经 Backend 原锁读取当次 metadata，缺失时才准备 previous；prepare 后再次读取决定 begin 或 clear，显式 `needsRime = false` 不提升。取消仍经 `NonCancellable` 恢复并传播，恢复错误保留到当次 primary 的 suppressed，具体时点见[维护与绑定恢复协调](#维护与绑定恢复协调)。`MaintenanceSaveTest` 继续覆盖 owner 前取消、操作后取消、失败反馈和维护中切换编辑器。

其他输入约束：

| 约束 | 当前入口 |
| --- | --- |
| 异步交付前验证 session/generation；同代次 `needsRime` 只提升 | `DirectRimeBackend.prepareInputSession` / `requireInputSession` |
| 分页遇组合变化必须取消，批间让出执行机会 | `core/CandidatePageReader.kt` 中的顶层函数 `readCandidatePage` |
| 部署、同步与重载期间关闭按键处理，finally 恢复 | `DirectRimeBackend.maintain` → `DirectRimeMaintenanceCoordinator.run`；实际 enter／leave 与 `keyGate` 回调仍在 Backend |
| commit 只消费一次，展示刷新不得移动光标或重放旧提交 | `refreshPresentation` 与 native action 13；action 9 仅用于真实原始编码光标移动 |
| 候选点选绑定实际显示的数据版本与原始序号 | `CandidateSelectionTarget`、`selectCandidateIfCurrent`、`DirectRimeInteractionTargets`；横向、展开和浮动入口共用服务串行队列 |
| DOWN 必须有兜底 UP；focus 不覆盖显式 inactive binding | `focus` / `deactivate`、`KeyboardInputLifecycleTrackerTest` |
| 临时线程优先级必须恢复；提升失败不拒键 | `core/InteractiveThreadPriority.kt` |

普通文本框仅在引擎已启动、方案列表为空，且输入绑定的拒绝原因为 `NoSession`（门控状态 2）时，才可绕过不存在的 Rime 会话，将按键 DOWN/UP 直送编辑器。该路径保持原有 ticket、代次、队列与维护屏障，不进入 Rime 组字，也不提供中文候选或方案标点转换；有方案但会话不可用时仍拒绝输入。维护、过期绑定和部署失败等其他门控拒绝同样继续拒键。密码/直接输入绑定另按既有策略通过同一门控转发 DOWN/UP：密码框是否进入 Rime 由「日常调整 → 输入与候选 → 允许在密码框中使用输入法」决定；开启后仍保留 `noLearning`、统计排除与语音按钮过滤，敏感会话隔离不取消。`Native.beginInput` 内的会话创建、方案/开关恢复与首次状态发布都属于同步绑定阶段，保持交互线程优先级，失败时也必须恢复原优先级。回归入口为 `InputBindingStartupTest.aWorkspaceWithoutASchemaStillTypesEnglishDirectly`、`ordinaryAndSensitiveRimeEditorsStillRequireASchema` 与 `directInputCannotBypassMaintenanceOrAStaleBinding`。

新会话的方案与 `ascii_mode` 直接采用 `Native.beginInput` 返回的快照，不能用上一编辑器发布的状态再次调用 `select_schema` 或 `set_option`。方案的 `reset`、已保存的开关值和 `switcher/fix_schema_list_order` 均由 librime 决定；临时西文状态不能由前端回放到下一应用。普通可学习编辑器默认经「使用单一 Rime 会话」跨应用复用仍有效的 live native session；复用前总是清空 composition，因此显式中英文状态、当前方案和会话内开关保留，临时 inline ASCII 随 composition 结束。关闭该设置后退回仅同应用复用。部署、同步、维护或停止使旧会话失效后，新会话才重新应用上述 reset／恢复规则。真实引擎回归入口是 `DirectRimeFrontendTest.newSessionsRespectRimeAsciiReset`、`newSessionsRespectRimeSchemaOrder`、`newSessionsKeepRimeSavedAscii`、`newSessionsKeepRimeRecentSchema`、`newApplicationDoesNotInheritInlineAscii` 与 `singleSessionPreferenceControlsCrossApplicationReuse`。
可选设置「每次打开键盘默认中文」开启时，Kotlin 经 `Native.beginInput` 传入 `resetAscii`，native 在会话绑定和方案／已保存开关恢复完成后、读取最终快照前检查 `ascii_mode` 并切回中文：普通会话走 `Engine::setOption`，命中 `switcher/save_options` 时同步将 `var/option/ascii_mode: false` 写入 `user.yaml`；敏感会话（`noLearning=true`）只调用底层 `set_option` 重置当前会话，不写用户配置。默认关闭，不改变方案 `reset`、单会话复用或菜单记忆规则。native 契约入口为 `engine_test.cpp` 的 `testStartInChineseResetsRestoredAscii`，JVM 入口为 `InputBindingStartupTest.startInChineseModeResetsReusedAndRestoredAscii`。

复用要求前后两个输入框的 native `noLearning` 都为 false、原 session 仍有效；同一非空应用名的普通编辑器始终可以复用，开启「使用单一 Rime 会话」（默认开启）时，跨应用以及无法取得应用名的普通编辑器也复用同一会话。密码、PIN、禁止个性化学习和 Direct Boot 均隔离会话，回到普通输入框时也不能复用先前的敏感 session；仅清空 composition 不足以清除 librime commit history、Lua 等组件的内部状态；公开 API 无法只清除这部分状态。普通 live 复用会保留这些上下文，这是单会话语义的固有部分，因此敏感边界仍必须销毁重建。经过密码框后恢复 `ascii_mode` 的方案 reset 值符合这一契约，不能为保留 Shift 临时模式而重放前端快照。

使用新版内置引擎时，编辑器的学习策略在 native owner 上同时写入 `private_mode` 和 `_no_learning`。敏感策略不写入 `user.yaml`；「每次打开键盘默认中文」在敏感会话中也只重置会话内的 `ascii_mode`，不落盘。敏感策略在同一编辑器代次内改变时，也销毁旧会话，重建提交历史与插件状态。普通绑定保留方案自身的 `private_mode` 选择及保存规则，主机强制设置只用于敏感会话或清理旧组字。切换方案后重新确认敏感标志，普通菜单开关不能覆盖编辑器强制的保护。接管的引擎日志在敏感期间不记录正文。普通输入、私密输入和恢复学习的实测见[2026-12-10 引擎适配](../changes/2026-12-10-rime-private-logging)。

状态区方案开关的 native action 8 和菜单中英文切换的 action 6 共用 `Engine::setOption`，仅将已部署 `default.yaml` 的 `switcher/save_options` 成员写入 `user.yaml` 的 `var/option/<name>`；内部下划线选项不保存。librime Switcher 使用 `.default`，不能合并当前输入方案下的同名列表。重部署、同步或重启后清除白名单缓存；互斥组和 `ascii_mode` 的关闭值与开启值都按列表保存，按键产生的临时西文变化不经过这一前端保存入口。会话恢复仍由 librime 执行，方案 `reset` 保持优先。菜单切换项用编码区相同的资源文案显示目标模式，英文状态的菜单入口也复用英文模式文案；内部 action ID、`ascii_mode` 名称与子模式身份不随显示名称更改。`engine_test.cpp` 检查写入范围，`DirectRimeFrontendTest.schemaSwitchPreferencesSurviveNewSessionsAndRestart` 使用真实 librime 检查跨会话、重启、互斥组、reset 和白名单更新；`modeMenuRemembersBothDirections` 与 `modeMenuWithoutSaveOptionsStaysSessionLocal` 检查菜单切换的保存与不保存边界。仅运行 fake API 测试不能证明真实恢复行为。

librime 内部 Switcher 也可能在自身应用开关时直接写 user config，而不经过 `Engine::setOption`。direct-rime 不在 option 通知回调里访问 librime；它在 owner 的 key/action 返回后比较 `var/option/<name>` 的内存值与上次已成功落盘的缓存，只对发生变化的 `save_options` 原子重写 `user.yaml`。写入失败保留待写标记并在后续 key/action 或绑定时重试，避免长会话或进程死亡使菜单偏好只留在内存。序列化只使用公开配置树；遇到无法用公开路径表达的键时失败关闭并保持原文件，成功重写则与 librime 自身保存一样会规范化 YAML，不承诺保留注释或原键序。

Native owner 只缓存 `schema_id`、`schema_name` 与 `ascii_mode` 三个稳定 status 字段，键为 generation、native session 与 `optionsRevision`。本次 context 和 tabs 动态读取完成后才能判断命中；命中和新读都要复查原子版本。读取期间版本变化最多复读一次，持续变化、API 失败或两段文本合计超过 64 KiB 时返回本次完整读取结果但不建立缓存。新 generation、end、stop、维护、部署、同步和重新初始化都失效；过期 generation 请求不得清掉当前编辑器的有效缓存。缓存不保存 `RimeStatus` 指针、不缓存 composing 字段，也不能用来恢复上一编辑器的方案或中英文状态。`read_status` 仍表示整个处理阶段，真实 API 调用另有 `rime.direct.get_status` trace。

Kotlin 的 `DirectRimeInputMethodEntryCache` 只保留最后一个不可变展示对象。中英文模式、中文态的方案 ID／名称或资源显示名变化时重建；西文态忽略没有显示的后台方案字段，回到中文态按当前方案重新比较。该缓存不保存输入绑定，也不改变方案恢复行为。

`core/DirectRimeAssetPrewarmer` 只预读文件页，不进入服务队列或 owner：键盘显示后延迟 200 ms，在 owner 上经 `Native.prewarmAssets` 取得生效方案的 `build/<translator/dictionary>.table.bin` 与 `<grammar/language>.gram` 相对路径，优先 profile、缺失时回退共享目录，再在单线程低优先级 IO 上按 `mincore` 读取缺失页（最大 512 MiB，Android 8.1 以下不执行）。Direct Boot、维护中、未就绪、ASCII、已有 preedit、直接输入及密码／敏感输入框不预热；真实按键或触摸、键盘隐藏、会话失效、方案或中英状态变化都会取消，低内存、省电或高热时预算为零。预热失败只记日志，不影响输入。

### 按应用设置与编辑器上下文

`AppInputPreferences` 以输入框的完整包名匹配规则。输入法无需查询已安装应用。用户启用最近包名记录后，普通输入的包名在主线程去重，只在进程内保留最近 12 个，自身、内部编辑和受保护输入跳过。手动保存的规则进入默认偏好，最近包名列表不落盘。

`DirectRimeBackend.begin` 在 owner 内读取本次绑定规则。指定语言的应用优先于全局 `resetAscii`。内置引擎与外置变体都在 `Native.beginInput` 的首次快照前临时应用开关。除三个常用开关外，只允许当前方案可见的独立二态开关。应用初始值直接使用会话的 `set_option`，结束时恢复被覆盖的旧值。用户后续主动切换、新方案显式重置的值优先。状态区和按键触发的方案切换都要核对新方案的 `reset`。敏感、禁学习和首次解锁前的输入跳过应用规则。

只有包名对应的规则明确开启上下文、活动 EVO 扩展表提供完整的 `set_editor_context` 槽、且引擎允许普通输入时，后端才发布可读的输入代次。主线程校验代次、输入连接、光标与内部编辑状态。优先用 `EditorInfo` 初始窗口，缺失时由 `EditorContextReader` 在单并发 IO 中补读，owner 按原按键队列处理。光标两侧分别截取最多 32 个 UTF-16 代码单元，避开截断的代理对。非零位置的空前文按未知处理。选区只传存在标记。离焦、换连接、外部移动或进入内部编辑时旧样本失效。原生交付前再核输入代次及隐私状态，清理会话时一并清除引擎上下文。

普通输入中，独立 Shift 等修饰键实际改变中英文模式时，撤销该项临时恢复记录。组字期间的行内英文仍由方案处理。向编辑器透传非修饰按键的按下事件或执行周围文本删除时，丢弃此前的上下文样本，即使光标坐标相同也要重新读取。

### 维护与绑定恢复协调

`core/DirectRimeMaintenanceCoordinator<B>` 唯一持有维护 Mutex，通过固定 `Owner<Binding>` 投影调用后端当次状态和实际动作。Backend 继续持有 private Binding、epoch／bindingLock、started／Snapshot、keyGate／events 和原 native owner；协调器不创建 owner、scope、dispatcher 或线程，不取得实时输入绑定或 native session 的所有权。

Mutex 覆盖屏障、owner 操作、`NonCancellable` 恢复及 finally；取消等待 Mutex 的请求不进入维护，不推进 epoch。取得 Mutex 后，`enterMaintenance` 仍在原 try 前，依次 maintenance=true、block、锁内保存 previous／推进 epoch／binding=null／invalidate，返回当次 token。屏障失败不进入恢复或 leave，但 Mutex 沿原 withLock 解锁；进入 try 后的 fatal Error 只经过 finally，不作为可恢复 Exception 捕获。

带暂存的管理操作通过 `runStaged` 复用同一 Mutex：外部控制面 lease 只能在取得 Mutex 后获取，排队或取消等待时不持有；prologue 在 owner 上执行，重文件准备在 `runInterruptible(Dispatchers.IO)` 中执行并可被中断。`enterMaintenance` 前复查取消；revalidate 与 commit 必须在同一次 owner critical section 内以 `NonCancellable` 完成。stage 失败、取消、屏障进入失败或 revalidate 失败且尚未开始 commit 时，在 `NonCancellable + Dispatchers.IO` 中 abandon；已经进入维护屏障的路径先离开维护，再清理暂存，不让文件清理占用输入 owner。commit 开始后的清理由操作自身事务负责。控制面 lease 覆盖暂存、提交和失败清理，在 finally 关闭，关闭失败不得遮盖原失败。

owner 内保持 clearBinding、清状态菜单并交付 token 事件、维护提示、operation、可选方案刷新、激活完成和恢复顺序。恢复动态检查 started、token／inputSession 和 usable，再按上述两次原锁读取使用 current 与 previous metadata；不将两次读取扩大成新锁区间，也不承诺锁区间外无条件的并发覆盖保证。

Exception 恢复继续 `withContext(NonCancellable)` 再进入原 owner，先处理 `DirectRimeEngineOperations` 激活失败，再检查 token，按外部失败 Boolean 决定是否恢复；取消和 `EngineSwitchRecoveredException` 不显示普通错误。恢复错误附加到协调器实际捕获的 primary，显式 self 排除、最后清 maintenance 及 keyGate.running(当次 started) 保留，实际 leave 动作仍由 Backend 执行。调试 coroutine transport 可能复制标准 Throwable，source 与跨边界实际 primary 的同对象不是新增约束。

`DirectRimeMaintenanceCoordinatorTest` 使用真实 dispatcher、Mutex、同步代次／metadata 与 InputKeyGate，检查屏障、并发等待、取消、两次 metadata 读取、错误恢复和门控；受控错误的 identity 与普通 IOException transport 分别检查。真实 Backend 的 `MaintenanceSaveTest`、输入绑定、发布状态及 `InputKeyGateTest` 继续同跑，原始当前提交与设备范围见[第 5 项固定记录](../changes/2026-11-14-direct-rime-responsibility-splits.md#第-5-项-维护与绑定恢复协调)。

### 后端展示与菜单

`core/DirectRimeStatusMenu` 只组装状态菜单并将动作 ID 解码为命令；互斥组选项仍先关闭其他成员，再启用目标。`core/DirectRimePresentation` 只将本次 Snapshot 转成预编辑、面板、带 generation／`tabsRevision` 的音节标签和候选展示值。展示转换不得消费 commit、调用 native 或自行推进候选版本。

`core/DirectRimePublicationState` 集中持有 client preedit、input panel、输入法展示条目、状态菜单四类缓存，以及 `publishedGeneration`、`candidateVersion` 和候选事件缓存。它在同一 owner 上判断展示变化、推进候选版本、登记候选点选目标，并生成统计／提交先于展示的完整输入事件批次；绑定结束时清空 client preedit、input panel 和候选缓存并使旧候选目标失效，状态菜单与输入法展示条目保留到新绑定发布。菜单构建与 commit 计时通过构造时注入的 builder／`CommitClock` 调用。状态类不持有 native 快照、不调用 Native、不创建线程、不直接写队列，不取得输入绑定或 native session 的所有权。

`DirectRimeBackend` 继续持有输入 generation、本次 native 快照、输入门控及 native 生命周期。后端先校验当前绑定与结果代次，在 owner 上按需调用 `Native.options`，再将结果与本次展示上下文交给发布状态，最后调用 `events.offer`。过期结果不得推进发布代次、候选版本或覆盖当前缓存；提示计时与寿命由 `DirectRimeStatusHintScheduler` 在原 owner 上协调，通过后端的 started／generation 检查后才调用发布状态更新面板。候选点选与分页读取沿原 owner／队列执行，目标规则交给 `DirectRimeInteractionTargets` 动态判定，实际 Native 与最终结果门仍在 Backend。`clearStatusActions` 只清菜单缓存，维护与启动等生命周期事件仍由 Backend 构造和交付。

`FcitxConnection.runImmediately` 的回调接收只读 `FcitxImmediateState`，在调用线程同步执行，不挂起或排到工作线程；进入回调前仍检查连接及生命周期取消。接口只暴露已发布展示和实时就绪／输入许可等状态，不暴露会话变更或输入操作。`runOnReady`／`runIfReady` 继续使用 `FcitxAPI`，由具体操作按原边界进入 owner 或维护流程。

完整 `buildBatch`、绑定清空及候选版本转换、菜单清空和提示过期继续在 owner 上执行。四类对外展示缓存通过一个不可变 `FrontendPublicationFrame` 的 volatile 引用发布；完整批次中的展示计算与整帧替换、部分写的复制替换都在 `frameLock` 内串行完成，热读仍只读 volatile 引用，不加锁。frame 内的数组和对象发布后不得原地修改。`FcitxImmediateState` 的四个展示缓存是同一次 frame 捕获；`eventFlow`、inputSession、候选上下文、输入许可和就绪状态仍是实时值。需要组合多个展示字段的调用方必须在一次 `runImmediately` 中读取，不能把多次 `runImmediately` 当作同一帧。`InputView.onStartHandleFcitxEvent` 在同一次回调中读取 panel、输入法条目和状态菜单，再按原事件路径初始化展示；本轮没有保留额外的 UI 布局或渲染优化试验。候选版本仍单独保留 volatile 校验边界。`EngineLifecycleController.start` 的同步 `onStarting` 沿原行为在启动调用线程显示“准备中”面板；这一 `showUnavailable` 只在 `frameLock` 内替换 panel 并返回原有不绑定 generation 的面板事件，不改变候选版本或已发布 generation。

`ImmediateConnectionTest` 检查即时读取不等待占用中的工作线程、生命周期取消和真实 daemon 连接的同帧捕获；`InputEngineApiTest` 检查展示帧捕获与仍为实时值的生命周期状态。`DirectRimeStatusMenuTest` 与 `DirectRimePresentationTest` 检查菜单和显示转换规则。`DirectRimePublicationStateTest` 直接检查整帧发布与并发写入串行、后续部分写不改变已捕获帧、完整批次、统计与 commit 计时关联、候选版本失效／强制重发、绑定清空后的菜单与输入法条目保留、提示过期、不可用面板以及菜单清空后重建。`DirectRimePublicationContractTest` 通过后端的 `sendKey`／`setCandidatePagingMode` 入口检查统计与提交先于展示、发布目标的版本和过期结果不改状态；满足 `Snapshot.isUnchangedRelease` 的松键只更新后端持有的 native 快照。强制刷新仍读取新快照，不能重放旧 commit；仅在同代次、同分页模式且未触发既有候选失效条件时，重发候选而不推进候选版本。清空绑定展示仍推进候选版本，使旧界面持有的目标失效。Backend 集成 JVM 夹具替换了 Native，真实开关保存、跨会话恢复与触摸行为仍由 `DirectRimeFrontendTest` 验证；本次发布状态拆分范围见[2026-11-14 核对](../changes/2026-11-14-direct-rime-publication-state.md)，此前验证保留在[2026-11-13 后端重构核对](../changes/2026-11-13-direct-rime-backend-seams.md)。

### 瞬时提示调度

`core/DirectRimeStatusHintScheduler` 持有提示文本、提示 generation、Job 和既有 `StatusHintLifetime`，复用 Backend 的 engineScope、owner 与 uptime clock。它不创建新 scope、dispatcher 或线程，不取得输入绑定或 native session 的所有权，也不保存 native Snapshot、候选版本或发布缓存。`statusHintPresented` 继续先进入原 owner，再将提示 ID 与实际帧时间交给调度器。

默认只提示方案和中英文变化。附加的标点、全半角和其他开关提示读取已发布的可见开关标签，互斥组选取新启用的成员，组字或上屏时让位。

show 先取消旧任务并清文本、提示 ID 与 generation，再启动未呈现时 10 秒的兜底。首次有效 presented 将帧时间限制到 owner 当前 uptime 以内，截止时间为该帧加本次选择的 300–5,000 毫秒，默认 1,500 毫秒。早于 start、已过兜底期、重复呈现及旧提示 ID 均拒绝。owner 迟到处理呈现回调时保留原帧时间，已到截止时间便立即过期。

expiry 先核提示 ID，匹配时先清 Job、文本与 lifetime，再检查引擎 started 及提示 generation 是否仍等于当前输入代次，决定是否更新面板。expiry 保留提示 generation，显式 clear 才归零；旧任务不能清新提示。finalize、clearBinding、真实 DOWN 与 publish 沿原条件调用 clear／show。纯过期回调继续使用 `DirectRimePublicationState.expireStatusHint`，只清面板 auxUp／statusHintId 并交付原同代次单面板事件，不调用 Native、不重放 commit、不推进候选版本、native revision 或 tabsRevision。

`showUnavailable` 与 `EngineLifecycleController.start` 的同步 `onStarting` 保留原启动调用线程更新 volatile 不可用面板的例外，不改为异步调度，也不清原瞬时提示；该面板事件不推进候选版本或已发布 generation。

`DirectRimeStatusHintSchedulerTest` 使用测试专用虚拟 owner／Delay 检查寿命、迟到帧、旧 ID、替换、取消和输入代次变化。`DirectRimeStatusHintContractTest` 使用真实 Backend 与既有 Native shadow 检查 expiry 无 Native 刷新／commit 重放、绑定结束、停止清理先于 native finalize，以及 owner 阻塞时 startup 仍同步更新面板；回调同时核原 owner 线程。既有 `StatusHintLifetimeTest`、`InputEngineApiTest`、发布状态及输入绑定测试继续守护原规则，实际执行见[第 3 项固定记录](../changes/2026-11-14-direct-rime-responsibility-splits.md#第-3-项-瞬时提示调度)。

### 候选目标、坐标与展示快照

「始终」模式下，`InputDeviceManager` 开启浮动候选窗的事件接收，不能在回放当前帧后强制显示窗口。初次绑定、深浅色主题切换和模式重设都由 `CandidatesView` 按预编辑区是否可见、主候选是否非空决定显隐。空菜单的 `is_last_page` 可能未置位，`DirectRimePresentation` 将空分页统一为 `PagedCandidateEvent.Data.Empty`，避免在仅有提示或笔画的窗口中显示翻页按钮。

`CandidateWord.selectionTarget` 由生产者在发布前登记，包含编辑器/候选版本、原始序号及其局部页/全局含义。它不参与文字显示相等性。界面可以在不重绑相同文字的情况下更新目标，但不能用 backend 的最新版本给仍未加载完成的旧分页数据重新贴标签；点击时还需确认 adapter 项与 holder 实际显示的文字相符。`CandidateGenerationTracker` 同时观察引擎版本，避免第一屏相同就漏刷懒候选尾部。

EVO 辅助候选仅在实际引擎提供完整面板接口时启用。会话绑定或方案切换后重新配置，失焦清理交互状态。触摸目标 `AuxiliaryTarget` 携带编辑器代次、引擎面板修订及原始序号，经过 `postCandidateSelection` 进入 owner。执行前核对当前会话、修订、索引和笔画状态，原生层再检查可选标志并把原修订交给引擎。跳过无效项时保留原始序号。点选通过引擎产生上屏和统计，过期点击直接失效。

快照分别携带 `panelRevision`、`panelTips` 和 `auxiliaryCandidates`。JNI 展示复用和按键释放去重都检查这三项。每帧最多接收 256 条提示与辅助项，文本合计上限 64 KiB。失效或异常的面板只清理辅助展示和目标，已取出的上屏仍要交付。提示独立于主候选、编码、状态消息和编辑器内预编辑。首字笔画筛选时仅保留只读提示。

`PreeditUi` 测量编码区后再测量辅助候选栏。编码区有文字时，辅助栏、滚动容器、候选行和候选项均以编码区高度的 `EXACTLY` 规格布局，箭头在栏内垂直居中。长编码按可用宽度换行，行数相同时辅助项出现或消失不得改变编码区胶囊高度。没有编码文字时，单独显示的提示使用自然高度。`ContentWrapper` 只在绘制辅助栏时套用与预编辑背景相同的连续圆角路径，编码侧保持直边，外侧圆角随 RTL、尾部紧凑排列和主题半径计算。`PreeditLayoutTest.auxiliaryChoicesFollowEncodingHeightAndTrailingCorners` 检查高度关系、圆角外侧裁剪和清除辅助项后的高度恢复。

音节标签另用 `CandidateTabActionTarget` 保存 generation、`tabsRevision` 与发布列表中的索引。native 比较整组有效 label／span，任一变化都会推进 `tabsRevision`，因此文字相同但跨度变化也必须刷新点击目标。`CandidateAction`、`AuxBarAction`、键盘辅助条、回退辅助条与展开／固定 tabs 都保留该目标，经 `postCandidateTabAction` 进入原有服务队列，并在进入 owner 前后复查；不从最新快照给旧标签重新生成目标。JNI 展示复用与 `Snapshot.isUnchangedRelease` 同样核对 `tabsRevision`。

librime-evo 的拼音选择绑定原码、光标和显示修订。选择后可继续筛选当前音节之后的编码。预编辑着色由引擎 UTF-8 选区映射到 Android 文本区间。

键盘和浮动候选窗共用 `PreeditUi`。它用 `AppPrefs.keyboard.preeditCursorStyle` 选择当前段下划线（默认）、下游标或隐藏，缓存同时核对面板、字体代次和样式。先按编码的 UTF-16 光标处理插入点，再拼接辅助文字与笔画后缀。方案启用 `soft_cursor` 时只处理插入点处的 `U+2038`。分段着色、辅助文字格式和传给编辑器的 `FormattedText` 独立于样式。

下划线模式中，`PreeditTextView` 把 `UnderlineSpan` 换成本地标记，按 `Layout` 的选区路径逐行裁剪，字形下沿预留 0.5 dp 间距，线宽 1 dp。行间和末行都预留空间，切换选区时高度稳定。`PreeditLayoutTest` 核对明暗配色、下伸笔画、选区边界及多行像素，`PreeditStrokeDisplayTest` 核对光标和笔画后缀，`SettingsEntryNavigationTest` 核对选择、保存和搜索定位。

以下为中州韵定制 SDK 的兼容行为。九键完整音节栏的展示与选中后的候选筛选分别处理。自 SDK `android-sdk-20261120-1`（librime `7c61add0…`）起，音节栏只对九键数字输入显示：当前音节（跳过方案分隔符后）为字母时不生成音节栏，确认前缀后剩余的数字音节仍显示。`UseLiteralTabLabels` 仅在方案存在 `derive/fuzz`、跳过真实前导分隔符后的当前位置为数字且存在反向字母映射时启用字面过滤；没有 `derive/fuzz` 的方案保持原有音节栏和选中行为，包括既有补全与简拼标签。启用时，完整音节栏只显示本音节拼写能匹配当前输入边的 label；模糊派生、简拼、补全或纠错可让候选进入图中，不能据此把其他音节名放进完整音节栏。例如用户九键规则下 `9826` 显示 `zuan:4`，不显示经模糊规则得到的 `zhuan`／`zhuang`；`94826` 显示 `zhuan:5`，`948264` 的 `zhuang:6` 边不再提供派生的 `zuan` 标签。展示投影按原 algebra 顺序保留普通变换和删除语义，也保留 `NormalizeT9TabLabel` 前后相同的 normal、非 correction 派生编码分支，例如万象的“小写派生大写，再将大写映射为数字”。不能把全部 `derive` 都视为音变而跳过，否则会丢掉这条九键编码路径。匹配沿真实 delimiter、canonicalizer 和 prism 边界处理，不用 `isalnum` 猜测分隔符；非数字输入、单键简拼和原始按键标签沿原路径处理。自 SDK `android-sdk-20261125-3`（librime `8c92891f…`）起，音节栏按占用按键数降序排列、同跨度按标签字母序；只重排音节标签，简拼与原始按键标签仍在末尾，标签子集不变。

引擎侧选中完整音节后的候选筛选仍由 librime 的 `ScriptSyllabifier::ApplyTabConstraints` 处理。模糊关联从原始带调音节按部署顺序重放完整 `speller/algebra`，由实际命中的 `derive`／`fuzz` 建立来源；普通变换只沿已有模糊分支传播，删除规则移除该分支。最终分支须对应实际 prism 中所选输入边的拼写 key，并保留分隔符、canonicalize 与补全边的匹配规则，不能仅凭数字重码或无视前后规则建立关联。选中实际展示的 `zuan:4` 后，方案可达的“转／专／装”和“转速／专属”模糊候选仍应保留；收窄音节栏不等于删除这些候选。字面过滤域内，标签生成、直接比较和派生标签比较共用 `NormalizeT9TabLabel`，在原有去调和大小写处理外统一 `ü/Ü → v`，避免 `lü` 与 `lv` 重复成栏并在选中后拆分同组声调候选；非适用输入继续使用原比较规则，不全局修改 `StripTones`。`xform/^n$/en/` 本身不建立 `n → en` 模糊关系，单键简拼的首字母约束保持。`android-sdk-20261125-3` 起，所选标签本身是模糊拼写时（如九键 `7436` 上的 `shen`），按方案模糊投影从该标签派生的音节保留，例如 `sheng` 及其“生”不再被完整音节约束删除；不按边类型 `kFuzzySpelling` 粗放保留所有同跨度边。测试的模糊集合按实际规则方向和当前输入图定义，不凭无向“等价类”补出方案未写的反向规则。

`android-sdk-20261116-1`（librime `8bbdf773…`）只有有序候选筛选，不含上述字面展示与兼容修订；`android-sdk-20261116-2`（`9a317501…`）起包含；`android-sdk-20261120-1`（`7c61add0…`）只增加上文的数字输入音节栏限制。`android-sdk-20261125-3`（`8c92891f…`）增加音节栏排序与模糊派生音节保留。各版本的固定源码、当时四 ABI SDK 核验、默认分支消费与设备回归见[双模糊与字面标签最终修复](../changes/2026-11-16-syllable-fuzzy-filter-fix.md#双模糊与字面标签最终修复)与[新版 SDK 消费与默认分支重写](../changes/2026-11-16-syllable-fuzzy-filter-fix.md#新版-sdk-消费与默认分支重写)，现行版本锁见[引擎、插件与依赖更新](/maintainer/engine-update#两条链路)。

横向候选高亮变化只通过专用 RecyclerView payload 调用 `setActive`；结构变化后的高亮位置必须采用 `CandidateUpdatePlan` 已换算的新坐标。高亮与角标位移 payload 可以合并处理，角标仍同时更新全局下标；候选内容、主题、字体或字号变化继续完整绑定。`fontGeneration` 独立穿过展开请求去重，字体变化必须使整页重新绑定，即使已有一行先完成字体绑定、offset 与候选 generation 均未改变；刷新仍先接收新的 offset／generation，不重置取数和滚动。字体刷新不能推进候选 generation 或重新标记 `selectionTarget`，横排与浮动列表也不能把可碰撞的文字 hash 当稳定 ID。局部 payload 不取消 `setActive` 内对正文／注释前景色和高亮背景的更新，也不改变 holder 的候选目标。

`InputView` 将分页快照直接交给 `InputBroadcaster`，不先合成列表事件。广播器向每个 `PagedCandidateReceiver` 交付完整页，其他接收方共享一份列表兼容表示；每个接收方只收到一种表示。真实列表事件仍正常广播，分页与列表切换立即生效，不使用 500ms 超时猜测模式。空页须清空两种接收方，相同显示文字的新快照仍须交付其真实选择版本。入口测试为 `CandidateBroadcastTest`。

`BaseInputView.bindCandidateGesture` 在真正上滑打开选字窗时才对当次绑定文字调用 `candidateCharacters()`，普通绑定和点击不提前拆分字形簇；既有触摸取消、重绑失效及选择目标校验继续保留。`AutoScaleTextView.setTypeface` 在实际字体引用变化时清理测量／绘制变换缓存，重新请求布局与绘制；正文、注释和高亮的 span 行为继续保留。字体状态回归见 `CandidateRenderingStateTest`，真实前端与字形行为沿 `tools/test-direct-rime-frontend.sh` 的设备用例验证。

候选优化只在正文及注释字体／字号均未变的高亮更新中复用文字测量与缩放缓存，同时保留实际 span；背景对象通过透明度切换，不能因颜色变化重新布局。`AutoScaleTextView` 缓存各 span 段的宽度和横向起点，重绘时复用单个 `TextPaint`，不逐帧重新测量；颜色更新保留边界相同的段宽并读取新 span，真实内容、字体和字号变化仍走完整失效。前阶段结果见[宏键与高亮本机对照](../changes/2026-12-06-macro-candidate-perf)，最终提交范围及未通过的验证边界见[应用侧性能复核](../changes/2026-12-06-app-perf-review)。局部绘制收益不得外推为万象引擎或按键到屏幕的稳定提速。

方案菜单的当前项由 `SubModeManager.resolveSelectedSchemaAction` 从同一份动作列表的勾选状态解析，不能用 `currentIme().subMode` 的西文/密码直接输入标记推断方案。方案切换后，密码字段仍应保持直接输入和原编辑器焦点。

Android 光标位置以 UTF-16 计，服务交给引擎 API 的位置以显示文本 Unicode 码点计，Rime setter 使用原始编码 UTF-8 字节位置。`moveCursorIfCurrent` 在原 owner 上委托 `DirectRimeInteractionTargets.moveCursor`，校验排队时的编辑器及预编辑文本，再经 Backend 回调按需调用 `Native.rawInput(generation, revision)`。原始读取不消费 commit、不推进 revision，也不加入每键快照；`preeditCursorToRawBytes` 只接受可确定的文字、分隔符和边界映射，无法确定时重新发送当前 client preedit 恢复光标。“候选预览”不按预测词位置改写原始编码。

`refreshPresentation` 使用 native action 13 读取新结果，仍只消费一次待提交文字，但不调用 `set_caret_pos` 或重新 Compose。同模式重新呈现可以发送候选而不增加 `candidateVersion`；native `revision` 仍然前进。不能重新发送带旧 commit 的缓存快照，也不能把显示偏移传给原始光标 setter。

JNI 对未处理、无新 commit、同代次且所有展示值相同的结果沿用 `Snapshot.reusePresentation`，创建新 revision 且清空旧 commit 的不可变快照。其他结果同样返回携带本次 revision、handled、commit 与统计元数据的新 `Snapshot`；同一输入 generation 内，可逐字段复用与上一份可缓存展示内容完全相同的 candidates／comments／tabs／labels 数组。值变化立即重建，跨 generation 或引擎切换不借用旧会话数组，接收方不得修改共享数组；不能因此跳过 native 按键、读取 commit 或推进／校验发布版本。缓存至多一份，文本预算为 64 KiB、数组字符串合计至多 1024 个，大结果不进入缓存。打包时可在一次 `newSnapshot` 内复用 grow-only UTF-16 转换缓冲，因为每次 `NewString` 返回前已经复制输入；缓冲不能跨 snapshot 保存或替代 Java 字符串所有权。停止、部署及同步返回时清理展示缓存。这是缓存预算，不是进程内存或延迟测量值。`DirectRimeFrontendTest.nativeSnapshotsShareOnlyEqualDisplayArrays` 使用真实引擎检查复用、变化重建和提交不重放；分配／耗时探针独立放在 `SnapshotAllocationPerfTest`，不进入普通前端门禁。

JNI 分配失败后停止后续构造，只做允许的引用释放，已有 Java 异常优先于新包装的 native 异常。成功取得的 Rime 结果与 JNI 字符引用由作用域清理保护，包装层后续复制失败仍恰好释放一次。候选迭代需区分两种失败：`candidate_list_next` 正常返回后，包装复制失败可以调用 `candidate_list_end`；锁定 SDK 的 `candidate_list_next` 内部会先释放旧文本，若它自身抛出异常，指针可能部分失效，此时禁止再次调用 `end`。这避免包装层二次释放，不表示已修复 SDK 内部所有部分分配的回收。`engine_test.cpp` 的 `testCandidateIteratorFailureDoesNotReclosePartialApiState` 固定该边界。

笔画筛选由原生 owner 通过公开候选接口读取当前组合的候选。`Snapshot` 和 JNI 缓存一起传递 `strokeSequence`、`strokeAvailable`、`strokeTruncated` 与 `strokeEpoch`。无笔画时沿用原候选读取路径。有笔画时最多扫描前 2000 项，使用候选第一枚 Unicode 码点的已有笔顺做前缀筛选。点选、分页与忘词保留原候选绝对序号，并在交付时重新检查候选版本及笔画代次。

前端的辅助选择栏、展开候选和编码区都读取同一笔画状态。原编码进入编辑器时，笔画后缀留在键盘显示层。布局的拼音／笔画模式和默认关闭的划动入口相互独立。数据表与来源清单随包核验，资料原始字节和固定摘要用于离线重现。[笔画数据来源与许可](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ab47f1854bfcebd47697cdb58a14c56e2f9d37d6/tools/stroke-data/NOTICE.md)

划动笔画在 `DOWN` 读取灵敏度。长按时限前任一轴的有效位移达到系统触摸容差后，追踪器继续等待所选档位的接管距离。实际发生的长按优先，取消后的抬手不派发笔画。未设置和无效值都回退到中档。旧滑杆整数在 0–100 范围内按 0–33、34–66、67–100 分别映射为低、中、高档；超出范围时取最近端点。有效档位和更高的迁移版本号均保留。[三档触发距离](../../features/keyboard/swipe-actions#键盘划动笔画筛选)

候选高亮默认继承主题，带高亮贴图的候选保留配套前景色。可选渐变只作用于辅助栏，按书写方向从接缝渐隐。渐变配色使用整段合成颜色范围校验对比度，文字至少 4.5∶1，箭头至少 3∶1。默认自动换行，开启单行时只有实际组字的上行进入横向视口，布局完成后按 UTF-16 光标和实际字形位置跟随。提示和辅助选项保留各自的布局及滚动位置。

空闲日期默认关闭，仅在停靠的虚拟键盘、可输入的普通编辑器和就绪的空闲引擎中显示。Rime 在没有菜单时也可能返回 `is_last_page=false`，因此首页没有候选时，以实际编码、提示和候选内容判断是否空闲。键盘尺寸调整、语音会话及文字处理期间隐藏日期，退出时重新检查。原生任务排队后等待先前输入事件交付，再次核对编辑器、连接、按键票据和空闲状态。日期独立于引擎编码。点击不得确认或重置排队期间新出现的组合。

`AuxiliaryStrip` 统一绘制箭头和滚动区的底色，启用渐变时整栏换用同一渐变。辅助文字按编码区行高适配。可选实体键盘快捷键只认左 Alt 与主键区数字 1–9，匹配实际显示的辅助栏和选择目标。只读提示不占序号。已消费的数字按下对应其重复及抬起，面板更新后也要保持配对。浮动候选窗按 `CursorAnchorInfo.composingTextStart` 的绝对 UTF-16 位置取组合起点，选择跟随光标时优先使用有效插入标记。

### 交互目标校验与光标操作

`core/DirectRimeInteractionTargets` 仅持有固定 Owner 引用，不保存 Snapshot、代次、运行／维护标志或展示版本副本，也不创建 owner、scope、dispatcher 或线程。Owner getter 投影 Backend 当次状态；inputSession 可在非 owner 线程失效，原短路顺序及重复读取保留，不能把它们解释成一次捕获后的新原子保证。

`admitsAction` 依次核输入门控、expected generation、候选 context 与 tab context；`actionStillCurrent` 在原 owner 内再核 generation、当前 Snapshot native revision 及两种 context。后续 `act` 仍由 Backend 读取最新 Snapshot／started／maintenance／epoch 作最后门控，不把这一检查前移或去掉。候选 context 比较实际发布的 candidateVersion，tab context 比较 tabsRevision；分页 `candidatePageStillCurrent` 只核运行／维护、generation 和 candidateVersion，不以 native revision 变化拒绝同展示的候选读取。

光标流程先读取当次 Snapshot，依次核 started／maintenance／ready、Snapshot generation 和 expectedSession，保留后两者各自的 inputSession 读取，再核 ComposingText 与排队时 client preedit；状态或代次门失败直接返回 false。mode／文本不匹配、raw 为空或映射失败时调用原 client cursor 恢复回调并返回 false；目标已等于 raw caret 时恢复并返回 true，不调用 act 9。其余移动仍经 Backend callback，act 返回空或非 ready 时返回 false，不新增恢复事件；raw／act 异常沿原入口传播。Native raw 请求保留 Snapshot 的 generation／revision，UTF-8 映射复用既有函数，恢复不重放 commit。

索引、局部／全局分页、legacy／schema action、admission 等待、诊断／统计及 `readCandidatePage` 批次仍在 Backend。`DirectRimeInteractionTargetsTest` 直接检查动态 getter、三类版本、短路与光标分支；`DirectRimeInteractionContractTest` 使用真实 Backend owner 和共享 Native shadow 检查拒绝 stale target、分页读时点、act 最后门及 Unicode 映射。当前原始验收及旧守卫／只读／映射回归范围见[第 6 项固定记录](../changes/2026-11-14-direct-rime-responsibility-splits.md#第-6-项-交互目标校验与光标操作)。

### 同步完成与备份门控

`RimeSyncUserData` 的返回值表示是否启动维护线程。`Engine::sync` 等待线程后，还必须确认本次请求收到成功完成通知；失败在同次维护中保持有效，后续成功通知不能覆盖它，下一次请求则重新计数。原生同步会清理 session，不能继续复用旧句柄。运行时 `save()` 走相同维护门控；引擎未启动时跳过 native 同步，使已有用户文件仍可导出。系统关机广播直接进入最终关闭门控并等待 `Native.stop()`，不调用 `save()` 启动词典同步；关机门控一旦设置，迟到的连接或恢复回调不能重启引擎。真正复制备份时仍须通过下方停写入口，不能把同步成功当作停写完成。

会话销毁后，Lua 的 `Memory` 对象可能尚未回收，仍占用 LevelDB。同步维护先通过 `stop` / `initialize(false)` 释放模块与词库资源，再发起同步；不重跑进程级 `setup`，也不强制重编方案。初始化失败时不能继续同步并覆盖错误；`PluginSdkSmokeTest` 实际覆盖 Lua 已学习词条的同步与重启读取。

## 资源维护与方案导入

### 管理命令解析

`core/DirectRimeManagementCommands` 只将 `profile-manager`、`import-profile` 和 `schema-selector` 的 RawConfig 字段解码为只读命令，不调用 Native、不检查文件或引擎、不进入维护。后端保留路径分发、输入 owner 与维护，工作目录操作由 `DirectRimeProfileOperations` 在该边界内调用实际 Config／Repository；未知路径继续不进入维护、不改变输入代次或展示缓存。三类资源更新请求的准备仍由 `DirectRimeMaintenanceFiles` 负责。

Profile 的 `Name` 后 `Action` 继续在原 Direct Boot 检查之后读取。未知动作解码为 `ProfileAction.Unknown`，仍在原 mutation lease／try 内报错并更新 `config.error`，不能把这一步提前到守卫或租约之前。`RawConfig` 的字段可变：命令头部捕获已读取的名称与动作，但 `ExternalPath` 和 `NewName` 仍在原分支执行时读取；后者保持在引用检查、必要停止之后的 rename try 内，不能为统一解析而提前冻结这些字段。

导入的 `Archive` 后 `Destination` 继续在原 idle 与 builtin 检查之后读取。缺少 Archive 与空字串保留区别，解析不修剪或规范化路径；canonical path、目录可用性与 ZIP 安装校验仍按原次序执行。方案列表按 `split('\t', limit = 3)` 读取，仅选择第一列恰为 `1` 的三列行，保留空 ID、重复项、顺序及第三列剩余内容，不新增方案有效性过滤。

`DirectRimeManagementCommandsTest` 检查字段默认值、头部捕获与后续字段读取、导入字串以及方案行规则。`DirectRimeManagementCommandContractTest` 通过真实后端维护入口及临时 repository 检查未知路径、未知动作、Direct Boot、busy lease 和 import 前置检查的错误顺序；没有用新生产回调替代原守卫。固定范围与实际结果见[职责分批核对](../changes/2026-11-14-direct-rime-responsibility-splits.md)。

### 工作目录操作协调

`core/DirectRimeProfileOperations` 同步协调管理和导入操作，沿后端的单一维护 owner 调用实际配置、Repository 与文件事务。Backend 保留 Direct Boot、维护门控、导入初始 idle／builtin 检查、命令解码及 transaction prepare。协调器在 Backend 中 `by lazy` 构造，并以 supplier 取得 Repository；manager 的首次实际 Repository 访问仍在原 try 内的 mutation lease 位置，初始化异常也会记录 `config.error`，构造协调器不能提前读取 CE。

manager 在 Name／Action 解码后进入 try，取得 lease 后执行各分支，释放 lease 后清空 `config.error`；任一 Exception 记录原 message 并重抛。Unknown 动作继续在 lease／try 内报错。create 在原调用处才读取 ExternalPath；switch 先检查 builtin，再保存选择并重启，重启失败保留已写入的新选择。

rename／delete 先检查 profile 未被引用。活动 profile 的 rename 首次停止在内部 try／finally 之前；NewName 在停止后的 rename try 内读取，finally 为活动 profile 重启。首次停止失败不会读取 NewName 或重启；重命名持久化失败沿 Config 自身事务恢复文件，重启失败保持原 finally 异常优先级。目录持久化和文件保护继续由 Config／Repository 的实际实现负责。

管理操作与[方案 ZIP 导入](#方案-zip-导入)各自保留原恢复顺序：管理切换失败保留新选择，导入切换失败尝试恢复先前 profile。只有 manager 清空或设置 `config.error`；import 沿自己的登记和清理规则执行。两条路径保持原 catch(Exception)、取消及恢复／finally 异常覆盖规则。

`DirectRimeProfileOperationsTest` 用实际 Config、Repository 和 ZIP 事务检查 lease、字段读取、目录持久化、注册前后清理与恢复，通过回调记录停止／重启顺序和异常。`DirectRimeManagementCommandContractTest` 的真实后端 Direct Boot case 同时检查构造与两条拒绝路径没有初始化 Repository。实际执行范围见[第 2 项固定记录](../changes/2026-11-14-direct-rime-responsibility-splits.md#第-2-项-profile-操作协调)。

### 设置与资源更新

高级设置保存、自定义方案更新和万象安装均通过维护协调器进入不可取消的提交阶段。`WanxiangUpdateWorker` 遇未上屏编码或最近 1.5 秒内的输入时先保留暂存、等待空闲，等待期间可取消。空闲后重验原目标。owner 在进入维护前再核输入状态，竞争时以 `RimeInstallDeferred` 退回等待。`core/DirectRimeMaintenanceFiles` 在停止引擎前校验目标与文件，生成含目标目录、payload 和安装策略的 `PreparedRimeInstall`。空自定义／万象 payload 在停机前返回，高级设置的空 payload 仍交由安装事务报错。[万象更新](#万象方案更新与配置编辑) · [自定义更新](#自定义方案更新)

`data/RimeProfileUpdateInstaller` 先停止 native，再调用 `WanxiangUpdateTransaction`。初次停止失败不在安装器内恢复或重启；安装失败则在底层恢复之外再次调用恢复，恢复成功后才重启，并将恢复或重启异常附加到原错误。这层恢复也覆盖底层事务进入自身恢复段前的校验失败，不能因底层已有恢复而移除。停止和重启继续沿用后端维护回调，由 `DirectRimeEngineOperations` 在原 owner 上协调外部引擎启动守卫及 watchdog。

开启万象 EVO 附加词库自动挂载时，`DirectRimeMaintenanceFiles.prepareWanxiangUpdate` 仍保持 `WANXIANG_UPDATE` 策略并附带 `extraMount`；安装器据此在底层事务中同时设置 `overrides` 与 `generic`，让 `WanxiangUpdateTransaction` 按万象白名单放行全新目录的 `wanxiang_abbrev.dict.yaml` 等模板文件并仅额外允许 `resource_imports/` 下的清单与资源，同时继续在 `CUSTOM_UPDATE` 与 `RESOURCE_IMPORT` 路径硬排除 `wanxiang_abbrev.dict.yaml`。

`DirectRimeMaintenanceFilesTest` 检查三种安装策略、空资源边界及 EVO 自动挂载安装；`RimeProfileUpdateInstallerTest` 检查替换前停止、激活失败回滚、事务前校验失败、初次停止失败和恢复异常。既有 `WanxiangUpdateTransactionTest`、更新 Worker 测试及 `MaintenanceSaveTest` 继续分别守护底层事务、任务状态和维护绑定恢复。

### 方案 ZIP 导入

补充方案前同时核对用户目录、共享源和仅存的编译结果。仅有编译结果的同名方案跳过。安装时在事务内逐项核对源文件与编译配置的方案 ID，调用 `deploy_schema` 单独编译新增方案及其词库。失败时依据事务记录撤回新增文件和本批新生成的方案配置，保留已有编译结果。

内置引擎可用 `add-schemes` 向当前目录补充方案。`RimeSchemeAddition` 按路径和类型划分新增、同名跳过及排除项，确认页提供分组和完整路径。预览与暂存均要求至少一个待新增的根级方案源文件。`runStaged` 在 owner 捕获工作目录与部署修订，IO 重新核对清单摘要和压缩包内容，提交前再核原目标、保护规则和同名路径。安装复用 `WanxiangUpdateTransaction`，校验部署结果，失败时按实际新增记录回滚。成功后由用户选择启用方案。

普通方案 ZIP 的 `import-profile` 通过 `runStaged` 复用维护 Mutex 与控制面 lease。prologue 完成 Direct Boot、repository idle、builtin 和字段／注册表捕获；stage 在可中断 IO 中 canonicalize parent、prepare transaction、先将 transaction 登记到 preparation holder，再解压到隐藏 staging。进入屏障后的 revalidate+commit 在同一 owner critical section 复查 started、daemon shutdown、user-data IO、repository idle 和 builtin。

`data/RimeProfileImportTransaction` 只负责文件部分：限定 archive 来自缓存导入目录，选择未被登记或占用的名称，解压到同一父目录的隐藏 staging，再以目录 rename 发布。`DirectRimeProfileOperations.commitImported` 先 `publishStaged`，再在 profile mutation lease 内重新检查 builtin，完成 `config.create` 后立即 `markRegistered`，捕获先前 profile 后切换并重启。切换或重启失败先切回 previous 并重启；若恢复重启也失败，原失败加入恢复异常的 suppressed。外层捕获 `Throwable` 时只做文件事务的 best-effort `recoverAfterFailure` 再重抛；commit 开始后协调器不再重复 abandon。

事务按 staged／installed／registered 清理：`recoverAfterFailure` 删除 staging，且仅在 installed 且未 registered 时删除 target；登记后的目录保留，import 不改 `config.error`。生产 `ProfileArchive.extract` 对所有条目逐块检查中断，文件正文和目录条目携带的数据共用 512 MiB 累计解压预算。只将文件正文写入暂存区，取消后清理暂存内容。固定节拍测试的 fixture 准备使用独立解压实现，其 1 GiB 预算不改变生产方案导入上限。输入类型与 `setImConfig` 对活动 profile 的写在导入 staging 期间不做额外 control-plane busy 拒绝：边界是 owner 全序、互不重叠文件集和提交前 revalidate。未来替换活动 profile 的更新入口才需要 stage-start→commit-end busy 状态。

`RimeProfileImportTransactionTest` 检查 stage／publish／abandon 文件事务，`DirectRimeProfileOperationsTest` 检查登记、lease、回滚 suppressed chain 和 `Throwable` 后清理；`DirectRimeManagementCommandContractTest` 检查后端 staged import 成功、停止、shutdown 与 user-data 守卫；`ProfileArchiveTest` 检查中断不发布或遗留 artifact。真实引擎回归为 `DirectRimeFrontendTest.profileImportSelectionAndMigration`。外部引擎活动时的导入限制继续遵循下文引擎变体契约。

## 运行时引擎变体

内置引擎始终存在，Direct Boot 固定使用内置引擎。外部引擎只在凭据解锁后的普通进程选择，并绑定已经登记、互不重叠且可读写的 Rime profile；切换时保存内置 profile，在 `maintain` 和单一 owner 上阻止按键、销毁当前会话、停止当前引擎槽、选择目标槽并执行完整部署，普通成功路径不得重启 Android 进程。外部引擎活动时，旧 `profile-manager` 的直接切换和 `import-profile` 的导入切换必须拒绝，绑定变更只能由引擎变体事务同时写 profile 与启动守卫。任何导入记录、provider 授权或内置回退状态仍引用的 profile 都不能重命名或删除。删除导入记录只删除受管 DSO 和代码缓存执行副本，不递归删除 profile、词典或用户数据。

文件导入在任何执行前完成有界复制、SHA-256 与 ELF 静态校验。校验范围至少包含 ABI、共享库类型、16 KiB LOAD 对齐、W^X、不可执行栈、TEXTREL、RPATH/RUNPATH、动态依赖与 Rime API 导出；动态节、PT_DYNAMIC、DT_STRTAB 和字符串表须指向同一加载映像，不能只信任可伪造的节表。静态通过不等于授权执行。

首次确认后，探测服务在 Android `isolatedProcess` 的独立一次性进程中加载文件，核对 `RimeApi.data_size`、主链路必需函数和版本。它使用 isolated UID，不继承应用已授予权限，只接收调用方传入的只读文件描述符，也不执行应用的常规偏好、恢复和数据初始化。isolated UID 不能直接执行主应用 `code_cache` 的 inode；探测 native 层必须把同一 FD 的有界字节复制到隔离进程自己创建、封印且不可再写的可执行 memfd，再从该 memfd 加载，不能退回共用 UID、可写 ashmem 或另开未校验路径。旧内核没有 `memfd_create`、系统策略拒绝 memfd 或无法加完整 seal 时明确拒绝探测，本功能在该设备不可用，不降低隔离边界。调用方在进程内串行化探测；取消可能发生在 Binder 连接之前，清理以绑定租约为准，调用方在主线程解除唯一绑定，服务销毁时由隔离进程自行退出。该探测不初始化目标 profile、不部署方案，只证明 C API 入口满足当前桥接要求；不能把通过写成方案、词典、Lua 或模型已可用。最终 DSO 仍在输入法主进程运行，因此第二次授权必须说明完整信任边界，不能把探测隔离等同于正式运行隔离。

导入文件在第二次授权前再次静态检查摘要，持久副本发布为只读；Android 执行副本按摘要放入 `codeCacheDir`。提供 APK 的授权固定包名、签名证书、SONAME 和载荷摘要，并记录 provider ID；每次发现仍要求受支持的协议/API 版本。真正加载前先取得当前候选，把 provider 载荷复制、重新静态检查并原子发布为应用管理、按授权摘要命名的只读执行快照，然后再次查询安装包，确认 provider ID、协议/API 版本、证书、SONAME、载荷摘要和入口在复制期间没有变化。任一安全相关值与授权不符或在复制前后变化均拒绝加载，不直接执行 provider 路径，也不沿用旧探测结果。证书读取在 API 33 及以上使用 `PackageInfoFlags` 重载，在 API 28–32 使用整数 flags 的 `GET_SIGNING_CERTIFICATES`，并以当前 `apkContentsSigners` 而非历史证书生成摘要；API 27 及以下保留 `GET_SIGNATURES`。`RimeEnginePluginsTest` 覆盖 API 27、28、32、33 的真实发现入口、当前证书和再次身份校验，不能用只覆盖新 Android 的设备结果代替旧版接口分支验证。

每次准备启动外部引擎时都在发布或加载外部代码前原子写入启用守卫，不只守护首次切换。显式切换和活动 profile 变更设置完整部署标志；稳定外部引擎的普通进程启动仍有守卫，但不因此无条件完整部署。只有 native 初始化、所需部署和方案刷新完成后才清除。native 为内置身份及每个载荷 SHA-256 保留独立 `Engine` 槽，每槽的进程级 `setup` 只执行一次；切换必须先 `stop` 当前槽，使其销毁 session、移除通知回调并 `finalize`，运行中的槽不得被另一身份替换。已授权外部 DSO 的 handle 在普通切换中不 `dlclose`，进程内外部槽数量必须有界。

目标槽以可恢复异常加载或部署失败时，事务先写入 `activationFailed`，再在同一 owner 上启动仍保留的先前／回退槽；恢复成功后重建方案与当前输入绑定，旧 composition、commit 和切换期间的按键不得重放。目标执行原生代码时崩溃、停止或启动超时、回退槽也失败时才允许进程级看门狗结束进程；未清除的守卫使下次进程继续回退，最坏回到内置引擎。外部引擎、授权或绑定目录在稳定运行后失效，也要写入回退原因并按保存的回退链处理。

### EVO 部署降级

`Engine::deploy()`／`start()` 收到 `deploy/failure` 不得改写成成功，也不得忽略失败通知。应用侧把“部署任务失败”和“当前工作区可用”分开判定：只有 `<user>/build/default.yaml` 是普通文件、`get_schema_list` 非空、当前方案的 `build/<schema>.schema.yaml` 非空，且当前方案 `translator/dictionary` 对应 `build/<dict>.table.bin` 与 `build/<prism>.prism.bin` 都存在且非空，才可清除 `deployFailed_` 并置 `deployDegraded_`；任一条件不满足继续失败关闭。主 prism 按方案解析：优先 `translator/prism`；`translator/prisms` 引用 `input_types` 时按当前输入类型取对应 `name`，列表形式取首项；两者都未声明时使用 `build/dictionaries/<dict>/algebra` 的首个分组。显式名称优先限定为 `<dict>.<prism>`。没有活动会话时，`switcher/fix_schema_list_order` 为真则使用 `get_schema_list` 首项；否则仅通过 `user_config_open("user")`、`config_get_string("var/previously_selected_schema")` 和 `config_close` 读取偏好，命中的方案必须在该列表中。配置读取失败或缺少这些可选接口时使用列表首项，不手写 YAML 行解析器，也不为查询建立输入会话。词典与 prism 的查询接口不完整时，相关可用性检查仍可退回 YAML 与文件检查。

`gate()` 仍以 `deployFailed_` 为准；降级只解除输入门禁，不等于部署成功、方案完整、词典全部编译或模型能力可用。日志、缺失文件和失败通知保持原样，不自动补文件。回归 `engine_test.cpp` 的可用性用例（主词典、主 prism 解析、`input_types/reset`、`enabled/@0`、`fix_schema_list_order` 与缺文件拒绝）和 `RimeEngineVariantDeviceTest` 的原样方案部署；`ReviewNativeConfigDeviceTest` 在真实 librime 上另核对无会话选择的引号、注释、错误键路径及列表回退，主机 fake API 测试不代替真实 YAML 解析。

### EVO 候选操作

候选编辑先验证会话、版本和笔画筛选后的实际索引。每个引擎实例独立记录是否曾有候选通过查询。收到过有效查询结果，或扩展表超过 31 个指针槽时，严格使用该候选的查询结果。旧短表无法声明查询能力，所有查询均为零时先验证候选存在，再提供兼容菜单。扩展表已增加到 32 槽且尚未支持查询的过渡版本可能隐藏编辑操作。两代引擎都报告 1.18.0，版本号无法区分这项能力。

### EVO 输入类型

内置槽的 EVO 能力取自 `Native.selectBuiltin()` 对实际链接引擎的识别。`Engine::schemaSelection` 在原有的首列 `0`（未启用）、`1`（已启用）之外，按 EVO 部署结果中明确列出的 `failed_schemas` 标出 `2`（已启用且部署失败）和 `3`（未启用且部署失败）。`SchemeSettingsList` 允许取消已启用的失败项，计算可用方案下限时排除失败项。勾选变更携带 `Target` 交给 `schema-selector`，以 `1` 和 `0` 编码启用状态。部署后从引擎重新加载列表。

打开「输入方案」时，`GenericMultiSelectFragment` 先获取方案列表和当前方案。展开已启用的卡片后，按方案 ID 读取 `runtime-settings/<id>`。`SchemeSettingsList` 对引擎返回的可见组做稳定排序，优先级依次为 `input_types`、`page_size`、`aux_input`、`aux_types`、`direct_aux_mode`、`enable_aux_yield`、`fuzzy_types`。其他组沿用引擎顺序。键盘套装是前端独立入口，排在输入方式之后。旧方案可以独立提供 `direct_aux_mode`，选项和顺序由该方案声明。

单选、多选和只读状态依据各组声明。单选立即提交，多选在复选对话框中调整草稿，点确定才按声明顺序一次写入，空集按方案允许范围处理。无变化、取消或关闭时丢弃草稿。提交前核对行和设置对象仍属于当前卡片，拒绝旧弹窗和迟到的回读。候选数量由方案给出可选值，分页由引擎处理。

`SchemeSettingsFeedbackTest` 通过方案列表页面检查直接辅助、间接辅助和关闭之间的联动、辅助码选中值与固定项，还覆盖旧方案、其他组相对顺序、多选提交和过期回读。`derive` 和 `visible_if` 由引擎解释，前端按可见组刷新。[运行时设置示例](https://github.com/amzxyz/librime-evo/blob/a3c648249e71d29595b06c21307db2b45783b10f/docs/deployment.zh-CN.md#L195)

内置和外置 EVO 共用运行时设置路径。原生层检查当前引擎的扩展表长度和六个接口（获取组、释放组、获取值、释放值、获取描述和选择设置），缺少任一项就返回空组。引擎运行异常导致的读取失败沿用卡片的重试提示。

写入 `runtime-setting` 前，`DirectRimeInputTypeOperations` 校验工作目录、引擎身份、部署修订及可选值。后端在调用原生写入前清理该方案的设置缓存，覆盖引擎已经修改部分状态又报告失败的情况。应用后回读该方案各组，刷新当前输入的候选展示。部署修订变化时，列表重新加载，旧卡片的异步结果失效。只有引擎返回的运行时设置组为空时，才查询下述旧式输入类型。相关回归见 `InputBindingStartupTest.failedRuntimeWriteReadsBackTheActualGroupInsteadOfTheWarmCache` 和 `RimeEngineVariantDeviceTest.externalEvoSupportsSettingsAuxiliaryAndSpelling`。外置引擎设备用例在独立方案中检查候选数量、三种辅助方式的可见组、固定与派生项拒写，以及设置隐藏再显示后的选择。

运行时设置通过页面已有连接写入，按方案 ID 和组 ID 阻止重复提交。写入和回读期间，进度显示在当前组内，其他组可以操作。全部回读结束后恢复方案启停。启停会切换已部署方案集合，沿用部署进度对话框。

`SchemaKeyboardBindings` 按 `schema_id` 绑定已有布局文件，跨工作目录复用同一 ID 的绑定。编辑器成功重命名或删除文件后，`replaceProfile` 更新或移除所有引用该套装的绑定。解析失败或文件缺失时，`TextKeyboard` 回退到全局套装。选择「跟随全局」会解除该项绑定。中英文切换沿用所属方案的套装，密码专用布局、首次解锁前的设备保护存储快照和预览覆盖分别走各自的解析路径。

方案切换按稳定的方案 ID 发给引擎，确认切换结果后更新前端。空格键进度只属于本次请求与编辑器代次。

输入类型从当前方案 `input_types/options` 读取；`*.custom.yaml` 的 patch 按 Rime 的键排序与整组替换语义应用：平铺 `input_types/enabled` 只改该子键，整组 `input_types` 会替换整个组，因此需重述 `options`。`enabled` 缺失视为全部声明选项；可选菜单取有效声明、合并后的 `enabled` 与 native 已部署且棱镜文件可用的选项交集。当前类型优先取这个交集中的运行时选项，其次为有效 `reset`，最后为首个可用项；选项按 `label` 显示。只有 EVO 引擎且已部署配置确实由 `translator/prisms: input_types` 消费这些选项时可编辑，非 EVO 保持能力说明。普通 `set_option`／`get_option` 的布尔值不构成编码已切换的证明。

读取与写入均通过唯一 owner 的 `DirectRimeInputTypeOperations` 和 native API，UI 不自行读写配置或保存第二份运行态。写入命令携带读取时的 profile、canonical 目录与引擎身份，设置偏好不绑定编辑器 generation；正常弹窗焦点或输入框变化不应使同一配置管理操作失效。维护、取消或这些配置目标变化仍拒绝旧命令。管理用 native 选择传入无编辑器限制的代次，局部捕获输入 generation 只决定是否刷新当前输入展示，不作为保存成功的条件。只改对应方案 `*.custom.yaml` 的 `input_types/reset`，保留 `enabled`、`options`、注释、键序、换行和其他键；使用原子写并做结构化校验。当前 schema 即时切换运行选项并检查互斥结果，非活动 schema 在下次激活时应用；不为设置创建虚假的编辑器会话，也不因切换触发部署。运行态拒绝、异常、取消或目标失效时恢复原文件完整字节；本次新建的文件撤回，不遗留半次选择。停止、重启及部署清除 native 暂存选择，再从当前有效 `reset` 恢复；部署后不沿用旧棱镜列表。回归 `RimeInputTypesRepositoryTest`、`DirectRimeInputTypeOperationsTest`、native 输入类型契约、`PluginSettingsUiTest`、`SettingsEntryNavigationTest`、`SettingsSearchIndexCoverageTest` 与设备方案行实际切换。

导入暂存只属于当前 Activity 和当前两次确认流程，不跨配置重建恢复。每个 Activity 使用独立 token 子目录；创建时只回收当前进程没有登记为活动的旧 token，销毁时无条件删除自己的暂存。主题、语言、旋转或系统配置导致重建时，旧确认流程取消，用户必须重新选择文件。不能让一个页面实例删除另一个仍在确认的文件，也不能为恢复对话框而让尚未完成第二次授权的代码文件跨 Activity 生命周期存活。

相关回归包括 `RimeEngineElfTest`、`RimeEngineStoreTest`、`RimeEngineProbeServiceTest`、`RimeInputTypesRepositoryTest`、`SettingsSearchIndexCoverageTest`、设置搜索覆盖，以及 `RimeEngineVariantDeviceTest` 的真实 DSO/provider 探测、部署、候选上屏和进程内停止重启。方案测试必须区分 API 探测通过、引擎加载失败、方案编译错误与缺失模型；修补过的测试夹具不能表述成原上游方案已经无错误。

### 引擎运行协调

`DirectRimeEngineOperations` 在既有 owner 上同步协调配置、槽切换、维护重启与激活结果，唯一持有 activeSelection、newActivation、维护 pending selection 和 Handler／watchdog。`DirectRimeBackend` 继续持有唯一 volatile started、本次 Snapshot 与 startupError，提供原方案刷新及展示缓存重置；启动阶段及实时输入绑定／门控由 Backend 负责，维护流程与 finally 时点由 `DirectRimeMaintenanceCoordinator` 控制，实际屏障、绑定动作和事件仍由 Backend 回调完成。Repository 和 shared supplier 继续惰性取得，授权、启用守卫和目录保护复用原 Store／Config，不增加 owner、线程、scope 或会话状态副本。

startup 每轮在原 try 外先重置 selection／newActivation，再进入 assets、config、engine-selection 和 native 阶段。configure 在载荷发布、provider 再校验和 profile 检查前登记本轮选择及完整检查标志，失败不能误归因给旧槽或内置引擎。Direct Boot 固定内置，不读取外部选择或写激活记录；普通启动的 fullCheck 条件与维护重启的 fullCheck=true 保持。

槽切换先停止当前槽，且该 stop 位于可恢复目标加载 try 之外。切换 stop 先 arm watchdog、started=false、清 Snapshot，再调用 Native.stop；失败后不得在污染进程加载目标或回退槽。维护 stop 则先准备／核对激活守卫，再调用 Native.stop，成功后才写 started=false；不能统一成同一种失败写入顺序。启动／停止 watchdog 的内置与外部条件、超时和取消时点保持原规则。

目标加载失败先清启动 watchdog，再停止 target。target 清理停止失败保留原 targetError 和 addSuppressed 调用，取消 watchdog 后安排 500ms 进程恢复，不加载 fallback。Kotlin 2.4.10 的 addSuppressed 扩展遇 self 忽略追加，继续抛原异常；这条路径没有新增显式 self 判断。清理成功后才登记 activationFailed 并尝试先前／回退槽；回退失败保留原 targetError 优先级、显式 self 排除和 attempted 守卫，安排新进程继续回退。回退成功仍抛 `EngineSwitchRecoveredException`，由原 maintain 识别；方案刷新与槽展示 revision／缓存重置保持原时点，旧输入和 commit 不重放。

维护成功先调用 activationSucceeded，再清 pending 和 watchdog；失败先清 pending，再调用 activationFailed，之后才处理 started／watchdog／进程恢复。Repository 写入异常继续传播，不能提前清理后续状态或用 Boolean 返回值吞掉。`DirectRimeEngineOperationsTest` 的 24 项使用已登记载荷夹具、实际 Repository／Config 目录事务和共享 Native shadow，覆盖停止污染、目标清理／相同异常、回退、完整检查、维护守卫、持久化错误顺序及 startup 归因；描述符观察保留生产 fd 原值。既有 `RimeEngineStoreTest`、`RimeEnginePluginsTest`、`MaintenanceSaveTest`、`EngineLifecycleControllerTest` 和 `DirectBootStartupTest` 同跑，本机 shadow 回归与真实设备执行范围分别记录。

## 首次解锁前启动

`FcitxApplication.onCreate` 的所有设置初始化使用已选择的 `directBootAwareContext`。DE Context 的外部文件目录仍可能受凭据保护，`DirectRimeConfig` 在此模式只使用 DE 内部文件目录中的独立空 profile。锁屏阶段 `DefaultConfigProvider` 不扫描 CE 或外部配置目录，布局、弹出预设、字体、图标、工具栏和符号表均回退到应用内置资源。自定义文件图标解析在锁屏时直接返回空；`JsVoiceProviders` 仅返回内置清单并在状态变化时重注册，`JsApps` 所有入口与 `CustomActionExecutor` 中指向非 `directBootAware` 页面或桥接服务的宏应用动作在锁屏阶段一律拦截提示。首次解锁后的正常进程再加载用户配置；不把用户方案、词库、剪贴板历史或密钥搬到 DE。

密码键盘在 Direct Boot 下沿既有回退链使用内置 QWERTY 或数字盘，按键直接输入，不依赖中文方案。`DirectBootStartupTest` 覆盖设置存储边界、内置字体与图标回退、无方案输入和锁屏动作拦截，不能代替真机冷重启验证。

`DirectoryObservers` 按规范路径共享唯一 `FileObserver`，配置提供器的热重载通过订阅使用它；最后一个订阅退出才停止监听。目录替换后重新挂载并拒绝旧代次事件，`DirectoryObserverRegistryTest` 守护这个约束。配置热重载订阅不把 `FileObserver.CREATE` 或 `MODIFY` 当成完成信号；`CLOSE_WRITE` 表示写关闭，`MOVED_TO` 表示已写好的目标被原子移入。新文件创建后尚未关闭写入时不读取半成品，原子移入无需再等目标文件的 `CLOSE_WRITE`；移出、删除及目录失效事件仍处理。

布局选择变化后，`ConfigProviders.refreshConfigTargets()` 按当前实际目标重用或重定向订阅，保留路径未变化的字体、图标 watcher；不通过给 provider 自身重新赋值来重启全部监听。显式字体通知也只复核当前目标并通知字体监听器。

候选偏好监听通过 `CandidatesViewRecreatePolicy` 判断是否重建：`show_candidates_window` 和 `physical_keyboard_horizontal_candidate_bar` 由既有运行时更新路径处理，不额外重建整窗；方向、位置、宽度、字体、圆角、边距，以及果冻动效的启用、移动、强度和时长均在构造时读取，修改后重建。未来未知候选键默认重建。`CandidatesViewRecreatePolicyTest` 检查这两类、未知键及所有已登记候选偏好的分类覆盖。

锁定状态检查与解锁接收器注册之间需要复查解锁状态，避免错过广播后一直停留在 DE 模式。已经进入 DE 模式的进程收到解锁广播时仍退出，由正常 CE 初始化恢复用户设置；同步只保持原有 CE → DE 偏好白名单，不反向覆盖。`DirectBootStartupTest` 对普通 Context 的锁定存储访问抛异常，调用真实 Application 初始化，并检查正常解锁启动和注册竞态；不能用替换整个 `onCreate` 的 shadow 代替此回归。

## 备份与内置资产

- 完整备份先通过 `FcitxDaemon.beginUserDataBackup` 暂停原生写入，再生成缓存归档；`save()` 不能证明 Rime/LevelDB 已停止写入。恢复同样使用已有停机与事务入口。`UserDataManager.export` 在打包前等待默认偏好 `commit()` 成功，使已改名布局文件与方案绑定／全局选择同时进入归档；冲刷失败必须停止导出，不改既有备份格式。回归入口为 `LayoutBackupTest`。
- 共享目录在归档期间被其他写入者修改时须报错。多个输入法各用独立工作库，不删数据库或 `LOCK` 绕过占用。
- 更新 `app/src/main/assets/bundled/` 内布局或主题时，在 `data/BundledPresets.kt` 的 `assetSizes` 登记上一版字节数，并在 `originalAssetDigests` 登记已核实旧版内容的 SHA-256；只有长度和摘要同时匹配才能替换。退役资源也必须双重匹配才删除，同长用户改写和摘要未知的旧文件均保留。
- 用实际旧 Git 对象或发布资产核对尺寸及摘要，不推测历史 APK 的换行字节。纠正登记时，安装器还记录本次更新所匹配的旧版 SHA-256，已有文件只更新可确认的未改原版，保留用户修改。目标文件缺失时不受旧处理记录阻止，按原名补装；删除内置主题不能作为长期禁用补装的标记。`BundledPresetsUpgradeTest` 使用真实旧谷歌图标 JSON 检查升级、同长修改保留、错误旧标记和缺失补装。
- Debug 与 Release 的包名隔离属于迁移约定。文件图标的真实位置是 `input/config/ButtonIconFile.kt`，主题文件管理在 `data/theme/ThemeFilesManager.kt`。

应用私有文件的原子写入通过 `FileUtil.writeAtomically` 完成。`FilePathGuard.resolveWritePath` 仅将系统 `Context.applicationInfo.dataDir` 作为可信根，允许该根本身的系统路径别名；根内目标、父目录和临时文件仍须逐级拒绝符号链接或规范路径越界。目标不在可信根内，或无法取得应用 Context 时，继续使用完整祖先检查。写入和同步临时文件后，只有原子替换成功才能报告完成，失败保留原件。`FilePathGuardTest` 覆盖宿主文件系统分支，`FileUtilAppDirectoryDeviceTest` 覆盖真实 Android 私有目录写入、失败保留及根内链接拒绝。

完整事务见[整包恢复](./user-data-restore)与[加密备份](./protected-backup-format)。

用户词典枚举通过 `UserDictManager::GetUserDictList` 精确跳过恢复专用的 `.temp` 名称，不扩大到全部隐藏词典。每次整批同步在枚举前通过数据库自身的删除操作回收旧 `.temp`；锁定或删除失败须终止同步。单个快照恢复在打开临时库前安装清理守卫；打开或合并失败均须尝试清理，最终清理失败也须传播失败。下一次恢复必须先确认旧数据已清空，不能把两个词典的记录混入同一临时库。数据库实现不认识的文件只记录路径并保留，不能递归删除。状态栏入口用 `activateStatusAreaAction` 接住同步／部署异常并显示提示；底层 `save()` 仍传播失败，不能让备份把失败当成功。

独立用户词管理页只列当前工作目录中的 Rime 用户词典。备份、恢复、TSV 导入和导出均通过当前引擎的用户词典接口完成；导入与恢复按 Rime 语义合并，不整库替换。操作开始前核对捕获的工作目录、同步目录和同步 ID，若引擎或目录在页面停留期间变化则拒绝写入。

下载用户词典快照时，`UserDictionarySnapshotValidator` 在原子写入的临时文件阶段核对文件名、`/db_name` 和 `/db_type`。EVO 格式还要求 `/record_count` 与数据行数一致。旧格式的 `# no comment` 终止注释解析，之后以 `#@` 开头的词条按数据处理。校验失败保留本地副本并允许重试。

修改同步 ID 时，先验证新 ID 与目标目录不存在大小写冲突；迁移本机设备目录中的完整 .userdb.tsv／旧 .userdb.txt 快照并更新快照所有者，再让引擎更新 installation ID。Rime 更新失败时回滚目录和文件；回滚失败需传播错误并保留恢复现场，不能静默报告成功。

WebDAV 的**用户词典通道**只枚举各设备目录下完整的用户词典快照，跳过临时文件、其他文件类型及更深层目录。路径须先按设备 ID 和快照名称校验，再通过 `FilePathGuard` 解析目标；远端不能任意写入实际同步根目录。比较记录兼容旧版只保存 `files` 的状态文件，新增的待合并标记缺省为 false。下载到快照后持久记录合并待办；Rime 合并成功后才清除。组字期间的自动与手动同步均推迟并重试，延期不推进下一次定时执行时间。同步连接与控制面租约覆盖镜像和下载后的合并，用户词典管理操作与 WebDAV 共用同步互斥锁。

`LayoutSnapshot` 是与上述词典通道独立的**手动布局快照**：仅用户明确确认的设置操作读写 `layouts-v1.json`，不进定时／自动词库任务。v1 包含 `profiles` 原始布局文本、`global`、按方案 ID 的 `bindings`、`numeric`、`editing`，总传输限制 16 MiB，不含主题／字体／词典。接收先整包检查版本、套装名、引用、每份布局的严格传输与编辑器校验，再发布同名同内容复用或另存的文件；选择和用途偏好随名称重映射一起提交。同名不同内容不覆盖本地文件，下载不自动删除其他套装。

上传不存在的远端使用 `If-None-Match:*`，存在时使用 ETag 或修改时间条件；没有可用版本条件时拒绝覆盖，不把客户端确认当并发互斥。安装失败尝试恢复原选择并删除本次新建文件，但当前没有进程级 journal，回滚写盘／删除结果未形成完整恢复保证；存储持续失败或进程中断不在“全部撤回”的承诺内。相关源码／测试入口：`LayoutSnapshot`、`WebDavClient`、`WebDavSyncActivity`、`LayoutSnapshotTest`、`WebDavClientTest`。用户操作与宏隐私提示见[手动布局快照](/features/webdav-sync#手动布局快照)。

WebDAV 快照比较记录按远端集合、账号、本机规范同步目录和同步 ID 隔离。仅有远端身份的旧记录缺少归属，升级时重新建立比较基线。首轮遇到本机 ID 下的同名文件或发现该远端文件变化时，核对实际内容。已知只有本机变化时可条件上传。远端缺少可靠版本和时间时回读摘要，下载再次核对选定内容。上传后复查同一路径、长度和版本，缺少可比的强 ETag 时回读。逐文件保存版本和待合并状态后才报告进度。Rime 再次同步后核对目录和 ID，成功才清除标记。[同步说明](../../features/webdav-sync)

WebDAV 连接测试使用表单草稿，手动任务校验已保存的目标与请求 ID。协议、主机、实际端口和账号共同决定可否复用密码。跨设备无法解密时要求重新输入。上传读取校验过的快照副本，文件名大小写有歧义时停止处理，单项失败保留其他项的进度。手动与定时结果按目标独立记录。

`WebDavRimeSync` 为导出和下载后合并保留同一份预检状态。每次取得维护锁后、进入 `Native.sync` 前，owner 复核工作目录、同步目录、本机同步 ID 及组字状态。定时任务还要复查最近 30 秒的输入活动，在控制面租约内写回下次时间。备份拒绝、取消或输入延期时保留原时间。

完整备份包含同步偏好，WorkManager 在设备本机保存任务数据库。`MainActivity` 首次进入和 WebDAV 保存连接后，`WebDavSyncScheduler.ensureScheduled` 检查已启用且连接可用的计划。已有活跃任务时沿用原 ID 与执行时间，缺失时用 `KEEP` 补建唯一周期任务。[定时同步说明](../../features/webdav-sync.md#配置与运行)

## 键盘形态与渲染

`KeyboardWindow` 在重新挂载、开始输入和收到图标变更通知时比较 `IconThemeManager.iconRevision`。修订改变后刷新缓存按键，再应用当前回车动作图标。同名主题修改也能更新，重复选择同一内容时复用原图标。`DirectRimeFrontendTest.retainedKeyboardRefreshesIconThemeAfterPicker` 覆盖切到符号盘、返回键盘、退格键像素及继续触摸输入。[图标主题](../../features/theme/icon-themes)

| 约束 | 实现入口 |
| --- | --- |
| 不在布局回调中同步重建视图树；自动形态不写手动偏好，切换后显式重建 | `input/keyboard/BaseKeyboard.kt`、`toggleFloatingMode(persist = false)` |
| 工具栏尺寸统一换算，44 dp 足迹和 40 dp 最小宽度不随百分比变，候选字体/格子独立 | `input/bar/ToolbarMetrics.kt` |
| `kawaiiBarPosition` 缺省时均分，0–100 按整组按钮的剩余宽度偏移。溢出时从起点滚动，运行时和预览共用测量逻辑 | `ButtonsLayoutConfig`、`KawaiiBarRowMetrics`、`KawaiiBarRowLayout` |
| 表情面板是可选动作，使用独立图标槽 `toolbar.emoji`。在状态区打开面板后，动作完成回调只在原窗口仍附着时返回键盘 | `ButtonAction.EmojiAction`、`StatusAreaWindow` |
| 文件夹限一层。固定按钮独立显示，成员参与重复检查、密码框语音过滤和图标引用检查。首项隐藏时禁止将短按动作转交下一项 | `ButtonsConfig.kt`、`ButtonsCustomizerActivity`、`KawaiiBarComponent` |
| 文件夹执行前校验当前输入会话和锚点，关闭后沿按钮和宏的既有执行路径分发。取消返回手势保留面板，完成返回优先收起面板 | `ToolbarFolderPopup`、`FcitxInputMethodService`、`StatusAreaWindow` |
| 浮动移动与四角缩放沿既有帧回调合并；宽、高、位置一次提交，结束同步落地，分离时取消；缩放不走完整工具栏刷新，纯移动不请求键盘布局 | `InputView.commitPendingSize`、`applyFloatingGeometry`、`input/floating/` |
| 浮动高度偏好继续表示内容区；48 dp 底栏单独计入卡片，横竖屏沿旧偏好独立记忆，不改变旧比例的分母；重置只写当前方向 | `InputView.resolveFloatingHeight`、`resetFloatingSize` |
| 首次浮动和重置共用屏幕短边 80% 的默认宽度，再按最小值和可用窗口限制；角标几何变化即使透明也须失效绘制缓存，重显不得沿用旧路径 | `InputView.defaultFloatingWidthPx`、`FloatingResizeFrame.positionTo` |
| 浮动触摸区域分别合并卡片、可见角标、预编辑与弹窗；仅手势期间临时覆盖窗口，隐藏外侧角区透传；按压预览继续复用已附着视图 | `getFloatingKeyboardRegion`、`FloatingResizeFrame`、`PopupComponent` |
| API 30 以下只退化 `setRoundRect`；不能把 `setConvexPath` 当安全退路 | `input/bar/ContinuousCornerGeometry.applyCardOutline` |
| 自定义版本判据用 `@ChecksSdkIntAtLeast(api = 30)`，分支让静态分析可识别 | 不使用 `@Suppress("NewApi")` 掩盖调用错误 |

键盘形态、工具栏和主题显示必须用真机或模拟器画面验证；涉及边缘、留白或圆角时按需测量像素/墨迹，不能用 JVM 单测结果代替。

共键识别 2 至 4 个 ASCII 字母，字母之间可省略空格。字母按键核对首字母，九键按键核对标准数字及其字母组。图标复用单字母尺寸并压紧透明留白。三、四字母需要缩小时，由空间最受限的键帽确定当前主键区的统一字母图标尺寸。布局重测及主题刷新后重新计算。缺任一枚图标或键帽容不下完整笔画时回退完整标签。显式槽位优先，自动槽位仅用于渲染。数字槽同时校验主标签与实际点击键值，普通数字／小键盘数字事件及宏动作照常派发。`BundledKeyFaceIconTest` 使用真实大同、Sandy、水彩资源，并验证跨行同步缩放和恢复。`KeyFaceIconRenderingTest` 核对双字的原尺寸像素以及多字缩放，`ComposeKeyFaceGeometryTest` 验证合成替换后的边缘内缩。

实际 IME 的定向门禁 `ThemeLabelsDeviceTest#bundledKeyFaceIconsInTheRealIme` 使用已选中的 Debug 输入法、真实测试编辑器及内存中的布局夹具。它核对大同八组双字母（含无空格的 `WE`）、Sandy 九键的三、四字母组、窄键触发的统一字母图标尺寸、主键盘数字行及从 `?123` 进入的数字盘。结束时恢复主题、布局来源及相关偏好，调用方负责恢复原系统输入法。无边框空格宽图的横向预算取实际键帽内缩。锁定大写时，按住后延迟替换的新键帽仍须立即反映 Caps，宏按原值提交。

打字与落字共用 `InputView` 中覆盖当前键盘窗口内容的透明图层。按键和文字提交分别在入口检查开关。落字仅从 `FcitxInputMethodService.dispatchCommitText()` 的已受理分支派发，校验编辑器代次和实际输入连接并使用现有敏感能力判定。输入会话切换、IME 隐藏和窗口分离清空粒子及帧回调。

特效参数通过 `ThemePrefs.typingEffectPrefNames` 路由到现有图层，保存时清理旧效果，下一次触发读取新值。键盘布局和主题外观仍走各自的刷新路径。粒子坐标使用原生浮点数，所选颜色的 alpha 与每一帧的淡入淡出系数相乘。星轨与龙游的首个落点只作坐标记录，共用的帧回调按所有批次中最早的下一次变化唤醒，停在末端的轨迹等到淡出或新输入时继续。

落字按 Unicode 码点处理，单次扫描最多 512 个码点、绘制最多 16 个文字粒子，同时保留最多四批。流星和龙游保留最多 32 个轨迹段，丢弃旧段时同步裁剪行进计划并平移弧长基准。相关回归为 `TypingEffectEditorTest` 与 `KeyEffectViewTest`。

## 布局字段与手势兼容

| 约束 | 实现 / 回归入口 |
| --- | --- |
| 子模式和分体条目统一解析，不在调用方 substring 或改内部键字符串 | `LayoutJsonUtils.VARIANT_SUBMODE_PREFIX` 与 `parseEntryKey` |
| 空格光标移动优先于自定义划动；空格不注册通用 `Swipe` | `SpaceSwipeMode.kt` 的顶层函数 `resolveSpaceSwipeEnabled`、`SpaceSwipeModeTest` |
| 合成中退格上滑仅清编码（Escape），非合成才清正文；连删边界单独保护 | `input/BackspaceBoundaryGuard.kt`、`BackspaceBoundaryGuardTest` |
| `PlaceholderKey` 不注册 behavior/popup | `KeyDefPreset.kt`、按键行为绑定 |
| override 链末尾继承 `transparentBackground` / `staticDisplay` 等显示标志 | `KeyDef.Appearance`、`inheritPresentationFlagsFrom` |
| `AlphabetKey.displayText` 是否显式设置按 JSON 字段存在性判断，不用值是否等于字符判断 | 显式文本不作 Shift/Caps 改写 |
| 默认子模式可合法映射 null，不以 null 判越界 | `SubModeManager.isValidSpinnerPosition`、`SubModeSpinnerSelectionTest` |
| 分体行标记只位于行首，首键隐藏或被移动/删除/替换时仍保留；复制单键不复制整行设置 | `SplitRowLayoutPolicy`、`LayoutKeyOperations`、`LayoutJsonUtils.parseKeyJsonArray` |
| 编辑器按键／整行互换上下滑时，动作与副标签分别按方向成对交换，单侧移到另一侧；只修改当前条目里的有效方向字段和对应合成态覆盖，不改行元数据、默认手势或保存时序 | `LayoutKeyOperationsTest`、`LegacySwipeEditorRoundTripTest` |
| 向下浏览编辑列表时可收起应用标题栏，反向立即可找回保存/返回，系统状态栏保留；预览只随标题让出的高度上移，继续滚动列表时不动。预览内部的滑动与编辑列表独立，短窗不压扁键帽，点击仍按原始键索引选中 | `KeyboardEditorWorkspace`、`KeyboardEditorWorkspaceTest`、`LayoutSwipeWorkspaceDeviceTest` |
| 普通键盘和数字盘的显式 `grid` 区段按物理行数参与高度分配，内部按 `rowHeights` 划分。跨行跨列按键保留源索引，空槽不命中，分体时保持整个网格。行数组与网格混排须经编辑、导入、保存、重载往返校验，旧文本编辑行数组继续按原几何解析 | `LayoutJsonUtils`、`LayoutDataManager`、`BaseKeyboard`、`KeyboardLayoutAdapter`、`BaseKeyboardGridRenderingTest`、`KeyboardGridStructureTest` |
| 预览与结构页在同一显式网格内实时预览让位，越界显示红框。横向挤出网格后，临时坐标独立于布局文件。两处均按显示位置点选同一网格的任意键（含越界键），按其 `keys` 下标修改键面和动作，保留临时位置并支持继续拖动与撤销。所有按键回到网格内才允许保存。手势取消、落回原位、移出可见网格、拖动的键超出底边或按键重叠时，松手保留拖动前的草稿。保留 `keys` 顺序及每键内容、动作和样式，整次重排可一次撤销 | `TextKeyboardLayoutEditorActivity`、`KeyboardPreviewManager`、`KeyboardCanvasOverlay`、`KeyboardLayoutAdapter`、`KeyboardEditorWorkspaceTest`、`KeyboardGridStructureTest` |
| 默认将整键横向插入目标行，同时推开所覆盖各行的邻键，保留跨度且不自动换行。目标键左侧插到键前，右侧插到键后。落在中央时，仅同行向右拖插到键后，其余插到键前。同排与跨排采用相同的占格规则。大键之间的手势小键逐枚参与命中、插入和推移，每个键的手势随键移动。本次编辑勾选「网格拖动时交换按键」后互换两键位置，按原跨度放不下时交换完整占用矩形 | `KeyboardGridOperations`、`KeyboardGridOperationsTest`、[拖动网格按键](/features/editor/layout-editor#拖动网格按键) |
| 布局助手把显式网格视为一个逻辑行，按键下标对应 `keys` 顺序。允许更新既有按键的可写字段，必须保留几何。拒绝从普通行注入网格几何、跨网格移动按键或把几何写入 `composeOverride`。随包混排示例需通过严格导入、条目校验及导出重载 | `LayoutAssistantPatch`、`LayoutAssistantTextEditingPatchTest`、`LayoutAssistantWorkspaceTest`、[助手操作范围](/features/configuration-assistants#用助手修改已有网格) |
| 对象行正数权重与 `auto` 按整行计算，提案以最后一步的完整排列校验。跨行拖动保留原权重，目标数组行只接受缺省或 0 到 1 的值，目标对象行须给 `auto` 留出正份额。拒绝拖动或取消手势后恢复原顺序。删除网格键须保留区段高度 | `LayoutJsonUtils.foxyRowWidths`、`LayoutKeyOperationsTest`、`KeyboardGridStructureTest`、`LayoutAssistantTextEditingPatchTest` |
| `cc_grid_4` 随内置布局安装，补齐缺失文件，保留同名文件和原选择。默认与英文层各 194 枚键覆盖 48×15 格，数字盘回车占两行，Foxy 文本底栏保留 7 个键位 | `BundledPresets`、`BundledPresetsUpgradeTest`、`BundledLayoutSuiteTest`、[内置布局](/features/editor/layout-editor#内置布局) |
| “合成中”只作用于普通键盘布局预览，不修改保存内容或实际输入状态；常规文本编辑布局与 Foxy `text_editor` 的专用面板预览都不叠加合成态 | `KeyboardPreviewManager`、`TextKeyboardLayoutEditorActivity` |
| 候选预设是写值动作，不切换模式，数值保持偏好允许范围 | `AppPrefs.Candidates`、`CandidatesPresetsTest` |
| 符号、表情和颜文字面板固定用 `zh-CN` 选择目录组名，缺失时沿用目录的语言回退。面板独占键盘区，长按浮层在有效抬手时提交 | `SymbolCatalogs` 保留 `recentKey` 和 `Emoticon`。取消触摸时 `SymbolPanelUi` 派发 `DismissAction` 关闭浮层 |
| 符号、表情、颜文字三类 JSON 独立导入导出；导入上限 4 MiB 原始字节，要求严格 UTF-8、可解析 JSON 和至少一个有效分组，兼容 BOM 与 `//` 行注释；重名追加序号不覆盖，失败不写入 | `SymbolCatalogs.importDocument`／`openDocument`、`UserConfigFiles`、`FileUtil.writeAtomically`；`SymbolCatalogDocumentTest`、`SymbolCatalogParseTest`、`SymbolSettingsFragmentTest` 覆盖导出模板与当前来源、原样内容、重名和边界 |
| 天鹅风格在首次测量时按网格宽度确定表情列数。颜文字按每组或每批搜索结果的最宽条目与键帽边距统一排为一至三列，测宽沿用兼容语言配置 | `SymbolPanelUi` 的网格条目与底栏按钮沿用键帽外观，分组高亮和搜索按钮使用共享的主题圆角、边距及按压反馈。`SymbolPanelStyleTest` 核对第一轮布局、窄幅、分组换行、底栏外观和 API 30 的颜文字布局 |
| 天鹅风格通过三个既有 picker 入口使用同一目录、最近记录和策略过滤。搜索只检索当前已过滤目录，按目录次序去重。替换结果后旧网格项失效 | `PickerSearch` 借用 IME 本地编辑器和文字键盘。进入、清空和退出搜索时更新引擎输入代次以拦截旧按键和事件。选择结果时先释放本地连接，再核对原编辑器代次和连接后上屏。关闭后只在当前编辑器及键盘仍有效时返回面板 |
| 常规文本编辑按偏好解析当前 profile，Foxy 底栏固定读取 `text_editor`，两条读取路径独立 | `TextEditingLayoutResolver`、`TextEditingLayoutLoader.load` / `loadSwipeBar`；新动作仍须进入 `TextEditingWindow.executeTextEditingAction` |
| T9 侧栏只在左／右布局且启用 `pinLastKey` 时作为独立符号／音节区；符号列表与 T9 功能键不混入普通 `aux_bar.keys`，普通音节、符号和笔画内容按当前输入状态切换 | `AuxBarT9Config`、`BaseKeyboard.applyT9AuxBarContent`、`AuxBarT9Layout`、`AuxBarT9SymbolsDialog` |
| T9 `symbols` 按整行保留多字符项和重复项；T9 功能键单独计算高度并限制在侧栏一半以内。万象命令和计算器输入只在引擎会话允许读取时进入专用路径，运算符由方案继续解释 | `AuxBarT9Config.parseSymbols`、`AuxBarT9Layout.functionKeyHeights`、`DirectRimeBackend.isCalculatorInput`、`t9CalculatorKey` |

字段的用户说明见[按键参考](/features/keys/overview)和[布局编辑器](/features/editor/layout-editor)。特别注意：当前 SymbolKey 默认发送标准句号供方案处理，键面标签不等于上屏字符。

应用正文的左右移动由 `HorizontalCursorMover`／`CharacterCursor` 读取编辑器快照或有界邻文，按 ICU 扩展字形簇调用 `setSelection`。emoji、肤色修饰、ZWJ 组合、国旗、键帽序列与组合附加符都作为完整字形簇一步跨过，不落在其内部。普通编辑器只接受自洽且可锚定的窗口：未锚定请求先尝试校准，仍不能确认、窗口内容与已知范围矛盾、光标落在代理对中间或字形簇边界内部时不发请求；编辑器明确不提供正文或抛出读取错误时才退回 UTF-16 单位相对移动。超过 1024 个 UTF-16 单元的选区收拢到方向边缘时直接定位，不读取选区正文或调用快照校准。`CursorTracker.reconcile` 只在编辑器快照与最新预测不一致时重置整段历史，快照吻合时保留仍需由迟到回调确认的预测；未知负位置不移动，`setSelection` 拒绝时恢复此前位置并撤销预测，不退回 DPAD 把焦点移出输入框。URI 与 `TYPE_NULL` 继续使用原始方向键；密码／敏感编辑器、Direct Boot 与 JS App 本地输入连接跳过系统 `InputConnection` 正文读取，已有选区先向对应边界收拢。Rime 编码区仍独立使用 UTF-8 光标映射。

`applySelectionOffset` 用于退格滑动选取和文本编辑的选区动作，起点、终点同样按完整字形簇移动并保证起点不大于终点。对于可读取的普通编辑器，选区超过 1024 个 UTF-16 单元时只执行向外扩展：向左只读 `start` 左侧、向右只读 `end` 右侧的有界邻文，不能调用整段选区读取；向内收拢保持原位且不读取正文。窗口内的其他移动先校准选区，仍无法锚定或内容矛盾时不盲移；编辑器明确不可读、敏感编辑器与 Direct Boot 沿用 UTF-16 单位相对移动。`setSelection` 拒绝时恢复先前选区。`CharacterCursorMovementTest` 覆盖组合字形、快速方向输入、迟到回调、长选区外扩与向内收拢、敏感与 Direct Boot 跳过正文读取，`HorizontalCursorMoverTest` 覆盖大选区直接收拢、快照校准、截断窗口与延迟预测。

标点键面与弹出项按布局和预设原文展示，`TextKeyboard.refreshSymbolKeyLabels` 保留样式刷新、辅助标签、字母大小写和显式显示文本的边界，`PopupComponent` 不再通过 Fcitx 标点映射替换标签。旧 `transformPunctuation` 字段继续兼容读取，但不能重接 `PunctuationComponent`、`PunctuationManager`、`chttrans` 页面或旧回调。Rime 的 `punctuator`、通用 YAML 预设和 OpenCC 数据继续保留；`TextKeyboardLabelsTest` 与真实 `DirectRimeFrontendTest.symbolKeysAndPopupsUseRimePunctuation` 分别验证键面和引擎上屏。

退格滑动的取消标记须从普通或多指事件传到实际删除动作，撤回临时选区，取消不消费单次层。连删跨越组合边界时收起旧提示，同一次按压停在边界，独立按压重新判定。已经执行的连删或滑入热区触发的清空无法回滚。符号、Emoji、颜文字三种内容和各面板风格共用按压边界。单次层退出先恢复其下的常驻层或数字盘，不弹出常驻层历史。[退格](../../features/keys/backspace-key) · [层切换](../../features/keys/macro-key)

### 常规文本编辑布局与 Foxy 底栏

默认文本编辑风格的 `layoutOverride` 只解析当前 profile。空值按当前基线编辑层 → 独立编辑布局 → 其他基线中唯一编辑层的顺序自动发现，自动发现须排除专用于 Foxy 的 `text_editor`；显式条目仍可指定它。`@builtin` 固定内置面板；显式条目缺失或解析失败后重新自动发现，仍不可用才回退内置。歧义的其他基线编辑层不能被任意选中。设置页的编辑入口在默认风格下优先定位显式选中的文件条目，再使用设置页的自动识别结果；不能把已选中的有效常规编辑条目重定向到 `text_editor`。内置面板没有可编辑的文件条目。Foxy 经 `loadSwipeBar` 固定读取 `text_editor`，不读取常规布局偏好；Foxy 参数仅在滑动风格启用。

`TextEditingLayoutLoader` 的网格行号取外层行数组索引，`column` 从 0 开始；任意键出现 `column` / `columnSpan` / `rowSpan` 即启用整个布局的网格校验，每键必须有合法 `column`，两个 span 缺省为 1。数值必须有限且为整数，列号为 0–127，列跨度为 1–128，行跨度为 1–32；列结束位置不超过 128，行结束位置不超过实际行数，任何占用格重叠均拒绝整个布局。布局限 1–32 行、最多 512 键；网格中的不支持类型不能像普通行布局那样被跳过而留下部分面板。

`ConfiguredTextEditingUi` 对每个源按键只建一个视图，跨行仅影响边界，不复制按键。预览点击仍绑定原始 `(row, index)`，更改其他字段不得丢失网格位置与跨度。水彩、普蓝 `editor` 固定为 26 列、4 行、15 键，左右方向键分别从第 0 行跨 3 行；Foxy 六键底栏独立保留。方向键缺少显式重复动作时沿用其方向动作，选择锁定后方向、行首、行尾和翻页动作保留 Shift 扩选语义，复制／剪切／粘贴清除用户选择锁。布局图标、文字、逐键配色与主题回退由同一按键定义提供。

回归须覆盖显式选择、失效回退、自动识别优先级与歧义、`@builtin`、Foxy 隔离，以及跨行唯一视图、预览源索引、网格重叠／越界／缺列／非整数和字段保存。设备另核方向长按、选择锁与真实输入框收到的编辑操作；组件测试或示意图不能代替真实 InputConnection 验证。用户说明见[文本编辑](/features/text-editor)和[布局编辑器](/features/editor/layout-editor#常规文本编辑布局)。

### 粘滞修饰键

`StickyModifierController` 是 Ctrl、Shift、Alt 的点亮（`latched`）与物理按压占位（`pending`）的唯一来源。物理 Down 只登记待确认手势，不改变点亮状态；只有手势 id 匹配、未被系统取消且可点击的有效抬手才切换点亮。`consume()` 原子取走当时全部已点亮修饰键、清空点亮态，并把参与消费的 `pending` 标记为已消费，其后的抬手只释放占位、不得重新点亮；被消费的按压未松开前，同一修饰键的再次 Down 按重复按压拒绝。结束输入、隐藏输入视图、解绑和销毁时 `cancelAll` 清空三者。重复取消、过期手势与消费后的迟到 Up 都不得恢复旧组合。

`BaseKeyboard.onStickyConsumableAction` 只接单击、直接派发单键的长按及上下滑单键动作。宏只有一个 `tap` step 且仅含一个 Fcitx 键引用时才视为单键；Repeat、双击、左右滑、弹窗选择、多步宏、文本提交和显式按住/释放宏保持原动作语义，不消费组合。MacroKey 长按弹窗与直接单键长按须分别验证。粘滞键自身的上滑 / 下滑 / 长按是可选附加动作，按按下前状态执行，不切换也不消费粘滞状态。

快捷键沿 `sendSimulatedKeyEvent` 派发修饰键 Down、目标键 Down/Up，再在 `finally` 中逆序释放修饰键；`releaseMacroKey` 在编辑器失效时只平衡内部计数，不向旧编辑器补发 Up。字面逗号/句号与命名键均使用统一物理键映射，符号必需的 Shift 必须保留并去重；布局把字母写成大写名称不能自动增加快捷键 Shift。仅粘滞 Shift 加字母走虚拟大写字母通道，`TextKeyboard.onStickyShiftLetter` 只消费 `CapsState.Once`，保留 Lock，并只在当前编辑器内配对投递。

大小写需要改变独立字母 Tap 的派发时，`BaseKeyboard` 在登记按压之前检查编辑器类型及已按住的键。符合普通文本框条件时，使用解析后的字母 keysym 和虚拟修饰状态，按当前会话成对派发 Down/Up。物理路径的隐式 Shift 只作为字母事件的 meta state 随两次事件传递。显式 Shift 与 Ctrl 等修饰键保留物理派发和释放语义。`NumericMacroDeliveryTest` 验证大写字母的成对事件，以及 CapsLock 下的 Ctrl+A 仍到达编辑器。

虚拟大小写状态由 `FcitxInputMethodService` 的 `virtualCapsState` 单一持有，键盘挂载时读取并同步。`KeyboardLanguageModeTracker` 只在真实的 Rime 中英文状态切换时返回变化，以子模式图标的 `fcitx-rime:` 前缀区分真实方案与启动占位符；切换时复位一次大写与锁定大写并清除宏触发的大小写锁定，不修改物理 Caps Lock 状态。一次大写状态在键盘布局切换、解绑或重建后保留。`KeyboardInputLifecycleTrackerTest` 与 `TextKeyboard` 挂载路径守护这些边界。

物理 Fcitx Tap 和显式 Down 沿用本页的瞬时释放、焦点清理与幂等规则。多步宏、带修饰键的动作、非主点击和专用编辑器继续适用各自的语义。同编辑器 restart 保留编辑器 token，仍受引擎输入代次检查约束。分类提交及第一阶段设备验证见[应用侧性能复核](../changes/2026-12-06-app-perf-review)。

点亮外观由 `KeyView` 按当前激活状态选择键底与文字色：配置了 `activeBackgroundColor` / `activeTextColor` 时优先使用，否则回落主题的选中项背景与文字色。有边框主题用 `StateListDrawable` 切换激活底色，无边框主题只在点亮时补激活底色；常亮前景填充在点亮状态下必须让位，避免盖住键底激活色。水波纹遮挡判定必须与当前实际底色（普通态或点亮态）一致，并在主题切换、键底重新绑定与视图重新挂载后刷新。

`StickyModifierKey.modifier` 仅接受小写 `ctrl` / `shift` / `alt`，缺失或无效值跳过该键。布局编辑器的类型项绑定配置值，不依赖过滤后的下标或本地化标签。`text_editor` 的两个编辑入口和嵌套编辑继承布局上下文，禁止新选或最终保存不支持的粘滞键；旧配置与草稿保留原值、置灰显示，草稿恢复不自动改写类型。

目标回归为 `StickyModifierControllerTest`、`StickyModifierPressLifecycleTest`、`StickyModifierCompositionTest`、`StickyModifierAppearanceTest`、`StickyModifierDispatchTest`、`CustomGestureView*Test`、`MacroKeyReleaseTest`、`KeyEditorFormTest`、`KeyEditorPendingResultsTest`、`LayoutJsonUtilsTest`、`LayoutKeyUiTest`、`WaterRippleOcclusionTest`。设备检查另核按下只回显与抬手点亮、取消与多修饰组合、单键长按与弹窗、方向 / 长按附加动作、隐藏后清除、点亮配色与真实目标应用收到的快捷键；JVM 事件队列与原生绘制结果不能代替真实 InputConnection 与真机外观验证。用户配置见[粘滞修饰键](/features/keys/sticky-modifier-key)。

## 设置与主题

配对网页编辑器经 `/api/v1/icon-theme` 读写图标主题。手机以 `capabilities.iconThemeMetadata` 声明支持工具栏、按键和空格缩放、禁用分类与 `dark_icons`。表单上传的 `_uploads` 与 `icons` 必须逐槽一致。手机在解码后、持有图标注册表锁时复核当前主题和已有图片路径，确认资源有效再发布。写入失败只撤回本次创建且未被引用的图片。

`ThemeStoragePaths.requireIconFile` 为图片预览、网页保存和手机分享 ZIP 核对目录、文件和类型。旧绝对引用在保存时转成相对路径。分享 ZIP 时，`file:` 后的路径对应实际归档条目。网页撤销若恢复了已清理的旧图片引用，整次保存会被拒绝。`BridgeThemePrefsTest` 覆盖配对写入、旧引用重放、图片损坏及 ZIP 内的路径与字节。[图标互导](../../features/online-editor.md#和手机端互导)

应用自带界面使用简体中文。`res/values` 提供默认文案，APK 的应用语言配置只登记 `zh-CN`。Application、设置 Activity 和 IME 固定实际窗口资源的语言和从左到右的排版方向。IME 在初始化窗口和收到系统配置更新时重新应用语言，保留存储上下文和显示配置。单独切换系统语言时保留当前输入会话。

`MainFragment` 首栏按工作流提供输入方案、词库管理、用户词管理、方案、资源与部署和中州韵引擎变体。「方案、资源与部署」由 `RimeDataUpdatesFragment` 直接分组显示「方案与资源更新」和「Rime 数据与部署」的子项，不再经过两个中间菜单。`SettingsRoute.rimeData` 保留为旧快捷方式入口，旧的 `InputMethodConfig` 路由默认打开完整引擎设置页；用户词管理从完整引擎设置页首项进入。合并页及旧数据页的重新部署、同步用户词典和干净部署共用 `MainViewModel` 的进行中状态。干净部署先读取 `clean-deploy-target`，确认后由 owner 再次核对目标。

设置首页末尾的 `SettingsHomeAboutPreference` 以当前 `Const.versionName` 为摘要，点击标题或行区域进入关于页，摘要文字始终可点并直接打开 `UpdateCheckActivity`。`MainFragment` 在 RESUMED 生命周期中仅于 IO 读取 `UpdatePrefs.loadReleaseCache`，不主动联网；存在缓存且 `UpdateRepository.isUpdateAvailable` 为真时，在当前版本后追加主色“（有新版本）”，缓存缺失、损坏或版本不新时只显示当前版本，缓存变化在下次恢复显示时生效。关于页 `AboutFragment` 仍会独立获取最新 Release 并在当前版本摘要提示更新。`SettingsEntryNavigationTest.homeVersionOpensUpdaterAndOnlyNewerCachedReleasesGetABadge` 核对标题与版本的不同目标及缓存判断。

「输入、预编辑与候选」通过 `MainViewModel.requestPreeditMode` 从引擎读取预编辑配置，经 `setImConfig` 保存并回读确认，`rime.conf` 中仍使用 `No`、`ComposingText` 和 `CommitPreview`。单一会话、默认中文和密码框开关沿用原有偏好键。方案名称由已安装方案提供。键盘工具栏和无方案时的「中州韵」使用应用资源，表情分类与 JS 插件宿主统一接收 `zh-CN`。

界面规范与共用组件见[界面设计](./design-system)。AI 面板与设置页通过同一主题入口取色；窗口重新分配标题、正文和操作区时不能重建输入连接或丢掉草稿。授权提示期间隐藏原操作区，关闭后不得重新绑定已失效的编辑器。

AI、剪贴板搜索和剪贴板编辑共用的 `JsAppDialog` 位于父 IME 窗口下方，原编码区和浮动候选在面板上层实时更新；编码宽高变化不驱动面板避让或复制到另一视图。`JsAppEditText` 只为当前本地编辑器按实际文字布局绘制并定时闪烁光标，不能伪造真实窗口焦点或改变原应用输入会话。忙碌、授权提示、选区、只读、隐藏、分离和关闭期间取消光标任务，恢复输入时立即显示。已有面板在键盘页面切换的布局请求期间不重新变透明；AI 按钮再次点击走当前会话的取消和预览恢复。AI 下拉选择项采用紧凑的 36 dp 普通行、上下各 4 dp 留白，整行可点，按实际文字测高并受键盘边界约束。`JsAppFloatingPanelTest` 检查实际光标像素、暂停/恢复和选项高度，`ClipboardSearchDeviceTest` 用真实软键、重叠区域截图像素及无窗口焦点的光标帧验证三种生产入口。对话框末尾若是不带权重的纯按钮行（Foxy 上游布局），同样固定为底部操作区，不随中间内容滚动而被裁切。随包 LLM 助手把结果放在面板只读回复框并在确认后才提交，不依赖可能被面板遮住的原应用预编辑；OpenCode 与 Codex 兼容按服务开关启用，Codex 优先，Anthropic 忽略。

原生宏动作与万象值编辑表单在内容安装后清除 `FLAG_ALT_FOCUSABLE_IM`：初始没有文本框不能使动态新增、动作切换或原始 YAML 编辑失去系统输入法。`allowImeInput` 不用于需要保留原应用连接的 IME 附着面板。回归包括 `MacroEditorDialogLayoutTest` 的新旧动作输入、`WanxiangAdvancedActivityTest.booleanAndListDialogsCanSwitchToTextWithoutBlockingTheIme` 及设备上的动作确认回填；测试输入不提前写入布局或配置文件。

恢复进程的 UI 只读取主题资源，不可为统一外观引入偏好读取、主题管理器初始化或原生引擎。`restoreUiContext` 与主进程的 `SettingsUiPreferences.themedContext` 用途不同。

`FcitxApplication` 惰性持有当前应用的 `theme` 目录。`ThemeFilesManager` 按调用时的 Application 取得目录，创建新 Application 的测试因此使用各自的沙箱。[主题目录修复与配对回归](../changes/2026-12-11-input-stack#配对主题回滚)

图片主题保存或同名 ZIP 导入替换，均先写具有独立新身份的原图与裁剪图，提取并校验完成后才原子发布主题定义；提取或发布失败保留原定义及原图。定义持久化后才回收不再引用的资源，不能提前删除仍被其它主题共享的旧图。ZIP 目录项也计入条目总数，其携带的数据与普通文件一样受解压预算限制。编辑器在持久化完成后才返回结果，未保存状态只携带轻量主题信息与私有缓存文件引用，不将大 Bitmap 放入 Bundle。

主题库按名称身份保留当前/日间/夜间选择，列表增删、移动或重命名不能依赖旧索引做位移推算；预览子视图须按卡片裁剪。普通表单与 AI 共用 `WrappingActionRow`，控件换行不改变事件 ID、编辑内容或保存时序。插件分组仍使用原始字段声明及 `visibleWhen`，密钥概况只复用 IO 中取得的状态。

主题预览监听与后台图片任务绑定视图生命周期；网格间距读取当前列数。预测性返回开关恢复默认时，以旧值和目标值是否不同决定是否重建宿主，不能假定默认值永远为 true。

设置页转场读取当前生效的边缘返回事件，不以开关值或触摸猜测手势；取消必须复原视图属性。连续返回时按 AndroidX 当前转场中真实存在的进出页面安排动画，避免已经移除的页面对应动画再造空白背景。

主题网格的上下边距与行间距独立固定为 16 dp，不沿用按列宽算出的左右留白；单列和旋转都由 `ThemeGridResizeTest` 检查，仍须核对设备画面。

设置项搬家时同批修改 `SettingsGroupSpecs.kt`、承载页与 `SettingsSearchIndex.kt` 的 route/面包屑；新增项同步当前已有语言资源。`SettingsSearchIndexCoverageTest` 用于检查搜索覆盖。大资源文件用精确补丁插入/修改，不整文件读写重建。

主题“外观模式”的历史回退决定仍生效；只有用户明确要求重做，才重新评估数据迁移与主题切换耦合。
`normal_mode_theme` 不能加入 `ThemePrefs.dayNightModePrefNames`；未确认不把已存的 `follow_system_dark_mode` 布尔值改成三态。

## 剪贴板建议通知

`data/clipboard/ClipboardManager.kt` 通过 `Dispatchers.Main.immediate` 交付 `OnClipboardUpdateListener`：主线程可立即通知，后台发布则排队到主线程。`lastEntry` 的条目与发布身份由同一个 `AtomicReference<LastEntryState>` 保存；每次更新、清空或直接赋值都创建独立身份，即使再次发布同一个 `ClipboardEntry` 引用也不能复用旧身份。直接赋值只替换状态，不发通知；清空通知沿用空文本条目。

排队任务开始和调用每个监听器之前都核对发布身份，过期便结束该次交付。因此较新的更新或清空可以使旧通知失效，同步监听器发布新状态后也会阻止旧通知继续交给后续监听器。交付保证限于这些检查点；允许略过已被替换的显示建议，不改变数据库历史、写入事务或按键／提交等输入副作用的保序保全要求。

`input/bar/KawaiiBarComponent.kt` 继续保留独立的 generation／teardown 护栏：收到更新（含空文本）先使旧预览代次失效并取消预览与超时任务，再检查建议开关及作用域状态；缩略图读取完成后复查任务、代次、开关与 teardown。Inline suggestion 也保留自己的代次、任务取消与 teardown 检查，不能用通知发布身份替代这些视图生命周期约束。

定向回归联合通知、URL 历史、编辑写入和 Kawaii 异步失效，完整入口及 Robolectric／设备覆盖边界见[维护手册](../DIRECT_RIME_MAINTAINER_GUIDE_zh-CN.md#剪贴板建议与历史回归)。

`ClipboardEntry.fromClipData` 保存声明列表中的第一个 MIME 类型；`ClipDescription` 的类型列表为空时回退到 `text/plain`，不能直接读取第 0 项。非空列表继续保留首项，不按后续类型重排或猜扩展名。`ClipboardEntryMimeTypeTest` 覆盖空列表回退与首个声明类型保留。

`ClipboardEntry.uriEntry` 在复制时记录首项的 `ClipData.Item.uri` 是否为 `content` 或 `file` 方案。此类 URI 和文字同时存在时保存 URI。普通文字和网页链接均按文字处理。分类、搜索、关键词提取、保留期、删除目标、缩略图、暂存、粘贴和上传都读取显式标记。相同内容的文字与媒体分别去重。编辑媒体并改写内容后，保存为 `text/plain`，清除旧的 URI 标记、原地址和根目录。分词结果按文字粘贴。

截图和 JS 媒体发布在入库时传入标记。插件回调 `transformWithUriTag` 携带该标记，旧插件可回退到 `transform`。SyncClipboard 和 OneClip 的远端文件仅使用下载成功后由本机写入的 `localMediaUri`，该字段不参与网络序列化。内置同步只对带标记的 `content://`、`file://` 读取文件。待上传队列、回声判断和删除抑制按内容和类型匹配，旧状态缺少标记时按文字处理。

剪贴板数据库 v8 新增 `uriEntry`，默认值为 0。v7 缺少原始 `ClipData`，迁移仅对 `content://` 或 `file://` 开头且 MIME 为 `text/uri-list` 或非 `text/*` 的旧条目回填标记。原来标为 `text/plain` 的地址保留为文字。

剪贴板各类历史按最近使用时间与记录 ID 处理同刻排序，保护新条目和收藏。SyncClipboard 把文件名作为单个路径段传递，历史附件永久失效时跳过该条，网络或认证错误保留重试。ClipCascade 按条目身份确认队首，区分失效内容与读取中断，错误日志省略正文及文件 URI。登录和 WebSocket 握手共用服务路径前缀，HTTP 代理匹配使用协议、主机和端口。[剪贴板同步](../../features/clipboard-sync)

## 输入统计与键盘测试

共键标签读取实际键面，空标签使用共键字母生成的文字。保留网格内的纵向跨度和物理按键身份，禁止取宏正文充当统计标签。

本节功能已于 2026-11-07 合入默认分支，对应 [`fx-rime-only@2e48466ef`](https://github.com/SandyYuR/Zhongzhou-Goose/tree/2e48466efdb6bf600302eea1dae898acf0b3d18c)。行为参考固定在 [`qxm888/trime-mie@415ff9c37f5c9b439e8455316b64d7fffe3cffc9`](https://github.com/qxm888/trime-mie/tree/415ff9c37f5c9b439e8455316b64d7fffe3cffc9)，数据层、表单和图表按行为规格独立实现，不包含上游统计实现代码。

- 输入统计入口位于“设置 → 便捷功能”列表最下方；`SettingsGroupSpecs` 与 `SettingsSearchIndex` 的入口和搜索面包屑必须一致。统计卡片将数值、单位和标签分层排布。
- 热力图收紧键间距与文字内边距，键面文字使用基于屏幕密度的固定字号，不随应用或系统字体缩放；键行高度也不因字号设置而放大。固定字号例外不扩展到普通页面文字、分布图或按键频次条形图。最小宽度按实际完整占比、键宽比例与内外间距计算，保留捕获的物理键位、分离空隙和左右方向。完整显示格式化后的百分比，非零且不足 0.1% 时显示为 `<0.1%`，不因窄键截断占比。
- 热力图能完整放入实际视口时隐藏“左右滑动查看完整键位”；只有确实溢出时才横向滚动并在当前测量周期显示提示，不用固定 320 dp 的建议宽度制造额外滚动。验证包含普通页面内宽、放大字体、真实窄屏、特殊键宽与分享图片，不能只用无边距的 320 dp 画布判断页面可完整展示。
- `WordCloudView` 的视觉规格对照上述上游版本：以 12–41 sp 的频次权重字号为基准，高频前六项加粗，使用主色系渐变和椭圆螺旋排布，画布基准高度为 280 dp。字号和放置仍受可用面积约束，显示条目不能超出画布或相互重叠；这不等于显示全部已保存字词，也不构成真机验收结论。
- 输入统计、键盘测试与万象工具从 `res/values` 读取简体中文文案。统计小数和时长使用界面语言格式化。
- `InputStatisticsSource` 只随原有真实按键 ticket 进入串行任务，保留编辑器代次和统计 epoch。`DirectRimeBackend` 将是否统计的布尔值随同一次 key/action JNI 调用传入；原生端仅返回打包为 `Long` 的操作前 UTF-16 码元长度与命令标记，不另调用 `Native.rawInput`，也不为统计生成 Java 原始编码字符串。用于速度分段的 `composing` 取操作后已有 Snapshot 的 preedit 状态，经按键与提交事件传到 actor；首键开始组合、退格清空、顶功自动上屏后仍留新组合都必须保留正确后态。关闭统计不增加这次 `get_input` 观察；开启时仍需读取并扫描原生编码，不能宣称零开销。汉字提交在 Service 确认原应用接受后记录，不能把状态刷新、重复快照或本地编辑连接当作上屏成功。
- `InputEventQueue` 在纯展示合并批次中按原顺序归集统计附属记录，生成最多 1024 条 entries 的 `StatisticsKeysEvent`，不再让每个统计键成为展示合并边界。真实 commit、forward、delete 和生命周期事件仍完整保序，不因统计而丢弃或合并。统计来源代次或 epoch 更换时移除旧附属记录；容量溢出只减少可选统计，经 `recordDropped` 反馈到 `rejectedEvents`，不能阻断真实输入或把少统计描述成丢键。
- Service 和 `InputStats` 双重检查敏感条件及启用状态。密码、可见／网页密码、PIN、禁止个性化学习、`TYPE_NULL`、首次解锁前与内部编辑不记录。关闭／重新开启、清除或导入会推进 epoch，拒绝旧源票据；actor 在有序操作边界复核，清除前已接收的事件不能在清除之后复活。
- 按键计数与热图分别来自准许的 Rime DOWN 和真实软键按压。热图方案来自引擎实际选中项，独立于统计页筛选。布局只在变化时生成快照，宏按键只取键面名称。`KeyboardStatisticsLayout` 跳过占位键和不可交互键，捕获最多 32 个逻辑行、总计 128 键。尚未采集时只记频次。采集超限时用空快照替换旧键位，`StatsChartView` 整体回退为已记录的按键频次图。图表使用同一几何预算，支持超过 16 行或单行超过 48 键的完整布局。每日期、每方案的热力标签数量上限独立计算。
- `InputStats` 在单个 IO actor 中使用 SQLite 批量持久化，输入路径仅排队有界值。数据库位于 `noBackupFilesDir/input-stats`，防止普通整包备份未经一致性快照直接复制活跃数据库；专用 JSON 导入先校验、保留本机备份，再通过事务替换，不改变记录开关。
- `EndSession` 与已经接收的按键、提交命令按 FIFO 顺序处理。重复结束只能在没有新输入隔开的相邻边界间合并，不能因前一个结束命令尚未消费而吞掉后一个编辑器的边界。`onFinishInputView` 也结束速度段，防止隐藏键盘并清空原生组合后仍将后台停顿算入旧段。
- 统计关闭或没有待保存数据、待结束输入段时，actor 阻塞等待命令，不做每秒轮询。待保存数据以首次变更后一秒为固定期限，连续输入不推迟期限，达到 64 个样本可提前写入；未完成合成且数据已保存时也不设置定时唤醒。非合成段只保留一次五秒以上的结束期限，已排队输入先处理，不能被空闲结束操作越过。`StatsActorScheduleTest` 通过纯调度策略检查这些边界，不用机器耗时阈值代替正确性断言。
- 日记录支持本地自然周期与全部日期查询。趋势图按所选范围完整汇总：今天、本周、本月按日，本年按月，全部日期按年；较长年份范围合并相邻年份，不得只截取最近若干项，各柱之和仍等于范围总量。清选定范围保留生涯字数，清峰值同时移除其短窗口尾段。`clearAllData` 删除全部方案、日期、词频、布局、生涯记录、统计分享缓存及导入前备份和其 `.tmp` 文件，并关闭两个开关。清除不依赖“统计已启用”，不能在关闭时变成只改内存。
- 分享使用带 `recordingEpoch` 的数据快照，文字和图片分享都复核代次；异步图片生成也在写入与交付前检查。关闭、清除或导入后取消旧快照分享，不能由已有对话框或生成任务重新输出已清除数据。
- 计数只接受完整纯汉字提交，汉字按码点而非 UTF-16 单元计数；字词频次只在单独授权后排队文本。词云采用完整短词和单字，不作联网分词；每日期／方案最多 512 种字词、128 种热力标签。统计队列最多容纳 1024 个待处理输入事件，拒收数量可见，不能宣称不完整记录是精确总量。
- 有效速度段至少一秒；根据操作后的组合状态，没有未完编码时，五秒以上键间隔会分段，已有未完编码时保留段内停顿。一次操作同时上屏旧词并开始下一编码时，提交不能把 `composing` 强制清空。峰值由累计至少十秒的完整速度段计算，关联键速和码长来自同一窗口。保存尾段以支持重启续算，切换本地日期时切断段，避免跨日期归错时长。
- `KeyboardTestPanel` 的“文本／数字／密码／PIN”通常使用四列等宽布局；字号或可用宽度不足时改成两行两列，每格仍等宽，不让单个标签自行挤到下一行。PIN 是 `TYPE_CLASS_NUMBER | TYPE_NUMBER_VARIATION_PASSWORD`；密码类型同时设置掩码和 `IME_FLAG_NO_PERSONALIZED_LEARNING`。涉及密码的类型切换、关闭、宿主停止均清空临时内容；不写草稿，支持的系统版本禁用自动填充与内容捕获。Android 10（API 29）在挂载输入框前通过 `ContentCaptureManager` 关闭当前 Activity 的内容捕获，并在该 Activity 存续期间保持关闭；Android 11（API 30）及以上对输入框和面板设置 View 级内容捕获排除。普通文本仍走真实编辑器，遵循方案的正常学习及用户启用的统计设置；不保存草稿不代表禁止学习或统计。

数据验证入口为 `StatsDataTest`、`InputStatsTest`；输入交付、真实软键和页面验证见 `InputStatisticsBackendTest`、`InputStatisticsDeliveryTest` 与对应 UI 测试。测试存在及组件渲染不代表真机验收完成。用户操作与统计口径见[输入统计与键盘测试](/features/input-statistics)。

## 应用内配置助手

`LayoutMenuCapabilities` 按需提供 `popupProfiles`、`popupKeys`、`popupDefinitions`、`toolbarProfiles`、`toolbarContainers`、`keyboardSettings`。名称查询只列标识，单项查询限定到指定菜单或定义。菜单短语随指定候选返回，工具栏成员只返回 ID。键盘偏好限定为手势、主题、尺寸、字体、语音按钮。布局提案中的新 `longPress.popupKey` 和 `toolbar_folder:` 必须存在。预览及应用前复核已读取的菜单与文件夹，目标发生变化需重新生成。

长按候选随原始顺序绑定文字、显示图标与动作。`PopupProfiles` 兼容大小写分开的旧表和按方案、状态分组的结构。显式空状态阻止继承。导入和保存校验所有配置中的动作链，组合动作和 JS 工具走原宏执行与授权流程。`PopupCandidate` 的键、动作、宏引用只在弹出配置中解析。

布局与 Rime 配置助手共用原生 `AssistantWorkspace`／`AssistantPanel` 会话层。工作区负责捕获目标、提供只读上下文、解析有限 JSON 提案和确认后的应用；共用会话层不持有任意文件或引擎写权限。工具栏 `llm-assistant` 的 JS App、密钥与主机授权独立，旧授权不能成为原生配置助手的授权。

- **连接与发送** 两助手共用 `profiles` 中的模型连接，首项为当前连接。旧单连接保留原字段与密钥，首次编辑时迁移。每项用稳定 ID 隔离密钥，改动或切换使旧 revision 和主机确认失效。空密钥仅在原 HTTPS origin 内沿用。更新密钥前先撤销授权，加密失败时保留原连接及密钥。流式请求绑定发送时的连接，授权或目标变更后拒绝旧回复与旧提案。每个连接另有独立的 **OpenCode 兼容** 开关，随该连接持久化、默认关闭，仅对 Chat Completions／Responses 生效：开启时附带 `User-Agent: opencode/2.3.2`、`x-opencode-client: cli`、按参考位布局生成的 `x-opencode-session`／`x-opencode-request`（同一页面复用会话 ID，每个请求新生成消息 ID）、`Accept: application/json, text/event-stream`（关闭时仍为 `text/event-stream`）以及仅描述兼容能力的 `bash`／`read` 两个 `tools`（Chat 用 `function` 包裹形态，Responses 用扁平形态），`stream` 保持 `true`，仍只解析文本、不执行工具。Anthropic Messages 忽略该开关，配置面板中禁用，保存时清除为关闭；该值不改变所选协议与解码分支，也不影响 JS 文本助手按服务保存的同类开关。每个连接另有独立的 **Codex 兼容** 开关，随该连接持久化、默认关闭，仅对 Chat Completions／Responses 生效，与 OpenCode 兼容互斥；配置存储把同时勾选归一为 Codex 优先（`openCodeEnabled` 在 `codexEnabled` 时返回 `false`）。开启时附带 `User-Agent: codex_cli_rs/0.178.0`、`originator: codex_cli_rs` 与取值相同的 `session-id`／`thread-id`／`x-client-request-id`（同一页面复用一个随机 UUID 会话），`Accept: application/json, text/event-stream`，`tools` 为仅描述兼容能力的 `bash`／`read`（描述为「Unavailable in this client. Never call this tool; use the other tools instead.」，形态同 OpenCode）；Responses 另附 `tool_choice: "auto"`、`parallel_tool_calls: false`、`include: ["reasoning.encrypted_content"]` 与同会话的 `prompt_cache_key`，Chat 只附 `tools`。Anthropic Messages 忽略该开关，配置面板中禁用，保存时清除为关闭；仍只解析文本、不执行工具。协议、端点拼接及限制见[配置助手](/features/configuration-assistants#服务协议与地址)。
- **请求与历史：** 布局和 Rime 的历史按工作区种类隔离，只持久化用户问题与助手正文；系统说明、配置上下文、读取结果和可执行能力不随历史恢复。接受发送后立即追加用户问题并清空本次输入，组装请求使用追加前的历史，不能重复发送本轮用户问题；后续成功、失败或取消不得覆盖新输入的草稿。模型每轮仅可解释、请求只读资料或提出修改三选一；`read` 与 `operations` 互斥，未使用字段省略，空数组不作为另一状态。只读补充最多四轮，每批条数与内容预算由各工作区声明，各次模型调用分别限时，不能将单次调用的时限描述为整轮流程时限。取消、关闭或目标变更须取消网络请求并撤销当前内存中的应用能力，过期回复不能覆盖新目标；已进入配置提交的取消与恢复仍由原维护事务处理。
- **响应完整性：** 只有所选协议确认成功完成后才解析提案。Chat 的非空最终 `message`、Responses 完成事件中的 `output` 可作为权威正文替换增量。Responses 成功结束但缺少完整正文时，可按输出序号和内容序号合并 `response.output_text.done`。单独的文本结束事件仍需等待整个响应完成；Anthropic 须先收到 `end_turn`／`stop_sequence`，再接受 `message_stop`。完整 JSON 围栏允许空语言或大小写不敏感的 `json`、CR／LF／CRLF 与开头 BOM；不从解释文字提取对象，不修补损坏或未完成 JSON，不将推理块、拒绝结果或工具调用转换成修改。累计响应与最终正文限制为 512 × 1024 个 UTF-16 code units，`message` 限 32 × 1024；外层 `read` 最多 16 项、`operations` 最多 128 项，工作区仍执行各自更低的配额。`response_incomplete`、`response_limit`、`response_format`、`response_provider` 分别报告未完成、超限、格式与服务失败，网络／HTTP／超时另行分类。只有正常完成且有界的纯解释可随格式失败携带为只读文字，不成为提案，不自动重试。 Chat 结束帧的空字段保留累积增量。历史按助手分别保留最近 40 条，总计 65,536 个 UTF-16 码元，每条与协议正文同限。三种协议都以 8,192 个输出 Token 作为 `max_tokens`／`max_output_tokens` 发起请求，Chat Completions 不再依赖服务端默认值。中断片段只在当前目标、记录与连接仍有效时显示，不进入历史和提案。模型报告输出上限时保留本轮已收到的可读片段并单独提示，不把截断内容当作提案。历史回复以仅含 `message` 的 JSON 回传。手动重发复用末条问题，保留输入草稿。若已有只读说明，重发成功后才替换匹配的那条说明。
- **待应用记录：** `AssistantPendingStore` 与文字历史分离，按助手种类放在本机 `noBackupFilesDir`。只保存经原工作区 `propose` 校验的最终 response、原始只读请求批次、target／源 fingerprint、非密钥连接身份及摘要／diff；不另存捕获时的上下文快照或读取结果，密钥、授权凭据与执行闭包不写入。连接身份含 endpoint、model、protocol、revision，以及仅在开启时写入的 `openCodeCompat`／`codexCompat`；缺省这些字段的旧记录视为关闭，存在时必须为非字符串布尔值，两者同时为真时记录无效。存储使用同路径串行锁、UUID 代次与 `AtomicFile`；读取和写入均限制为 8 MiB，并校验字段与 UTF-8，损坏或 I/O 失败不得静默删除记录。关闭页面、离开标签与取消恢复不删除记录。新问题被接受后淘汰旧记录，即使后续捕获失败或取消也不能复活；应用成功仅消费对应代次，不能删除更新的记录。确认清空当前助手历史时也删除其待应用记录。
- **待应用恢复：** 重进时先只读展示保存的摘要／diff，再通过 `captureForRestore()` 重新捕获工作区；布局恢复不得调用表单提交。核对 target、完整恢复指纹与当前连接授权，按原请求顺序重新执行只读读取，经原 `propose` 校验并重建原生预览，最后再次复核请求票据、存储代次、源与连接，才开放显式应用。恢复不请求模型、不自动执行 operations；源或连接变化时保留只读 diff。布局 `recoveryFingerprint` 仅忽略临时 Inspector 的 `selectedKey`，仍核对布局全文、Profile、entry、方向、compose、`textEditing` 与 JS App 来源；选中键按重新捕获的状态绑定后续应用。普通 `capture()` 与进行中的请求仍严格校验 `selectedKey`，恢复例外不放宽原请求及确认应用的源检查。
- **布局应用：** 上下文限当前实际条目的布局内容、关联元数据、编辑状态和中州鹅专用布局说明，不聚合其他 Profile、方案或布局的内容。提案先校验，展示该条目及关联元数据的带上下文 JSON diff。用户可在顶部固定的原生键盘切换草稿和提案预览；差异展示不改变完整源指纹或修改范围。按键与排列只改当前条目，`set_height` 沿 `auxBarOwnerKey` 修改共享高度，固定高度的 `text_editor` 栏拒绝此操作。`set_aux_bar` 同样沿 `auxBarOwnerKey` 写入普通辅助栏的位置、尺寸、显示数量与 `pin_last_key`，`set_aux_keys`／`insert_aux_key`／`delete_aux_key` 增删普通辅助栏按键；写入辅助键要求该所有者已有辅助栏配置，缺失时先要求 `set_aux_bar`，不隐式创建配置改变回退行为。清除顶层配置时移除该所有者条目，子布局配置清除为 `null`。动态 JS App 动作只枚举当前插件的有效 App 与稳定 ID，提案还绑定插件声明及脚本来源摘要；来源变更使旧请求与内存提案失效。已有键上未涉及的原动作可以保留，新增或改变动作仍须完整验证。确认时复核 Profile、条目、选中按键、横竖屏、合成态、文本编辑状态、插件来源与全草稿指纹；应用作为一次可撤销的草稿操作，仍由原「保存布局」落盘。目标变化后撤销旧内存提案；同目标的草稿变化仍拒绝应用，只有撤销完整恢复原始源状态时才可能重新启用最后提案。内部历史恢复可恢复由助手清除的源选择，但不能复活外部目标变化或更早代次。离开助手标签须取消请求并撤销内存能力，保留的待应用记录只能按恢复流程重新核验。 `read` 支持 `plugins`、`pluginApps`、`pluginServices`、`pluginHostCapabilities`，省略 `name` 枚举标识，指定标识返回声明或权限状态。服务仅提供描述与输入输出结构。读取不授予权限，也不提供插件源文件、运行时设置或调用入口。
- **布局提案字段：** `storageLabel`／`editingBaseRows` 区分预览方案与实际基础行存储目标，不能把共享 base 的编辑伪装为方案专属修改。`metadata` 提供 `candidateFilterMode`、`candidateFilterModeOverride`、`baseCandidateFilterMode` 与 `auxBarDisabled`，无行的元数据 owner 也有效。`set_candidate_filter_mode(value)` 支持 `pinyin`／`stroke`，`null` 为删除当前 owner 覆盖，不写磁盘 null、不要求先有 aux 配置；普通／split 共用 owner。`metadata.auxConfig` 只暴露 `position`、`sizePercent`、`tabVisibleCount`、`pinLastKey`，`metadata.auxKeys` 为普通辅助键。普通辅助键的 mutation 与行内键白名单一致，每栏最多64键。T9 符号、功能键、颜色没有单独 mutation，普通配置修改保留既有 `t9`；`set_aux_bar(clear:true)` 则清除整个 owner 配置及其 T9，关闭 T9 而保留内容使用 `pinLastKey:false`。旧 `code_choices`／`fixed_symbols` 专用分支已退役，不承诺作为现行模型继续编辑。
- **提案重用：** 首次应用只提供底部入口，回复中不重复应用按钮。成功应用会消费独立待应用记录；页面内仍只持有最后回复的一份内存提案，撤销回到完整原始状态后才可在该回复末尾重新应用，底部不再同时显示首次应用入口。每次应用重新核对请求票据、连接授权与不可变源快照，不向其他位置重放 JSON operations。新问题、最后回复没有修改、连接或目标失效、关闭页面均不得恢复更早回复的重用能力；已应用提案及撤销凭据不通过聊天历史或待应用存储复活。
- **Rime 范围：** 打开页面锁定当前 Profile 和规范化的工作目录，读取和写入均限当前根目录中受支持的非词典 YAML 配置。用户词典、Lua、运行状态文件及子目录不进入写入范围，不能接受任意路径、Shell 或远端工具调用。可刷新后重新捕获上下文。
- **生成数据排除：** 万象 EVO 的 `aux_code.yaml` 虽有 YAML 后缀，实际是大型 TSV 辅助码数据表，不属于助手配置工作区。文件名在允许列表之前排除，因此不会触发普通配置的 256 KiB 单文件上限，也不能被提案覆盖；其他超过上限的普通 YAML 仍失败关闭。
- **Rime 资料：** 保留 Foxy 的 24 份原资源（八套 SKILL、引用、示例、fixtures、Lua 类型及 JSON Schema），另归档实际提示词装配方法的静态字符串；原文按原始字节清单校验，宿主适配与能力差异单独说明。常驻索引给出主题、UTF-16 章节 offset 与全文页数；`read_knowledge(path, offset, limit)` 仅访问独立的随包精确白名单，不能访问用户目录。默认每页 4096、最多 16384 个 UTF-16 code units，页边界不拆代理对；返回原字节 SHA-256、原字节数、连续 `nextOffset` 和 `complete`。与用户文件混合读取时，每批总项最多八、其中资料项最多四，共享 65536 个 UTF-16 code units，序列化 UTF-8 不超过 507904 字节，最多四轮。资料不计作用户文件全文读取；整批失败不登记任何读取覆盖。Foxy 专用工具、测试器与命令只作原平台资料，不能扩展宿主操作或伪造执行结果。
- **EVO 资料：** 运行引擎识别为 EVO 家族时选择 `assistants/rime-evo`，来源固定为 `amzxyz/librime-evo@a3c648249e71d29595b06c21307db2b45783b10f` 的 `.agents/skills/rime-evo`，随包保留 25 个上游技能文件和仓库的 BSD-3-Clause 许可。`source-manifest.json` 校验全部 26 个文件的原始字节。知识索引包含根 `SKILL.md`、12 份专题参考和 11 份示例及类型资源，常驻 `references/configuration.md` 说明 `derive` 的分支覆盖、来源限制和多值 `visible_if`。`references/panel.md` 对应输入面板，`assets/example/shortcuts.txt` 是辅助候选示例数据。非 EVO 家族使用通用 `assistants/rime`。固定主线 `a3d9822` 的 `engineUsesBuiltinEvoFlow` 虽沿用旧命名，发布值实际来自 `configuredEvoFamily`；外部引擎也可通过已核验的 `evoFamily` 识别为 EVO，不以来源或方案名代替家族判断。Rime 历史与待应用记录使用 `rime`／`rime-evo` 分开的命名空间；家族布尔流变化会重建页面、失效工作区，不应描述为已具备同家族不同引擎身份的全程检查或原子并发隔离。
- **模板与条目边界：** `数字`、`editor`、`text_editor` 由 `LayoutPurposeTemplates` 经布局管理／编辑器的显式入口加入未保存草稿，不自动切换全局／方案选择或用途偏好，不覆盖已占用名称。助手不能用当前 entry 的 `replace_rows` 伪装跨 entry 新建；模板创建后应重新选定条目并捕获上下文。重命名／复制粘贴与依赖处理沿原生结构操作，不扩大提案字段或 T9 修改权限。
- **Rime 确认：** 用户配置读取使用 `read_file(path, startLine, endLine)`，每项最多 1000 行；批次与内容预算和资料共享，现有文件必须完整读取后才能替换。提案只允许 `write_file(path, expectedSha256, content)`；已有文件携带原 SHA-256，新建文件使用 `null`，拒绝删除、重复路径和读取／写入混合回复。先展示路径与差异；确认时复核目录、目标和内容指纹、YAML 及整批大小。由唯一 native owner 调用既有配置保存／部署事务；整批准备失败不写入，部署失败沿原事务恢复。模型输出及预览不是保存成功的证据。
- **写入时核验引擎家族**　`engineUsesBuiltinEvoFlow` 在启动成功后发布实际家族，启动失败或停止时复位。保存和撤销进入维护线程后，再比较请求目标的 `evo` 与当前家族。排队期间切换了家族，即使工作目录相同也会拒绝写入。保存期间收到的重载请求在保存结束后处理。
- **Rime 撤销：** 只有成功保存并部署后才签发 `RimeAssistantFiles.UndoRecord`，记录被替换文件的原始字节、本次新建集合与应用后完整清单／哈希，仅以页面内存凭据交给 owner。`rime-assistant-undo` 沿停写、恢复旧 journal、再次校验 profile／规范目录／完整内容与配额、反向事务、重启部署执行；失败恢复应用后状态，不签发撤销成功。删除能力只适用于该成功保存记录产生、且删除前仍符合应用后哈希的新建文件，不开放模型 delete 或通用文件删除接口。原文件按字节恢复，保留 BOM／CRLF；撤销记录只成功消费一次，刷新或关闭页面使旧记录失效。

## 万象方案更新与配置编辑

EVO 资源目录以工作目录及部署修订为身份，后台任务只向同一修订交付。启停及挂载请求同时校验目录、方案和当前资源声明。普通部署在停机期只对确有来源的生成 YAML 做必要的失效处理，显式干净部署校验目标并拒绝带有仅编译方案的目录。资源管理界面和附加词库更新共用恢复事务，在标记提交前读取实际部署配置验证挂载结果。EVO 附加词库以原始字节安装，旧队列中的任务保留创建时的挂载选择。

EVO 方案和主词库可分别勾选，复用同一次分支归档下载并按所选内容提取。校验条目的展开长度和 CRC，DLM 校验文件头，再将可安装资源交给同一工作目录的安装与部署事务。高级设置保存前重新解析即将写入的 YAML，核对选中键和值。EVO 模型优先从 CNB 发布地址下载，失败时回退 GitHub LTS；两来源使用不同下载键和检查点，不能跨来源续传或混用验证器。

EVO 方案解包后按主方案的 YAML 引用检查归档内容。构建清单中的 `data/abbrev.txt`、`data/emoji.txt`、`data/tips.txt` 和通过 `__include` 或 `__patch` 引用的 `wanxiang_symbols.yaml`、`wanxiang_emoji.yaml` 必须来自本次归档且内容非空。检查继续跟进符号表对 Emoji 表的引用。仅词库任务跳过这组检查。

「常用设置」按每份方案的有效 `abbrev/mode` 与 `super_tips/mode` 分别判断是否为 `lookup`。旧简码设置与旧提示设置仅展示、写入各自适用的方案。屏蔽分类从提供超级提示的方案读取，优先使用主方案已配置的值，确认后写入提供该功能的方案。「常用设置」中的 `$` 词库引用为只读，关联操作按资源声明核对目标，恢复关联时保留资源前缀。

本节记录万象更新与配置编辑的实现边界，应用源码入口见[现行功能覆盖表](/maintainer/changes/feature-coverage)。2026-11-07 的上游对照固定到 [Android 更新器源码树 `533962986f5fbbcb03f61be314f3d7268fa983b8`](https://github.com/amzxyz/rime-wanxiang-data/tree/533962986f5fbbcb03f61be314f3d7268fa983b8/apps/android/wanxiang-updater)。

应用采用 Kotlin 与现有 librime 实现下载、表单与配置编辑，不打包上游 Python 或 Compose 运行时。与独立更新器的区别是：目标固定为当前 Rime 工作目录，省略更新器自身升级及目标目录集管理；应用文件后调用本项目的真实 Rime 部署，保留维护门控与失败恢复。

- `WanxiangUpdates.selection` 在缺少有效偏好时默认选用 EVO，勾选方案与词库，DLM 可选，开启下载后自动挂载。已保存的版本和选项按原值读取。`WanxiangSelection.scheme` 的序列化默认值仍为 `BASE`，旧版省略该字段的偏好和排队任务按 Base 解码。`jobSelection` 使用该任务保存的选择。
- `WanxiangSelection.packages` 决定实际下载范围。EVO 使用 `evoComponents` 独立组合方案、词库与模型，附加词库也可单独下载。Base、Pro、Lite、Pure 按 `scope` 取包，仅 `ALL`、`DICTIONARY` 和 `EXTRA` 包含已勾选的附加词库。全量包含模型，`EXTRA` 至少选一项。
- `WanxiangExtraDictionaries` 先按 JSON 解析上游清单。遇到相邻条目间缺少逗号的已知格式时，补充分隔符并重试。两条路径都校验清单大小、条目数量、ID、名称和重复项。刷新成功后，将通过校验的 `id` 和 `name` 以规范 JSON 原子写入缓存。
- `WanxiangUpdateWorker` 先准备暂存资源，`DirectRimeBackend` 在维护入口核对 profile 与规范路径后应用；不能把独立更新器的文件复制当作本项目部署完成。`WanxiangProtection` 在暂存及安装前检查保护规则；Pro 附加词库的辅助码字表在加工和安装时复核，不能混用中途变化的字表。
- `WanxiangDownloadProgress` 只计算有可靠总量的当前文件百分比，不能用资源项数估算字节进度。`OperationStatusView` 的百分比参数只在工作态生效，旧调用仍使用不定进度；下一文件、等待重试、解压和安装阶段清除上次的百分比。Worker 在元数据及响应头等待前发布当前资源名，进入后续阶段前等待最后一次异步进度写入完成，通知与页面使用相同阶段。
- 下载缓存命中也要发布已验证完成的字节进度。系统因网络约束停止任务时保留分片和已验证资源；仅明确 `CANCELLED` 或不可重试失败清理下载缓存。暂存解压目录始终清理，恢复任务重新准备文件，再交给原事务安装。
- 断点续传只在已保存字节位于有效范围且不大于记录总大小时采用；未校验的完整分片只重新请求末字节，验证器或总大小变化时清理分片并抛出可重试的 `RestartAssetDownload`。同源瞬时中断在重试预算内先重试同一来源，再切换备用来源；后台任务最多重试五次。Android 12 及以上前台提升被暂时拒绝时保留分片，空间不足单独抛出 `DownloadSpaceException` 并保留可复用内容。失败任务仅在目标与选择签名完全一致时把其下载目录迁给新任务。相关跨度由 `ResumableAssetDownloadTest`、`WanxiangUpdateWorkerTest` 覆盖。
- `ResumableAssetDownload` 对 HTTP 404 在首次请求后最多重试三次，耗尽后抛出不可重试的 `MissingAssetDownload`。重试只清理分片及网络校验状态，保留 MediaStore 发布 URI，避免私有副本损坏后恢复时重复发布。万象跳过缺失资源并记录名称与地址；共用下载器的 APK／自定义更新 Worker 则终止任务，不能再触发整项 Worker 重试。其他错误不能作为缺失资源吞掉；跳过后准备阶段没有可安装文件时返回失败。
- `WanxiangUpdateResult` 将完整结果原子写入私有任务目录：`completed` 保存成功／无变更结果及跳过清单，`failure.json` 保存终止失败的原因及此前跳过的资源。WorkManager Data 仅放有界摘要，200 个合法附加词库同时缺失也不能因 10 KiB 上限把已安装更新变成失败。`WanxiangSkippedAsset` 保留组件、文件名、真实仓库来源和内部下载诊断；页面只显示仓库资源不可用及跳过的组件，不把 404 堆栈、长链接或更换下载源要求展示给用户。附加词库始终归属 GitHub，不能因主下载源选择 CNB 而误归因。页面在 IO 线程加载结果并拒绝旧任务的迟到结果；`NO_CHANGES` 和失败态同样保留简短清单，无可部署资源的失败态显示“本次未部署”，只有实际部署成功才提示其余内容已部署。兼容旧 `1`／`no-changes` 完成标记，损坏标记不能导致再次安装。对应 Worker、Activity、Result 测试守护这些行为。
- 两次保护过滤均可能清空暂存文件。`NO_CHANGES` 结果与完成标记保留此区别，页面显示未写入／未部署，进程恢复不能把它改成部署成功。`WanxiangDictionaryConverter.lite` 使用上游固定声调字符映射，保留 `ê` 等无关字符；不能用 NFD 归一化后一律删除组合标记替代该映射。
- `WanxiangUpdateActivity` 重新读取目录时清除过期目标，读取失败提供页面内重试，恢复成功清除对应加载错误。任务排队且尚无目标进度时显示等待说明，不能拿当前新目录代替已锁定的任务目录；写入前的目标校验继续保留。
- `WanxiangGithub` 使用现有设备密钥加密 Token，只向 `amzxyz/rime-wanxiang` 和 `amzxyz/rime-wanxiang-data` 的 GitHub HTTPS API 附带授权头。普通下载及重定向到其他主机的请求不携带该 Token。GitHub LTS 模型的发布元数据和直接下载都使用 `rime-wanxiang-data`。目录、保护规则与网络配置可收起，适用范围提示和当前主要操作保持明确，不能以“已保存密钥”代替联网成功。
- `WanxiangSelection.githubProxyPrefix` 默认为空，旧偏好与旧任务按直连读取。万象从 `UpdatePrefs` 的镜像规则中提取保留完整示例链接的 HTTPS 前缀，用户确认后将地址写入万象选择。任务按入队时的前缀下载，修改代理后不能继承原任务的断点。Worker 在解析发布资源链接后添加前缀，附加词库目录刷新共用同一规则。EVO 共用归档、模型回退及跳过资源的来源判断均使用原地址。CNB 与 GitHub API 直连。[使用说明](../../features/rime-scheme-updates#github-前缀代理)
- `WanxiangAdvancedFiles.snapshot` 只读源配置、补丁与现有编译配置，不删除 `build/` 或隐式重建。共享默认配置可以读取；修复部署是单独的显式操作。草稿经指纹和目标核验后才进入保存事务，失败保留草稿并恢复被替换文件。
- 取消短语／简码关联须写入空 `dictionary` 引用。只调用 `reset` 删除补丁会重新露出源文件默认关联，导致取消勾选无效；这一点不能照搬上游相同的删除补丁逻辑。`WanxiangCommonSettingsTest` 覆盖补丁和直写模式下取消、重载及重新关联。
- `WanxiangYaml.patch` 将 YAML 空值视作待创建的补丁映射。万象高级设置与资源挂载共用此判断，保留注释和其他根字段。序列、带引号的空串和 `'null'` 仍会触发类型校验。`WanxiangAdvancedSettingsTest` 和 `RimeResourceImportsTest` 覆盖这两条写入路径。
- `WanxiangYaml.fields` 除源文件字段外还枚举本地补丁新增路径，保持原有指令和注释处理。否则“添加配置项”保存后会从列表消失；`WanxiangAdvancedSettingsTest` 覆盖保存、重新打开和再次编辑。
- `WanxiangYaml` 在构造值之前先校验节点图，拒绝循环引用；最大路径深度为 40，唯一节点和按别名重复计算的展开节点各不超过 100000，图边不超过 200000。输入文本、重复引用展开后的标量字符总量，以及包含注释和格式的序列化输出，分别限制为 2097152 个 UTF-16 代码单元（Kotlin `String.length`）；序列化在追加超限片段之前拒绝。编辑后生成的节点和等价比较遵守同样的图与文本预算，`WanxiangYamlBudgetTest` 覆盖共享别名、深链、循环和输出限额。这些限制适用于万象配置编辑路径，不代表 librime 通用 YAML 加载器采用相同预算。
- 恢复高级设置草稿时先校验已有指纹，再补载在保存实例状态时尚未完成的文件选择；已有编辑不能被重载覆盖。移除 `/=`、嵌套替换或映射合并覆盖须保留相邻字段的含义，复杂祖先补丁无法安全拆分时明确拒绝并保留整份草稿；后来的父字段编辑应移除已有子路径覆盖，不能依赖 YAML 插入顺序绕过 Rime 自身的路径排序。

页面继续使用 `SettingsUiActivity`、`EditorUi`、`MaterialSpinner` 与 `WrappingActionRow`，按范围隐藏不生效的选项，并将更新／保存状态与当前操作放在容易触及的位置。短窗口应能滚动到全部操作；用户步骤见[万象更新与高级设置](/manual/DIRECT_RIME_USER_GUIDE_zh-CN#万象更新与高级设置)。
高级设置的「配置文件」在 `MaterialSpinner` 本体显示所选文件的长按提示。文字子项负责显示文件名和无障碍说明，点按由下拉框处理。

Robolectric 页面及候选队列测试统一使用 `FcitxDaemonTestShadow`，每项用例安装独立 delegate，并在结束时清理；`@Resetter` 提供测试框架重置。不能给同一个 Kotlin singleton 注册多个 shadow 类型，否则复用沙箱后可能在页面销毁阶段发生类型转换异常。原页面导航、目标目录、保存回滚和候选顺序断言继续保留。

2026-12-08 的 API 35 模拟器回归验证了「配置文件」文字区和箭头区的点按、选择结果及长按全名提示。验证提交及上游目录复核见[万象更新修复记录](/maintainer/changes/2026-12-08-wanxiang-update-fixes)。

## 自定义方案更新

功能参考 `Carlson24/LyraIME@e5b2f0101cc35e6ce8b8f2a9667a93d1d5b6979e` 的 `CustomTasksFragment`、`TaskModels` 和 `DownloadManager`，在本项目中独立实现。保存任务、网络/本地来源、解压/复制、排除规则及批量执行均保留；输出改用当前 Rime 目录内的相对路径，通过系统文件选择器授权读取来源。当前支持 ZIP、TAR/GZ/BZ2/XZ，不依赖上游的设备 `tar` 进程，也不包含 TAR.ZST 支持。

- `RimeSchemeUpdates` 将目标和已选任务写入私有不可变快照，后台任务不读取后来编辑的列表。`RimeUpdateCoordinator` 保留原万象任务名称，并互斥两种更新入口的启动。
- `RimeSchemeUpdateWorker` 复用断点下载和设备 Hosts 配置，不复用万象 GitHub Token。已知大小显示当前文件百分比，未知大小保留不定进度；进入解压或下一阶段前等待最后一次进度持久化。更换目录时拒绝旧任务，排队时从任务快照读取目标。
- `RimeSchemePayload` 检查相对路径、重复项、TAR链接、文件数量、膨胀大小和剩余空间，排除项同样计入解压限制。任务可向多个相对子目录准备资源，后面的任务覆盖前面准备的同名资源；准备阶段不写工作目录。
- 整批准备成功后由 `DirectRimeBackend` 的维护入口再次核对目标，停止引擎后进入原有恢复事务。`WanxiangUpdateTransaction` 的通用资源标志默认为false，仍可恢复旧万象日志；自定义更新与万象更新的失败恢复都在引擎重启前完成。取消不能中断正在提交或恢复的事务。
- 默认排除补丁、短语、调频文件；用户可以编辑这些排除规则，但隐藏状态、`build/`、`sync/`、用户词典、`user.yaml`、`installation.yaml` 仍不能作为资源写入。未安装任何资源时不部署；重置任务仅清理配置并保留私有恢复副本，不清理已安装文件。
- 页面复用 MD3 色板、卡片、输入框和折行操作行。路径默认折叠，主要操作固定；小窗口改为可滚动布局。编辑草稿跨旋转和文件选择保留，非法规则和路径不能保存。

JVM与组件渲染不能代替设备上的文件提供方、真实网络续传及实际方案部署验收；现有 Windows 环境的符号链接用例仍受权限限制。

## 构建资源挂载

`RimeResourceImports` 从部署后的 `build` 配置识别资源类型和名称。清理失效挂载前会复查当前工作目录、部署代次及同名资源的所有声明。只有编译结果的方案也参与复查。读取失败时保留原挂载，待方案可完整读取后再判断。

用户在资源库确认移除挂载后，清单与旧补丁列表中的对应引用经 `RimeProfileUpdateInstaller` 一起提交，部署失败则恢复。`Action.DELETE` 只移除绑定，不删除清单中的资源或其文件；同一个文件仍可重新挂载。只有显式 `Action.DELETE_ASSET` 才永久删除资源：要求该文件没有挂载、没有源配置或编译结果中的引用、没有残留补丁引用。工作区原本已因残留补丁处于部分方案降级时，允许逐项解除失效挂载或删除未引用文件，直至失效补丁全部清完后恢复完整部署。其他挂载和导入文件都保留。

辅助码的导入、挂载、启停与解除只修改所属方案 `*.custom.yaml` 中 `build/<symbol>/source` 的标量补丁，值指向 `resource_imports/auxiliary/` 中的单一源文件，不再替换工作目录默认 `.yaml` 或创建新原始备份。新清单的辅助码绑定以 `sourcePatch = true` 标记补丁模式，禁用期间也保留该标记；旧清单缺少该字段时按物理覆盖迁移。一个资源只允许一个源文件；仅将已启用且带有补丁标记的挂载视为托管来源。对未声明托管的手写补丁，即使它与资源路径同值，也会拒绝接管或移除。列表、`source/+` 和映射同样受保护。取消启用或移除挂载会清除托管标量，让方案重新使用默认来源；新式补丁不阻止方案更新刷新默认辅助码文件。`editPatch` 保留其它补丁值，并通过原生部署输出核验实际生效值；覆盖共享辅助码文件时同时核对所有引用该文件的已启用目标。

旧版物理覆盖在后续辅助码操作中尝试一次性迁移。旧版本地备份模式要求旧备份存在，且工作目录现用文件与资源库导入副本长度及摘要一致，校验通过后把备份原文件恢复回默认路径并移除旧备份，否则拒绝并保留现场。共享源模式要求共享原件存在；本地覆盖若存在，其长度及摘要也必须匹配导入副本，校验通过后移除这份覆盖，否则拒绝。迁移后的绑定记录 `sourcePatch = true` 并写入 `source` 标量补丁，手动补丁冲突继续拒绝。覆盖一个被多个辅助码目标共享的资源文件时，同一事务迁移其全部已启用旧绑定并逐个核对方案结果。迁移、替换与部署位于同一事务，失败一起回滚；`protectedPaths` 只保护尚未迁移的旧物理覆盖，防止方案更新先改写它们。`RimeResourceImportsTest` 覆盖回滚、仅有编译结果、挂载和删除区别、手动补丁保护、两种旧版迁移、共享资源批量迁移及冲突拒绝。

`resource-imports-apply` 仅当变更计划没有删除文件、payload 唯一文件为 `resource_imports/manifest.json`、不存在待恢复的 `.wanxiang-update` 事务且当前部署核验通过时，由 `commitCatalogOnly` 原子更新清单，跳过停止引擎和重新部署。部署核验因过期编译结果或挂载不一致抛出 `IllegalArgumentException` 时返回 `false` 回退完整安装事务，其他异常继续传播；失败保留原清单和其他资源文件。通过万象附加包下载的资源在资源库保留「方案附加包」标记，移除挂载不改变该标记或文件。

批量导入一次最多 128 个文件，仅辅助码限制一个，替换现有资源时保持单选；文件名重复（忽略大小写）会在暂存前拒绝。整批请求写入单个 payload 与 manifest，并一次挂载、统一部署；请求上限为 64 KiB，旧单文件请求与 `input` 路径继续兼容。任一文件缺失、为空、超过 512 MiB 或存在未受管理的同名文件时整批失败，不留下部分挂载。[词库管理](/features/rime-enhancements#方案词库与资源)

## 语音与网络

更新器下载前通过 `UpdateDownloadStore` 核对明确的下载 ID／URI；只有文件内容与当前已安装 base APK 的 SHA-256 相同才可清理对应自有下载。安装回调不是成功依据，未知归属、内容变化、未安装或无摘要且发行身份不符的包不能删除或误复用。核对和摘要计算在 IO 线程，不能进入输入热路径。

AIDL 与 JS 复用会话和录音链路，密钥、主机授权、回调预算、stub/prelude 一致性都保持[JS 宿主协议](./js-voice-plugins)的约束。
远端剪贴板和语音缓冲可以有独立资源预算，但不能把它们的过载策略照搬到按键/提交事件上。语音预滚与实时流在同一边界交接：全部预滚包成功进入有界队列后才发布实时入口，失败须显式过载中止，不能静默丢包或使实时包超前；3000 ms 预滚窗口与 31 包预算保持不变。`queueMaxDepth` 只计算仍在队列中等待的包，不含正在调用 provider 的包；`oldestQueuedMaxAgeMs` 按真实待消费 PTS 队首推进。每个 feed 捕获本代独立统计，旧代收尾不能清空新代。回归入口为 `VoicePcmQueueBudgetTest`、`VoicePcmHandoverIntegrationTest` 与 `VoiceFinishIntegrationTest`；JVM 队列回归不替代真实麦克风、远端 Binder 和设备验收。

## 按症状定位

下表保留已有维护经验。路径发生变化时用真实符号、测试名和症状重新定位；不能因旧文件名未命中就判定问题不再需要守护。

| 症状 / 机制关键词 | 先看这里 |
|---|---|
| 首键丢字、启动中按键无反应、切应用后首键无效 | `core/InputKeyGate.kt`(门控与 Ticket)、`input/FcitxInputMethodService.kt` 的 `postFcitxKeyJob` / `postFcitxJob` 串行队列 |
| 翻页卡住、候选串页、长候选只加载一半 | 顶层函数 `readCandidatePage` 在 `core/CandidatePageReader.kt`、`DirectRimeBackend.getCandidates`、`input/candidates/expanded/ExpandedCandidateRefreshTest.kt` |
| 部署/同步/导入方案时乱码或吞键 | `DirectRimeBackend` 的 `maintain{}` 与 `redeploy`/`synchronize`/`reloadConfig`/`import-profile` |
| 同一段文字上屏两次 | `refreshPresentation`、native action 13、`Snapshot.reusePresentation` 与 commit 守卫。✗ 把带 commit 的快照重发一遍当「刷新」 |
| 候选序号角标、长候选滚动 | `input/candidates/CandidateIndexResolver`、`input/candidates/expanded/`;`CandidateIndexBadgeTest`/`CandidateOverflowTest`(androidTest) |
| 工具栏 / Kawaii Bar 尺寸、图标与按钮间距 | `input/bar/ToolbarMetrics.kt`、`input/bar/ui/idle/`;`ToolbarMetricsTest`/`KawaiiBarRowMetricsTest`。✗ 让 `BUTTON_FOOTPRINT_DP` 跟着百分比缩放 |
| 卡片圆角在 Android 10 崩溃(`path must be convex`) | `input/bar/ContinuousCornerGeometry.applyCardOutline`;真机墨迹测量见 `docs/maintainer/history/DIRECT_RIME_SCREEN_PERF_2026-10-17.md` |
| 键盘形态/分体/浮动、浮动手柄位置 | `input/keyboard/BaseKeyboard.kt`、`input/floating/`、`InputView`、`input/keyboard/SplitRowWidthsTest.kt`。✗ 在布局回调里同步重建视图树 |
| 布局编辑器保存丢配置、子模式/分体条目错乱 | `ui/main/settings/behavior/utils/LayoutJsonUtils.kt`、`ui/main/settings/behavior/data/LayoutDraftStore.kt`;`LayoutJsonUtilsTest`/`SplitLayoutSaveJsonTest` |
| 布局选择器(profile)行为 | `TextKeyboardLayoutProfileManagerActivity`/`TextKeyboardLayoutEditorActivity`;`KeyboardLayoutAdapterViewTest`(androidTest) |
| 符号/表情/颜文字面板组名或导入异常 | `input/picker/SymbolCatalog.kt`、`SymbolPanelUi.kt`、`PickerWindow.kt`、`PickerWindowPreset.kt`;`SymbolCatalogParseTest` |
| 空格划动 / 划动移光标开关不生效 | `input/keyboard/SpaceSwipeMode.kt`、`BaseKeyboard.kt`、`AppPrefs.spaceSwipeMoveCursor` |
| 空格长按（Rime 方案选单／Android 输入法选择器／语音） | `input/keyboard/CommonKeyActionListener.kt` 的 `SpaceLongPressAction` 分支；`SpaceKeyDefTest`、`SpaceLongPressBehaviorTest`。已保存的 `ShowPicker` 仍打开 Rime 方案选单。 |
| 退格在编码区/正文之间跳 | `input/BackspaceBoundaryGuard.kt`;`BackspaceBoundaryGuardTest` |
| 设置页入口消失、搜索搜不到、跳转错页 | `ui/main/settings/group/SettingsGroupSpecs.kt`、`ui/main/settings/search/SettingsSearchIndex.kt`、`SettingsSearchQuery.kt`;`SettingsSearchIndexCoverageTest`。✗ 只改偏好与承载页、漏登记索引 |
| 方案菜单/子模式下拉越界 | `ui/main/settings/behavior/manager/SubModeManager.kt`;`SubModeSpinnerSelectionTest` |
| 主题切换被打断、日/夜跟随异常 | `data/theme/ThemePrefs.kt`(`dayNightModePrefNames`)、`ThemeManager.kt`;`ThemeSerializationTest` |
| MD3 设置页布局/配色回归 | `tools/test-material-settings.sh`(诊断图落 `app/build/reports/androidTests/material-settings-diagnostics/`) |
| 内置布局/主题没更新、或覆盖了用户改动 | `data/BundledPresets.kt` 的 `assetSizes`（**上一版**字节数）与 `originalAssetDigests`（已核实旧版 SHA-256）、`app/src/main/assets/bundled/`。长度和摘要必须同时匹配，未知旧版及同长用户修改均保留 |
| 日志导出截断、子进程泄漏 | `ui/main/log/LogExportStore.kt`/`LogExportViewModel.kt`、`utils/Logcat.kt`;`LogExportStoreTest`/`LogcatLifecycleTest` |
| 语音结束时文本消失 | `input/voice/VoiceInputProviderManager.kt`(partial 提交);`VoicePcmQueueBudgetTest` |
| 语音插件设置页打不开、报 `ReferenceError: __n_xxx is not defined` | `input/voice/js/JsVoiceInputProvider.kt` 里的 `object JsVoiceStubNatives`(无网络求值用的原生桩)与 `JsVoicePrelude.kt` 的 `__native` 是否同时声明了该 API;`JsVoiceProviders.describe` |
| 语音插件导入失败 / 被拒绝 | `input/voice/js/JsVoiceImporter.kt`(体积、解析、`JsVoiceImportPolicy`)、`JsVoicePluginMeta`(id 形状、host 归一化、内置 id 保留);`JsVoiceImporterTest` |
| 语音插件导入后列表里没有 / 首选语音失效 | `JsVoiceProviders.install()`/`reload()` 的注册回收、`JsVoicePluginStore.list()` 的缺失文件清理、`AppPrefs.keyboard.preferredVoiceInput` 是否指向已删插件;`VoiceInputProviderManager.isProviderId` |
| 语音插件连不上、鉴权 401、域名被拒 | `JsVoiceHelpers.isAllowedUrl`(声明域白名单)、`JsVoiceHeaders`(认证头与前缀规则、保留头)、`JsVoiceSettingsStore`(密钥读写);`JsVoiceHeadersTest`/`JsVoiceHelpersTest` |
| 语音插件识别结果丢失、收尾卡住 | `JsVoiceInputProvider` 的 START/AUDIO/MESSAGE/STOP 超时与 `FINISH_WATCHDOG_MS`、`VoiceInputProviderManager` 的收尾看门狗分支 |
| 备份/恢复后用户词库异常 | `data/RimeProfileBackup`/`UserDataRestoreTransaction`、`FcitxDaemon.beginUserDataBackup` |
| 冷路径 IO、候选/按键耗时测量 | `tools/input-perf/`(含 `test-leveldb-open.py`、`probe-cold-io.sh`)、`tools/candidate-perf/`、`tools/screen-perf/` |
| 合并/交付/归档标签与历史决策 | `docs/maintainer/history/DIRECT_RIME_RELEASE_READY_2026-10-21.md`、`DIRECT_RIME_MAINTAINER_GUIDE_zh-CN.md` |
| 旧 Fcitx 实现与历史故障经验 | `docs/legacy/fcitx/notes/HANDOVER-rime-only.md`(顶部已标「历史维护记录」,**只作史料,不作现行依据**) |
