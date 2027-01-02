# 中州鹅直连版维护手册

本页描述默认分支 `Zhongzhou-Goose` 的现行维护方式；本轮范围与固定提交见[2026-11-05 代码与文档核对](changes/2026-11-05.md)，此前的完整基线见[2026-10-30 对照](changes/2026-10-30.md)。功能操作见[用户手册](../manual/DIRECT_RIME_USER_GUIDE_zh-CN.md)。
历史实验、阶段结论和当时的测试数量在[直连版历史](history/index.md)中保留，含 Fcitx 层的旧版资料在[靓企鹅中州韵档案](../legacy/index.md)中保留。

## 仓库与模块

| 位置 | 职责 |
| --- | --- |
| `app/` | 完整主应用、输入法前端、设置、布局、主题、语音与数据功能 |
| `direct-rime/src/main/cpp/` | 主应用使用的 JNI 桥与 `libdirect-rime.so` |
| `app/src/main/java/org/fcitx/fcitx5/android/core/` | 主应用的 DirectRimeBackend、owner 线程、生命周期和事件队列 |
| `direct-rime/src/engine/java/` | 主应用和诊断模块共用的 Native 接口、Snapshot 与方案 ZIP 工具 |
| `direct-rime/src/main/java/` | 独立诊断应用的 RimeRuntime、服务与实验页面 |
| `lib/common/` | IPC、剪贴板及语音 AIDL 公共接口 |
| `native/rime-sdk.lock.json`、`native/rime-sdk/` | 固定的 Android 依赖归档与本轮生成的 EVO SDK、来源清单 |
| `native/rime-prelude` | Rime 共享预设子模块 |
| `native/rime-data/default.yaml` | 空方案列表的共享默认配置，不删除 `schema_list: []` |
| `build-logic/`、`tools/`、`.github/workflows/` | 构建版本权威、验证脚本与 CI |

当前只有 `native/rime-prelude` 一个子模块。Gradle 校验固定的 Android 依赖归档，再按同一份源码快照构建 EVO 核心、Lua 和 Octagram。旧 `lib/fcitx5`、`plugin/rime`、`app/src/main/cpp` 已移除；本地遗留的未跟踪目录不属于构建输入。
代码分支不放 `docs/`；站点、协议和报告统一在 `docs` 分支。

### 直连后端的职责划分

下表的 Kotlin 路径相对 `app/src/main/java/org/fcitx/fcitx5/android/`。后续职责的分批拆分见[2026-11-14 分批核对](changes/2026-11-14-direct-rime-responsibility-splits.md)；发布状态拆分的固定源码与验证记录见[2026-11-14 发布状态核对](changes/2026-11-14-direct-rime-publication-state.md)，此前展示与文件事务提取的当次事实保留在[2026-11-13 后端重构核对](changes/2026-11-13-direct-rime-backend-seams.md)。

| 组件 | 职责与调用边界 |
| --- | --- |
| `core/DirectRimeBackend` | 持有单一 native owner、输入绑定与 generation、唯一 started、本次 Snapshot、启动错误及 keyGate／events；保留启动／停止与薄维护入口，提供原 enter／leave 屏障、实际状态事件、方案刷新及绑定读写回调，执行 native 命令并交付输入批次 |
| `core/DirectRimeMaintenanceCoordinator<B>` | 唯一持有维护 Mutex，编排 owner 维护操作、激活结果及绑定恢复；`runStaged` 将导入暂存和提交前失败清理交给 IO，提交前复查与提交仍在同一 owner critical section；private Binding 保持在 Backend，不增加 owner／scope／线程或实时状态副本 |
| `core/DirectRimeInteractionTargets` | 仅保存 Owner 引用，动态判定动作上下文、owner 内 revision 与候选分页版本，同步编排显式光标校验及既有位置映射；Snapshot、代次与展示状态仍从 Backend 读取，raw input／act 9／光标恢复事件仍由 Backend 回调执行 |
| `core/DirectRimeEngineOperations` | 在原 owner 上同步协调引擎配置、槽切换、维护停止／重启及激活结果；持有 activeSelection、newActivation、维护 pending selection 和 Handler／watchdog，惰性取得实际 Repository／shared，透过 Owner 访问后端唯一 started／快照／启动错误 |
| `core/DirectRimePublicationState` | 持有四类前端展示缓存、已发布 generation、候选版本及候选事件缓存；在 owner 上登记候选目标、构造有序输入发布批次、清空绑定展示及更新提示过期面板；不可用面板保留既有启动回调的同步更新方式 |
| `core/DirectRimeStatusHintScheduler` | 在原 engineScope／owner 上协调提示文本、提示 generation、Job 与 `StatusHintLifetime`；保留首次呈现及兜底寿命、替换／清理顺序，过期只调用后端提供的纯面板回调 |
| `core/DirectRimeStatusMenu` | 组装状态菜单并解码动作 ID；命令交回后端在 owner 上执行 |
| `core/DirectRimePresentation` | 将本次 Snapshot 转为 preedit、panel、带版本的音节标签及候选展示值；不调用 native、不发布事件 |
| `core/DirectRimeManagementCommands` | 解码 Profile、方案导入和方案列表管理请求的字段；保留只读命令头部及分支字段的原读取时点，交回既有维护入口执行 |
| `core/DirectRimeProfileOperations` | 在后端既有维护 owner 上同步协调工作目录管理、mutation lease、错误登记及导入注册／切换／失败恢复；调用实际 Config／Repository，停止和重启回调由后端提供 |
| `core/DirectRimeMaintenanceFiles` | 在 owner 上、停机前核对高级设置／自定义更新／万象更新任务，生成包含目标、payload 和策略的安装计划 |
| `core/DirectRimeAssetPrewarmer` | 键盘显示后在后台单线程 IO 上预读生效方案的主词典与语法模型缺失页；目标在 owner 上经 `Native.prewarmAssets` 取得，真实输入、隐藏、维护或状态变化即取消，不占用 owner 或服务队列 |
| `data/RimeProfileUpdateInstaller` | 共用停机、资源安装及失败恢复流程；停止和重启回调由后端提供，保留外部引擎启动守卫与 watchdog |
| `data/RimeProfileImportTransaction` | 负责方案 ZIP 的路径检查、暂存解压、目录安装与登记前失败清理；登记、切换和失败恢复由 `DirectRimeProfileOperations` 协调，重启沿用后端回调 |

发布状态、展示转换与菜单命令解码不取得输入会话所有权。`DirectRimePublicationState` 接收后端已校验的本次结果与展示上下文，不调用 Native、不创建线程、不直接写事件队列；完整输入批次和候选版本转换在现有单一 owner 上执行，后端调用 `events.offer`。四类展示缓存通过同一个不可变 `FrontendPublicationFrame` 的 volatile 引用发布；启动时同步 `onStarting` 可以在调用线程经 `frameLock` 复制替换其中的不可用面板，不推进候选版本。资源更新与方案导入的取消边界分别见[正确性契约](implementation/correctness-contracts.md#资源维护与方案导入)。

`FcitxConnection.runImmediately` 在调用线程读取 `FcitxImmediateState`，保留连接和生命周期取消检查；需要挂起、维护或输入副作用的操作仍通过原 `FcitxAPI` 路径进入 owner。一次即时读取捕获同一展示帧，组合多个展示字段时应放在同一个回调内；输入代次、候选上下文和门控仍读取实时状态。`InputView` 开始处理事件时据此读取 panel、输入法条目和状态菜单；这不构成额外布局、绘制或渲染优化。详见[后端展示与菜单](implementation/correctness-contracts.md#后端展示与菜单)。

引擎运行协调器复用原 Store 的授权、绑定保护和启动守卫，没有运行标志、Snapshot、native session 或 scope 副本。Backend 保留 startupStage 的 assets／config／native 顺序和输入实时状态；维护流程及恢复时点由 `DirectRimeMaintenanceCoordinator` 控制，enter／leave 的实际旗标、同步代次和 keyGate 仍由 Backend 回调执行。既有停止／重启薄委托 `DirectRimeEngineOperations`；槽切换规则见[引擎运行协调](implementation/correctness-contracts.md#引擎运行协调)，Mutex、取消及绑定恢复见[维护与绑定恢复协调](implementation/correctness-contracts.md#维护与绑定恢复协调)。

交互目标组件复用 Backend 的动态 Owner 投影，保留候选显示版本、native revision、音节 tabsRevision 和 inputSession 的不同检查；原短路及重复代次读取不合并成一次捕获。索引、全局分页、交互 admission、诊断／统计、实际 Native 调用及最后的新快照门仍在 Backend；目标判定和同步光标分支见[交互目标校验与光标操作](implementation/correctness-contracts.md#交互目标校验与光标操作)。

## 构建与安装

工具版本由 `build-logic/convention/src/main/kotlin/Versions.kt` 及构建配置决定。当前使用 Java 17、SDK 37、NDK `28.0.13004108`、CMake `3.31.6`，最低 Android 11 / API 30。

```sh
git status --short --branch
git submodule status
git submodule update --init --depth 1 native/rime-prelude
./gradlew -PbuildABI=arm64-v8a :app:assembleFxDebug
python3 tools/verify-direct-rime-apk.py app/build/outputs/apk/fx/debug/*.apk
python3 tools/audit-direct-rime-link.py app/build/outputs/apk/fx/debug/*.apk
```

`buildABI` 只支持 `arm64-v8a`、`x86_64`。非空 `BUILD_ABI` 环境变量优先于 `-PbuildABI` 属性；两者均未设置时才构建两种支持 ABI。
本机日常脚本默认选择 ARM64，设备回归使用 x86_64。签名 Release 矩阵与资产命名见[按改动选择验证门禁](#按改动选择验证门禁)。

| 包 | 包名 | 用途 |
| --- | --- | --- |
| Release 主应用 | `io.github.sandyyur.zhongzhougoose` | 日常使用，需要有效签名 |
| Debug 主应用 | `io.github.sandyyur.zhongzhougoose.debug` | 完整功能调试，数据与 Release 独立 |
| 独立诊断 APK | `io.github.sandyyur.zhongzhougoose.lab` | 最小引擎诊断，不是日用输入法 |

普通构建固定为直连，不需要选择后端。旧参数 `-PdirectRimeFrontend=true` 只作兼容，显式 `false` 会报错；`-PdirectRimePrototype=true` 才额外包含诊断模块。
`-PinputDiagnostics=true` 开启细粒度输入统计，日常构建避免承担这些统计开销。

版本号使用本仓库的历史基准标签 `0.1.3` 及提交距离；原始带注释标签已原样保留到本仓库。日常 CI 不再拉取 Fcitx 上游标签，后续基准版本由本项目自行维护。更新引擎 SDK 不会改变版本号生成规则。

Debug 产物在 `app/build/outputs/apk/fx/debug/`，Release 在 `fx/release/`。核对 `output-metadata.json`、文件时间及来源提交，不要从目录中随意挑旧 APK。
安装 Debug 后也需要自行导入方案并部署。签名或包名变化前先备份；同包名同签名才可能覆盖升级。

在 Windows 上构建内置 EVO 时，先按[引擎 SDK 与共享预设](LOCAL_BUILD_ENVIRONMENT_zh-CN.md#引擎-sdk-与共享预设)准备 Linux 生成的同轮 SDK，在当前进程设置 `ORG_GRADLE_PROJECT_releaseEvoSdkDir` 和 `ORG_GRADLE_PROJECT_evoSourceLock`。随后按需运行工作区脚本。

```powershell
pwsh -File D:\GitHub\fx2-rime\build-debug.ps1
pwsh -File D:\GitHub\fx2-rime\build-debug.ps1 -Test
pwsh -File D:\GitHub\fx2-rime\build-debug.ps1 -Install
pwsh -File D:\GitHub\fx2-rime\build-release.ps1
```

环境异常先看[Windows 本机构建](LOCAL_BUILD_ENVIRONMENT_zh-CN.md)。Release 签名、安装到用户设备与对外发布各有独立授权和验证要求。

### GitHub Codespaces 云端开发

代码分支的 `.devcontainer/` 提供 Linux x86_64 云端环境：JDK 17、Android SDK 37（`platforms;android-37.0`）、Build Tools 36.1.0、NDK `28.0.13004108`、CMake `3.31.6` 与固定的 Command-line Tools 15859902；`toolchain-check.py` 按 `Versions.kt` 核对实际安装结果。Gradle 缓存放在独立卷，建议规格为 4 核、8 GB 内存、32 GB 存储。创建后 `post-create.sh` 写入缺失的 `local.properties`（保留已有文件），再调用 `prepare_personal_build.sh` 初始化 `native/rime-prelude` 并默认构建 ARM64 的 EVO SDK。需要后续构建复用同一份源码时，可将生成的 `evo-release.lock.json` 另存到生成目录外，并用 `-PevoSourceLock` 指定。

```sh
bash .devcontainer/verify-build.sh   # ARM64 Debug + APK 白名单与链接审计
bash .devcontainer/test.sh           # 全量 JVM 与严格 JUnit 校验
```

两条命令也在 VS Code「Run Task」中提供，两者都固定 `BUILD_ABI=arm64-v8a`。容器内只能构建与跑 JVM，没有模拟器或真机，设备验收仍需另行安排。

## 输入事件链路

首次阅读先看[Rime 直连架构与职责](implementation/direct-rime-architecture.md)，包含完整事件图、状态归属和维护事务；具体修改边界继续由[正确性契约](implementation/correctness-contracts.md)约束。

```text
软键盘 / 物理按键
  → FcitxInputMethodService 串行队列（入队前获取 ticket，队列消费者运行在 rime-main）
  → DirectRimeBackend 与会话代次校验
  → rime-main 单一 owner 线程 → JNI → librime session
  → commit / preedit / 候选 / 方案 / 状态的一次快照
  → InputEventQueue 的有序批次 → InputConnection 与界面
```

`FcitxInputMethodService` 等保留的类名、兼容键名和布局字段不代表旧原生后端仍在运行。
自 [PR #50](https://github.com/SandyYuR/Zhongzhou-Goose/pull/50) 起，服务队列的消费者 `startFcitxJobQueue` 与按键、候选点选、音节标签任务（均经 `postFcitxKeyJob`）都使用后端提供的 `interactiveDispatcher`（即 `rime-main` owner），等待 Ready 的任务也经 owner 队列恢复；绑定等普通操作仍在连接的生命周期作用域执行。队列仍是同一条 FIFO，ticket 与代次校验不变。

| 必须保持 | 源码 / 验证入口 |
| --- | --- |
| 入队前取得按键 ticket，只有一条服务按键队列 | `InputKeyGate`、`postFcitxJob`、`InputKeyGateTest` |
| commit、delete、key down/up 有序且无损 | `InputEventQueue` 保留副作用批次；纯展示状态只在相邻无副作用批次间合并 |
| 结果消费前校验 session/generation | `prepareInputSession`、`requireInputSession` 与 binding |
| 组合改变时取消候选分页，批间允许其他工作运行 | 顶层函数 `readCandidatePage`、`CandidatePageReaderTest` |
| 部署、同步和重载期间不处理按键，结束后恢复 | `maintain`、`DirectRimeMaintenanceCoordinator`（唯一维护 Mutex）、`keyGate` |
| 刷新和状态提示不能重放 commit 或移动编码光标 | `refreshPresentation` 使用 native action 13；action 9 只用于真实原始编码光标移动 |
| DOWN 有兜底 UP，线程优先级在 finally 恢复 | 键盘生命周期、`InteractiveThreadPriority` |

当前事件载体是 `InputEventQueue` 的批次队列；其 `Channel.CONFLATED` 仅发出唤醒信号，不承载输入正文。容量等待发生在进入 owner 前，独立消费者仍可请求候选。早期 `Channel(UNLIMITED)` 的描述属于历史实现，不应据此恢复旧结构。

普通文本框只有在引擎已启动、方案列表为空，且绑定仅因 `NoSession`（门控状态 2）无法建立 Rime 会话时，才允许字面按键直达编辑器；这不提供组字、候选或方案标点转换。有方案但会话不可用，或处于维护、过期绑定、部署失败等拒绝状态时，不开放直通。密码、显式禁用组词的输入框及首次解锁前的输入另按既有直接输入策略处理，所有路径仍经过相同的 ticket、代次和有序事件队列。`InputBindingStartupTest` 覆盖空方案英文字面输入、无方案密码输入、DOWN/UP 顺序、重复 focus 与过期会话拒绝。

绑定时直接使用 `Native.beginInput` 返回的 Rime 初始快照，不再把上一编辑器的方案和 ASCII 状态回放给引擎。普通可学习编辑器默认经「使用单一 Rime 会话」跨应用复用有效 live session，关闭后退回同应用复用；复用前清空 composition，但 librime commit history 和组件私有状态会随 live session 保留，公开 API 无法只清除这部分状态。部署、同步、维护或停止后创建的新会话才由 librime 应用 `reset`、已保存开关及 `fix_schema_list_order`。进入密码、PIN 或禁止个性化学习的输入框后，回到文本框也会创建新会话，避免敏感输入带回普通会话的 Lua 内部状态。状态菜单的 action 6/8 共用按 `switcher/save_options` 保存的入口；独立 Shift 由 Rime `ascii_composer` 处理，不能把按键中的临时西文强制记为长期偏好。

长会话下不能依赖会话销毁触发 librime auto-save。前端 action 6/8 写入后立即冲刷 `user.yaml`；librime 内部 Switcher 绕过前端入口时，owner 在 key/action 返回后比较内存值和已落盘缓存，只冲刷实际变化的 `save_options`。写入失败保留待写项并在后续输入或绑定时重试；序列化只走公开 Rime Config API，成功重写会规范化 YAML，不承诺保留注释或原键序。

Direct Boot 启动时，应用设置使用 `directBootAwareContext`，引擎只在 DE 内部文件目录建立独立空 profile，不访问受凭据保护的外部方案目录。锁屏阶段不扫描外部布局、弹出预设、字体、图标、工具栏或符号目录，也不解析自定义文件图标，密码键盘使用内置 QWERTY 或数字盘。锁屏阶段仅保留内置 JS 插件清单，不扫描导入目录，`JsApps` 入口与配置页以及非 JS 宏应用动作（`addon_list`、`edit_buttons`、`split_keyboard_calibration`、`web_editor_bridge`）均在解锁前拦截并提示，不启动未声明 `directBootAware` 的设置页或桥接服务。首次解锁后的正常进程重新加载用户配置，旧 CE 资产清理也只在解锁后执行。

解锁接收器通过退出进程切回正常 CE 初始化，不把 DE 默认设置反写到 CE。`ConfigProviders` 只在配置写入关闭或原子替换后读取完成文件，避免加载半成品。`DirectBootStartupTest` 覆盖初始化、存储边界、内置资源回退、无方案密码输入与锁屏动作拦截，不能写成真机冷重启已验收。

历史问题与修正过程见[响应性记录](history/DIRECT_RIME_RESPONSIVENESS_2026-10-18.md)、[候选点选](history/DIRECT_RIME_CANDIDATE_TAP_2026-10-18.md)和[后续输入回归](audit/direct-rime-2026-10-25/index.md)。

## librime 从哪里来

在线源码构建从 amzxyz 的三个 `main` 分支取得 librime-evo、EVO Lua（LuaJIT）和 EVO Octagram 的最新提交。`native/rime-sdk.lock.json` 固定 `SandyYuR/librime` 的 `zhongzhou` 分支发布的 Android 依赖归档。Linux 上 `prepareRimeSdk` 准备选定 ABI 并执行链接验证。生成的 SDK 位于 `native/rime-sdk/`，源码清单和 SDK 清单随 APK 打包。

```sh
git submodule update --init --depth 1 native/rime-prelude
./gradlew -PbuildABI=arm64-v8a prepareRimeSdk
cat native/rime-sdk/evo-release.lock.json
cat native/rime-sdk/sdk-manifest.json
```

Windows 先初始化 `native/rime-prelude`。使用发行引擎时，把 Linux 生成的 SDK 完整复制到独立目录，同时传入 `-PreleaseEvoSdkDir=<目录>` 和 `-PevoSourceLock=<目录>/evo-release.lock.json`。准备好目标 ABI 后，`--offline` 可复用通过校验的 SDK。应用只构建 `arm64-v8a` 和 `x86_64`。[来源清单与复建](engine-update.md#内置-evo-与发布来源)

### 更新 librime

完整步骤、组件来源、摘要计算、变基与补丁重放、SDK 发布、输入法更新和回退见[引擎、插件与依赖更新](engine-update.md)。

本机可从普通 librime 工作树快照生成带开发标记的单 ABI SDK，在 Debug 中单独用 `-PlocalRimeSdkDir=<目录>` 验证。正式构建按本轮 EVO 源码清单与 Android 依赖锁校验。[Windows 本地开发](local-engine-development.md)

1. 查看 Actions 摘要或 APK 内的 `assets/bundled/evo-release.lock.json`，核对本轮三个源码提交。复建时用 `-PevoSourceLock` 传入保存的清单。
2. 需要更新 LevelDB 等复用的依赖时，另行构建、验证 Android 依赖归档，并更新 `native/rime-sdk.lock.json` 的来源和摘要。
3. 核对两种 64 位 ABI 构建、产物清单、APK 白名单与链接，同时运行引擎及前端设备回归。回退时恢复与目标版本匹配的源码锁、依赖锁和构建配方。

Android 依赖归档的构建、依赖锁和发布说明见 [librime Android SDK 维护文档](https://github.com/SandyYuR/librime/blob/zhongzhou/downstream/android/README.zh-CN.md)。10 月的四仓库迁移报告属于历史记录，保留当时的 SHA、测试与流程，不能作为当前升级步骤。

### 依赖与插件版本

内置 EVO 使用 EVO Lua（LuaJIT）和 EVO Octagram。外置引擎使用提供者随引擎打包的插件。以下 Lua 5.4、插件和交付记录对应中州韵定制依赖归档。

在 `SandyYuR/librime` 中，`downstream/android/sources.lock.json` 固定每个组件的源码 URL、版本或提交、源码包 SHA-256 和本地补丁摘要。重新运行 CI 或同步 librime 上游都不会自动更新这些组件。升级时同时修改来源、版本、下载 URL 和摘要，重放兼容补丁，必要时更新构建配方；更新应用复用的依赖时，发布新 SDK 后再更新输入法版本锁。

2026-11-05 这一轮更新涉及以下组件，具体提交以源码仓库的依赖锁为准：

| 组件 | 更新目标 |
| --- | --- |
| Lua 运行时 | 官方 5.4.9 源码包，保持 Lua 5.4 系列 |
| librime-lua | `6da5d6ce`，包含关闭 Lua VM 时的 GC 修正 |
| octagram | `57d18b9f` |
| LevelDB | `bb74ef73` |
| OpenCC | 正式版 1.4.2，Android 库与主机生成工具同源 |
| Boost | 正式版 1.92.0 |

predict 的固定提交为当次核对时的最新提交；spdlog 1.17.0、yaml-cpp 0.9.0、Marisa 0.3.1 在当次核对时均为最新正式版。万象方案自己的 `.lua` 脚本随方案管理，不会随 Lua 运行时或 librime-lua 升级而自动改变。

Lua 官方源码包的最小 CMake 配方与 Android 文件定位兼容修正保存在 `lua.patch`。Boost 头文件缓存按源码包摘要刷新，复用构建目录也不会沿用旧版本。`tools/input-perf/test-leveldb-open.py` 从已准备 SDK 的来源清单读取实际 LevelDB 版本，检查持久化、日志复用、显式同步与恢复；不再固定测试另一个旧版 LevelDB。

依赖的配置、编译和安装都限制 Git 向父目录查找，避免 OpenCC 在嵌套构建目录中误用 librime 的标签或提交号作为自身版本。Android 库与主机生成工具都要求 OpenCC 版本与依赖锁完全一致。

内置 EVO 的 Android 设备测试 `PluginSdkSmokeTest` 联合检查 Lua 翻译器、Memory 用户词库接口、Rewrite 转换及敏感输入保护，并在仍有 Lua 翻译迭代器时关闭引擎、重启后读取持久化词条。Android 依赖归档 CI 的主机原生回归仍使用 Ubuntu 系统依赖；两种 64 位 ABI 编译通过与 Android 运行验证需要分别核对。

## 语音宿主与原生打包

AIDL 外部提供方与 JS 插件共用会话、录音、静音判定和回填。JS 提供方使用 `js:` ID 前缀，QuickJS 依赖由版本目录固定。

当前 APK 原生白名单是 **`libdirect-rime.so`、`libc++_shared.so`、`libquickjs.so`**，权威为 `tools/verify-direct-rime-apk.py` 的 `allowed`。
任何新增 `.so` 都必须同时更新并审阅白名单，不能因为 Debug 能构建就认为发布门禁会通过。

`jniLibs.useLegacyPackaging = true` 是已有的打包策略：三类 `.so` 在 APK 中以 ZIP_DEFLATED 压缩，Android 安装时解压后加载。它减少下载包大小，安装目录仍有解压出的库，加载内存不会按 ZIP 压缩比例减少。APK 门禁同时检查压缩格式、ELF 加载段对齐和依赖白名单；压缩不能代替 16 KiB 对齐验证。比较包体需先 clean、使用相同 ABI、固定 SDK 和 Release 裁剪配置，不把已有压缩收益当作本次清理收益。

APK 已精确排除 Commons Codec 的 `org/apache/commons/codec/language/bm/**` 和 `dmrules.txt` 姓名匹配规则，压缩依赖及实际解包能力仍保留。过时 `assets/README.md` 不再进入 APK 和 `descriptor.json`。旧输入法选择弹窗、Table 文件选择页、弃用分隔线及 Fcitx `punctuation`/`chttrans` UI 和回调已移除；`tools/verify-direct-rime-apk.py` 检查退休前端类及闲置资源不能回到产物中，静态链接审计仍由 `tools/audit-direct-rime-link.py` 检查实际库和 linkmap。

以下 Fcitx 名称仍有生产用途，不能据名字继续删除：`FcitxInputMethodService`、`FcitxAPI`、`FcitxEvent` 和队列/连接接口承载直连前端。Kotlin/Java 命名空间、AIDL 描述符、备份归档字段与 `fcitx://` 路由不是 Android 安装包名；这些兼容标识仍保留。`direct-rime/src/engine/java` 的 `Native`/`Snapshot` 及 `direct-rime/src/main/cpp` 同时供主应用使用，独立 `.lab` 诊断入口也保留。Rime 通用预设、OpenCC、内置布局/主题/符号及语音/AI 脚本均继续由生产入口加载。

语音宿主的密钥、逐插件主机授权、prelude/stub 双侧接口和收尾预算见[JS 宿主协议](implementation/js-voice-plugins.md)。
目标测试加载真实 bundled 脚本；JVM 使用 `quickjs-kt-jvm` 替换 Android native 依赖。

## 按改动选择验证门禁

PR CI 在选中构建或设备检查后解析一次 EVO 来源。ARM64 SDK 可供 JVM、Debug APK 和原生契约复用，x86_64 SDK 可供引擎、前端、设置页及导航测试复用。Commit CI 每轮准备两种 64 位 ABI 的 SDK，签名构建、JVM 和按路径选中的设备任务下载同轮相应 ABI 的产物，由 Gradle 复核来源与文件摘要。专项性能对照使用仓库中的 `native/evo-release.lock.json` 固定基准。[EVO 来源与复建](engine-update.md#内置-evo-与发布来源)

| 改动 | 最低检查 |
| --- | --- |
| 文档和站点 | 人工核对、`git diff --check`、站点构建、链接与历史完整性检查；布局调整检查桌面及窄屏 |
| 纯 Kotlin | 相关 JVM 测试，必要时 Debug 出包 |
| 即时读取与展示帧 | `ImmediateConnectionTest`、`InputEngineApiTest`、`DirectRimePublicationStateTest`、`DirectRimePublicationContractTest`；同时保留输入队列、门控与设备输入回归 |
| 方案 ZIP 暂存与提交 | `DirectRimeMaintenanceCoordinatorTest`、`DirectRimeProfileOperationsTest`、`DirectRimeManagementCommandContractTest`、`FcitxDaemonControlPlaneLeaseTest`、`RimeProfileImportTransactionTest`、`ProfileArchiveTest`；设备另查导入后的选择、输入与恢复 |
| 配置完成事件与候选窗重建 | `DirectoryObserverRegistryTest`、`CandidatesViewRecreatePolicyTest`；设备另查配置／主题／布局变化及设置预览往返 |
| UI、IME、协程和输入链路 | 目标测试 + Debug；行为改动补设备回归。空方案直通重点运行 `InputBindingStartupTest`、`InputKeyGateTest` 和维护协调测试；空格长按运行 `SpaceLongPressBehaviorTest`，另在设备核对空方案字面输入、导入部署后的恢复与长按实际切换 |
| 粘滞修饰键与布局键型 | `StickyModifier*`（含 `StickyModifierPressLifecycleTest`）、`CustomGestureView*`、`MacroKeyReleaseTest`、`WaterRippleOcclusionTest` 与布局编辑器相关 JVM + Debug/lint；按[消费和释放约束](implementation/correctness-contracts.md#粘滞修饰键)分别补抬手点亮、取消、单键长按、方向动作、弹窗、点亮配色和目标应用快捷键设备验证 |
| 剪贴板建议、历史与编辑 | [剪贴板定向回归](#剪贴板建议与历史回归) + Debug；涉及实际 IME 建议显示、复制、删除与编辑交互时补设备回归 |
| JS 语音 | `--tests 'org.fcitx.fcitx5.android.input.voice.*'` + Debug；API 改动补真实脚本契约测试 |
| 笔画筛选、数据与随包许可 | 校验固定数据生成结果和 `tools/stroke-data` 的 Python 检查。原生筛选回归覆盖 `stroke-filter-contract`，实际候选触摸由 `StrokeFilterBarTouchTest` 验证。[验证入口](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ab47f1854bfcebd47697cdb58a14c56e2f9d37d6/tools/stroke-data/VALIDATION.md) |
| JNI、native 或 librime | native 出包 + APK 白名单和链接审计 |
| Gradle、AGP、Kotlin、KSP 与构建约定 | 全量 `./gradlew --no-daemon -p build-logic :convention:test`，再用 `python3 tools/check-junit-results.py build-logic/convention/build/test-results/test/` 核对；应用 JVM、Debug、两种 64 位 Release、签名、APK 白名单与链接审计；按授权补设备及远端 CI |
| 键盘形态、主题、工具栏尺寸 | 真机或模拟器截图与实际输入，不能仅凭 JVM 单测 |
| Release / 签名 | 本地签名脚本 + `apksigner verify --print-certs` |

```sh
./gradlew :app:testFxDebugUnitTest --tests '完整测试类名'
tools/test-direct-rime-frontend.sh
tools/test-material-settings.sh
```

上面的 `connected*AndroidTest` 入口面向可重置的隔离测试设备；Gradle 管理测试包与被测包的安装、卸载生命周期，不能在长期保留数据的手机或本机 `rime` 上直接运行，并假定测试结束后应用数据和系统授权仍在。本机验证先核对当前包名、签名、引擎与绑定目录，保存本轮会改变的设置；获准后使用同签名 `adb install -r` 更新产品与测试 APK，再通过指定设备的 `am instrument -w -r` 运行明确的测试类。文件备份不包含 Android 系统授权或 Keystore，内容摘要相同也不证明应用仍能访问文件；恢复外部目录须核对应用 UID 的实际读写和属主，不能用 shell 解包后的字节一致代替。

`DirectRimeFrontendTest` 要求稳定内置引擎，不能把外置引擎上的前置拒绝记成产品功能失败。`ReviewNativeConfigDeviceTest` 在无 daemon 的独立进程中使用自己的 smoke 目录；`ReviewSessionFixesDeviceTest` 必须显式传 `-e expectedEngineKind BUILTIN` 或 `PLUGIN`，并先确认当前已授权引擎与参数一致。会话夹具临时注册独立方案，保持唯一 owner；结束时先等待 native 停止，再逐字归还当次捕获的目录及引擎记录、核对原方案文件并删除自有目录。保留用户随后部署或修改的新数据，不以更早快照覆盖。每组核对实际逐例结果、零失败／错误／跳过，以及设置和记录归还；失败前置、连接中断、重复运行和恢复夹具分别记录，不累计为功能通过。具体覆盖与限制见[2026-11-28 对照记录](changes/2026-11-28-review-hardening)。

代码 PR（含以其他开发分支为目标的堆叠 PR）通过 **PR CI** 自动验证。`Select checks and test tools` 列出本次选择。同一 PR 再次推送会取消旧运行。开 PR 前需要检查分支时，在 Actions 手动运行 **PR CI** 即可执行工具、JVM 与 ARM64 Debug 门禁。[工作流及验证记录](changes/2026-12-10-ci-workflows)

| 改动 | 自动运行的 Android 检查 |
| --- | --- |
| 仅根目录 Markdown、`.gitignore` 或 `docs/` | PR CI 只判断范围。目标为 `docs` 的 PR 由文档工作流按路径检查 |
| 仅手动性能工作流、问题模板或选择器测试 | 运行仓库和性能工具单测，新增的未知工作流按完整检查处理 |
| 仅 `.devcontainer/`、`.vscode/tasks.json` 或 Codespaces 工作流 | 工具单测和容器入口脚本回归。完整镜像验证取决于 Codespaces 工作流的启用状态 |
| 输入性能 Python 工具、采样脚本 | 工具单测在轻量任务中执行。节拍 Kotlin 探针改动另走 Debug 和 AndroidTest 编译 |
| 应用 JVM 测试或其夹具 | 完整 JVM 门禁 |
| 应用生产代码、资源、共用前端模块 | JVM、ARM64 Debug 与审计、API 35 前端设备回归，含设置页和明暗模式截图 |
| 主界面、设置导航与动效、主题、应用资源或清单 | 额外运行 API 34、35、36 与 37.0 系统返回手势测试 |
| 单独修改设置页或导航测试脚本 | 分别运行 API 35、37.0 设置页测试或四版导航测试 |
| 独立诊断模块的 JVM / AndroidTest | 分别进入原生与诊断 JVM 任务 / 引擎设备冒烟 |
| JNI、共享快照或夹具、SDK 锁、构建配置、未知路径 | JVM、ARM64 Debug、原生契约、引擎与前端设备回归。导航按相关路径单独选择 |

多类改动取并集。PR 选择器比较测试合并提交与目标父提交，默认分支推送比较推送前后的完整差异，删除和重命名均计入。基线无法确认时，PR 运行全套检查，默认分支额外运行两组设置测试。本人和贡献者的代码 PR 使用同一套规则，外部 fork 的运行受 GitHub 审批策略约束。[设置检查与运行记录](changes/2026-12-17-pr95-input-ci)

**Material settings UI** 由 PR CI 和默认分支推送的 Commit CI 按路径调用。独立设置页和完整前端共用 `tools/test-material-settings.sh`。同时选中完整前端和设置页时，API 35 的设置用例并入完整前端，独立任务只跑 API 37.0。单独选中设置页时，独立任务覆盖 API 35 与 37.0。设置页逐版上传 JUnit 结果和明暗截图。导航测试使用带 SystemUI 的系统镜像，开启动画并在 API 34、35、36、37.0 验证边缘返回的取消和完成。尚未创建 PR 的开发分支可在 [Actions → Material settings UI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/workflows/material-settings.yml) 选择分支，手动运行完整矩阵。

**Direct Rime CI** 手动选择 `all` 时，按同一份 EVO 源码清单准备两种 ABI 的 SDK。原生契约和完整前端 APK 构建共用 ARM64 SDK，API 35 的引擎与前端设备测试共用 x86_64 SDK。`engine-smoke` 只为引擎设备冒烟准备 x86_64 SDK。专项性能工作流按各自的手动协议执行。[工作流核对记录](changes/2026-12-17-pr95-input-ci)

默认分支推送修改原生桥、引擎变体、Direct Rime 后端、核心设备测试、SDK 锁或前端测试脚本时，Commit CI 也调用完整前端设备回归。路径范围由 `tools/ci_pr_checks.py` 计算。无法核实改动范围时一并执行前端、设置页和导航检查。

完整前端任务在同一台可重置的 API 35 x86_64 设备上依次运行 `bash tools/test-external-evo.sh` 和 `bash tools/test-direct-rime-frontend.sh`。前者下载固定的外置 EVO 测试库，传输前和设备隔离探测前分别核对 SHA-256。测试会从关闭切到直接辅助、间接辅助，再关闭并重新打开，核对可见组、只读项和已保存的辅助码。还会检查候选数量、辅助候选上屏和九键筛选。后者使用内置 EVO 验证输入及设置页，覆盖方案卡片回读、按应用设置初始输入状态、补充导入方案和缺词典时的回滚。排查时，在 `direct-rime-frontend-android-results` 中分别查看 `external-evo` 和 `connected` 的 JUnit 报告。[外置引擎样本与联动回归](changes/2027-01-02-evo-auxiliary-settings)

默认分支的 **Commit CI** 构建签名的 `arm64-v8a`、`x86_64` Release，运行 ART profile 审计与 JVM 测试，并上传 `direct-rime-frontend-<abi>-release`。推送不会创建标签或 GitHub Release。

发布时进入 [Actions → Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/workflows/ci.yml) → **Run workflow**，选择默认分支 `Zhongzhou-Goose`，勾选 `publish_release`（默认不勾选）后运行。只有此次运行的两路签名构建与 JVM 门禁全部成功，才创建 Nightly 预发布；资产由 `tools/foxy-perf/prepare-release-assets.py` 校验，文件名为 `zhongzhoue-<versionName>-<abi>.apk`。不勾选仅运行构建与验证。
实际执行项以 workflow 内容为准；`lintFxDebug` 通过不等于所有构建变体的 lint 均已执行。测试类“仍在仓库里”不等于仍被 CI 执行。

PR Debug 在准备固定 NDK 后，用 4 GiB Gradle 堆一次执行 `assembleFxDebug`、`compileFxDebugAndroidTestKotlin` 和 `lintFxDebug`。节拍和 P4 触摸探针只在这个作业的 AndroidTest 源目录中临时编译。Gradle 的资产和 CMake 任务依赖会准备并校验 SDK，随后审计本次 APK 与链接输入。Commit CI 的签名 Release 通过 `tools/foxy-perf/build-release.sh` 构建并校验各 ABI 产物，并保存本轮实际使用的 `evo-release.lock.json`。两条流程均在构建前恢复 Gradle 缓存。缓存未命中时，Wrapper 按 `gradle/wrapper/gradle-wrapper.properties` 中的固定地址下载分发包，网络超时为 60 秒。

PR Debug 和 Commit CI 的单测任务执行 `python3 -B tools/stroke-data/check_sources.py`，核对 Kotlin 与 JNI 快照签名、笔画与预编辑选区字段、辅助候选的面板修订、提示及候选数组、CMake 测试入口与资源引用。脚本会调用生成器的 `--check` 验证笔画数据可复现，打包资产另有单测。

Commit CI 和 PR CI 的 JVM 任务共用 `.github/actions/jvm-checks`。构建逻辑在独立 Gradle 进程执行全量 `:convention:test`，覆盖 SDK 完整性、ABI 选择、资产路径与增量恢复。应用 Robolectric 测试使用单个并行 worker 和 1536 MiB 堆。两份 JUnit 目录分别校验，成功与失败均收集报告。

Windows 文件回归同样须实际覆盖旧文件并核对失败时原件保留，不能以平台或测试类名豁免。符号链接用例须先实际创建链接；只有创建步骤明确报权限不足时，才可记录宿主环境未覆盖，不能计作功能通过。原生主机可执行文件的位置约束见[本机构建环境](LOCAL_BUILD_ENVIRONMENT_zh-CN.md#原生主机测试的可执行文件位置)。
没有跑的检查明确写“未运行”。Gradle 构建成功只证明能出包，不证明功能已经验收。

### 剪贴板建议与历史回归

修改剪贴板建议通知、条目 MIME 解析、URI 标记与迁移、URL 入库、同步分流、编辑保存或 Kawaii 异步预览时，在主代码工作区联合运行以下完整测试类；交付语义见[剪贴板建议通知](implementation/correctness-contracts.md#剪贴板建议通知)。

```sh
./gradlew :app:testFxDebugUnitTest \
  --tests 'org.fcitx.fcitx5.android.data.clipboard.ClipboardEntryMimeTypeTest' \
  --tests 'org.fcitx.fcitx5.android.data.clipboard.ClipboardDatabaseMigrationTest' \
  --tests 'org.fcitx.fcitx5.android.data.clipboard.ClipboardMediaIdentityTest' \
  --tests 'org.fcitx.fcitx5.android.data.clipboard.ClipboardNotificationTest' \
  --tests 'org.fcitx.fcitx5.android.data.clipboard.ClipboardUrlHistoryTest' \
  --tests 'org.fcitx.fcitx5.android.data.clipboard.ClipboardRemoteLifecycleTest' \
  --tests 'org.fcitx.fcitx5.android.clipboardsync.network.ClipboardUriTagRoutingTest' \
  --tests 'org.fcitx.fcitx5.android.data.clipboard.ClipboardSearchPagingTest' \
  --tests 'org.fcitx.fcitx5.android.input.clipboard.ClipboardSearchPanelTest' \
  --tests 'org.fcitx.fcitx5.android.clipboardsync.ClipboardEchoTest' \
  --tests 'org.fcitx.fcitx5.android.data.UserDataClipboardImportTest' \
  --tests 'org.fcitx.fcitx5.android.data.SqliteSnapshotsTest' \
  --tests 'org.fcitx.fcitx5.android.ui.main.ClipboardEditActivityTest' \
  --tests 'org.fcitx.fcitx5.android.input.bar.KawaiiBarAsyncInvalidationTest'
```

Windows 本机先加载 `D:/GitHub/fx2-rime/tools-env.ps1`，并按[本机构建环境](LOCAL_BUILD_ENVIRONMENT_zh-CN.md)复用共享 Robolectric 缓存，显式传入 `-I D:/GitHub/fx2-rime/local-tests.init.gradle.kts`；不要为临时 worktree 建独立下载目录。

| 测试类 | 定向覆盖 | Robolectric SDK |
| --- | --- | --- |
| `ClipboardEntryMimeTypeTest` | 空 MIME 列表回退 `text/plain`，非空列表保留首项，URI 前缀普通文字不标记，系统 URI 项保留显式标记 | 30 |
| `ClipboardDatabaseMigrationTest` | v7→v8 只按旧 MIME 提示保守回填 URI 标记，纯文本 URI 前缀保持文字 | 30 |
| `ClipboardMediaIdentityTest` | 真实媒体暂存与去重，普通文字 `content://` 的内容提供方访问次数为零 | 30 |
| `ClipboardUriTagRoutingTest` | 普通文字与真实媒体的上传分流、远端文件的本地来源、旧同步状态恢复 | 30 |
| `ClipboardSearchPagingTest` | 同值文字和媒体的去重、搜索、删除及改写 | 30 |
| `ClipboardSearchPanelTest` | 粘贴 URI 形式的文字时保留原文，内容提供方查询次数为零 | 35 |
| `ClipboardEchoTest` | 同一地址按文字和文件分别判断同步回声 | 纯 JVM |
| `UserDataClipboardImportTest`、`SqliteSnapshotsTest` | WAL 记录恢复与高版本数据库拒绝 | 30 |
| `ClipboardRemoteLifecycleTest` | 插件生命周期、旧回调空返回兼容，以及新回调收到显式 URI 标记 | 30 |
| `ClipboardNotificationTest` | Main 通知、排队更新／清空被新发布覆盖、同一条目引用再次发布、交付前移除监听器，以及真实 Room 重复复制导入与删除交错 | 30、35 |
| `ClipboardUrlHistoryTest` | URL 过滤先于插件处理、URL／邮箱提取保留原文及排序、敏感文本不提取 | 30 |
| `ClipboardEditActivityTest` | 真实 Room 写入完成后再结束或复制、失败重试、重复确认、删除和过期加载／保存结果 | 30 |
| `KawaiiBarAsyncInvalidationTest` | teardown 后空剪贴板更新仍取消旧预览与超时，空 inline response 仍取消旧 inflation 任务树 | 30、35 |

这些 SDK 配置都是 JVM 上的 Robolectric 覆盖，API 30／35 的通知测试也不代表相应版本的模拟器或真机验证。核对实际 JUnit 逐例结果；实际 IME 建议显示、复制／删除及编辑交互仍需单独记录设备范围与结果。

## 资产、数据与配置维护

- 修改内置布局、主题时，在 `BundledPresets.assetSizes` 登记**上一版**字节数，并在 `originalAssetDigests` 登记由实际旧 Git 对象或发布资产核实的 SHA-256。长度和摘要必须同时匹配才更新；没有可核实摘要的旧版保留，不用推测的换行形式补造摘要。退役资源删除也遵守相同保护。
- 资产描述采用相对路径、POSIX 分隔符与流式摘要；新增、移动或同名文件必须触发正确增量更新。
- 完整备份先停止原生写入，再归档缓存；保存词典不等于停止引擎。外部目录并发修改须检测并报错。
- 密钥在备份中保持密文，Android Keystore 密钥不导出；跨设备后需重填语音密钥。
- 设置入口变化同步分组、承载页、搜索索引与现有语言资源，避免出现入口能点但搜不到的情况。

协议详见[同步接收](implementation/clipcascade-receive-limits.md)、[加密备份](implementation/protected-backup-format.md)、[整包恢复](implementation/user-data-restore.md)。

## 性能与历史证据

性能工具分别位于 `tools/input-perf/`、`tools/candidate-perf/` 和 `tools/screen-perf/`。`tools/input-perf/` 是当前 P0 输入性能基线主协议，场景、指标语义、证据保留和 disposable emulator 红线见[P0 输入性能基线协议](perf/p0-baseline.md)；`tools/candidate-perf/` 是历史对照，`tools/screen-perf/` 是专项确认。复现前核对比较版本、方案、模型、ABI、构建类型、设备、输入速度和计时区间。
相同文件名的远端模型也可能换过内容，应按原报告哈希找匹配夹具，不能跳过检查。

核对视图诊断时，在普通和开启 `inputDiagnostics` 的 Debug 构建中运行 `P4ViewTimingTest`、`CandidateBroadcastTest` 与 `CandidateRenderingStateTest`。`P4InputViewScenarioTest` 用于专门的 AndroidTest。分析时按 trace 模式保留样本，并登记窗口监听前的首显空窗。[P4 采样协议](https://github.com/SandyYuR/Zhongzhou-Goose/blob/051c6a6f1d7cc0b17ab9147345de4bfea6eef61b/tools/input-perf/P4_PROTOCOL.md) · [堆栈 #96 变基复核](changes/2026-12-12-input-stack-rebase) · [原七层验收](changes/2026-12-11-input-stack)

固定节拍的进程首轮与同进程后续轮次分别统计，进程首轮不代表操作系统页缓存冷态。配置变化、导入期间输入、设置预览及应用往返由[控制面补充探针](perf/p0-baseline.md#控制面补充探针)单独观察；探针存在、编译或 JVM 通过不等于设备测量完成，也不能补齐原 P0 三场景。经单独授权取得的本机补充证据与 disposable CI 基线分别标记，保留失败、缺失覆盖和恢复记录。

旧 candidate、rebind、replay 与 cold-probe 性能入口也必须显式传入 `--serial`、`--expected-avd-name` 与 `--allow-destructive-reset`，依次核对序列号、在线状态和 AVD 名称后才允许安装、清理测试应用数据或修改设备设置。参数只是工具确认，不替代本机数据保护及安装授权；不得在长期使用的本机 AVD 上直接执行破坏性研究。比较器从实际 APK 的 Manifest 读取包名、测试 runner 和目标包；万象跨包名比较须传入匹配 after 产品的 `--after-tests`。候选研究的产品构建不再复用旧 Gradle 构建缓存；pilot／formal 须显式提供 `fixture_run` 与 `fixture_artifact_id`，先通过 GitHub API 核对 artifact 归属与未过期，再校验原夹具摘要，并随结果保留来源 JSON。

`tools/input-perf/build-study-products.sh` 的旧研究保持原冻结 SDK 锁摘要，不随应用 SDK 升级而更新。新研究须将源码引用、SDK 身份和产物元数据整体版本化；通过 `products_run` 复用产物或 `--recover` 恢复元数据时，继续按原研究身份核对，不能用当前应用锁替代历史锁。审阅更正的来源与验证见[2026-11-15 SDK 换版记录](changes/2026-11-15-engine-sdk-spdlog.md)。

手动触发性能 workflow、上传日志或设备数据前取得明确授权。

[2026-11-14 职责拆分性能对照](history/direct-rime-refactor-performance-2026-11-14.md)固定默认产品与拆分产品，在两组 Actions Debug 模拟器测量候选点击及 Backend 工作负载；保留对象分配增加与延迟波动的信号和边界，不将职责移动或行数变化写成提速结论。

日常构建的 `RimeLifecycle bind` 记录每次绑定的总耗时，以及 `native_begin_us`、`publish_us` 和会话 `created`/`reused` 计数。前者包含 native 创建或复用会话、由 Rime 恢复方案/开关和读取初始快照，后者记录前端发布与绑定门控处理；前端快照回放已移除，不再输出单独的 `restore_us`。单位为微秒，总计 `duration_ms` 为毫秒，不包括进入 owner 前的排队。`ready` 表示 native 方案可用，`usable` 表示此编辑器可以收键，`direct` 标识直接输入。`binding_key wait_ms` 是按键在绑定期间的等待时间，`delivered=true` 表示延后交付，不能据此归为丢键。

绑定及首次快照发布的同步工作均在 `InteractiveThreadPriority` 作用域内，退出或异常时恢复原优先级。日常日志只增加每次绑定的少量计时与计数；逐键 CPU、缺页和文件 I/O 统计仍须 `-PinputDiagnostics=true`。没有分段记录的旧日志只能定位到整次绑定，不能直接断言耗时来自词库重开、Lua 或界面绘制；优化后的真机延迟须在相同方案和设备上复测。

文件日志由 `LogSink` 的单一排空任务批写：普通记录队列最多 256 项及 256 Ki 字符，每批最多 64 项后 flush。普通记录过载时汇总丢弃数量；ERROR、ASSERT、带异常记录及 clear／flush／close 屏障使用背压保序，不按普通记录丢弃，关闭后不再重新打开。这个预算限制日志内存和 I/O，不作为按键、提交或统计事件的丢弃策略。

所有原始报告及 ZIP/JSON/截图见[验证证据目录](evidence.md)。历史 Actions artifact 有保留期限，不能当成永久下载或当前版本证明。
完整 XKB Compose、按应用行为等价和广泛真机回归仍有边界，不因旧后端被移除而自动视为完成。


输入、键盘、布局、主题和数据保护的详细约束与故障定位，见[正确性约束与代码定位](./implementation/correctness-contracts)。
