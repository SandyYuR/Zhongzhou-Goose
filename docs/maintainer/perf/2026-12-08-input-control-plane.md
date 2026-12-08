# 2026-12-08 输入与控制面本机性能观察

## v8 当前收口（2026-12-09，UTC+08:00）

本次正文冻结时点：**2026-12-09 04:43:55（UTC+08:00）**。代码 CI 采用 2026-12-09 04:17:07.308（UTC+08:00）的最终凭据；这是固定时点的证据记录。文档自身门禁、提交、草稿 PR 与 CI 由收口执行者随后完成，其最终状态以对应 docs 草稿 PR 的最终 HEAD 和关联 workflow 记录为准。

P1／P2／P3 实现及对应 JVM 范围已完成，P4 本轮不扩大拆分。四个 v8 分类分支已推送并创建开放的草稿 PR；P2、P3 以 v8 P1 为 base。旧 #85–88 已标记 superseded 并关闭，旧分支保留，未强推。

| 范围 | 完整 HEAD | 草稿 PR | PR CI | Direct Rime CI |
| --- | --- | --- | --- | --- |
| P0 | `08306e5ac92be32ebebda31706885f83ad7997fe` | [#89](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89) | [push 48147011387](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147011387)；[PR 48147478599](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147478599) | [Direct Rime 48147478774](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147478774) |
| P1 | `b8122941017c5a1c653767f34f8dd31e3932cc84` | [#90](https://github.com/SandyYuR/Zhongzhou-Goose/pull/90) | [push 48147030562](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147030562) | [Direct Rime 48147493114](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147493114) |
| P2 | `896ff0b2be69bdbdcbeac88703731b7122b3d2bf` | [#91](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91) | [push 48147047662](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147047662) | [Direct Rime 48147503117](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147503117) |
| P3 | `a97864ad5c63e0952a0e1a50347e27d0a34fed94` | [#92](https://github.com/SandyYuR/Zhongzhou-Goose/pull/92) | [push 48147067011](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147067011) | [Direct Rime 48147515116](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48147515116) |

v8 联合点为 `4cae0c084b5a128de856cb71a9e3eabd9ad48dfc`。相对普通设备实际执行点 `b7687543fe95b8e228d51bea4c753a332d37b280`，只调整性能工具测试的 Linux 平台 mock 和 PR CI 的工具目录触发；app 生产、JVM 与普通 AndroidTest 源码不变。v7 的 Linux CI 失败及旧 PR 按历史保留，v8 本机工具测试通过不代替远端 CI。

| 验收对象 | 当前已证实状态 |
| --- | --- |
| 普通前端设备 | 实际源码 `b7687543fe95b8e228d51bea4c753a332d37b280`，完整 67/67 通过；保护及 12 项 cleanup 通过。 |
| v8 性能工具测试 | 实际源码 `4cae0c084b5a128de856cb71a9e3eabd9ad48dfc`，181 项、5.909 s，日志汇总 `OK`。 |
| JVM | 实际 `53aafd45625d86e5cfad8c7c71c036b29a7c6871` 全量 3,629 项／434 XML 通过；P1 51、P2 82＋11、P3 55 项继续保留各自执行身份，后继范围比较不重标执行 SHA。 |
| 正式导入 | 固定 v6、两侧各 3 个新进程，六份样本与独立复核通过。API 区间中位数 4734.717142 → 5284.622700 ms，after 变差；API 内的组合态／候选 collector 更新不等于呈现或 native owner 阶段。 |
| 正式回程 | 固定 v6 六份正式样本及独立复核通过，54 次触摸／108 份窗口回执有效，内部与外层恢复完整；分阶段耗时有改善和恶化。v7 snapshot 2/2 仅为诊断，不并入正式统计。 |
| v8 代码 CI | 9/9 workflow 均 completed／success：四个分类 HEAD 的 push PR CI、额外 P0 pull_request PR CI，以及四个 Direct Rime CI，链接见上表。按 GitHub `head_sha` 绑定，pull_request checkout 可能使用 merge ref。ARM64 frontend job 条件跳过，不计作 ARM64 运行时覆盖。 |
| 文档自身交付 | 本次冻结不预写本站门禁、文档提交、PR 或 CI 成功；后续由收口执行者统一运行与提交，实际结果以对应 docs 草稿 PR 的最终 HEAD 和关联 workflow 为准。 |

设备已归还 `b7687543fe95b8e228d51bea4c753a332d37b280` 的普通 APK 与测试 APK，两者摘要与 67/67 设备结果一致；三项设置读回及 380 文件／25 目录保护检查通过，未新增前端复跑。v8 的源码范围等价不继承新 APK 字节身份。

本机最小补充对照现已有有效 before／after；各批原有 `original_p0_complete=false`、`ci_baseline_eligible=false` 保留。历史性能产品仍为 `130d14bc4631acc55663011d888833c73539f5f7`／`66f822ec7b68d481d3974299fb04357636bc432e`，不改归到 v8。未声明合入或发布完成。

**以下保留较早批次的状态、数值和失败原文。下文“尚未推送”“整体未测”“待验证”等表述属于其记录时点；当前交付与验收状态以上表为准。**

> **后续收口（2026-12-09，UTC+08:00）：P1／P2／P3 实现与对应 JVM 范围已完成，P4 本轮不扩大拆分；最终普通前端 v7 已通过。** `b7687543fe95b8e228d51bea4c753a332d37b280` 完整执行 67 项、67 通过，开始／结束保护及 12 项 cleanup 全部通过。固定 v6 正式导入和正式回程各六进程已完成；最终 CI 与完整文档门禁仍待收尾；旧失败、校准和独立恢复不回写成通过。范围及各批次记录见下文范围收口与后续设备复核。

> **前次正确性状态（2026-12-09，UTC+08:00）：全量 JVM 与性能工具测试通过，普通设备前端未通过。** 当前普通产品整套 67 项中 66 通过、1 失败；同 APK 单方法复现仍为 1 项执行、1 失败。具体源码、断言和恢复凭据见下文最终正确性复核。旧产品的 67/67 通过仅为历史记录，不能代表当前产品；v6 校准不计入正式测量，整体尚未验收。

> **后续复核（2026-12-09，UTC+08:00）：v5 固定节拍正式六进程已完成，整体仍未验收。** 首轮／热态和准备成本见下文独立记录；结果有好有坏。v5 设置正式第三次返回应用失败，独立导入正式在宿主绑定准备阶段失败。P1／P2／P3 与联合点上游功能 JVM 门禁只绑定本次实际执行的 v2 SHA；下方历史正文保留原状态。

> **历史状态（原产品）：部分证据已完成，整体尚未验收。** 本页记录本机授权的补充观察，不是 CI 基线。万象后端重放的 p95、p99 下降，p50 和分配量上升；普通前端完整复验已通过，前次两项失败仍保留；固定节拍和管理并发对照尚未完成。现有数据不能支持全面提速或交付通过的结论。

本轮对照为 before `130d14bc4631acc55663011d888833c73539f5f7` 与 after `66f822ec7b68d481d3974299fb04357636bc432e`。after 是 P1、P2、P3 的联合测量点；不能据此分别归因于某个分支，也不能替代独立分支门禁。P2 与 P3 均从 P1 分出，P4 的额外 UI 布局／渲染优化已撤回。分类与父节点关系见[日期对照页](../changes/2026-12-08-input-control-plane.md)及[提交映射](../changes/commit-map-2026-12-08-input-control-plane.json)。

## 运行条件与身份

本机执行分类为 `local-authorized`，`ci_baseline_eligible=false`、`original_p0_complete=false`。成功的子流程只将自己的 `subset_execution_complete` 置为 true，不表示原 P0 三场景或整轮验收完成。原始 P0 的条件与首轮／后续轮次分组规则见[P0 输入性能基线协议](./p0-baseline.md)。

| 项目 | 本页所用证据 |
| --- | --- |
| 设备 | 唯一长期 AVD `rime`，`emulator-5574`；Android 15、API 35、x86_64。 |
| 系统构建指纹 | `Android/sdk_phone64_x86_64/emu64x:15/AE3A.240806.019/12368160:userdebug/test-keys`。 |
| 普通测量产品 | `io.github.sandyyur.zhongzhougoose.debug`；测试包 `io.github.sandyyur.zhongzhougoose.debug.test`；`input_diagnostics_enabled=false`。 |
| before 源码 | `130d14bc4631acc55663011d888833c73539f5f7`。 |
| after 源码／tree | `66f822ec7b68d481d3974299fb04357636bc432e`／`3a23d49a7b6ab74c8d105de44520f43888747867`。 |
| 共享预设子模块 | `native/rime-prelude@082425ea0684bca36474415d4a0e8db9b016487e`。 |
| 对照探针 | 两侧构建叠加相同的专用 AndroidTest 探针；生产源码对应上述提交。 |
| 旧节拍协议 | `fixed_cadence_100ms_input_manager_async_cached_targets_v2`。下文失败／部分完成记录属于这一版本。 |
| SDK、运行时引擎与配置身份 | 最终汇总仍需补齐本次构建锁、SDK／native 二进制摘要和配置身份；此处的 API 35 仅表示设备系统版本。 |

| 产物 | SHA-256 |
| --- | --- |
| before 主 APK | `8c976f15554738ed23da378c3c740c2b721fcd812d679665e50e35a64471e3bc` |
| before AndroidTest APK | `a70daa2c24724899c704ee96c2344052940deeab3a5c92aa634865cf2759c237` |
| after 主 APK | `782691a7c57d802ca062151654ceaa6a5dc258da548e10bca047d9d8f0a9286d` |
| after AndroidTest APK | `d7455832a6cc80bf01ffe06a229ce549047fad5712e9d1697a254306b93cc5df` |
| 旧节拍探针 | `ee5c41e884d1eec8d7a938d3d393dde0f17af4397ab39a039088839fb4ff854e` |
| 前端探针 | `7fc8f9c46db650e523e1aa29db50166544b9cd0518dc05cf0a53eda55cf744f4` |
| 控制面探针 | `99626f953b3670ec748cc9809d9e771c4b4bc1cf25df78203e37abdad6cc0316` |

### 方案副本与保护核验

原方案目录 `/storage/emulated/0/Documents/rime-wanxiang` 只读；测试使用一次冻结的完整副本，只有应用私有测试副本允许部署和写入。没有为缩小输入而裁掉模型或数据。受保护源目录的前后清单包含 380 个文件和 25 个目录：逐文件 SHA-256 映射及目录列表一致；本页所列本机运行的保护检查也均返回未变化。该核验只覆盖这份源目录，不替代应用私有状态、剪贴板和设置的独立恢复记录。

| 副本身份 | 值 |
| --- | --- |
| 完整 fixture ZIP SHA-256 | `29fcf7a2f29b847d9e4d582e2e2e03698be7dc32397f814d5bfd1d42d884d316` |
| ZIP 字节数／展开字节数 | 758,795,196／758,736,794 |
| 文件数 | 380 |
| 模型 SHA-256 | `d4f64356231764ff27b79c9b0db79cd9d665013464cf5544e2fbd9a71e0f1c5a` |

专用测试 fixture 的解压预算为 1 GiB；生产 `ProfileArchive` 的累计解压预算仍为 512 MiB。这次测试数据准备不构成放宽生产导入限制。

## 后端重放：完成延迟与分配

证据运行 `measurement-backend-final-1` 已完成。每侧分别重放 100 词：bundled smoke 为 300 次按键，万象副本为 784 次按键。四份结果的提交字符串和按键数对照一致，`entry_identity_changes=0`。每份都有 100 个 `CommitStringEvent`；`PagedCandidateEvent` 与 `InputPanelEvent` 各为对应的 300 或 784 次。万象两侧均记录 `model_mapped=true`；smoke 为 null，不视作模型映射验证。

这里计时的是 `sendKey` 调用完成，包含适配层与 native owner 的工作，不是输入到屏幕显示的延迟。下表每个场景、每侧来自当前记录中的一批重放；它没有提供跨进程重复批次的置信区间，不能将按键数当作独立的多次实验。

| 场景 | 指标（ms） | before | after | 相对变化 |
| --- | --- | ---: | ---: | ---: |
| bundled smoke，300 键 | p50 | 0.5799 | 0.4302 | -25.81% |
| bundled smoke，300 键 | p95 | 0.8806 | 0.9595 | +8.96% |
| bundled smoke，300 键 | p99 | 1.1517 | 1.3110 | +13.83% |
| 万象完整副本，784 键 | p50 | 2.7427 | 2.7975 | +2.00% |
| 万象完整副本，784 键 | p95 | 9.3949 | 8.9080 | -5.18% |
| 万象完整副本，784 键 | p99 | 20.5454 | 20.3903 | -0.75% |

相对变化按 `(after - before) / before` 计算；正值表示数值增加。分配指标是本批重放的 ART 计数，不是峰值内存或每键分配。

| 场景 | ART 指标 | before | after | 相对变化 |
| --- | --- | ---: | ---: | ---: |
| bundled smoke | 分配对象数 | 17,900 | 18,133 | +1.30% |
| bundled smoke | 分配字节数 | 884,736 | 983,040 | +11.11% |
| 万象完整副本 | 分配对象数 | 39,192 | 40,086 | +2.28% |
| 万象完整副本 | 分配字节数 | 2,490,368 | 2,555,904 | +2.63% |

万象样本的尾部分位数下降，同时中位数与分配量上升；smoke 的中位数下降，但尾部分位数与分配量上升。两组都不支持“所有指标改善”的结论。`long_string_fixture=false`、`heavy_algebra_fixture=false`，因此这些数据也不覆盖专门的长串或重代数负载。

## 重绑定后立即输入

证据运行 `measurement-rebind-final-2` 的 before、after 均为 6 轮通过，且两侧 `model_mapped=true`。应用 generation 依次为 9–14，Android binding generation 为 3–8；不能将两个计数或其增长解释为 native 会话被重新创建。对应六轮的 `RimeLifecycle` 均为 `ready=true`、`usable=true`、`created=0`、`reused=1`。准备绑定阶段另有 `created=1`、`reused=0`，所以本页只对上述测量轮声称复用。

此探针通过 UI 注入后轮询后端、视图和编辑器状态；以下毫秒值包含注入与轮询开销。候选视图 bound 仅表示观测到绑定状态，不是帧呈现，更不是触摸到光子时间。每格依次列出 before → after，保留首轮和后续轮次，不混合为“重绑定提速”百分比。

| 轮次（应用／Android 代次） | 首次触摸至 preedit 可观测（ms） | 首次触摸至候选视图绑定（ms） | 候选触摸至编辑器可观测（ms） |
| --- | ---: | ---: | ---: |
| 1（9／3） | 1361.1967 → 952.5645 | 2106.5373 → 2799.6571 | 355.2993 → 367.3211 |
| 2（10／4） | 609.2174 → 555.9507 | 926.6243 → 1120.9572 | 691.1267 → 311.3576 |
| 3（11／5） | 347.5201 → 1212.5870 | 1016.9227 → 1552.6477 | 320.8126 → 307.1539 |
| 4（12／6） | 658.5575 → 857.1263 | 973.9722 → 1173.3835 | 707.9254 → 701.8644 |
| 5（13／7） | 330.9912 → 599.8244 | 664.2442 → 935.5560 | 714.1080 → 684.6190 |
| 6（14／8） | 345.8043 → 340.7670 | 1519.9953 → 1011.4037 | 321.3879 → 312.0094 |

这些结果证明该批次的重绑定后输入和提交观察完成；不覆盖完整跨应用切换会话归属矩阵，也不能替代普通前端回归。

## 保留的失败与不完整运行

| 运行 | 已观察事实 | 证据边界与处理 |
| --- | --- | --- |
| 控制面校准 `gaps-calibration-final` | 首个配置／主题／布局样本等待 30 秒超时。执行复核记录屏幕休眠、host 未 served。 | 按准备失败保留；没有完成该控制面场景，不能把超时记为产品延迟或零 CPU。 |
| 第一次固定节拍 `measurement-final-1` | before 的首进程等待 60 秒超时；执行复核记录屏幕休眠。 | 按准备失败保留，没有形成完整 before／after 对照。 |
| 第二次固定节拍 `measurement-final-2` | before 三个进程各完成 6 轮；after 第一进程完成 6 轮，第二进程第一轮等待 60 秒超时。失败日志出现切换到 Clipboard 窗口；屏幕当时已醒。 | 第二个 after 进程未落下 raw JSON，无法用完整的注入／接收时间轴唯一定位原因。不能仅凭 Clipboard 记录断言是产品回归或仅是探针故障；保留已完成轮次和失败，不将整组标为通过。 |
| 第一次重绑定 `measurement-rebind-backend-final-1` | before 6 轮通过；after 在把 fixture 复制到应用私有目录时返回状态 1。 | 这次 after 没有有效测量。执行者随后复核空间充足，同一复制操作重放成功；新的 `measurement-rebind-final-2` 两侧才各完成 6 轮。成功重跑不删除原复制失败，也不证明其根因已唯一确定。 |

### v2 探针的独立记录

v2 探针已经完成两侧 AndroidTest APK 编译并开始运行；两侧主 APK 仍与上表逐字节相同。源码提交与完整 fixture 也沿用上文身份。版本化产物记录中的协议名仍为 `fixed_cadence_100ms_input_manager_async_cached_targets_v2`，目标选择策略另记为 `horizontal_candidate_holder_exact_text_v1`。下列探针和测试 APK 身份只用于新版结果，不改挂旧样本。

| v2 身份 | SHA-256 |
| --- | --- |
| 节拍探针 | `0ac242438ec8d2d27c3f70fea660f2e5361f8106506c8f5b6f7970f18c0105ae` |
| 控制面探针 | `9f22c11a2cd72d400b6c1c9c46e04b27826c7256330a76dbdf0cdfaa7c242a5c` |
| before AndroidTest APK | `93a12f00d481bfa6146a3d373b479ad8d5199f5fc868717c3acc2b5f73722bfa` |
| after AndroidTest APK | `6b782e40e2667b029ff9ac6193e0372cd87f7dc40860d27c80dbcf6f4e0a2d84` |

新版节拍运行 `measurement-cadence-probes-v2` 中，before 第一个和第二个进程各完成 6 轮；第三个进程第一轮在 `ni_preedit` 阶段等待 60 秒失败，after 尚未运行。失败保存了 raw 诊断：只注入 `n`、`i` 两次触摸，两者 `geometry_valid=true`，没有候选触摸；事件中却出现 preedit `j`，同次日志出现 Clipboard 窗口切换。坐标校验通过不能单独证明命中了预期业务键；这些观察仍不足以唯一确定根因。该运行整体失败，不与旧探针样本拼接为一组完整对照。

新版控制面校准 `gaps-calibration-probes-v2` 中，before 的配置／主题／布局首样本为 `complete`，记录 12 次有效触摸。随后导入首样本实际执行，但 API 调用与触摸的重叠计数为 0，探针明确返回 `incomplete`，不能算管理与输入的并发覆盖；此批次未覆盖 after 或设置入口。校准也没有解析次数、导入 stage／owner 时间区间或帧呈现时间，不能将其外推为正式性能结论。

上述新版节拍和控制面校准的受保护源目录核验均通过。后续配置正式对照的独立结果如下，校准样本不并入正式样本。

### 设置往返校准：首键投递到应用窗口

`settings-calibration-probes-v2` 是独立的单 trial 校准：`calibration_only=true`、`measurement_phase=calibration`、`trace_mode=no-trace`，仅执行 before 首样本。进入设置前的输入、设置索引、三个设置页、布局编辑器载入和 SubMode 预览选择均为 `observed`；`second-package-editor` 未完成，返回原应用的阶段和 after 对照未覆盖。失败为 `Timed out after 30000 ms waiting for ni publication`。该校准继续使用上述 v2 控制面探针与历史 before 产物，不能算正式通过样本。

窗口日志与 raw 时间戳对照表明：第二应用的首个 `n` 被投递到 `RimeImportActivity`，随后 `i` 才投递到 `InputMethod`。设备 logcat 原始时间为 12-08 15:14:54.392 的 `show(ime)`，15:14:54.496 的应用窗口 interaction，15:14:54.583 的输入法窗口 interaction，随后才在 15:14:55.164 记录 `onShown`；这里保留日志原始时钟，不转换为维护者本机时区。

| 第二应用测试触摸 | inject_down_ns | v2 记录的 dispatch_down_ns | 对应系统 input_interaction 目标 |
| --- | ---: | ---: | --- |
| `n` | 8990481966700 | 8990497653300 | 15:14:54.496，`3ba32ff RimeImportActivity` |
| `i` | 8990581503600 | 8990585196200 | 15:14:54.583，`18c5ec5 InputMethod` |

上述纳秒值来自 `elapsedRealtimeNanos`，不是墙上时钟。第二应用输入前快照为 session 11、`is_ready=true`、`accepts_input=true`、唯一 TextKeyboard、编辑字段 `2131296466`，preedit 为空。随后在 `8990611454100 ns` 采集到同一 session 的 preedit `i`，`omitted_event_records=0`。这条事件链符合首键未进入输入法的实际投递情况，不能记为 Rime 丢失 `ni`、事件订阅失效或绑定错乱。

冻结的 v2 探针在所有被观察窗口中共用 `touches[event.downTime]`；`watch()` 只检查目标 view 已挂载、可见，以及缓存中心点仍在它的屏幕矩形内，没有核对实际接收窗口，也没有用事件的 raw／局部坐标校验目标。因此 app-editor 窗口的回调同样能为 IME 目标写入 dispatch 时间和 `geometry_valid=true`。第二应用的就绪条件也只等待 editor 包名和 `n` 键存在，随后同时观察 IME 与 app-editor 窗口；它不足以证明首键当时已可路由到 IME。

这次证据已经定位到首键的实际接收窗口及探针误判，但没有记录 IME 显示动画的具体 Surface 事务、InputDispatcher 映射或键内接收者的局部坐标，不能进一步宣称底层切换原因已唯一确定；也不能把 `onShown`、布局帧或一段静默时间当作输入映射保证。后续 v3 探针的两侧 AndroidTest 已编译通过；节拍校准仍失败，设置校准在首次 fixture 上传失败后以同版本复跑、两侧各 1 个 trial 通过。下一版节拍准备协议与设置正式测量仍待独立验证，实现已修改不等于门禁通过，不增加等待、预热或重发来覆盖原失败。此校准的 start、before-end、finally 保护核验均通过，`cleanup_complete=true`，各恢复项均为 `restored`。

本段复核锚点为冻结源码 `watch()` 第 292–310 行、`typeNi()` 第 445–453 行、第二应用就绪逻辑第 815–825 行；raw 第 221–231 行（preedit）、285–311 行（两次触摸）、2106 行（事件记录未截断）、2836–2870 行（输入前快照），以及 logcat 第 1311、1317、1318、1327 行。准确本机路径见文末证据键。

### v3 节拍校准：窗口映射与实际接收键

`products-probes-v3` 与 `source-provenance-probes-v3` 单独固定了本次探针身份。before／after 生产源码仍为本页的 `130d14bc…`／`66f822ec…`，两侧主 APK 字节、共享预设和完整 fixture 均沿用既有身份，`input_diagnostics_enabled=false`。产物中的协议名仍为 `fixed_cadence_100ms_input_manager_async_cached_targets_v2`；目录名 v3 不代替协议字段。节拍目标策略为 `active_text_keyboard_key_and_horizontal_candidate_holder_v2`，观察策略为 `window_local_and_passive_gesture_receiver_v1`，新增窗口局部坐标及被动手势接收者记录。

| v3 身份 | SHA-256 |
| --- | --- |
| before AndroidTest APK | `5fa972e806c5dd0ec7cf5d3ff06606c9dac2eea25cbc5816936cbfa7ef4fd174` |
| after AndroidTest APK | `5d7e5ca21b8dc6369e0a13c018daccc5cc3b9dd3c9213c09f62f8f98ed9f70ae` |
| 节拍探针 | `7ad27e57d87d4c16572ab0b305fe4287704b7582c373dc5b4b5eb9cc6047bcb6` |
| 控制面探针 | `43c5d4dd5e13ac522bd7a08ad9b0ec0c150619d8e8410899e9133b0e3dcba91e` |

两侧 AndroidTest 后续构建日志均记录 `assembleFxDebugAndroidTest` 成功。before 首次编译曾因 `Unresolved reference 'displayId' on receiver of type 'MotionEvent'.` 失败，该日志继续保留；随后编译成功只说明测试产物可构建，不能记为设备校准或测量通过。

`cadence-calibration-probes-v3-2` 按校准记录：run-manifest 指定 before、after 各 1 个 trial，`profile=false`。before 第一个进程完成 6 轮；after 第一个进程在首轮 `dispatch_i` 阶段失败，错误为 `java.lang.IllegalStateException: Round 1 missing i dispatch`，没有完成的 round。子流程返回码为 1，`passed=false`、`subset_execution_complete=false`；本次仍为 `local-authorized`、`ci_baseline_eligible=false`、`original_p0_complete=false`。一个 before 进程的六轮不构成双侧正式对照，也不与旧版本合并统计。

after 首轮计划输入 `n` 时，DOWN 与 UP 的窗口观测均给出下列纵向坐标，单位为 px：

| 观测字段 | 数值 |
| --- | ---: |
| `raw_xy[1]` | 1891.5 |
| `window_xy[1]` | 1611.5 |
| `decor_screen_xy[1]` | 66 |
| `mapping_delta_xy[1]` | 214 |

记录中的差值为 `1891.5 − (1611.5 + 66) = 214`。屏幕矩形校验仍给出 `geometry_valid=true`，但 `window_local_hit=false`。被动观察到的实际 DOWN／UP 接收者 identity 为 `222076116`，安装时登记的键标签含 `j`，两次均为 `expected_receiver=false`、`inside_receiver=true`、`cancelled=false`；采集器随后记录 preedit `j`。`i` 则没有窗口 DOWN／UP 或接收者 DOWN／UP 记录，其 dispatch 时间为 0，不能解释为零延迟。

这些记录说明该轮不是有效的 `ni` 输入样本，应保留为校准失败；它们不能唯一确定系统窗口映射偏移的原因，也不能证明引擎发生性能回退。下一版准备阶段与触摸协议的调整仍待重新校准和复验，方法建议或代码完成不等于测量通过，本页不据此声明性能收益。

本次 `local-run` 的最终保护核验返回码为 0，记录原目录 380 个文件、25 个目录未变。before raw 的 5 项、after raw 的 6 项恢复记录均为 `restored`，覆盖权限、手势观察器、窗口回调、事件采集与连接等探针资源；wrapper 没有提供 `cleanup_complete`，不能将这些记录扩展为全部设备设置已恢复的结论。

### v3 设置校准：上传失败与同版本复跑

首次 `settings-calibration-probes-v3` 为 `calibration_only=true`、`measurement_phase=calibration`、每侧计划 1 个 trial 的运行。向设备上传完整 fixture 时出现 `remote write failed: No space left on device`，结果 `status=failed`、`samples=[]`；设置行为尚未开始采样，不能记为设置回归，也没有可用于性能比较的样本。

该次 start 与 finally 的受保护源目录核验均通过；`cleanup_complete=true`，原默认输入法、屏幕超时、硬键盘显示输入法设置和最终原目录核验四项均为 `restored`。此处的准备失败和恢复凭据与前一节的节拍失败分别登记。

执行者另记载：核对三份旧运行登记的远端上传路径及冻结 fixture SHA-256 `29fcf7a2f29b847d9e4d582e2e2e03698be7dc32397f814d5bfd1d42d884d316` 后，只清理了三份旧上传副本，合计约 2.12 GiB；本地失败日志、raw 和冻结 fixture 保留。该项属于执行者的清理操作记录，不是本页新增的设备实测。后续复跑的临时上传清理结果另记如下。

随后 `settings-calibration-probes-v3-2` 使用同一组生产 APK、AndroidTest APK 和 v3 探针复跑，两侧各 1 个 trial，共 2 个样本，均为 `passed=true`、`probe_status=complete`、instrumentation 返回码 0；整组 `status=complete`。该批仍为 `calibration_only=true`、`measurement_phase=calibration`、`trace_mode=no-trace`，只登记校准通过，不能替代正式每侧 3 个独立进程的测量与统计。start、before-end、after-end、finally 四次保护核验均通过；`cleanup_complete=true`，临时 fixture 上传副本及四项设备／保护恢复记录均为 `restored`。首次上传失败继续保留，单批校准成功也不覆盖节拍失败或全部跨应用／原生会话矩阵。

## 2026-12-09 补充：v4 节拍正式运行与 v3 控制面失败

以下为后续批次，保留上文各版本当时的失败与校准状态。生产源码仍为 before `130d14bc4631acc55663011d888833c73539f5f7`、after `66f822ec7b68d481d3974299fb04357636bc432e`，两侧主 APK、共享预设和冻结 fixture 身份不变；这些记录不能继承到后来分类整理的分支 HEAD。运行仍为 `local-authorized`、`ci_baseline_eligible=false`、`original_p0_complete=false`，普通产品 `input_diagnostics_enabled=false`。

### v4 身份与校准边界

v4 节拍仍使用 `fixed_cadence_100ms_input_manager_async_cached_targets_v2`，目标与接收观察策略沿用 v3，新增准备策略 `first_cache_sync_input_transactions_noarg_v1`。它在首次目标缓存前调用一次无参数 `UiAutomation.syncInputTransactions()`；`barrier_status=returned` 只记录调用返回，`internal_wait_status=unknown`、`input_mapping_guaranteed=false`，不能据此宣布内部等待成功或输入映射已经正确。

| v4 节拍身份 | SHA-256 |
| --- | --- |
| before AndroidTest APK | `a804c00589acad4743aa2dbc9b0946c6242cc32f6e78eea960815bab24aeb84d` |
| after AndroidTest APK | `425e1df6282c3a8f2a486341725e913eb34ae2402013426e34f3a20f7197f093` |
| 节拍探针 | `43e2ba916de749c174f56f8a0fbd435bc38380b6c707e29b5d8978a6faa63e65` |
| 产品 manifest | `2b3591eafef903704df63b3f88448f09b094f44cf69897388e29fd0e6813e0af` |

`cadence-calibration-probes-v4` 的 run-manifest 为每侧 1 个 trial、`profile=false`；两侧各完成 6 轮，子流程返回 0、`passed=true`、`subset_execution_complete=true`。这两份校准记录独立保存，不补入随后正式运行的失败位置，也不与 v2／v3 或正式首轮／热态数据混算。控制面正式运行与设置／导入校准仍使用此前 v3 的两份 AndroidTest APK 和控制面探针 `43c5d4dd5e13ac522bd7a08ad9b0ec0c150619d8e8410899e9133b0e3dcba91e`，不能把 v4 节拍身份套给控制面样本。

### v4 正式运行：五个进程完整，第六个首轮失败

`measurement-cadence-probes-v4` 的 run-manifest 计划每侧 3 个独立进程、每进程 6 轮，`profile=false`。before 的 3 个进程共 18 轮完整，after 前 2 个进程共 12 轮完整；这五份结果均为 `status=complete`、`model_mapped=true`，各自有 round 1–6 的计时记录。after 第 3 个进程在首轮 `dispatch_n` 失败，`rounds=[]`，错误为 `java.lang.IllegalStateException: Round 1 missing n dispatch`；整组子流程返回 1、`passed=false`、`subset_execution_complete=false`。

按每个新进程第 1 轮为首轮、其余 5 轮为热态的既定口径，当前可用首轮为 before 3／after 2，热态为 before 15／after 10；不是双侧各 18 轮完整对照。第六个进程的失败必须与五个成功进程并列保留，不能用校准、重试或零值替补，也不能只统计成功子集就宣称正式对照通过。

失败 raw 中，`n` 的窗口 DOWN／UP 和实际接收者均未观察到，dispatch 时间为 0。`i` 虽然有窗口回执，但 DOWN／UP 的 `mapping_delta_xy[1]` 分别为 150／99 px，`window_local_hit=false`；旧 `geometry_valid` 与窗口、token、目标几何、decor 几何的缓存一致性字段仍为 true。实际 DOWN／UP 接收者均是标注“剪贴板”的 `ToolButton`，`expected_receiver=false`、`inside_receiver=true`、`cancelled=false`。这不是有效的 `ni` 输入，不能将缺失回执写成零延迟，也不能据此唯一归因到系统映射时序或引擎回退。

准备成本按 raw 的 `elapsedRealtimeNanos` 相减保留如下，单位 ms。最后一行是失败进程，也保留在同一表中；这些区间互有包含关系，不应逐列相加，亦不是 compositor 首次呈现时间。

| 进程 | PID | sync 调用 | 目标缓存 | sync 返回至首键注入 | host 启动至首键注入 |
| --- | ---: | ---: | ---: | ---: | ---: |
| before 1 | 15544 | 43.0148 | 1937.7447 | 1968.2366 | 6357.0960 |
| before 2 | 15780 | 850.7304 | 63.2591 | 92.0584 | 7856.2188 |
| before 3 | 16056 | 183.4668 | 153.5847 | 185.5025 | 7492.1147 |
| after 1 | 16393 | 312.6916 | 587.4140 | 627.2562 | 6793.7867 |
| after 2 | 16633 | 488.0924 | 514.1610 | 548.3099 | 7629.5143 |
| after 3（失败） | 16884 | 51.8927 | 1851.7071 | 1879.9380 | 6292.4735 |

成功的 before 1 从 sync 返回到首键注入为 1968.2366 ms，长于失败 after 3 的 1879.9380 ms，因此较长间隔并非已证明的唯一原因。不能删去 sync、缓存和宿主启动准备成本后声称启动变快；当前样本不支持全面性能收益或稳定尾延迟结论。

v4 校准与正式 wrapper 的最终保护检查均返回 0，记录原目录 380 个文件、25 个目录未变。校准两份 raw 各 5 项、正式五份成功 raw 各 5 项、失败 raw 6 项探针资源恢复均为 `restored`。两个 wrapper 均没有 `cleanup_complete` 字段，不能将资源恢复记录扩大为全部设备设置恢复的证明。

### v3 控制面正式运行：第二应用成功，返回原应用失败

`control-formal-probes-v3` 明确为 `calibration_only=false`、`measurement_phase=measurement`、`trace_mode=no-trace`，计划每种方法每侧 3 个 trial。实际只产生 before 第 1 次 `settingsPreviewAndApplicationRoundTrip`，PID 18475，`probe_status=failed`、`passed=false`；instrumentation 进程返回 0 不改变探针失败的判定。该批 after、其余设置 trial 及正式 import 均未执行。

该样本的 SubMode 预览已观察到，`preview_preserved_runtime_raw_json=true`；`second-package-editor` 为 `status=observed`，有计划测试文本的编辑器结果和 commit，第二应用并未失败。两次 commit 分别对应起始输入和第二应用输入，不能当作返回原应用成功。随后 `after-application-return` 仅留下 `before_state`／`before_structure`，返回 BenchHost 的 `input_session=14`、`is_ready=true`、`accepts_input=true`；接下来的 n／i 实际 DOWN 持续分别为 21.718／21.429 ms，但两键的窗口 DOWN／UP 均为空、dispatch 均为 0，实际去向未知。失败栈对应返回阶段的 `typeNi` 调用；不能沿用旧 v2 校准的“第二应用首键失败”定位，也不能从公共 ready 推断触摸已经投递。

原始事件、FrameMetrics 与 draw 记录的 omitted 计数均为 0；失败 raw 未导出 `app_editor_edits`／`app_editor_draws` 数组，不能补写第二应用的编辑／绘制延迟。8 项内部恢复均为 `restored`，`recovery_complete=true`；外层 start、before-end、finally 保护检查通过，独立比较 start／finally 的 380 份文件摘要与 25 个目录也完全相同。外层 5 项 cleanup 均为 `restored`、`cleanup_complete=true`，其中包括本次临时 fixture 上传副本的清理。

### 设置和导入的单 trial 校准仍单独保留

| 校准批次 | 实际覆盖 | 结论边界 |
| --- | --- | --- |
| `settings-calibration-probes-v3-2` | 两侧各 1 个 trial、各 9 次有效触摸，均 complete；身份与上文同版本复跑一致。 | 校准通过，不能替代后来失败的正式设置返回阶段或每侧 3 进程统计。 |
| `import-calibration-probes-v3` | 两侧各 1 个 trial、各 18 次有效触摸，均 complete；合成导入 payload 为 128 MiB（134217728 bytes）、seed 20261208。两侧导入阶段的 `touch_api_overlap_count` 与 `touch_valid_dispatch_api_overlap_count` 均为 12。 | 证明这两次校准出现有效窗口触摸与 API 区间重叠；不等于 native owner 占用测量，也不代表正式导入或完整并发矩阵通过。 |

这两批均为 `calibration_only=true`、`measurement_phase=calibration`、`trace_mode=no-trace`。各自的 start、before-end、after-end、finally 保护检查通过，外层 5 项 cleanup 均为 `restored`、`cleanup_complete=true`；导入两份 raw 也各自记录 `recovery_complete=true`。早先 v2 导入重叠为 0 的 incomplete 记录继续保留，不能改写成首次已有有效覆盖。

下一版 v5 在本次记录中仅列为待验证。尚无可在本页登记为通过的 v5 校准、完整正式对照或性能收益；后续产物和结果必须按各自身份单独核验，保留失败及准备成本。

## 配置／主题／布局正式对照

`config-probes-v2` 已完成：`calibration_only=false`、`measurement_phase=measurement`、`trace_mode=no-trace`，普通产品诊断字段关闭。before 与 after 各 3 个独立进程，每个进程 12 次有效触摸；六个样本均 `passed=true`、探针 `status=complete`、恢复完成。进程 PID 分别为 before 25134／25458／25768、after 26610／26924／27239。此节使用新版控制面探针及测试 APK 身份，主 APK 仍为上文历史测量字节。

### 请求至正确内容 PreDraw 的观测耗时

单位为 ms。数值取各 stage 的 `request_to_observed_predraw_ns / 1,000,000`，即请求时间到探针观测到正确内容的 PreDraw 回调时间。候选阶段从自身的请求点计时，不能与首键注入开始等同。PreDraw 在呈现之前发生，这些数值不是 compositor presentation 或输入到光子时间；FrameMetrics 的 `dropped_reports` 表示遗漏报告，不能当掉帧数。

| 阶段 | before 1 | before 2 | before 3 | after 1 | after 2 | after 3 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 初始候选内容 | 19.2811 | 18.6583 | 15.3040 | 16.4032 | 7.1133 | 3.4913 |
| 无变更刷新（no-change） | 2.1863 | 6.2659 | 6.5853 | 4.3729 | 19.6660 | 3.1793 |
| 布局文件原子替换 | 33.6069 | 40.1026 | 37.5287 | 31.1597 | 72.0493 | 570.8981 |
| 替换后的候选内容 | 7.2098 | 5.0721 | 14.4763 | 5.9786 | 14.1981 | 9.4559 |
| 布局 profile 切换 | 30.4673 | 34.4258 | 35.2642 | 40.4941 | 33.6683 | 42.1263 |
| profile 切换后的候选内容 | 15.1015 | 15.0209 | 13.7406 | 7.0592 | 16.7736 | 6.2517 |
| 主题切换 | 91.7346 | 109.6705 | 101.0313 | 108.8453 | 96.0989 | 95.9474 |
| 主题切换后的候选内容 | 6.7517 | 12.1125 | 4.7886 | 4.0594 | 6.2066 | 17.4242 |

after 第三进程布局原子替换的 570.8981 ms 为有效样本，原样保留。每侧只有 3 个进程、每个阶段每进程一个观测，不能由此建立稳定尾延迟分布；不将校准、其它候选阶段或同进程触摸混作更多独立样本。阶段表现有升有降，本组不支持整体提速结论。

### 查询、回调和结构快照

下表是各阶段末的原始计数快照；六个进程在同一阶段读到的值均相同，因此用 before 1／2／3 与 after 1／2／3 三元组保留逐进程对照。快照不能相加当作阶段独立次数，也不能将 `provider_file_queries` 当作解析次数。

| 阶段 | provider_file_queries：before | provider_file_queries：after | layout_callbacks：before／after | theme_callback_count：before／after |
| --- | --- | --- | --- | --- |
| 无变更刷新 | 110／110／110 | 110／110／110 | 0／0／0；0／0／0 | 此阶段未记录 |
| 布局文件原子替换 | 119／119／119 | 119／119／119 | 1／1／1；1／1／1 | 此阶段未记录 |
| 布局 profile 切换 | 130／130／130 | 130／130／130 | 1／1／1；1／1／1 | 此阶段未记录 |
| 主题切换 | 178／178／178 | 178／178／178 | 1／1／1；1／1／1 | 5／5／5；5／5／5 |

结构比较只在同一进程的阶段前后进行，不跨进程比较 identity 的整数值。下面的模式在 before 三进程和 after 三进程全部一致；各候选观察阶段也未改变其前后结构。

| 阶段 | InputView identity | raw JSON identity | layout_cache 大小与条目 identity | watcher 目录／订阅数 |
| --- | --- | --- | --- | --- |
| 无变更刷新 | 前后一致 | 前后一致 | 2 → 2，条目 identity 一致 | 4／5 → 4／5 |
| 布局文件原子替换 | 前后一致 | 发生变化 | 2 → 1，条目 identity 变化 | 4／5 → 4／5 |
| 布局 profile 切换 | 前后一致 | 发生变化 | 1 → 1，条目 identity 变化 | 4／5 → 4／5 |
| 主题切换 | 发生变化 | 前后一致 | 1 → 1，条目 identity 一致 | 4／5 → 4／5 |

这组观测没有显示 before／after 的查询或回调计数差异，也没有提供 parse 计数。identity 的变化或保持只说明所取快照的对象关系，不能等同于解析次数、分配次数或全部视图重建次数；watcher 数量稳定也不能单独证明监听器对象没有重建。内置亮／暗主题切换未覆盖绑定自定义字体／图标内容替换，导入 stage／owner 区间、完整设置入口、native 会话 identity 和诊断事件仍不在本组覆盖内。

正式运行的 start、before-end、after-end、finally 四次受保护源目录检查均通过；`cleanup_complete=true`，所有清理／恢复项均为 `restored`。这些结果证明本组配置场景完成及记录的状态恢复，不将其扩展为管理并发、固定节拍或整体交付验收。

## 2026-12-09 复核：v5 正式节拍与 v2 独立门禁

本节登记后来完成的 v5 批次；上文 v2／v3／v4 的失败、单 trial 校准及当时的“待验证”记录继续保留。生产源码仍为 before `130d14bc4631acc55663011d888833c73539f5f7`、after `66f822ec7b68d481d3974299fb04357636bc432e`，主 APK、预设子模块、冻结 fixture 与本页原身份一致。新探针的结果不能继承到后来整理的 v3 分支或新构建；下述独立 JVM 门禁另按实际 v2 源码 SHA 登记。

### v5 固定身份与采集范围

| v5 身份 | SHA-256 |
| --- | --- |
| before AndroidTest APK | `c6e3ab8a365d48ce3387901548506fcda889080adb46483281c97ea9b9fe2b14` |
| after AndroidTest APK | `c14f3b6d340ed36bbd82982523dc3f7f0fbef5623495b0012d2215f3a196e228` |
| 节拍探针 | `e18d6a87c53f0b3f34252333acf9c4e746cfe21c493ca70e73b4ab23037f4acc` |
| 控制面探针 | `d5ed91d883469046039f82adc6ecdd6611bf2dce8c16e853f5ee6d77646632b2` |
| 产品 manifest | `ae1993479e65645781b8068a6e3985273f03c15395c9d572782792341063591e` |
| 源码与探针 provenance | `66319241d26a45acc94668ead690f98fecf424e10da42f6552e71742b7b1be58` |

四份 APK 与两份冻结探针的文件摘要均与 manifest 相符。节拍协议仍为 `fixed_cadence_100ms_input_manager_async_cached_targets_v2`；v5 准备策略为 `post_setup_sync_input_transactions_and_immutable_validation_v1`：先完成目标缓存与观察器安装，在非主线程同步一次，再对不可变缓存校验一次。六份 raw 的 `barrier_status=returned`、`validation_status=unchanged` 均有记录；`internal_wait_status=unknown`、`input_mapping_guaranteed=false` 仍然适用，正常返回与缓存未变均不保证实际输入映射。

`measurement-cadence-probes-v5` 的 before／after 各 3 个独立进程、各 18 轮完整；六份 raw 均为 `status=complete`、`model_mapped=true`，round 恰为 1–6，子流程返回 0、`passed=true`、`subset_execution_complete=true`。每份有 18 次触摸和 36 条窗口 DOWN／UP 回执；其中 n／i 共 12 次触摸要求被动手势接收者验证，对应 24 条实际接收者回执，6 次候选点击只按窗口与几何证据验证，不宣称也具备被动手势接收者覆盖。未发现缺失窗口分发、无效窗口命中或错误的字母键接收者；事件 omitted 计数均为 0。

该批 `profile=false`、`input_diagnostics_enabled=false`，仍为 `local-authorized`、`ci_baseline_eligible=false`、`original_p0_complete=false`。它完成的是固定节拍子流程；不能由此推导控制面正式场景、完整 P0、最终设备门禁或 CI 已完成。v4 的第六进程失败独立保留，不由 v5 成功覆盖。

### v5 首轮与热态的描述性对照

下表单位均为 ms，列出每组所有观测的中位数与最小–最大值，不筛掉不利样本。首轮取每个新进程第 1 轮，每侧 n=3；热态取同一进程第 2–6 轮，每侧 n=15，来自 3 个进程，不是 15 个独立进程。首轮不是操作系统页缓存冷态。此处不估计稳定 p95／p99；样本量和单设备覆盖不足以支持稳定尾延迟结论。

以候选为起点的指标从该次选中候选的 UP 开始，不能称作从最初 n／i 输入到完成；n、i 各自的注入与分发指标另列。host onDraw 与本页其它 PreDraw 都是 CPU 侧回调，不是 compositor 呈现或触摸到光子时间。

**进程首轮（每侧 3 轮）**

| 指标 | before 中位数（最小–最大） | after 中位数（最小–最大） |
| --- | ---: | ---: |
| 候选实际注入 UP → IME dispatch UP | 1.0623（0.3873–10.8930） | 6.5521（0.7613–14.1410） |
| 候选 IME dispatch UP → commit collector | 12.1066（11.4762–13.1911） | 14.5734（10.2213–22.4746） |
| 候选 IME dispatch UP → 编辑器 InputConnection | 37.3968（18.7432–41.3699） | 33.5301（14.8595–34.3853） |
| 候选 IME dispatch UP → 编辑器文本变化 | 43.0857（27.7790–49.6028） | 35.8708（17.1578–37.4215） |
| 候选 IME dispatch UP → host onDraw | 56.8904（39.0904–60.1386） | 47.1023（29.6054–52.0837） |
| n dispatch UP → preedit collector | 36.5767（31.6977–44.2120） | 46.1493（41.5927–51.8460） |
| i 计划 UP → dispatch UP | 13.6214（7.3728–16.7335） | 17.1902（8.7082–26.7253） |
| i 实际注入 UP → dispatch UP | 8.5411（3.1106–13.6267） | 12.0861（5.2583–21.7690） |
| i 的 UP 提交迟到量 | 4.2622（3.1068–5.0803） | 4.9563（3.4499–5.1041） |

**同进程热态（每侧 15 轮）**

| 指标 | before 中位数（最小–最大） | after 中位数（最小–最大） |
| --- | ---: | ---: |
| 候选实际注入 UP → IME dispatch UP | 8.9194（0.6064–34.3180） | 7.7110（0.5393–19.6114） |
| 候选 IME dispatch UP → commit collector | 3.6279（2.7910–6.7897） | 3.3404（2.0813–8.3250） |
| 候选 IME dispatch UP → 编辑器 InputConnection | 6.4740（3.5441–49.5573） | 5.3327（3.7165–34.6380） |
| 候选 IME dispatch UP → 编辑器文本变化 | 7.1843（3.9493–50.0605） | 7.0844（4.5013–35.0923） |
| 候选 IME dispatch UP → host onDraw | 20.1810（9.3787–52.9327） | 14.3004（5.6890–36.4476） |
| n dispatch UP → preedit collector | 6.7140（5.4537–25.3473） | 7.1477（4.6949–27.1887） |
| i 计划 UP → dispatch UP | 16.2179（2.8809–393.8938） | 10.6007（3.7575–460.1217） |
| i 实际注入 UP → dispatch UP | 11.1979（0.4842–389.7464） | 7.9677（0.5242–458.3633） |
| i 的 UP 提交迟到量 | 3.7300（1.7490–6.6310） | 3.1126（1.7481–6.4297） |

结果有好有坏：候选 UP 至 host onDraw 的中位数下降，但首轮 commit collector 中位数从 12.1066 升至 14.5734 ms、最大值从 13.1911 升至 22.4746 ms；热态 collector 中位数从 3.6279 降至 3.3404 ms，同时最大值从 6.7897 升至 8.3250 ms。热态 i 实际注入至分发的最大值也从 389.7464 升至 458.3633 ms。以上只能作这一批次的描述性对照，不支持全面提速或稳定尾部改善，也不能单独归因于 P1、P2 或 P3。

### v5 六进程完整准备成本

以下全部取正式六进程 raw，单位 ms；“排队／执行／返回”依次为主线程进入前等待、主线程工作、工作完成至调用方返回。缓存、主线程阶段及端到端区间可能互相包含，不应逐列相加。这里没有以校准的短间隔替代正式准备成本。

| 进程 | PID | 目标缓存 | 目标设置：排队／执行／返回 | sync 调用 |
| --- | ---: | ---: | --- | ---: |
| before-1 | 22196 | 297.3104 | 293.6056／10.4502／2.1989 | 597.6402 |
| before-2 | 22427 | 2673.3254 | 2671.0401／5.2513／0.0662 | 87.5042 |
| before-3 | 22672 | 162.3832 | 160.6248／12.3728／0.0961 | 86.5010 |
| after-1 | 23034 | 188.0097 | 185.4397／9.0932／0.1201 | 312.4195 |
| after-2 | 23270 | 251.3360 | 248.8868／9.4263／0.4295 | 56.4720 |
| after-3 | 23501 | 217.0174 | 213.7307／8.9322／0.9415 | 115.3947 |

| 进程 | 不可变校验：排队／执行／返回 | 校验主线程完成至首键注入 | sync 返回至首键注入 |
| --- | --- | ---: | ---: |
| before-1 | 42.8534／0.1688／4.2565 | 29.5885 | 74.5457 |
| before-2 | 588.7842／0.1523／0.3898 | 24.5653 | 613.6890 |
| before-3 | 564.3553／0.1985／0.1107 | 27.8694 | 592.6299 |
| after-1 | 569.1985／0.2656／0.1041 | 26.1253 | 595.7339 |
| after-2 | 586.7085／0.1807／0.5055 | 24.5446 | 611.6039 |
| after-3 | 15.3806／0.2332／0.0759 | 25.0733 | 41.2395 |

| 进程 | host 启动至首键注入 | host 启动至首 commit | replay 开始至首键注入 | replay 开始至首 commit | 首键注入至首 commit |
| --- | ---: | ---: | ---: | ---: | ---: |
| before-1 | 6813.9098 | 7877.4125 | 6906.6221 | 7970.1248 | 1063.5027 |
| before-2 | 8852.1633 | 9908.5976 | 8992.5997 | 10049.0340 | 1056.4343 |
| before-3 | 6473.4049 | 7559.9099 | 6564.2396 | 7650.7446 | 1086.5050 |
| after-1 | 7630.0952 | 8495.0054 | 7747.3085 | 8612.2187 | 864.9102 |
| after-2 | 7751.5773 | 8849.7305 | 7907.9653 | 9006.1185 | 1098.1532 |
| after-3 | 6938.1601 | 8546.7901 | 7025.2554 | 8633.8854 | 1608.6300 |

例如 before-2 的目标设置排队为 2671.0401 ms，校验排队为 588.7842 ms，sync 返回至首键为 613.6890 ms；after-1 的校验排队为 569.1985 ms，sync 返回至首键为 595.7339 ms。这些延迟仍在正式样本内，不能只摘取校验执行时间，也不能用校准间隔宣布准备或启动变快。

六份 raw 各 5 项探针资源恢复均为 `restored`。wrapper 最终受保护源目录检查返回 0，记录 380 个文件、25 个目录未变；wrapper 没有 `cleanup_complete` 字段，因此这里不把探针资源恢复扩展为全部设备设置恢复的证明。

### v5 控制面：校准通过，正式设置与导入分别失败

控制面准备策略为 `per_show_cache_observers_sync_noarg_validate_v1`。`control-calibration-probes-v5` 使用同一 v5 身份，以 `calibration_only=true`、`measurement_phase=calibration`、`trace_mode=no-trace` 执行设置与导入，两侧每方法各 1 个 trial，共 4 个样本，均 `passed=true`／`probe_status=complete`；整组 `subset_execution_complete=true`。两份导入校准的 `touch_valid_dispatch_api_overlap_count` 均为 12，只证明有效触摸 DOWN 落在 API 请求至完成的区间内，不证明 native stage／owner 占用重叠。该校准不补入下面任一正式失败。

`control-formal-probes-v5` 为 `calibration_only=false`、`measurement_phase=measurement`，每方法每侧计划 3 个 trial。实际仅 before 设置 trial 1、2 完成，各 9 次有效窗口触摸，返回应用阶段也 observed；before trial 3（PID 29015）失败，整组 `subset_execution_complete=false`。第三次的 `second-package-editor` 已 observed 并有 commit；`after-application-return` 的 session 14、ready 与准备校验均有记录，该次 sync 正常返回耗时 209.4167 ms，但 n／i 的窗口 DOWN／UP 均为空、dispatch 均为 0，实际去向未知。n 的实际 hold 为 21.3620 ms，报错为 `Touch dispatch missing`；不能将未分发默认值 `geometry_valid=false` 解释为已经测得几何偏移。该批 after 与 import 未执行，instrumentation 返回 0 也不改变探针失败的判定。

随后独立的 `import-formal-probes-v5` 在 before trial 1 的 `showHost` 准备阶段失败，错误为 `java.lang.IllegalStateException: Timed out after 30000 ms waiting for BenchHost IME binding`。raw 中 `sync_call_count=0`、`letter_preparations=[]`、`stages=[]`、`touches=[]`，首键与 commit 时间均为空；导入 API 和键入尚未开始。它属于宿主绑定准备失败，不能归类为管理 API 阻塞，也不能填作零耗时或并发通过。两个正式批次的失败分别保留，校准与新代码构建均不能替代正式 settings／import 缺项。

v5 校准有 start、before-end、after-end、finally 四次源保护通过；两个正式失败批次各有 start、before-end、finally 三次保护通过。三个 wrapper 的外层 5 项 cleanup 均为 `restored`、`cleanup_complete=true`。正式设置三份 raw 各 8 项内部恢复均 restored；失败样本事件／FrameMetrics／draw 的 omitted 计数均为 0。其 start／finally 的 380 份文件摘要及 25 个目录另经逐项比较一致。独立导入失败仅执行并恢复了 1 项 input presentation preferences，`recovery_complete=true`，不能借用其它样本的内部恢复项。

### 已执行的 v2 独立 JVM 门禁

分类验证记录绑定代码基线 `4fa86c3607a7c5411ca647726f3c52c99ceaa369`，逐套 JUnit XML 汇总与实际执行日志一致。下列每套失败、错误、跳过均为 0；上游功能回归是在联合验证点执行的既有 PNG／图标／主题测试，不把它称作上游基线提交自身的测试。

| 验证范围 | 实际源码完整 SHA | 实际执行项数／XML 报告数 |
| --- | --- | ---: |
| P1 即时读取／展示 | `212816cff0a5a8ea76931f5eefc4214ca662e04c` | 51／7 |
| P2 导入／维护 | `9884a4570344cdbb743fad47443748d19a341ef9` | 82／5 |
| P2 ProfileArchive | `9884a4570344cdbb743fad47443748d19a341ef9` | 11／1 |
| P3 配置／候选重建 | `c6b28414535ac3d1936d640f42bd2891d3480019` | 55／5 |
| 联合点上游 PNG／图标／主题回归 | `eb2263c664ba9decadf5b11a9afeba63e1c70b60` | 49／5 |

P1 首次 PowerShell 标量任务参数调用失败、没有执行测试的日志继续保留；P2 ProfileArchive 的先前 `FROM-CACHE` 尝试也单列保留，上表 11 项来自随后实际执行的日志与报告。新 v3 探针整理、分支 HEAD 或新 APK 构建须另行核验，不能继承这些 v2 门禁或旧生产 APK 的测量；本节不改写冻结提交映射，也不声明最终 CI、推送、PR、合入或发布完成。

## 范围收口与后续设备复核（2026-12-09）

### 实现范围、P4 决定与既有跨应用覆盖

后继范围比较已核对：`53aafd45625d86e5cfad8c7c71c036b29a7c6871` → `b7687543fe95b8e228d51bea4c753a332d37b280` 只变更普通前端 AndroidTest；v2 P1／P2／P3 → 各自 v7 分支仅变更该 AndroidTest 和两份专用性能探针，生产与 JVM 范围不变。此结论说明受测范围保持一致，实际执行身份仍为前述 SHA。历史性能 after `66f822ec7b68d481d3974299fb04357636bc432e` → v7 联合点另有上游 inline PNG 等生产改动，范围比较明确不等价，故旧性能数值不归属 v7。

P1 即时读取／一致展示、P2 导入暂存与取消清理、P3 配置完成事件／候选重建的实现及对应 JVM 范围已完成。上节 P1 51 项、P2 82＋11 项、P3 55 项继续绑定实际 v2 执行 SHA；全量 3,629 项／434 份 XML 与性能工具 181 项继续绑定实际执行源码 `53aafd45625d86e5cfad8c7c71c036b29a7c6871`。后继仅 AndroidTest／专用探针改动的源码范围比较独立登记，不能将执行 SHA 换成后继 HEAD，也不把这些结果当作最终设备或 CI 通过。P2、P3 仍是基于 P1 的兄弟分支，联合测量点不替代各自交付与验收。

本轮跨应用目标是保持既有单会话生命周期契约。已有回归组合覆盖 program／session 的跨应用复用与 ASCII 策略、临时 inline ASCII／preedit 清理，以及非空 composition 切换 editor epoch 后清空、随后只提交一次；票据／取消队列与候选选择队列的实际 JVM 回归另有记录。真实双包控制探针覆盖已提交文本后切换、设置与 SubMode 预览、第二包输入和返回时文本／方案保留，v6 校准两侧各 1 trial 完成这些路径；它不等于同一条真实双包非空 composition 的全组合矩阵。保留正式回程和现有设备门禁的完成要求，不新增该全组合矩阵或更广泛采样作为本轮门槛。

P4 本轮不扩大 InputView、候选渲染或布局职责拆分：当前证据没有把剩余成本归因到可支持大拆收益的具体职责。原六份正式配置样本显示 no-change 保留 raw／InputView，atomic／profile 更新 raw 但保留 InputView，theme 保留 raw 而重建 InputView；双侧均为 4 个监听目录、5 份订阅，provider 累计查询 110／119／130／178、layout 累计回调 0／1／1／1。结构相同并不证明 parse 减少、热点消失、CPU 为 0 或 P3 获得性能收益；after 第 3 进程 layout atomic 的 570.8981 ms 不利长尾继续保留。这个范围决定不要求新增 trace 才能成立；后续若证据定位了具体职责，再另行规划。

### v5／v6 失败历史与 v7 普通前端通过

| 普通设备批次 | 实际执行源码 | 已核对结果 |
| --- | --- | --- |
| v5 菜单单方法 | `f747adb3219be93aef673f35ee46cfd4d67bad04` | 1 项执行、1 通过，`full_gate=false`；不能替代整套门禁。 |
| v5 整套 | `f747adb3219be93aef673f35ee46cfd4d67bad04` | 67 项执行、66 通过、1 失败；`symbolKeysAndPopupsUseRimePunctuation` 报 `Original keyboard did not settle key '。'`。 |
| v6 整套 | `6d46a30f16585a72c8b5a15d3dce981afde9e8aa` | 67 项执行、66 通过、1 失败；标点方法通过，`candidateActionMenuCannotOutliveItsEditor` 在菜单打开前发生 producer context 不匹配。 |
| v7 整套 | `b7687543fe95b8e228d51bea4c753a332d37b280` | 67 项执行、67 通过，`full_gate=true`；原始 instrumentation、保护与恢复记录均完整。 |

v6 断言原文为 `Displayed candidates must keep their producer context expected:<CandidateActionContext(inputSession=289, version=859)> but was:<CandidateActionContext(inputSession=289, version=857)>`；双方 session 同为 289，是显示版本 859／857 不一致，须与 v3 的 epoch 4／6 取样缺陷分开。v5、v6 失败报告的 `instrumentation.test_count=0` 是缺少成功 `OK(N tests)` 汇总，并非没有执行；每份整套均有 67 个开始事件、66 个通过状态和 1 个失败状态。上述 v5／v6 三份报告的开始／结束保护及各 12 项 cleanup 均通过，`cleanup_complete=true`。

v5 主 APK／AndroidTest APK SHA-256 分别为 `2879654345a9874a01f4aa27e9a819a6f489bd10de26b92e7f690a6ff9f4f4a3`／`75eb207e2f07369b77aefdd721d0c5b76b8e69e6df35d3bc053ccfbedad63dd5`；v6 分别为 `e75904ddfd9250f633078189359e644e890c09a973c9a396cdd4c67ae048640d`／`7e635aea81243a5395d7e1859b3549bdbdbdc86a7c250ed8af898664a2724adc`，均与报告及实物摘要一致。

修正均限定 AndroidTest 准备条件：v5 把编辑器与 live epoch 放在同一 Main 观察中；v6 在原有五次稳定观察内一起解析实际标点 alias 与 bounds，避免一次暂缺视图就选中不存在的别名；v7 在原有 await 内于 Main 同时观察视图、显示 producer 与当前 producer，一致后选 anchor、执行原 ownership／session／context 断言并只打开一次菜单。owner 按键处理返回不保证 Main 已收集新候选事件，仅匹配候选文字不足以建立版本一致。v7 超时与断言未放宽，生产代码未改；这些准备条件修正随后通过了源码 `b7687543fe95b8e228d51bea4c753a332d37b280` 的完整普通前端复验。诊断文件保留其创建时的 `runtime_status=pending`，实际完成状态由下面独立设备结果提供。

v7 完整回归为 `full_gate=true`，67 个开始事件、67 个通过状态、原始汇总 `OK (67 tests)`，错误列表为空；开始／结束源保护与 12 项 cleanup 全通过，`cleanup_complete=true`。主 APK SHA-256 为 `47978bc068a434b8d34c4d7531692bacc204af3681af772e99f54e7242beaac5`，AndroidTest APK 为 `7d404f94e359c2d1d3ea88d71cb5e435d00b6464734ff7caad3e5966b27e6b24`，均核对了实物字节。此前 v3、v5、v6 的失败和各自执行身份继续保留；本次通过不补成正式控制面的缺失对照。

### v6 正式控制、断线批次及独立恢复

v6 设置正式批次仅 before 第 1 trial，第二包已观察到输入，返回原应用时 n／i 没有窗口回执；sync 正常返回和几何验证不能补成真实接收，实际去向未知，after 未运行。该批次 `subset_execution_complete=false`；开始／before-end／finally 三次源保护及五项外层 cleanup 均通过。

v6 独立导入正式的 before 第 1、2 trial 原始探针均 `complete`，instrumentation 各为 `OK (1 test)`，分别 36.286 s、39.286 s，每份有 18 次有效触摸。第 3 次在 fresh-process 准备时设备离线，没有有效 instrumentation／原始测量，after 未执行；before-end／finally 未能完成源核验，五项外层 cleanup 失败、`cleanup_complete=false`。最终 ledger 及前两份 sample 的 `passed=false` 保留 `Overall device/source recovery failed; see local-gaps-run.json`，整批失败，不能从前两份内部完成推导正式对照完成。

断线后独立恢复记录确认原 AVD、无数据清空，临时 fixture 清理和设置恢复已回读，保护校验退出码 0，380 个文件／25 个目录未变；原正式批次状态明确仍为 `failed`。这份恢复不补写原批次的 finally 或 cleanup 成功，也不证明设备退出的唯一原因。

后续 `import-formal-probes-v6-recovered-1` 为 `samples=[]`、`status=failed`、`subset_execution_complete=false`。ledger 直接异常为 `TypeError('data must be str, not NoneType')`；执行者另定位到前置 logcat 的 UTF-8 解码问题，二者分开记录。此次开始／before-end／finally 三次保护及五项 cleanup 全部成功，`cleanup_complete=true`；恢复成功没有增加性能样本。wrapper 后续仅将 logcat 按二进制留存原始字节、在人读文本中 replacement 解码，不改变输入／接收／比较协议。v7 诊断为独立观测，不能并入普通正式 pair 或回填任何失败样本。

### v6 固定协议正式导入完成

独立批次 `import-formal-probes-v6-recovered-2` 使用固定 v6 协议和旧生产源码 before `130d14bc4631acc55663011d888833c73539f5f7`／after `66f822ec7b68d481d3974299fb04357636bc432e`，`measurement_phase=measurement`、`calibration_only=false`、`trace_mode=no-trace`、`input_diagnostics_enabled=false`。两侧各 3 个新进程，PID 分别为 before 16802／17109／17417、after 18239／18544／18850；六份 raw 均 complete，instrumentation 返回 0、每份 18 次有效触摸，samples 全部 passed、errors 为空。

本次四次源保护（start／before-end／after-end／finally）与五项外层 cleanup 全通过，`cleanup_complete=true`、`subset_execution_complete=true`，`original_p0_complete=false`。它完成了普通正式导入这一子流程；此前断线批次及 recovered-1 零样本失败保留，校准、诊断和独立恢复不并入统计。API 请求到完成只表示应用层区间，不识别 native owner 或导入内部阶段，不从完成状态推导输入性能收益。

每份 raw 的 5 个 stage 均 observed、3 项内部恢复 restored，event／frame／draw 省略数均为 0。每个进程有 18 次有效触摸、36 份有效窗口回执，实际 DOWN→UP 保持不少于 20 ms；其中 API 区间内计划注入的 12 个 n／i DOWN 全部有效，首个计划 DOWN 为 request＋10 ms，计划节拍 100 ms。以下单位均为 ms；最后两列只统计该进程 API 区间内这 12 次触摸的实际 DOWN 注入→IME dispatch，不是 candidate UP→commit，也不将 36 次触摸当作 36 个独立进程。

| 产品／trial | PID | 导入 API 请求→完成 | 归档准备 | 12 次 DOWN→dispatch 中位数 | 12 次 DOWN→dispatch 最大值 |
| --- | ---: | ---: | ---: | ---: | ---: |
| before 1 | 16802 | 4277.036778 | 5127.159694 | 4.695837 | 23.801222 |
| before 2 | 17109 | 5144.650557 | 5590.057119 | 1.852203 | 10.483977 |
| before 3 | 17417 | 4734.717142 | 4722.209294 | 14.121019 | 248.229655 |
| after 1 | 18239 | 5284.622700 | 5730.272928 | 14.147071 | 52.417991 |
| after 2 | 18544 | 5211.542663 | 5221.410619 | 24.571948 | 92.848574 |
| after 3 | 18850 | 5516.577478 | 5156.693419 | 15.440717 | 107.891566 |

三进程 API 区间中位数为 before 4734.717142（范围 4277.036778–5144.650557），after 5284.622700（5211.542663–5516.577478）；after 更大，不能称整体提速。归档准备中位数分别为 5127.159694（4722.209294–5590.057119）和 5221.410619（5156.693419–5730.272928）。六个进程的 API／归档区间从原始纳秒时间戳复算；触摸分发统计来自逐 raw 独立复核。样本量为每侧 3 个新进程，保留逐进程最大值，不外推稳定 p95／p99。

导入前首次输入与恢复原 profile 后输入分别统计，不能混作 API 内输入延迟或一组冷／热态。各列起点均为该阶段 candidate select 的实际 IME dispatch UP；collector 终点为事件采集时刻，host commit／draw 为独立宿主记录，单位 ms，各侧 n=3：

| 阶段／终点 | before 中位数（范围） | after 中位数（范围） |
| --- | --- | --- |
| 导入前 collector | 24.409774（21.177336–27.203169） | 43.105866（24.056464–52.863173） |
| 导入前 host commit | 81.122781（46.237858–107.013396） | 86.467563（83.480636–137.356268） |
| 导入前 host draw | 92.880693（68.768886–143.442290） | 105.579689（94.092272–170.723215） |
| 恢复后 collector | 15.692866（14.148641–16.614601） | 19.185634（18.464125–51.376761） |
| 恢复后 host commit | 35.402928（18.223234–46.761483） | 47.009714（16.098054–56.343274） |
| 恢复后 host draw | 50.600252（36.715506–65.862103） | 61.774536（30.591338–66.764016） |

API 区间内按原始事件时间严格筛选，before 三份的非空 InputPanelEvent 都为 0；after 各有 12 个非空 InputPanelEvent 和 12 个 candidates=6 的 PagedCandidateEvent，首个 preedit 为“n”，最后为“ni ni ni ni ni ni”。after 首个非空事件距 API request 分别为 77.284482／78.850242／67.917067 ms；这只说明 collector 有组合态和候选更新，不是从某个键 dispatch 到响应或可呈现时刻，也不识别 native／owner 阶段。

准备成本也未排除：before 第 3 进程初次 sync 为 315.900465 ms、初次 show→首 commit 为 5684.706027 ms；after 第 2 进程恢复 show→首 commit 为 915.848989 ms。复核报告保留全部进程的 show、首键、首 commit、sync、主线程排队与输入前后 commit／edit／draw 明细。API 内没有新增 sync；sync 正常返回或 immutable validation 成功不证明窗口映射，命中由实际窗口回执另证。

每份宿主记录在导入前后各提交一个“你”，最终“你你”并有正确文本 draw；API 期间编辑器仍保留第一个“你”。12 次 API 内触摸不等于 12 次 commit，也不能据此认定丢字。API 时间重叠不等于精确 owner／native 阶段重叠，正确文本 draw 也不是 compositor 呈现时刻。


### v6 固定协议正式回程完成

独立批次 `settings-formal-probes-v6-recovered-1` 继续使用 v6 控制探针 SHA-256 `7a37501ac914c7b77d18af9c2b84e8b717114045a015079f629c86bc3b15685c`、`single_explicit_reorder_keep_editor_until_cleanup_v1` 回程策略，以及同一旧生产 before／after 源码。`measurement_phase=measurement`、`calibration_only=false`、`trace_mode=no-trace`、`input_diagnostics_enabled=false`；它与 v7 snapshot 诊断分开。

| 产品 | trial 1 PID | trial 2 PID | trial 3 PID | 每份有效触摸／样本状态 |
| --- | ---: | ---: | ---: | --- |
| before | 23258 | 23590 | 23914 | 9／passed，raw complete |
| after | 24747 | 25068 | 25387 | 9／passed，raw complete |

六份 instrumentation 均返回 0，错误列表为空；四次源保护（start／before-end／after-end／finally）与五项外层 cleanup 全通过，`cleanup_complete=true`、`subset_execution_complete=true`，`original_p0_complete=false`。此前 v3／v5／v6 的正式回程失败按原状态保留；本批完成不用于推断此前失败的唯一根因。逐 raw 回程断言、触摸回执和内部恢复已由独立复核确认。

独立复核完整解析六份 raw 与 30 份宿主／instrumentation／命令／sample 旁证：54/54 次触摸、108/108 份实际 IME DOWN／UP 回执有效；18 个 show-cycle 各一次 sync、36 个缓存目标 valid、72 个结构／可见阶段 observed。六次预览保留 live raw 并重建 preview；绑定按 Host→第二包→Host 切换，wanxiang 保持。三阶段各提交一次“你”，共 18 次产品 commit，其中 Host 12 次、第二编辑器 6 次；每份外部 Host 最终为“你你”，两次正确文本 draw 均存在。6×8=48 项探针内部恢复全成功，与四次源保护和五项外层恢复分别计数；事件／frame／draw 省略数均为 0。

以下均为 ms、每侧每阶段 n=3。首轮为本进程首次输入，第二包及回程为同一进程内后续阶段；trial 2／3 仍是新进程。show 从该 show-cycle 开始算起，包含启动、焦点、绑定、观察器与 sync；n／选的起点为实际注入 DOWN，commit 是测试事件采集、draw 是正确文本回调，不能与上节 candidate IME dispatch UP 的起点混用或当作屏幕呈现。

| 产品 | 阶段 | show→ready | sync | show→n | show→commit | show→draw | n→commit | n→draw | 选→commit | 选→draw |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| before | 首轮 | 3629.679 | 48.245 | 3663.758 | 4374.932 | 4438.390 | 711.174 | 774.633 | 87.352 | 165.844 |
| before | 第二包 | 2799.143 | 55.363 | 2845.207 | 3204.706 | 3228.967 | 383.106 | 407.367 | 43.024 | 67.286 |
| before | 回程 | 1574.552 | 70.242 | 1607.350 | 2002.033 | 2037.950 | 394.684 | 428.140 | 36.870 | 53.054 |
| after | 首轮 | 3538.032 | 56.555 | 3576.436 | 4228.765 | 4293.435 | 650.291 | 714.961 | 66.835 | 137.549 |
| after | 第二包 | 2910.503 | 67.912 | 2943.212 | 3385.432 | 3469.346 | 442.219 | 526.134 | 43.169 | 120.044 |
| after | 回程 | 1226.315 | 97.132 | 1271.980 | 1726.769 | 1774.917 | 454.789 | 502.937 | 30.695 | 78.842 |

回程 show→draw 中位数从 2037.950 降至 1774.917，但 n→commit 从 394.684 升至 454.789、n→draw 从 428.140 升至 502.937、选→draw 从 53.054 升至 78.842、sync 从 70.242 升至 97.132。after 第 2 进程第二包 show→ready 4695.579／show→draw 5511.575、回程 show→draw 2999.741 的长尾保留。首轮设置页完整启动→pre-draw 为 2205.228–3065.280，不能只报 observer 的 2.391–16.954。复核报告保留 18 行准备与输入逐 trial 明细，等待和 sync 不扣除、不作重叠相加。

实际注入 hold 全部不少于 20 ms，窗口接收 DOWN／UP 间隔最低 0.912790 ms 是另一指标；计划 n／i 100 ms，实际间隔 88.973986–104.823100 ms。每侧只有 3 次、before 后 after，结果混合，不作整体提速或显著性结论；成功恢复不证明此前路由问题已修复或永久无 race。


独立 v7 snapshot 批次使用 `control_plane_return_route_input_snapshot_v7`，`measurement_phase=diagnostic`、`diagnostic_only=true`、`ci_baseline_eligible=false`；before／after 各 1 份、共 2/2 通过，PID 20578／21466，每份 9 次有效触摸，四次源保护和五项 cleanup 通过。它加入被动宿主／callback identity 及一次 input-window dump，控制探针 SHA-256 为 `4cbebf887178383bf51e7e680efe75d42dc2d48fc8c7538d2b6f6c28143debf6`，AndroidTest 与 v6 不同，`formal_v6_comparable=false`。两份 receipt 的 `input_mapping_guaranteed=false`、`service_dump_complete_guaranteed=false` 保留；成功诊断不证明此前失败根因已定位或路由已修复，也不并入 v6 正式统计。

本机补充测量的最小对照现已具有固定节拍、配置、正式回程与正式导入的有效 before／after；各批次仍保持原本的协议、普通／诊断及正式／校准身份，`ci_baseline_eligible=false`，不改成原 P0 全部完成或 CI 基线。

最终普通前端 v7、固定 v6 正式导入和正式回程子流程已通过；最终 CI 与完整文档门禁仍待登记。v7 snapshot 只作独立诊断，不充当正式样本。本节不声明 PR、合入或发布完成。

## 最终正确性复核（2026-12-09）

本节保留 v3 普通前端及 v4 JVM 的原始复核状态；后续 v5／v6／v7 进展以上节独立记录为准。

全量 JVM 和性能工具实际执行源码均为 `53aafd45625d86e5cfad8c7c71c036b29a7c6871`；普通前端两次设备执行的产品源码为 `1cd2e8b39070c6de3c30e84ef38b8983548a5bc0`。结果分别登记如下，不用 JVM 或构建通过代替设备行为验证。

| 当前检查 | 实际执行与结果 |
| --- | --- |
| 全量 JVM | 434 份 XML 报告、3,629 项执行，失败／错误／跳过均为 0；实际 `:app:testFxDebugUnitTest` 执行成功，汇总与逐报告计数一致。 |
| 性能工具 Python | 181 项，3.888 s，退出码 0，失败／错误／跳过均为 0；凭据标记 `executed=true`。 |
| 普通前端整套 | `frontend-final-v3` 实际 67 项，66 通过、1 失败；`candidateActionMenuCannotOutliveItsEditor` 报 `Candidate actions must not rebind the editor expected:<275> but was:<277>`。 |
| 同 APK 单方法复现 | `frontend-menu-diagnostic-v3` 实际 1 项、1 失败；同一方法报 `Candidate actions must not rebind the editor expected:<4> but was:<6>`。 |

两次前端均为普通产品，主 APK SHA-256 为 `949335593c43e7f242fe4fff13714c227111a06242a1d759e7304b74ed73da9a`，AndroidTest APK 为 `b47baecedd6f09ec1d6cddfe29317d1aba73b94ae9e71bcafb8185d09789a907`，与实物摘要一致。整套报告的 `full_gate=true` 表示选择了完整套件，报告仍为 `passed=false`；单方法报告为 `full_gate=false`、`passed=false`，不构成完整门禁。两次均通过开始／结束源目录保护核验，12 项 cleanup 均通过、`cleanup_complete=true`。诊断凭据定位到等待条件跨主线程取样：先读 live `inputSession` 的 epoch 4，再结合真实编辑器已为 epoch 6 的可见性，单次等待跨过 750 ms 稳定期仍可误判；本次修正仅涉及 AndroidTest，改为主线程原子观察并增加 producer／menu／settled epoch 三方断言，待编译与设备复验。

固化的 Git 比较凭据记录退出码 0：从该普通产品源码到上述 JVM 源码仅 `tools/input-perf/ControlPlaneWorkloadTest.kt` 不同。这只说明源码差异范围，不能把在 `1cd2e8b…` 上的失败改成在 `53aafd45…` 上通过，也不能将旧执行重标为新 SHA。v6 校准不补入 v5 或其它正式测量，进行中的正式采集未登记为通过；正式控制场景的失败、旧产品 67/67 的历史记录均保留。最终 CI、推送、PR、合入与发布均不由本节宣称完成。

## 历史验证状态（原产品与 v5 批次）

| 检查 | 本页核对到的状态 |
| --- | --- |
| 联合代码全量 JVM | 最终汇总为 432 份报告、3,614 项执行，失败 0、错误 0、跳过 0；这一门禁通过。 |
| 性能工具 Python | 执行者更新为 181 项通过；对应最终日志入口待补齐。它不代表 Android 设备场景通过。 |
| 普通前端设备回归 | 首次 67 项中 65 通过、2 失败；双侧定向各 2/2 通过后，after 完整复验 67/67 通过，`full_gate=true`。源码与 APK 未变，前次失败仍保留。 |
| 后端重放 | smoke 与万象当前批次完成，提交内容与按键数对照一致；指标按上述口径保留，不作全面性能提升声明。 |
| 重绑定后立即输入 | 新运行两侧各 6 轮通过；只覆盖该批次的输入／提交观察。 |
| 固定节拍最终对照 | v5 正式 before／after 各 3×6 完整，每侧首轮 3、热态 15；v2／v3／v4 的失败与校准保留。六进程准备成本与不利样本完整登记，仅固定节拍子流程通过，不代表完整 P0 或稳定性能收益。 |
| 配置／主题／布局变化 | 正式两侧各 3 进程、每进程 12 次有效触摸全部通过；阶段耗时、计数及结构对照见上文，未推断整体提速。 |
| 管理并发输入 | v3／v5 校准均独立保留。v5 两侧导入校准各 1 trial 有 12 次有效 API 区间重叠；独立正式 import 的 before 第 1 trial 在 BenchHost 绑定准备阶段超时，尚未开始 API 或键入，无有效正式并发对照。 |
| P1 编辑器／SubMode／预览／设置路径、既有跨应用回程 | 旧失败保留。v5 设置校准两侧各 1 trial 通过；正式 before 第 1、2 trial 完整，第 3 trial 第二应用成功、返回原应用时 n／i 无窗口回执，after 未执行。该批次正式回程未完成；不据此新增全组合矩阵要求。 |
| 诊断构建、trace／no-trace 与 CPU／调度覆盖 | 尚未完成最终汇总；不填零，不与普通构建结果混算。 |
| 独立分支、CI、文档完整门禁及发布 | v2 实测 SHA 的 P1 51、P2 82＋11、P3 55、联合点上游功能 49 项 JVM 均通过，失败／错误／跳过为 0；后续 v3 HEAD 不继承。最终 CI、完整文档门禁和发布仍未完成登记。 |

| 原产品普通前端首次失败用例（历史） | 当次断言信息 |
| --- | --- |
| `symbolKeysAndPopupsUseRimePunctuation` | `Original keyboard did not settle key '。'` |
| `candidateActionMenuCannotOutliveItsEditor` | `The current candidate action menu must be usable` |

普通前端首次回归的结果凭据记录开始／结束源目录核验均通过，`cleanup_complete=true`，12 项 cleanup 检查均通过。后续 `frontend-focused-before-v1` 与 `frontend-focused-after-v1` 各 2/2 通过，但均为 `full_gate=false`，不代替完整门禁；`frontend-after-rerun-v1` 随后完整执行 67 项、67 项通过，`full_gate=true`，开始／结束源目录核验和恢复均通过。三个复验均使用原产品字节，after 仍对应 `66f822ec…`；未因这两项失败修改生产源码或 APK。本次完整复验通过，前次瞬态失败的根因仍未唯一定位，不能写成已修复根因。早先全量 JVM 的两项夹具失败和定向修正也保留在日期对照页；最终通过不回写成首次运行已经通过。

## 证据索引与后续补充

本页只摘录汇总数值、身份和失败结论；没有复制用户方案、输入内容或原始私有日志，也没有创建可下载附件。下列是维护者在本机工作区内复核的证据键，不是已发布下载链接。方案和原始日志继续留在受保护的本机证据区。

```text
证据根：.verify/p0-20261208/
最终 JVM：final-v4-full-result.json、final-v4-full-junit.log、final-v4-full-gradle.log、final-v4-full-junit/*.xml
最终性能工具：final-v4-tool-tests.json
最终源码差异范围：final-v4-source-equivalence.json
当前普通前端诊断与待验证修正：frontend-menu-fix-diagnosis-v5.json、frontend-menu-diagnostic-v3/logcat-live.stdout.txt
当前普通前端整套失败：frontend-final-v3/frontend-result.json、frontend-final-v3/034-instrumentation.stdout.txt
当前普通前端单方法复现失败：frontend-menu-diagnostic-v3/frontend-result.json、frontend-menu-diagnostic-v3/034-instrumentation.stdout.txt
产品身份：products-final/products.json
源码与探针：source-provenance-final.json
冻结副本摘要：rime-local/candidate-fixture.manifest.json
源目录逐文件核验：rime-local/protected-source-before.json、protected-source-after.json
后端重放：rime-local/measurement-backend-final-1/child-logs/backend_completion_replay.log
后端运行状态：rime-local/measurement-backend-final-1/local-run.json
重绑定成功：rime-local/measurement-rebind-final-2/rebind/{before,after,comparison}.json
native 复用：rime-local/measurement-rebind-final-2/rebind/{before,after}-logcat.txt
重绑定运行状态：rime-local/measurement-rebind-final-2/local-run.json
控制面准备失败：gaps-calibration-final/local-gaps-run.json
两次节拍失败：rime-local/measurement-final-{1,2}/local-run.json 及 cadence/
复制失败：rime-local/measurement-rebind-backend-final-1/local-run.json 及 child-logs/rebind_immediate_input.log
新版产品身份：products-probes-v2/products.json、source-provenance-probes-v2.json
新版节拍：rime-local/measurement-cadence-probes-v2/local-run.json
新版节拍失败 raw：rime-local/measurement-cadence-probes-v2/cadence/before-3.ime-failed.json
新版控制面校准：rime-local/gaps-calibration-probes-v2/local-gaps-run.json
设置单 trial 校准：rime-local/settings-calibration-probes-v2/local-gaps-run.json
设置 raw：rime-local/settings-calibration-probes-v2/before/settingsPreviewAndApplicationRoundTrip-before-1-107f74dd2a974b569b432ceee63df29f/control-plane-settingsPreviewAndApplicationRoundTrip-before-1-107f74dd2a974b569b432ceee63df29f.json
设置窗口时序：rime-local/settings-calibration-probes-v2/before/settingsPreviewAndApplicationRoundTrip-before-1-107f74dd2a974b569b432ceee63df29f/logcat.txt
设置失败断言：rime-local/settings-calibration-probes-v2/before/settingsPreviewAndApplicationRoundTrip-before-1-107f74dd2a974b569b432ceee63df29f/instrumentation.stdout.txt
冻结 v2 控制探针：products-probes-v2/ControlPlaneWorkloadTest.kt
v3 产品与源码身份：products-probes-v3/products.json、source-provenance-probes-v3.json
v3 AndroidTest 编译：products-probes-v3/{before,after}-tests-v2-build.log
v3 首次编译失败：products-probes-v3/before-tests-initial-failed.log
v3 节拍校准：rime-local/cadence-calibration-probes-v3-2/local-run.json、cadence/run-manifest.json
v3 before 六轮：rime-local/cadence-calibration-probes-v3-2/cadence/before-1.json
v3 after 失败 raw：rime-local/cadence-calibration-probes-v3-2/cadence/after-1.ime-failed.json
v3 设置上传准备失败：rime-local/settings-calibration-probes-v3/local-gaps-run.json
v3 设置同版本校准复跑：rime-local/settings-calibration-probes-v3-2/local-gaps-run.json
v4 节拍身份：products-probes-v4/products.json、source-provenance-probes-v4.json
v4 节拍单 trial 校准：rime-local/cadence-calibration-probes-v4/local-run.json、cadence/run-manifest.json 及 cadence/{before,after}-1.json
v4 节拍正式运行：rime-local/measurement-cadence-probes-v4/local-run.json、cadence/run-manifest.json
v4 五个完整进程：rime-local/measurement-cadence-probes-v4/cadence/{before-1,before-2,before-3,after-1,after-2}.json
v4 第六个进程失败：rime-local/measurement-cadence-probes-v4/cadence/after-3.ime-failed.json
v3 控制面正式运行：rime-local/control-formal-probes-v3/local-gaps-run.json、products.json、source-provenance.json
v3 正式设置失败 raw：rime-local/control-formal-probes-v3/before/settingsPreviewAndApplicationRoundTrip-before-1-915013c5afe844479c926c857b4d7aa3/control-plane-settingsPreviewAndApplicationRoundTrip-before-1-915013c5afe844479c926c857b4d7aa3.json
v3 正式设置失败调用栈：rime-local/control-formal-probes-v3/before/settingsPreviewAndApplicationRoundTrip-before-1-915013c5afe844479c926c857b4d7aa3/instrumentation.stdout.txt
v3 正式设置源目录核验：rime-local/control-formal-probes-v3/{start,finally}-protected-source.json
v3 冻结控制探针：products-probes-v3/ControlPlaneWorkloadTest.kt
v3 导入单 trial 校准：rime-local/import-calibration-probes-v3/local-gaps-run.json 及 before/、after/ 各一份 control-plane JSON
v5 固定身份：products-probes-v5/products.json、source-provenance-probes-v5.json
v5 冻结探针：products-probes-v5/CadenceCandidateTapTest.kt、products-probes-v5/ControlPlaneWorkloadTest.kt
v5 正式节拍：rime-local/measurement-cadence-probes-v5/local-run.json、cadence/run-manifest.json
v5 正式节拍六进程：rime-local/measurement-cadence-probes-v5/cadence/{before-1,before-2,before-3,after-1,after-2,after-3}.json 及对应 .ime-raw.json
v5 控制面校准：rime-local/control-calibration-probes-v5/local-gaps-run.json 及 before/、after/ 原始样本
v5 控制面正式：rime-local/control-formal-probes-v5/local-gaps-run.json
v5 正式设置第三次失败：rime-local/control-formal-probes-v5/before/settingsPreviewAndApplicationRoundTrip-before-3-2c9655f2fd554309a49f54c76bc81f54/control-plane-settingsPreviewAndApplicationRoundTrip-before-3-2c9655f2fd554309a49f54c76bc81f54.json
v5 正式设置源保护：rime-local/control-formal-probes-v5/{start,finally}-protected-source.json
v5 独立导入正式：rime-local/import-formal-probes-v5/local-gaps-run.json
v5 导入准备失败：rime-local/import-formal-probes-v5/before/profileImportWhileTyping-before-1-015ec8eb55f44139a3c605f6852c04d9/control-plane-profileImportWhileTyping-before-1-015ec8eb55f44139a3c605f6852c04d9.json
最终 v7 源码范围比较：final-v7-source-equivalence.json
v8 完整身份与范围比较：final-v8-refs.json、final-v8-source-equivalence.json
v8 实际工具测试：final-v8-perf-tools-executed.log
v8 CI 进行中分项凭据（历史）：ci-final-v8-jobs-1.json
v8 代码最终 CI：ci-final-v8-code-complete.json（SHA-256 f6faf4222a92b78d82f19bd1fe71b55995edfa157cf9cfe265cfdb8d0589705f）
普通设备归还核验：final-device-handback-v8-verified.json（SHA-256 00bc347702f8eb862c2455136781d077ce9ff3715fa4c1420c30b770c4de19da）
范围决定：p4-scope-decision.md
既有覆盖复核：p0-final-evidence-review-v6-calibration.md；final-v4-full-junit/TEST-org.fcitx.fcitx5.android.core.CandidateSelectionQueueTest.xml；final-v4-full-junit/TEST-org.fcitx.fcitx5.android.input.FcitxServiceJobQueueTest.xml
v5 普通前端：frontend-menu-final-v5/frontend-result.json；frontend-full-final-v5/frontend-result.json 与 034-instrumentation.stdout.txt
v6 普通前端：frontend-full-final-v6/frontend-result.json 与 034-instrumentation.stdout.txt；final-v6-frontend-failure.json
v7 完整普通前端：frontend-full-final-v7/frontend-result.json 与 034-instrumentation.stdout.txt；products-final-v7/after.apk、after-tests.apk
测试准备诊断：frontend-menu-fix-diagnosis-v5.json；frontend-punctuation-fix-diagnosis-v6.json；frontend-producer-fix-diagnosis-v7.json
v6 控制产品身份：products-probes-v6/products.json；source-provenance-probes-v6.json
v6 正式设置：rime-local/control-formal-probes-v6/local-gaps-run.json
v6 正式导入断线批次：rime-local/import-formal-probes-v6/local-gaps-run.json 及 before/ 内原始 JSON、instrumentation.stdout.txt、sample.json
v6 断线后独立恢复：rime-local/import-formal-probes-v6/post-disconnect-recovery.json
v6 恢复后零样本重试：rime-local/import-formal-probes-v6-recovered-1/local-gaps-run.json
v6 正式导入完整对照：rime-local/import-formal-probes-v6-recovered-2/local-gaps-run.json 及六份 raw／instrumentation／恢复记录
v6 正式导入独立复核：import-formal-v6-recovered-2-review.md（SHA-256 41d17a7b1561a2da4d3d991e4efbbb8566b08f7538ce740609f68eccbebcb71e）
v6 正式回程完整对照：rime-local/settings-formal-probes-v6-recovered-1/local-gaps-run.json 及六份 raw／instrumentation／恢复记录
v6 正式回程独立复核：settings-formal-v6-recovered-1-review.md（SHA-256 0c77b2c4efd6b2de52c888f04fa95c1bad8359784799191b1178b3e7039bad03）
v7 回程独立 snapshot 诊断：return-route-v7/runs/snapshot-before-after-1/return-route-v7-run.json
v2 分类门禁：classified-validation.json、final-v2-{p1,p2,p2-archive,p3,upstream}-junit/*.xml、final-v2-{p1,p2,p2-archive,p3,upstream}-gradle.log
v2 保留调用失败／缓存尝试：final-v2-p1-gradle-argument-failed.log、final-v2-p2-archive-gradle-cached.log
配置正式对照：rime-local/config-probes-v2/local-gaps-run.json 及 before/、after/ 各三份 control-plane JSON
历史原产品 JVM：final-junit-verified.log
历史原产品普通前端初次：frontend-after-final/034-instrumentation.stdout.txt、frontend-result.json
历史原产品普通前端定向：frontend-focused-{before,after}-v1/frontend-result.json
历史原产品普通前端完整复验：frontend-after-rerun-v1/frontend-result.json
```

前次后续计划（历史，当前剩余范围以上文收口为准）：后续应将新的完整节拍结果与旧失败分开登记，补齐有效管理并发、未覆盖配置内容替换与设置路径、诊断证据、前次普通前端瞬态失败的归因、独立分支和 CI 状态；同时核对本次 SDK／运行时引擎和配置身份、恢复凭据及最终门禁日志。若公开附件，须先单独整理可公开内容并按[文档维护约定](../documentation.md)登记证据，不直接上传这份本机用户数据副本或私有日志。
