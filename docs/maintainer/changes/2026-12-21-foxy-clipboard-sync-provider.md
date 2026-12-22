# 2026-12-21 Foxy 剪贴板同步提供方与局域网宿主

> **后续更正（2026-12-22 合入复核）** 代码 PR [#137](https://github.com/SandyYuR/Zhongzhou-Goose/pull/137) 已压缩合入默认分支，合入提交为 [`da9ca7c5842d819e23635f6cc1ae865a6c5c883a`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/da9ca7c5842d819e23635f6cc1ae865a6c5c883a)，原 PR 最终提交为 `1a102341a197d7d87b586852f5a85856b4f94fce`。下文“本地改动尚未提交”“没有提交、推送或更新 PR”及本机构建受限的描述分别记录当时的状态。
>
> 最终实现补充同步会话生命周期、来源授权回收与事件派发，并把 WebView 面板上下内边距对齐为 Foxy 的 8 dp，增加小恐龙与五子棋固定高度页面回归测试。本地全量 JVM 测试实际执行 4,740 项，失败、错误与跳过均为 0。Debug APK 构建、APK 白名单检查和 native 链接审计通过。[PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50939937594) 的静态检查、全量 JVM 测试、Debug APK 构建及 Direct Rime 前端触摸与引擎测试均通过，三个条件性任务按工作流跳过。本机设备验证尚未执行。
>
> 本次文档站本地构建成功，目录含 350 篇正文与 46 条保留路由。链接检查覆盖 403 页、51,062 个页面链接与 5,973 个资源链接，错误为 0。历史完整性、目录、搜索、证据索引、源码覆盖、8 项文档门禁单测及 `git diff --check` 均通过。源码覆盖检查对照已合入的 `da9ca7c5842d819e23635f6cc1ae865a6c5c883a`。

本轮对照 Foxy 参考实现，补齐五个 JS 插件实际依赖的宿主能力。代码提交为 [`623e3fcd3`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/623e3fcd3a542faff72f2511d94419f8b3cefe16) 与后续修复 [`0029fa489`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0029fa4892fb6c7ae502fa5d12d5e9aae1d3af89)、[`919d46cbd`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/919d46cbd0d396c0ed4f4ba8fd91832ee00950c3)，基线为 [`3f613198a`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/3f613198af3d6a969596c76b581c3485dcdb8c1f)，文档基线为 [`a1ae8ea3e`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/a1ae8ea3efcfce7a5d4d8d68a1669ab1fb51f7cf)，代码 PR 见 [#137](https://github.com/SandyYuR/Zhongzhou-Goose/pull/137)。逐提交映射见[commit-map](./commit-map-2026-12-21-foxy-clipboard-sync-provider.json)。

> **后续复核（本地工作区）** 以 PR #137 的 `919d46cbd0d396c0ed4f4ba8fd91832ee00950c3` 和 PR #138 的 `6bf97530bcfba2d30495823c68f32196e7ce3b87` 为基线，对照 Foxy `0.0.1-930-g5fc0fd54`。下文保留初次提交时的实现和验证记录。现行接口及最小示例以[宿主协议](/maintainer/implementation/js-voice-plugins#剪贴板同步提供方)为准。
>
> 本轮修改覆盖纯同步插件导入、默认端点与授权回收、事件派发、WSS 与媒体写入、SHA3 和 AES-GCM 数据格式、LAN 入站限制和 TLS 双向证书。内置服务独立调度插件，暂停状态可持久保留，关闭云快速同步时捕获内容只交给已选且获准的插件。远端删除回调保留接口，目前没有独立的远端条目 ID 来源。

## 后续复核验证

代码分支 `feat/foxy-clipboard-sync-provider` 与文档分支 `doc/foxy-clipboard-sync-provider` 分别停在 `919d46cbd0d396c0ed4f4ba8fd91832ee00950c3` 和 `6bf97530bcfba2d30495823c68f32196e7ce3b87`。本地改动尚未提交。Foxy 对照包为 `0.0.1-930-g5fc0fd54`。

- 全部 145 个 JVM 测试类分两批串行运行，共 1,249 项，失败、错误和跳过均为零。首次同批运行在未进入测试正文前遇到 Robolectric 字体 ZIP 文件系统重复打开异常，逐类复跑及最终分批复跑均通过。
- ARM64 Debug 构建与 `tools/verify-direct-rime-apk.py`、`tools/audit-direct-rime-link.py` 均通过。APK SHA-256 为 `5e513e84003cb282544d8d6f322e70ac76fa62115ab9974a4399d8722f8843a8`，原生库白名单为 `libc++_shared.so`、`libdirect-rime.so` 和 `libquickjs.so`，链接审计未发现 Fcitx 原生依赖。
- `:app:lintFxDebug` 完成（BUILD SUCCESSFUL，39 分 11 秒），0 个错误、672 条警告。
- Docs 站点构建完成，目录含 350 篇正文与 46 条保留路由。链接检查覆盖 403 页、51,062 个页面链接和 5,973 个资源链接，错误为零；旧文档、目录、搜索、证据索引、源码覆盖、文档门禁单测及 `git diff --check` 均通过。
- 未在 AVD 或设备安装 APK。没有提交、推送或更新 PR。

## 用户可见行为

- 设置页「剪贴板同步」新增提供方选择与逐项权限授权入口。选择本身不授予权限，需在「同步权限」里逐项批准能力与主机；授权后由内置同步服务承载，未配置云同步服务器也会运行，tick 间隔 5 秒。
- 剪贴板同步沿用内置 `MainService` 的进程、前台通知、系统剪贴板写入与回声标记、截图监听；源码替换、恢复内置、移除或撤权会退休旧会话并清理旧授权。
- 插件可发布文本与媒体到系统剪贴板。媒体落 `cacheDir/clipboard_shared` 后经 `FileProvider` 写回，限制 20 MiB、MIME 白名单并校验落点仍在缓存目录内。
- 插件可通过 `foxy.lan` 在局域网内收发 UDP、TCP 与 TLS 连接，用于 KDE Connect 一类的设备配对与载荷传输。

用户与维护说明见[现行宿主协议](/maintainer/implementation/js-voice-plugins)。

## 实现要点

- 剪贴板同步注册为声明式：`{id,label,permissions,endpointSettings,callbacks}`，每个插件最多 8 个注册，强制实现 `onStart` 与 `onStop`，`endpointSettings` 的键必须是 `configure()` 已声明字段；权限只允许 `clipboard.read`、`clipboard.write`、`network.request`、`network.lan`、`media.read`、`background.task`。
- `foxy.lan` 提供 `identity`、`udpOpen`、`udpSend`、`listen`、`connect`、`startTls`、`readLine`、`watchLines`、`sendLine`、`readBytes`、`serveBytes`、`close`、`onEvents`、`drain`。只接受私有地址（10/8、172.16-31、192.168/16、fc00::/7），并且 DNS 解析结果与实际连接目标都要校验，避免解析后换用公网地址的重绑定绕过；上限为行 64 KiB、UDP 8 KiB、字节 20 MiB、端口跳数 129、句柄 16 项；TLS 使用自签名证书并按 SHA-256 指纹 pinning，指纹不符即断开。
- SHA3-512 由宿主自带 Keccak-512 纯 Kotlin 实现提供：AOSP 基线的 Conscrypt 与精简 BouncyCastle 都不含 SHA3，`minSdk 23` 到最新版本取 `MessageDigest` 均抛 `NoSuchAlgorithmException`，降级会让 Nextcloud 登录哈希与服务端不一致。实现以 FIPS 202 向量校验。PBKDF2 的轮数与密钥长度夹取到安全区间。
- `foxy.background` 在提供方会话提供 `sleep`、`every`、`cancel`；App 的 `background.task` 只让 `wake()` 唤醒已选中的提供方，不新建计时器。App 侧新增 `network.lan` 与 `background.task` 两个权限及权限文案，配套 LAN 事件泵与 `JsVoicePrelude` 挂载。
- 设置页选择后直接驱动内置同步服务；清空选择且未开启快速同步时停止服务，移除对应前台通知。
- WebSocket 资源集合改用 `Collections.newSetFromMap(ConcurrentHashMap())`：`ConcurrentHashMap.newKeySet()` 的 `clear()` 需要 API 24，而 `minSdk` 为 23，`:app:lintFxDebug` 会报 NewApi 并中断 Debug APK 构建（`919d46cbd`）。
- 设置存储与同步来源失效共用同一入口，因此 `0029fa489` 让非插件 id（如配置助手的 `configuration-assistants`）的失效调用成为空操作；否则配置助手保存会撞上同步来源闸门的 `require` 并抛 `IllegalArgumentException`。

## 验证

均在 `fx-rime-only/` 下以单 worker、离线并附加 `-I D:/GitHub/fx2-rime/local-tests.init.gradle.kts` 执行：

- `:app:compileFxDebugKotlin` 成功，仅有既有的冗余 `!!` 与 delicate API 警告。
- `:app:testFxDebugUnitTest --tests 'org.fcitx.fcitx5.android.input.voice.*' --tests 'org.fcitx.fcitx5.android.clipboardsync.MainServiceJsSyncGateTest' --tests 'org.fcitx.fcitx5.android.utils.Clipboard*'` 为 103 个 suite、884 项测试，失败、错误与跳过均为 0。
- `:app:testFxDebugUnitTest --tests 'org.fcitx.fcitx5.android.ui.main.settings.assistant.*' --tests 'org.fcitx.fcitx5.android.input.voice.js.*'` 为 945 项测试；修复前配置助手一侧 46 项因来源失效抛错，修复后仅剩上述 Robolectric 抖动，单类重跑即通过。
- `:app:assembleFxDebug` 成功；`:app:lintFxDebug` 在修正 `newSetFromMap` 后成功（BUILD SUCCESSFUL 7m3s），此前因 `KeySetView#clear` 的 NewApi 报 2 个错误。
- 工作区 `git ls-files --eol -m` 中 CRLF 与混合行尾文件数为 0。

`JsTextProcessingChooserTest` 在本机偶发 `FileSystemAlreadyExistsException`，来自 Robolectric 共享解压缓存，单类重跑即通过，重跑全量后为绿；本轮改动不涉及该路径。

本轮未在设备上安装 APK，也未运行真机或模拟器回归；五个插件的 JavaScript 附件只做静态读取，未执行、未修改。

## 文档验证

- `check-links.py` 检查 402 页、50,654 个页面链接与 5,959 个资源链接，错误为 0。
- `check-legacy-docs.py` 核对 64 个恢复页面、13 份维护报告与 83 个原始文件，错误为 0；`check-evidence-index.py` 核对 59 个附件根目录、60 个逐文件小节与 26 个表格行，错误为 0。
- `check-coverage-sources.py --code-dir D:/GitHub/fx2-rime/fx-rime-only --ref 0029fa4892fb6c7ae502fa5d12d5e9aae1d3af89 --require` 对照 2,091 个代码路径与 170 个源码引用，现行与历史问题均为 0。
- `check-doc-search.mjs` 完成 8 项查询与 5 项范围检查，错误为 0；`git diff --check` 通过。
- `node docs/scripts/build-catalog.mjs` 重新生成 350 篇正文与 46 条保留路由，`check-doc-catalog.mjs` 的目录比对段随之通过。
- `npm --prefix docs run build` 在本机被沙箱拒绝：`esbuild` 读取站点上级目录时报 `Cannot read directory "../../..": Access is denied.`，在干净工作区 stash 后同样复现，属环境限制而非本轮改动。因此 `dist/` 仍是上一轮产物，`check-doc-catalog.mjs` 末尾读取 `dist/contents.html` 验证可达性的断言会报本页“不在完整目录中”；该段以 CI 的 Docs 工作流构建结果为准。

[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
