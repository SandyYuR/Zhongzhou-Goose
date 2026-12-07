# 2026-12-06 应用侧性能复核与取舍

> **后续复核**　12 月 7 日在 API 35 CI 复测四种路线，代码 PR 新增了普通文本中的单字母宏快路径。后续 CI 修复和实测覆盖见[字母宏路径和候选交付复测](./2026-12-07-letter-macro-tradeoffs)。本页记录 12 月 6 日的源码与样本。

本次针对“部分帧指标反而变差”继续复核，并整理代码与文档 PR。保留已有实测支持的宏键释放修复、候选局部绘制优化和 JNI 分配减少；撤回新增的候选批次流及视图后台合并队列。**这项撤回是缩小未经证实收益的改动范围，不代表已经定位或解决整窗卡顿。** 没有修改 librime、SDK 锁、用户布局或候选点击版本校验，也没有引入 SurfaceView 或猜测候选。

前阶段原始结果分别保存在[宏键与候选高亮](./2026-12-06-macro-candidate-perf)、[应用侧候选与 JNI 分配复测](./2026-12-06-app-pipeline-perf)，不以本次复核覆盖失败及不利样本。

## 最终代码范围

| 分类 | 保留内容 | 收益与边界 |
| --- | --- | --- |
| 宏键 | 下一次输入前提前释放尚未结束的瞬时 Fcitx Tap；保留显式 Down、孤立 Tap 50ms 持键；移除最后一步之后的多余间隔；合并延后焦点清理 | 前阶段五次快速单次 Shift 从 `HE` 变为 `He`。没有证据表明原来每个宏键首字都固定延迟 50ms |
| 候选 | 高亮背景不更换对象，颜色更新保留测量；缓存 span 段宽及起点，复用 TextPaint | 前阶段高亮循环布局请求 512→0；后阶段局部八候选绘制 P95 0.9761→0.6767ms。不能换算为整窗或引擎提速 |
| JNI | 同 generation、内容完全相同的四种展示数组逐字段共享；新建本次 Snapshot、revision 和 commit | 独立 `direct_smoke` 样本对象分配计数减少约 17.6%–18.8%，耗时仍重叠。未绕过按键计算或提交读取 |
| 测试 | 真实引擎数组身份／变化／不可变性回归，独立宏键／中文及分配探针；测试结束恢复配置 | 性能探针不加入普通前端回归，不把错误字符串的剩余片段计成成功延迟样本 |
| 撤回试验 | 不提交 `eventBatches`、`CoalescedPresentationFlow` 及其专属测试 | 服务和视图保持原完整 `eventFlow`；原有 InputEventQueue 合并、背压和 owner 边界不变 |

新增后台队列的合成测试只能证明积压时能合并刷新；它本身增加的收集、队列和线程交接成本是否值得，必须由真实工作负载回答。最终范围不把这种机制测试当作性能验收。

## 对此前不利数据的更正

同探针的前阶段长串热态 adapter P95 为基线 68.3810ms、试验版 67.1041／64.0978ms，并非两次都变慢；中位数则一次升、一次降。整窗帧 P95 为 34.8605→37.9233／35.0390ms，布局 P95 为 6.7147→6.8844／7.0531ms，两者确有不利样本。此前将“长句及整窗”合写容易造成误解。

窗口 FrameMetrics 不是按键到候选上屏的延迟，不能把两次 P95 相减当成某个按键的额外等待。现有数据既不支持“整体已提速”，也不足以把退步全部归因于新增合并或模拟器噪声。

## 验证与数据保护规则

设备继续使用唯一 AVD `rime`、`emulator-5574`。保留用户配置后的全 MacroKey 布局和 `rime-wanxiang`；通过 `install -r` 和显式 `am instrument` 运行，不执行会卸载应用的 `connectedFxDebugAndroidTest`。中文探针复制已关闭的原 profile 到临时目录，结束后恢复原 profile、布局来源与设置。用户方案、模型和原始偏好归档仅保留本机，不上传到 PR。

中文探针每轮包含 369 次 API 调用及 364 次真实触摸，120ms／35ms 节拍，实际 DOWN 持有至少 22ms。首轮与热态分开；每次八组最终预编辑及前五候选与同轮 API 参考比较。诊断 APK 的计时结果不与无诊断、真机或带 trace 的样本混算。

前阶段频繁 `restartInput` 压力条件前后均为 0/8 完整正确，仍不属于性能通过样本。普通前端 `immediateTypingAndCandidateTapAfterRebind` 先前在基线及试验版都失败，其中基线诊断为目标 `n`、实际预编辑 `j`；必须区分触摸命中、窗口变化与引擎交付，不能继续简单称作首键丢失。没有通过增加等待、跳过断言或删去失败记录取得通过。

本机证据位于 `.verify/app-perf-next-20261206/`；此前完整 APK 身份、源码补丁和失败日志继续保留。分类提交和最终验证结果在本页后续章节登记，原阶段报告中的“尚未提交”只描述当时状态。

## 候选交付合并的单项对照

本次固定同一中文探针，按 A→B→B→A 运行。A 为上一阶段包含候选后台合并的完整试验版，B 仅撤回新增批次流和视图后台合并，其余生产修改保持一致。四轮采样期间不运行构建任务；额外的首个预备样本 `ablation-full-1` 曾与构建并行，保留在本机，但不纳入下表。没有用重新运行覆盖它。

| 运行顺序 | 长串热态 adapter P95（ms） | native P95（ms） | 整窗帧 P95（ms） | 布局 P95（ms） | 帧数 | 最终匹配 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| A1 保留合并 | 71.4060 | 68.1811 | 112.5024 | 8.4542 | 705 | 8/8 |
| B1 撤回合并 | 72.4787 | 69.1582 | 180.1136 | 13.3168 | 628 | 8/8 |
| B2 撤回合并 | 80.0248 | 77.0912 | 102.6152 | 9.0314 | 718 | 8/8 |
| A2 保留合并 | 73.4828 | 71.1652 | 101.4970 | 8.7238 | 718 | 8/8 |

四轮均完成并记录 `restored=true`，合计 32/32 匹配。B1 的帧与布局耗时反而更差，B2 帧 P95 接近 A2；**没有证据证明撤回可以提速，也不能说原新增队列就是退步根因**。A、B 的整窗结果也明显高于早先 35–38ms 的组别，不能跨批混算百分比或据此定位宿主／模拟器／应用中的具体原因。A 是否提供可重复收益仍需更多独立样本及更直接的可见候选端点，因此最终选择更小的交付范围，而非将任一组包装为性能胜出者。

| 单项对照身份 | SHA-256 |
| --- | --- |
| A APK | `cd078c492d6d6409268d09219117a8787e6599fceb7dc34c33545e863a943e1a` |
| B APK | `14057d367675aad988c9afa34b651af99fdc24aacaadff8d4b361538ceb04d40` |
| 四轮共用探针 | `3e5ef6ced796dba18f46fe606c207399637b2525045d23bad0759738d5d87c1c` |

A 和 B 均来自 `b979c00bc782a59646be71a674c835d3c55e7890` 加对应工作区补丁；逐轮来源见 `ablation-controlled-*/manifest.json`，指标由 `run_ablation.py` 汇总到 `ablation-comparison.json`。A 对应原有 `changed-sources.zip`，B 撤回差异与本次代码提交互相核对；不能仅凭构建时的相同 Git SHA 区分两个 APK。

四轮布局摘要均为 `a87c7647d89d321b87468c2029ae595ef857b10035a94af45837c49b97e8dfbb`，每轮实际注入及窗口接收均为 364 键，最短实际 DOWN 持有分别为 22.079／22.064／22.061／22.060ms。模型及已部署文件摘要一致；`user.yaml`、`sync/00000002/user.yaml` 两项用户元数据摘要有变化，没有声称完整目录逐字节固定。

## 分类提交与文档映射

代码分支为 `perf/app-input-candidate-20261206`，基于默认分支快照 `5914302f3a32929cf5ebd91bf52a80a09d05d965`。整理时已保留该上游的小键盘数字宏修复：`allowVirtualDigit` 的 DOWN/UP 配对与瞬时 Tap 标记并存，没有用旧版本覆盖新逻辑。上述单项性能对照在同步前完成，不将它冒充新 HEAD 的性能采样。

提交前再次获取远端时，默认分支已新增 `474d482bf535a0f1b8797e021fa4dc6bca931d60`（水彩 CapsLock 图标、Sandy 布局和符号资源）。本分支保留已验证的源码身份，不把这些资源带入已完成的性能对照；`git merge-tree --write-tree` 检查可无冲突组合，但组合后的树未重新构建、安装或采样。PR 的目标仍是 `Zhongzhou-Goose`，合入前应对届时的组合结果复验。

| 提交 | 分类 |
| --- | --- |
| `539240a9586c9409b4097a4ed70c58f5cebbe37e` | 宏键释放、尾部等待与焦点清理 |
| `6f035056adcc291a7eb8534981b85d96b8948a8b` | 候选高亮及文字段测量缓存 |
| `e71da43521b614113119eba8332a3fd2003397cd` | JNI 展示数组复用及真实引擎契约 |
| `e2deb3f8e2809280ace143efebf117173aa2eebc` | 独立性能探针 |

机器可校验的完整路径映射见 [commit-map-2026-12-06-app-perf.json](./commit-map-2026-12-06-app-perf.json)。文档基线为 `727a30cae198df4e53e567fe02dc89f2190f2f98`，文档分支为 `docs-app-input-perf-20261206`，面向 `docs` 单独提 PR。提交及 PR 不代表已经合入或发布。

## 最终源码上的验证

最终源码 `e2deb3f8e2809280ace143efebf117173aa2eebc` 已重新构建普通 x86_64 Debug 和 AndroidTest，并安装到同一 AVD：

| 门禁 | 本次实际结果 |
| --- | --- |
| 相关 JVM | 12 类、96 项；失败／错误／跳过均为 0，包含上游数字宏兼容测试 |
| input-perf Python | 133 项通过 |
| native 契约 | 重新配置并构建主机测试，2 项通过 |
| APK 白名单／链接审计 | 均通过，匹配本次普通 APK 与当前构建输入 |
| 普通前端设备门禁 | 64 项，63 项通过、1 项失败；没有称为整套通过 |
| 最终普通 APK 中文正确性 | 369 次 API、364 次真实触摸，8/8 最终预编辑及前五候选匹配，`restored=true` |
| 最终普通 APK 快照探针 | 720 次 DOWN/UP、90 次正确提交，实际复用 `[180, 0, 180, 180]`，共 540 个数组 |

设备失败仍是 `immediateTypingAndCandidateTapAfterRebind` 的第一键断言。本次诊断为预编辑空串，ready／acceptsInput 为真，触摸前后 generation 同为 222；前阶段基线另一份记录为目标 `n`、实际 `j`。不能将所有失败归为同一种丢键或触摸错误，根因仍未定位。保留 `review-final-frontend/` 内完整 64 项输出、失败 JSON 和原日志；不加等待、不删测试、不把进程退出码 0 当作 instrumentation 成功。因此代码 PR 以草稿交付，不能据此发布“回归全绿”。

最终中文和快照确认使用普通非诊断 APK，只确认输入与数组复用的正确性，不与前表诊断版耗时计算提升比例，也不把未启用的 native 计时零值当作零 CPU。最终快照探针对象分配增量为 5343，仅保留为该次观察值。

| 最终交付身份 | SHA-256 |
| --- | --- |
| 普通 x86_64 Debug APK | `ad61470a68cf60712e10e4bcb3e17d68a55839f89f6364e9714675dabeb5ff40` |
| 匹配的普通 AndroidTest APK | `e03a384c7a3915d1558575bbafa3b6ae0ca01da05137472e521acff92284f291` |

安装后重新读取设备上的 APK，摘要与上表一致；各阶段 appId 与首次安装时间未变。结束后当前 profile 为原 `rime-wanxiang`，注册列表仅原有两个 profile，保留原全宏布局与默认输入法。对首次受控采样前的已存偏好作语义比较，仅运行时 `pid` 与更新检查响应缓存 `update_release_cache_v1` 变化；没有将缓存更新说成配置逐字节未变。状态核对及每阶段身份检查保存在本机 `review-final-manifest.json`。

验证限 API 35 x86_64 模拟器及上述用例；未完成真机呈现对照、四 ABI Release 或频繁 restartInput 正确性修复。

## 取舍与后续重新应用

以下是本次交付选择，不是对其他路线的永久否定。两个 PR 的说明同时保留这些理由、反例与重新评估条件，避免后续只看到“撤回”而失去实验来源。

| 路线 | 当前选择及代价 | 再评估的依据 |
| --- | --- | --- |
| 瞬时宏键提前释放 | 保留物理键语义及孤立 Tap 50ms；连续输入时上一瞬时 Tap 可能短于 50ms，显式 Down 不受此规则影响。未使用纯字母虚拟键快路径，因此没有消除普通物理宏键的 DOWN/UP 双任务 | 游戏／远程桌面确实依赖瞬时 Tap 的重叠或最小持有时间时，单独验证该应用；若要启用虚拟字母路径，先分清无修饰键、显式按住、数字框与 MacroConsumedAction，单独做正确性和延迟对照 |
| 候选局部缓存 | 保留文字段测量和颜色高亮优化；需要维护缓存失效路径。正文、注释、字体或字号变化仍重新测量，不能为了少布局放松字形及样式契约 | 增加样式类型、动态字体或注释行为时补缓存失效测试；局部收益需要以完整候选上屏端点复测，不能沿用局部循环比例 |
| JNI 展示数组共享 | 保留同代次且内容完全相同数组的共享。需要内容比较和有界引用缓存；该成本可能抵消时间收益。每次仍生成新 Snapshot 并读取本次提交，不缓存旧输入状态 | 在真实万象长串及删除场景测分配、比较成本和 native 耗时；跨代次、候选变化、提交顺序或旧数组不可变性失败即不能接受 |
| 新增候选批次流／后台合并队列 | 从产品范围撤回，但保存完整补丁。减少一次实验性订阅、队列及线程交接；也放弃它在积压时压缩中间展示的潜在收益。ABBA 中 B1 更差，不能称撤回修复卡顿 | 先定位有意义的展示积压，再用独立样本验证收益能覆盖额外调度成本；检查慢订阅者、生命周期取消、输入会话切换及副作用顺序 |
| SurfaceView／后台绘制 | 未实现。这是候选面板实现与交互模型的重构，而本轮证据没有证明它能解决所见长串引擎耗时或 `PostAndWait` 等待 | 先用轨迹拆开 native、服务排队、布局／绘制和实际可见候选时刻；若绘制占主导，再单独设计字体、点击目标、主题、无障碍和生命周期回归 |
| 猜测候选／乐观 UI | 未从 user_phrase 或 super_sequence 猜测首选。本次沿用真实 Snapshot 对应 generation／candidateVersion 的选择目标；没有证明猜测结果能保持方案行为与选择语义 | 必须先定义“仅展示”与可点击候选如何区分、过期和纠正，明确错词及回滚行为，再设计独立实验；不能将 30–50ms 当作已有保证 |

### 撤回方案补丁与精确基线

下载 <a href="./candidate-coalescing-experiment-2026-12-06.patch" download>候选后台合并实验补丁</a>，SHA-256 为 `8afab92721a66a6916a5350d7e92b8a2d12563296775a88e338f7cbecce7c8d3`。该附件只含源码与合成测试，不含 APK、用户方案、输入日志或偏好文件。补丁空白上下文行采用无空格的空行，并以针对该附件的 `eol=lf` 属性固定换行，避免尾空白或跨平台 checkout 改变下载摘要；应用检查仍使用默认 `git apply --check`，没有放宽空白或上下文校验。

补丁从本机原始 `final-source.patch` 中提取三个原有文件的合并逻辑，并从原始 `changed-sources.zip` 恢复两个新增文件；未用旧文件整体覆盖当前代码，因而不会把上游小键盘数字宏修复撤销。五个路径如下：

- `app/src/main/java/org/fcitx/fcitx5/android/core/DirectRimeBackend.kt`：保留原 `eventFlow`，另发布完整批次。
- `app/src/main/java/org/fcitx/fcitx5/android/core/FcitxAPI.kt`：增加可选 `eventBatches`。
- `app/src/main/java/org/fcitx/fcitx5/android/input/BaseInputView.kt`：视图改收可合并展示，服务仍收原事件流。
- `app/src/main/java/org/fcitx/fcitx5/android/core/CoalescedPresentationFlow.kt`：每个订阅者建立独立队列；不让两个接收方争抢同一个破坏性消费队列。
- `app/src/test/java/org/fcitx/fcitx5/android/core/CoalescedPresentationFlowTest.kt`：三个合成测试覆盖慢订阅者、取消及候选目标身份。

已在最终源码 `e2deb3f8e2809280ace143efebf117173aa2eebc` 上通过 `git apply --check`，**没有在该基线上应用、编译或设备验证这一补丁**。前表 A 的设备证据来自旧基线加原工作区补丁，两者不可混淆。

在已保存工作、干净的代码 checkout 中新建试验分支，设置 `$patch` 为文档 checkout 内附件的绝对路径，再执行：

```powershell
git switch -c perf/retest-candidate-coalescing e2deb3f8e2809280ace143efebf117173aa2eebc
git apply --check "$patch"
git apply "$patch"
git diff --stat
```

先确认改动恰好为上述五个路径。不要用 `--reject`、跳过冲突或恢复整份旧文件的方式强行应用；未来代码若已变化，应按当时 owner、队列、取消与版本契约重新移植。需要撤销时先检查 `git apply --reverse --check "$patch"`，仅在没有混入其他编辑时反向应用。

### 重新应用后的验收协议

1. 先跑新增 `CoalescedPresentationFlowTest`，以及 `InputEventQueueTest`、`DirectRimePublicationStateTest`、`CandidateBroadcastTest`、`CandidateRenderingStateTest`；再跑完整普通前端设备门禁和中文探针。合成测试通过只能说明机制符合这些测试，不能说明真实设备提速。
2. 服务仍须收到每个提交、转发键和生命周期副作用，并保持顺序；只合并相邻展示。每个订阅者独立收到所需事件，取消后不留收集任务，旧 generation／candidateVersion 的点击拒绝；在慢 UI、慢原流订阅者和视图重建下检查背压及服务／视图交付关系。
3. 对照组和实验组只差这五个路径，固定完整源码 SHA 加补丁摘要、SDK、APK／探针摘要、方案／模型／布局摘要及配置。构建与采样分离，同批交替运行并保留不利及失败样本；首轮、热态、带 trace、无 trace 分组，实际 DOWN 持有不少于 20ms，记录计划／注入／窗口接收时刻。
4. 若目标是用户等待，补齐“按键窗口接收→匹配当前输入的真实候选可见”的端点；分别报告引擎、服务排队、展示交付、布局／绘制、分配及整窗帧指标。当前八组最终状态匹配不等于每个中间状态的可见延迟已经测到。
5. 在采样前约定工作负载、重复次数和收益判断方法；没有可重复的目标收益，或正确性／内存／尾延迟退步，就不将补丁作为优化合入。既有频繁 restartInput 0/8 和普通重绑用例失败必须另行定位，不能靠增加等待、删失败或改阈值“通过”。本次没有设定或事后补造一个通过百分比。

## 复现入口

探针是本轮专用 AndroidTest，不加入普通前端名单。中文模式要求当前配置的 `rime.wanxiang` 页面使用全 MacroKey；ASCII 模式额外从设备 `/data/local/tmp/sandy_user_layout.json` 读取对照布局，生成 AlphabetKey 变体时只改内存，不能把不同布局结果混算。调用前按本机数据保护规则确认设备、安装授权及当前 profile；产品与测试 APK 必须来自同一次构建。

```sh
./gradlew -PbuildABI=x86_64 -PinputDiagnostics=true :app:assembleFxDebug :app:assembleFxDebugAndroidTest
adb -s emulator-5574 install -r "$APP_APK"
adb -s emulator-5574 install -r "$TEST_APK"
adb -s emulator-5574 shell am instrument -w \
  -e class org.fcitx.fcitx5.android.input.MacroAndPipelinePerfTest \
  -e workload chinese -e label comparison \
  io.github.sandyyur.zhongzhougoose.debug.test/androidx.test.runner.AndroidJUnitRunner
```

检查 `macro-pipeline-perf.json` 的 `completed`、`restored`、八组 `matches_api_reference`、实际触摸保持时间与方案／布局摘要后才能纳入有效样本。`SnapshotAllocationPerfTest` 为独立类；普通前端沿 `tools/test-direct-rime-frontend.sh` 的八类名单，长期使用的本机 AVD 只以 `am instrument` 执行相同过滤，不运行脚本中的受管理设备任务。
