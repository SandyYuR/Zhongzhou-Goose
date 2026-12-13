# P0 输入性能基线协议

`tools/input-perf/run-p0-baseline.py` 与 `tools/input-perf/p0_report.py` 定义当前 P0 输入性能基线的编排、版本化 summary 和机器可读判定。本页只说明协议与证据边界，**不包含任何已测毫秒结果**；示例命令、dry-run plan 或 schema 文件本身都不是性能结论。

## 工具分工

- `tools/input-perf/` 是当前 P0 输入性能主协议：固定输入夹具、APK／源码／harness 身份、disposable emulator 核验、三个场景的采集顺序和 `p0-summary.json` 判定。
- `tools/candidate-perf/` 是历史对照：用于追溯旧候选研究、frozen fixture 与原报告口径，不替代当前 P0 协议，也不把旧结论自动继承到现行版本。
- `tools/screen-perf/` 是专项确认：用于画面、录屏或像素级问题的定向核查；它不是纯粹的触摸到光子测量，也不并入 P0 总延迟。

## 运行边界与本机红线

`run-p0-baseline.py` 只做编排，不重新实现测量。默认是 dry-run：写出 `plan.json` 和一份明确 `valid=false` 的 `p0-summary.json`，不查询 adb、不安装、不清数据、不改设置。只有显式传入 `--execute-destructive-device-run` 才会执行子测量；这些子工具会安装／卸载测试应用、清理测试应用数据并修改设备设置。

本编排器与 `p0-summary.json` 的正式基线面向 **disposable CI emulator**。`emulator-5574` 或 AVD 名 `rime` 是本机长期设备红线：编排器在参数阶段拒绝，schema 校验也会把相应 identity/provenance 判为 `non_disposable_local_avd`。即使命令行带有 destructive 参数，也不得把本机长期 AVD 或个人模拟器当作该 CI 基线的合格证据来源。

输出目录必须为空，避免覆盖既有测量。命令中的 serial 与 AVD 名只是示例，必须与本次实际 disposable CI emulator 完全一致：

```sh
python tools/input-perf/run-p0-baseline.py \
  --serial emulator-5556 \
  --expected-avd-name ci-p0-disposable \
  --apks /path/to/products \
  --fixture /path/to/frozen-fixture.zip \
  --fixture-manifest /path/to/fixture-manifest.json \
  --host /path/to/neutral-host.apk \
  --output /path/to/empty-output \
  --trials 3
```

实际执行另行追加 `--execute-destructive-device-run`。dry-run 返回 0 但 summary 仍无效，这是“未授权测量”的机器可读记录，不是产品回归；execute 只有最终 summary 有效才返回 0，否则返回 2 并保留部分证据。单独复核 summary：

```sh
python tools/input-perf/p0_report.py validate /path/to/empty-output/p0-summary.json \
  --output /path/to/validation.json
```

经单独授权进行的本机补充研究须使用与上述破坏性入口分离的受控流程，保留长期设备数据及原方案，并核对实际安装、夹具和设置恢复。结果明确标记 `local-authorized`、`ci_baseline_eligible=false`、`original_p0_complete=false`；这些标记不改变原编排器的拒绝规则。校准与正式采集使用不同的新输出目录，少于三个 trial 的校准不能记为正式覆盖。本机 wrapper 属于当次验证辅助，不是项目构建或 CI 的依赖。

单独运行 `run-cadence.py` 时，显式 `--keep-installed` 将产品和测试 APK 安装限定为 `install -r`，要求签名匹配，不在失败后回退为卸载；未设置该选项时原有先卸载策略不变。它只控制安装策略，应用数据重置仍需显式授权，夹具、用户数据和恢复仍按本次授权核对；它不放宽 P0 编排器的长期设备拒绝规则。

## 三个独立场景

`p0-summary.json` 必须同时包含三个 `.no_trace` namespace。trace 样本如果存在，只能放进对应 `.trace` namespace，不能与 no-trace 样本合并，也不能用 trace 样本替代正式 no-trace 覆盖。

| namespace | 子工具所有者 | 场景与覆盖语义 |
| --- | --- | --- |
| `cadence_fresh_process.no_trace` | `run-cadence.py` | fresh process 后按固定协议 `fixed_cadence_100ms_input_manager_async_cached_targets_v2` 注入首轮输入和候选点选。coverage 记录 before/after 各自 trial 数，以及 `trials × 6` 轮；协议、触摸几何、direct 输入、模型映射和源码 commit 均是证据检查。 |
| `rebind_immediate_input.no_trace` | `compare-rebind.py` | `restartInput`／rebind 后立即输入并提交首个候选。coverage 固定 before/after 各 6 轮；instrumentation、模型映射、harness 与产品 commit 一致性是证据检查。 |
| `backend_completion_replay.no_trace` | `compare-apks.py` | warm backend `sendKey` completion replay 与 ART allocation 诊断。coverage 固定 before/after 各 100 个 word、100 个 `CommitStringEvent`；before/after 输出 commit、key 数、commit 事件数和 harness/source commit 必须匹配。 |

三个 namespace 的 coverage、metrics、evidence_checks 与 artifacts 互相独立。缺失 coverage、缺失样本、子工具失败或未执行场景都是机器可读 invalid 原因，**不得补零**。

固定节拍场景同时保留 `cold_first_round`（每个 fresh-process trial 的第 1 轮）和 `warm_subsequent_rounds`（同进程第 2–6 轮）的 coverage 与指标。首轮表示进程首轮，不表示操作系统页缓存冷态；后续轮次不能计作额外的新进程。两组保留各自缺失样本和完整轮次标识，不能把总轮数满足当作首轮及热态都覆盖。

计划的 `sampling_order` 和摘要的 `extensions.sampling_order` 记录固定的 before → after 顺序，各产品的 trial 集中执行。`product_order_confounded` 表示主机负载与设备温度的时间变化也可能贡献差值。`valid` 表示采集契约通过，单次固定顺序对照只能描述观测差值。

持续时间与汇总计数须为有限非负值。相对计划时刻的 `i_up_submission_lateness` 和 `i_planned_up_to_dispatch` 允许为负。重绑与后端子工具在经过身份核验和重置授权的临时模拟器上先尝试覆盖安装。Android 报告 `INSTALL_FAILED_UPDATE_INCOMPATIBLE` 时，仅替换清单标明的冲突包。其他安装错误保留原始失败，本机长期设备始终保留原包。

## 控制面补充探针

`tools/input-perf/ControlPlaneWorkloadTest.kt` 的协议为 `control_plane_visible_structure_v1`。报告正文的 `run_id` 与 instrumentation 返回的文件名共用同一个运行 ID。该探针补充观察以下场景，结果与原 P0 三个 namespace 分开保留：

| 方法 | 观察范围 |
| --- | --- |
| `configThemeLayoutChanges` | 配置、主题和布局变化后的实际结构及可见状态 |
| `profileImportWhileTyping` | 方案导入期间的输入、提交结果与恢复 |
| `settingsPreviewAndApplicationRoundTrip` | 设置预览和应用往返后的实际输入与可见状态 |

探针要求已准备的 `candidate-bench`、中立 host、匹配源码的产品／测试 APK、启用的 Debug IME 及 API 29 以上设备；它自身不安装、不清数据、不解压 fixture。固定节拍的 `CandidateTapTest.prepare` 使用独立的 fixture 解压器；[生产方案 ZIP 导入预算](../implementation/correctness-contracts.md#方案-zip-导入)不因此扩大。

host 启动与 IME 绑定是准备条件。探针在准备时唤醒非 interactive 的屏幕，只对非安全锁屏请求 dismiss，遇到安全锁屏拒绝继续。报告可通过顶层 `preparation` 数组保留显示状态、启动输出、等待标签、ready／failed 及绑定摘要；屏幕休眠、host 未 served 或绑定等待失败属于准备失败，保留失败记录，不能作为产品性能样本。

每次采集将探针报告与匹配的源码、APK 和 harness 身份证据配套保留；报告记录唯一 runId、进程、显式 trace 模式、阶段、触摸、事件、帧／draw 观察、缺失覆盖及恢复结果。触摸从实际 DOWN 起至少保持 20 ms，同时保留计划、注入、窗口接收和几何核对；缺少窗口接收或覆盖时不能以零耗时补齐。普通构建与 `inputDiagnostics` 构建、trace 与 no-trace 分开解释；诊断关闭时相应计数保持不可用。

PreDraw／draw 时间只是 CPU 侧观察，不是实际呈现或触摸到光子延迟；视图 identity 变化不是解析次数，API 调用时间重叠也不能证明文件 stage 与输入 owner 实际并行。`status=incomplete`、`missing_coverage` 或恢复失败必须保留，不能把 instrumentation 结束、schema 检查或探针编译当作场景验收。探针存在本身不证明设备测量已经完成，更不证明输入、导入或配置切换获得性能提升。

独立结构诊断会固定额外的观测源码、APK 与准备协议，并分别记录真实 owner 执行区间、输入服务队列、文件读取／解析、物理监听启停和视图调用次数；它不自动继承本节普通产品的性能资格。被动 FrameMetrics 采集另记实际帧时长、逐帧 deadline 和指标漏报；应用 deadline miss 不等于 compositor 丢帧，预算不同的超期率不能单独作为提速依据。实际批次、失败、恢复和比较边界见[输入控制面对照记录](/maintainer/perf/2026-12-08-input-control-plane)。

## 指标语义与禁止解释

每个 metric 保留独立 `kind`、`unit` 与 `semantics`；schema 对版本化 catalog 中的单位与语义做精确校验。不得把不同场景相加、平均或拼成“总 latency”。

| namespace | metric | kind / unit | 语义边界 |
| --- | --- | --- | --- |
| cadence | `injection_up_to_ime_dispatch` | samples / ms | InputManager injection touch-up 到 IME dispatch；只是注入管线时间，不是 input-to-display latency。 |
| cadence | `ime_dispatch_up_to_commit_collector` | samples / ms | IME dispatch 到 harness commit collection；backend/adapter 观察时间，不是 input-to-display latency。 |
| cadence | `ime_dispatch_up_to_editor_input_connection` | samples / ms | IME dispatch 到编辑器 InputConnection 回调；不是 frame presentation latency。 |
| cadence | `ime_dispatch_up_to_editor_change` | samples / ms | IME dispatch 到编辑器文本变化回调；不是 frame presentation latency。 |
| cadence | `ime_dispatch_up_to_editor_draw` | samples / ms | IME dispatch 到编辑器 draw 回调；这是编辑器 CPU 侧回调时间，**不是 input-to-photon latency**。 |
| cadence | `ime_touch_up_handler` | samples / ms | 插桩输入路径中的 touch-up handler 时长；不是端到端延迟。 |
| cadence | `n_dispatch_up_to_preedit_collector` | nullable samples / ms | n 键 dispatch 到 preedit collection。快速输入可合法合并 preedit，因此样本可为 null；null 计入 `missing_sample_count`，绝不补零。 |
| cadence | `i_planned_up_to_dispatch` | samples / ms | 计划 i 键 touch-up 到实际 dispatch 的固定节奏偏差；不是用户感知延迟。 |
| cadence | `i_actual_inject_up_to_dispatch` | samples / ms | 实际注入 i 键 touch-up 到 dispatch；只表示 injection-to-dispatch。 |
| cadence | `i_up_submission_lateness` | samples / ms | 实际注入提交相对固定计划的正负偏差；正为晚、负为早。 |
| rebind | `first_touch_to_preedit_observed_ms` | samples / ms | UI 注入首次触摸到观察到的 preedit 状态，包含注入和轮询；不是 frame presentation latency。 |
| rebind | `first_touch_to_candidate_view_bound_ms` | samples / ms | UI 注入首次触摸到候选视图绑定，包含注入和轮询；不是 frame presentation latency。 |
| rebind | `candidate_touch_to_editor_observed_ms` | samples / ms | UI 注入候选触摸到观察到的编辑器文本，包含注入和轮询；不是 frame presentation latency。 |
| backend | `p50_ms` / `p95_ms` / `p99_ms` | aggregate / ms | warm replay 中 `sendKey` completion 分位数，包含 adapter 与 native owner；不是 input-to-display latency。 |
| backend | `entry_identity_changes` | aggregate / count | warm replay 中 input-method entry identity 变化次数；诊断计数，不是 latency。 |
| backend | `art_objects_allocated` | aggregate / count | warm replay 中 ART object allocation 数；诊断计数，不是 latency。 |
| backend | `art_bytes_allocated` | aggregate / bytes | warm replay 中 ART allocation 字节数；诊断量，不是 latency。 |

额外禁止事项：

- backend completion、rebind observed、cadence editor draw 不得混成总 latency 或互相替代。
- screen-perf 结果只作专项确认；它不是纯触摸到光子证据，也不能补上 P0 缺失场景。
- 没有对应证据时不得设定或宣布毫秒回归阈值；schema 通过只表示证据完整，不表示快慢结论。
- dry-run 的 `valid=false` 表示没有测量授权与覆盖，不得解读为产品性能失败。

## `p0-summary.json` 版本化 schema

当前 schema 为 `org.fcitx.zhongzhou.input-perf.p0-summary` version `1`。顶层必须包含 `schema`、`valid`、`errors`、`warnings`、`identity`、`provenance`、`scenarios`、`collection_errors`；`errors` / `warnings` 条目均为机器可读的 `code`、`path`、`message`。

`identity` 必填：`run_id`、UTC `created_utc`、`mode`（`dry_run` 或 `execute`）、host 的 `os`／`python_version`／`machine`、device 的 `serial`／`expected_avd_name`、orchestrator 的 `path`＋SHA-256，以及三个子工具 `run-cadence.py`、`compare-rebind.py`、`compare-apks.py` 的 `path`＋SHA-256。

`provenance` 必填：`products_manifest`、harness、fixture、fixture manifest、中立 host APK、before/after 的 product/test APK、`before`／`after` 40 位源码 commit，以及 host/device environment。APK、fixture、harness、脚本与源码身份必须能追踪到实际字节或提交。

coverage 的 `expected` 与 `completed` 都必须是非空对象并逐项匹配。缺失条目是 `coverage_missing`，数量不足是 `coverage_incomplete`；缺失证据不会被写成 0。sample metric 必须有非空 `samples`，并显式维护 `sample_count` 与 `missing_sample_count`；aggregate metric 必须有数值 `value`。`evidence_checks` 必须非空且全为 true。scenario 或顶层 `collection_errors` 会原样并入机器可读 errors，使最终 `valid=false`。

未知扩展字段、额外 metric label、未知 metric 或未知场景 family 只产生 warning，不因扩展本身失败；但版本化 catalog 中已知 metric 的单位、kind、nullable 与语义错误必须失败。这样可以在不破坏旧证据的情况下增加诊断字段，同时防止改写核心语义。

## 证据保留与失败语义

输出目录中的主要证据：

| 路径 | 内容 |
| --- | --- |
| `plan.json` | 编排计划、destructive 授权状态、preflight errors、三个子步骤 argv 与输出位置。 |
| `p0-summary.json` | finalize 后的版本化机器可读 summary；execute 返回码由它的有效性决定。 |
| `child-status.json` | 已启动子工具的 returncode、开始／结束时间和日志路径；dry-run 或 preflight 失败时可能不存在。 |
| `child-logs/<scenario>.log` | 子工具 stdout/stderr、timeout 或 spawn failure 记录。 |
| `cadence/`、`rebind/`、`backend/` | 对应子工具原始 comparison、manifest、instrumentation、logcat、replay JSON 等证据。 |

子工具失败时，编排器保留已经写出的 artifact 与日志，停止后续 scenario，并用 `child_failed`、`scenario_not_executed`、缺失 artifact、coverage/evidence 错误标记最终 summary。不得删除不利样本、重跑到覆盖失败现场，或把部分样本当成完整覆盖。

离线 schema 与编排单测入口：

```sh
python -m unittest discover -s tools/input-perf -p "test_*.py" -v
```

这些测试不连接设备；它们验证 schema、参数、hash/serial/AVD 拒绝顺序、dry-run 行为和失败证据保留。真实测量仍需在授权的 disposable CI emulator 上另行执行并保留完整输出。
