# 2026-12-08 输入与控制面分支对照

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

> **后续范围收口（2026-12-09，UTC+08:00）：P1／P2／P3 实现与对应 JVM 范围已完成，P4 本轮不扩大拆分，最终普通前端 v7 已通过；整体收尾尚未完成。** P1 51、P2 82＋11、P3 55 项保持下方实际 v2 执行 SHA；全量 3,629 项／434 份 XML 和性能工具 181 项保持实际 `53aafd45625d86e5cfad8c7c71c036b29a7c6871`。后继 AndroidTest／探针差异范围单独核对，不重标旧执行，也不继承旧产品性能数字。
>
> 跨应用保持既有单会话生命周期契约：已有 program／session、临时 ASCII／preedit、editor epoch 与提交保全，以及真实双包已提交文本后切换和预览的组合覆盖；不夸称同一条真实双包非空 composition 全矩阵，也不新增该矩阵为门槛。P4 缺少指向 InputView 具体剩余职责的可归因证据，本轮不继续大拆。六份配置样本的双侧结构相同，after layout atomic 570.8981 ms 长尾保留；不据此声称 parse 减少、热点消失、CPU 为 0 或 P3 性能收益。
>
> v5 普通产品 `f747adb3219be93aef673f35ee46cfd4d67bad04` 菜单单方法 1/1 通过，但整套 67/66/1 为标点失败；v6 `6d46a30f16585a72c8b5a15d3dce981afde9e8aa` 标点通过，整套仍 67/66/1，菜单打开前同一 session 289 的 producer version 期望 859、显示 857。该断言与旧 epoch 4／6 不同。v7 `b7687543fe95b8e228d51bea4c753a332d37b280` 仅修正 AndroidTest 准备观察，完整普通前端 67/67 通过、`full_gate=true`，开始／结束保护和 12 项 cleanup 全通过；下方前次状态与失败记录均保留。
>
> v6 正式回程失败；独立导入的 before 前两份 raw／instrumentation 完成，但第三次断线、外层 cleanup 和整批失败。后续独立恢复确认 380 个文件／25 个目录未变，不改原批次状态；recovered-1 为零样本、直接 `TypeError('data must be str, not NoneType')`，三次保护与五项 cleanup 成功，前置 UTF-8 日志解码问题另记。诊断、校准和恢复均不补成正式 pair。随后独立 recovered-2 在固定 v6 协议、无 trace／诊断的正式模式下完成 before／after 各 3 个新进程，六份样本各 18 次有效触摸、全部通过；API 区间中位数 before 4734.717142 ms、after 5284.622700 ms，after 变差，逐进程分发长尾保留。四次保护及五项 cleanup 通过，`subset_execution_complete=true`、`original_p0_complete=false`。固定 v6 的独立 settings recovered-1 随后也完成 before／after 各 3 个新进程，六份样本各 9 次有效触摸、全部通过，四次保护及五项 cleanup 通过。最小本机补充对照现具有效 pair，但不提升原 P0／CI 基线身份；最终 CI 与完整文档门禁仍待登记。详见[范围收口与后续设备复核](../perf/2026-12-08-input-control-plane.md#范围收口与后续设备复核-2026-12-09)。

> **前次正确性复核（2026-12-09，UTC+08:00）：JVM 与性能工具通过，普通设备前端未通过。** `53aafd45625d86e5cfad8c7c71c036b29a7c6871` 已实际执行全量 JVM，434 份报告、3,629 项，失败／错误／跳过均为 0；性能工具 181 项、3.888 s、退出码 0。
>
> 普通产品 `1cd2e8b39070c6de3c30e84ef38b8983548a5bc0` 整套 67 项中 66 通过、1 失败；`candidateActionMenuCannotOutliveItsEditor` 断言为 `expected:<275> but was:<277>`。同一组主 APK／AndroidTest APK 的单方法复现为 1 项执行、1 失败，断言为 `expected:<4> but was:<6>`。两次开始／结束源保护和各 12 项 cleanup 均通过，`cleanup_complete=true`；诊断已定位测试等待条件的跨主线程取样问题，本次修正仅涉及 AndroidTest，待编译与设备复验。完整身份与凭据见[性能报告的最终正确性复核](../perf/2026-12-08-input-control-plane.md#最终正确性复核-2026-12-09)。
>
> 已固化源码比较仅见 `tools/input-perf/ControlPlaneWorkloadTest.kt` 在这两个提交间不同，不将 JVM／构建通过或源码范围相同解释为设备通过，也不重标历史执行的 SHA。下方旧产品前端通过记录与 v5 正式统计保持原范围；v6 校准不插入正式测量。最终 CI、文档完整门禁、推送、PR、合入与发布仍须各自验证。

> **后续复核（2026-12-09，UTC+08:00）：v5 正式节拍与 v2 独立 JVM 结果已登记，整体仍待完成。** [本机性能观察](../perf/2026-12-08-input-control-plane.md)新增固定 v5 探针在旧生产 before `130d14bc4631acc55663011d888833c73539f5f7`／after `66f822ec7b68d481d3974299fb04357636bc432e` 上的六进程正式记录：每侧 3 个进程×6 轮、首轮 3／热态 15，全部完整；准备排队、sync、首键与首 commit 成本以及不利样本均保留。部分中位数下降，但首轮提交采集中位数及部分最大值变差，不据此称全面提速；host onDraw／PreDraw 不是呈现时间。
>
> | 已执行门禁 | 实际 v2 源码完整 SHA | 项数／XML 报告数 |
> | --- | --- | ---: |
> | P1 即时读取／展示 | `212816cff0a5a8ea76931f5eefc4214ca662e04c` | 51／7 |
> | P2 导入／维护 | `9884a4570344cdbb743fad47443748d19a341ef9` | 82／5 |
> | P2 ProfileArchive | `9884a4570344cdbb743fad47443748d19a341ef9` | 11／1 |
> | P3 配置／候选重建 | `c6b28414535ac3d1936d640f42bd2891d3480019` | 55／5 |
> | 联合点上游 PNG／图标／主题回归 | `eb2263c664ba9decadf5b11a9afeba63e1c70b60` | 49／5 |
>
> 各套失败／错误／跳过均为 0，分类验证记录与 JUnit XML、实际执行日志一致。P1 首次参数调用失败且未执行测试、P2 Archive 先前 FROM-CACHE 尝试继续保留；上表不以缓存命中代替实际执行。v2 范围以表中 SHA 为准，不将这些结果或旧生产 APK 测量继承给后续 v3 HEAD／新构建。下方分类快照和[冻结提交映射](./commit-map-2026-12-08-input-control-plane.json)保持原登记，未回写历史门禁。
>
> **控制面仍未完成：** v5 设置／导入校准两侧每方法各 1 trial，共 4 样本通过，只作校准。随后设置正式 before 第 1、2 trial 各 9 次有效触摸完整，第 3 trial 第二应用输入成功、返回原应用时 n／i 缺少窗口回执；after 未执行。独立 import 正式在 before 第 1 trial 的 BenchHost 绑定准备阶段超时，API 和键入尚未开始。这两类正式失败、恢复与保护凭据分别保留，不能由校准或新 APK 构建代替。`ci_baseline_eligible=false`、`original_p0_complete=false`；最终 CI、文档完整门禁、PR 与发布均未据此宣称通过。

> **后续更正（2026-12-09，UTC+08:00）：最终分类提交已固定，验证待完成。** 代码基线更新为 `4fa86c3607a7c5411ca647726f3c52c99ceaa369`，文档基线更新为 `docs@0699593526af22fa4efd717026d01558be792781`，文档工作分支为 `fix/docs-input-performance-v2-20261208`。下表登记最终本地分类；[提交映射](./commit-map-2026-12-08-input-control-plane.json)的顶层对应新分类，`historical_classification` 完整保留原映射。下方原分类正文与验证数字保持当时记录。
>
> | 分类 | 最终分支与完整提交 | 标签距离／可达提交数 |
> | --- | --- | --- |
> | P0 前置夹具 | `0e82cd03ba929518313682da71be2ddd2966476f`；重放自 `a195617b471d1ce3ff4ec63c3cc8fed54f68951d` | 5／2908 |
> | P0 初始探针 | `d2825ea3a1d949d101ead52aa4cc117637df918f`；重放自 `d0006c18955c8df33b6a3f005ab1633139ee00cf` | 6／2909 |
> | P0 探针修正 | `fix/input-p0-final-v2-20261208` · `a6c613c93b802d2dbe544a83e449369879c5488d`；校验真实触摸接收并保留准备成本 | 7／2910 |
> | P1 即时读取 | `fix/input-p1-final-v2-20261208` · `212816cff0a5a8ea76931f5eefc4214ca662e04c` | 8／2911 |
> | P2 导入事务 | `fix/input-p2-final-v2-20261208` · `9884a4570344cdbb743fad47443748d19a341ef9` | 9／2912 |
> | P3 配置刷新 | `fix/input-p3-final-v2-20261208` · `c6b28414535ac3d1936d640f42bd2891d3480019` | 9／2912 |
> | 联合验证点 | `fix/input-integration-final-v2-20261208` · `eb2263c664ba9decadf5b11a9afeba63e1c70b60` | 10／2913 |
>
> P0 顺序为前置夹具 → 初始探针 → 探针修正，P1 直接基于最终 P0。P2 与 P3 的直接父提交均为 P1 `212816cff0a5a8ea76931f5eefc4214ca662e04c`，P3 不依赖 P2。联合点直接基于 P2 `9884a4570344cdbb743fad47443748d19a341ef9` 并加入 P3 内容，仅供联合验证，不作为混合 PR 或发布分支；联合结果不能代替独立分支门禁。
>
> 版本计数使用 `git rev-list --count <sha>` 与 `git describe --tags --long --always --exclude=v0-archive-* <sha>` 分别核对。本地最近标签为 `nightly-0.1.3-929-gb65bdfcda-20261208-014956`，新代码基线的标签距离／可达提交数为 4／2907；各提交完整 describe 值见映射。这些是 Git 元数据，不是 Android `versionCode`，也不表示已有对应 APK。六组旧新重放提交经单提交 `git range-diff` 核对均为 `=`，新 P0 修正独立登记；补丁一致不代替新树的验证。
>
> **测量与验收边界：** [本机性能观察](../perf/2026-12-08-input-control-plane.md)仍固定旧产品 before `130d14bc4631acc55663011d888833c73539f5f7`／after `66f822ec7b68d481d3974299fb04357636bc432e`。新最终分类的正确性、构建、产物审计、普通前端设备、独立分支和文档完整门禁均待执行或核验；旧 JVM、工具、前端与性能数值不继承到新 HEAD。性能报告在 P0 独立审查后另行登记；本次只更新分类关系。最终分支当前未推送、未创建 PR、未合入或发布。

> **后续证据补充：** [本机性能观察](../perf/2026-12-08-input-control-plane.md)已登记后端、重绑定和配置正式对照，以及全量 JVM／普通前端复验与保留的失败。v2 设置往返单 trial 校准确认第二应用首个 `n` 误投应用窗口，旧探针因缺少接收窗口检查而误判命中。后续 v3 两侧 AndroidTest 已编译通过；节拍校准 before 完成 6 轮，after 首轮计划 `n` 实际由登记为 `j` 的键接收且窗口映射差为 214 px，随后缺少 `i` dispatch；v3 设置校准首次因上传空间不足而 samples=0，随后同产品／同探针两侧各 1 个 trial 校准通过。固定节拍与正式统计仍未完成，整体尚未验收。下文保留分类时的提交和门禁快照，后续结果不回写为首次已通过。

> **交付状态：待完成。** 本页固定本轮分类时的代码与文档关系；最终独立分支门禁、设备测量、CI、PR 和交付状态尚待补充。已执行的局部门禁只按各自范围记载，不据此宣称整体通过或性能提升。

代码基线为 `130d14bc4631acc55663011d888833c73539f5f7`，文档基线为 `docs@c3f24f2aae4e95b499640eaea85ec038c63ea884`。本轮文档工作分支为 `fix/docs-input-performance-20261208`；下列代码分支均按本地分类时的固定提交登记，不代表已经合入默认分支或发布。完整提交元数据、改动路径及文档对应见[提交映射](./commit-map-2026-12-08-input-control-plane.json)。

## 分类与分支关系

| 分类 | 分支与固定终点 | 内容及边界 |
| --- | --- | --- |
| 测试夹具修正 | `a195617b471d1ce3ff4ec63c3cc8fed54f68951d`，位于 P0 之前 | 规范词库测试换行并复位维护夹具；与生产改动分开登记。 |
| P0 测量工具 | `fix/input-p0-probes-20261208` · `d0006c18955c8df33b6a3f005ab1633139ee00cf` | 补齐输入性能场景探针、版本化 summary、首轮／后续轮次及相应测试；工具协议与测量结果分开。 |
| P1 即时读取 | `fix/input-p1-immediate-20261208` · `5591810a458668547c2921a2a37dd6d73f5e9a89` | 限定只读即时 API，并以同一展示帧捕获相关缓存；保留真实输入 owner、门控与事件顺序。 |
| P2 导入事务 | `fix/input-p2-import-20261208` · `bf5ba8cb33675e267feb1dec3f7055dca17e0e1d` | 将 ZIP 暂存及提交前失败清理移到 IO，提交前复查和提交仍在同一 owner critical section。 |
| P3 配置刷新 | `fix/input-p3-config-20261208` · `61b95dce2bea750fd2ca38d7eece4d956b65eefb` | 按文件完成事件刷新、重用未变目标的监听，并按候选偏好区分运行时更新与整窗重建。 |
| 联合测量 | `fix/input-performance-integration-20261208` · `66f822ec7b68d481d3974299fb04357636bc432e` | 在 P2 上加入 P3 内容，仅用于组合测量，不作为新增功能组或独立发布分支。 |

P2 与 P3 的直接父提交均为 P1 `5591810a458668547c2921a2a37dd6d73f5e9a89`，是兄弟分支；P3 不以 P2 为前置。联合测量点的父提交是 P2，不能由联合结果替代两个独立分支的验证。映射按真实提交时间排序，末项 `61b95dce` 同时作为映射的 `head`；这里的 `head` 是跨分支索引终点，实际拓扑以各行 `parents` 和 `branch_topology` 为准。

P4 的额外 UI 布局、绘制和渲染优化已全部撤回，不列为交付项。仅保留 P1 所需的 `InputView` 同一回调读取 panel、输入法条目和状态菜单，不将其表述为独立的 UI 性能优化。

## 行为与文档对应

| 内容 | 保持的行为边界 | 现行文档 |
| --- | --- | --- |
| 即时 API 与展示帧 | `runImmediately` 只读、不可挂起，在调用线程执行并保留取消检查。四类展示缓存捕获同一帧；会话、候选上下文和门控保持实时校验，副作用继续走原 owner。 | [后端展示与菜单](../implementation/correctness-contracts.md#后端展示与菜单) |
| 导入暂存与提交 | 取得原维护 Mutex 后再持有控制面 lease；重文件准备和提交前失败清理在 IO，revalidate 与 commit 保持同一 owner 区间，取消、回滚和 lease 收尾均保留。 | [维护与绑定恢复协调](../implementation/correctness-contracts.md#维护与绑定恢复协调) · [方案 ZIP 导入](../implementation/correctness-contracts.md#方案-zip-导入) |
| 配置完成事件 | `CREATE`／`MODIFY` 不作为半成品的读取信号；写关闭、原子移入及目标变化沿共享监听处理。构造敏感项与未知候选偏好继续重建。 | [正确性契约](../implementation/correctness-contracts.md) |
| 验证入口与测量语义 | 相关 JVM 与设备门禁各自保留；固定节拍首轮和同进程后续轮次分组，控制面补充观察不替代原 P0 三场景。 | [维护门禁](../DIRECT_RIME_MAINTAINER_GUIDE_zh-CN.md#按改动选择验证门禁) · [P0 输入性能基线协议](../perf/p0-baseline.md) |

## 本机补充测量的边界

本轮本机测量经过单独授权，使用长期设备上的受控补充流程。其结果须标记 `local-authorized`、`ci_baseline_eligible=false` 和 `original_p0_complete=false`；它不是 disposable CI 基线，也不放宽原 P0 编排器对本机长期 AVD 的拒绝规则。

夹具准备只读取原方案目录 `/storage/emulated/0/Documents/rime-wanxiang`，不改写原目录；冻结完整副本用于测试，不裁掉模型或数据来缩减输入。最终报告仍需补齐原目录前后清单核验、fixture 摘要、APK／源码／harness 身份及恢复记录。测试 fixture 准备的 1 GiB 解压预算仅属于测试实现，生产 `ProfileArchive` 的累计解压预算保持 512 MiB。

校准、正式采集、trace／no-trace、普通／诊断构建和进程首轮／后续轮次分别保留。屏幕休眠、host 未 served 或绑定等待超时属于准备失败；失败日志和不利样本保留，不能删掉后只报告有利结果。缺失覆盖不补零，CPU 侧 draw 或 PreDraw 回调不解释为触摸到光子时间。

已完成的局部观测、失败与覆盖限制见[本机性能观察](../perf/2026-12-08-input-control-plane.md)。该报告保留固定源码、APK 和探针身份，原始私有日志未作公开附件；整体测量尚未完成，本页不填写全面提速、功耗或帧率收益。

## 分类时的历史门禁记录

| 检查 | 分类时的记录与范围 |
| --- | --- |
| 联合 JVM 初次运行 | 执行 3,614 项，失败 2、错误 0、跳过 0；这次运行没有通过。失败归为测试夹具问题，随后以独立测试提交修正。 |
| 夹具修正定向复跑 | 分类记录中 12 项通过，失败、错误、跳过均为 0；只证明定向覆盖，不能覆盖为最终全量通过。 |
| 性能工具测试 | 分类记录中 177 项通过，失败、错误、跳过均为 0；后续探针或安装策略修复后仍须更新最终工具门禁。 |
| 最终全量 JVM 与独立分支门禁 | 待完成；需分别记录 P1、P2、P3 的实际测试提交和范围。 |
| 最终产物、设备前端回归与完整测量 | 待完成；需固定实际 APK／源码／SDK／fixture／harness 身份，记录失败、恢复及缺失覆盖。 |
| 文档完整门禁 | 待完成；最终正文和证据落盘后再构建并运行链接、目录、搜索、覆盖与证据检查。 |
| CI、草稿 PR 与发布 | 待完成；本页不将本地分类提交称为已推送、已合入或已发布。 |

## 最终交付前更新

后续测试工具修复可能推进或重写提交。最终交付前需要重新核对：各分类分支终点及父子关系、联合测量源码和 APK 身份、提交映射的 `base`／`head`／`commits`／`branch_topology`、完整验证表，以及性能报告和附件入口。正式记录固定后，如提交再改写或合入，按[文档维护约定](../documentation.md#提交对照的登记方式)在页首追加后续更正／复核说明，不回填成原先已经通过。
