# 输入控制面堆栈 #96 的七层改动与验证（2026-12-11）

> **2026-12-13 后续复核。** 六个活跃 PR 已依次压缩合入 `Zhongzhou-Goose`，主题目录修复已在此前入主线。最终提交、内容树与合入后的 CI 见[合入记录](./2026-12-13-input-stack-merge)。

> **2026-12-12 后续复核。** 六个活跃代码 PR 已在 `22f241b71b705d58620166214349691f5827aed2` 上重新变基，栈顶为 `5960d40c13066ddf33d5f1b9323663302a3a356d`。主题目录修复已由 `b21eec5640de4e3de42305824200d9e58e73bdd4` 进入默认分支，#109 已关闭。当前六层依赖、23 笔提交与本轮 CI 见[变基复核](./2026-12-12-input-stack-rebase)及[新旧提交映射](./commit-map-2026-12-12-input-stack-rebase.json)。下文的七层提交、APK 摘要、测试计数和性能样本均对应 12 月 11 日的验收。

这组改动从输入采样开始，覆盖即时读取、方案导入、配置刷新和视图热点，最后两层处理诊断开销与主题目录。七个代码 PR 的合入目标为 `Zhongzhou-Goose`，配套文档 PR #94 面向 `docs` 分支。[代码堆栈 #96](https://github.com/SandyYuR/Zhongzhou-Goose/stack/96) · [文档 PR #94](https://github.com/SandyYuR/Zhongzhou-Goose/pull/94)

## 七层改动与依赖

代码基底为 `d44b9bbccd1c07fd28cbe89197f8d104840bf3df`，栈顶为 `2023bc08c6b66947a92a8b385d09c6709bb176bb`。下表按合入顺序列出各层的直接基底、固定提交和对应的 API 35 普通前端设备作业。每份 JUnit 均实际执行 71 项，失败、错误和跳过均为零。[24 笔提交与文档映射](./commit-map-2026-12-11-input-stack.json)

| 代码 PR | 直接基底 | 本层改动 | 固定提交与设备验收 |
| --- | --- | --- | --- |
| P0 [#89](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89) | `Zhongzhou-Goose` | 固定节拍探针记录实际触摸与窗口接收，分别统计进程首轮和热态。重绑定与后端回放另有各自的测量口径。 | [80116585d](https://github.com/SandyYuR/Zhongzhou-Goose/commit/80116585dcc5ae66eddd58eb809a3c92ad30c361) · [71/71](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48639824050/job/149486394072) |
| P1 [#90](https://github.com/SandyYuR/Zhongzhou-Goose/pull/90) | #89 | 一次即时读取从同一发布帧取得输入法条目、状态区、预编辑和输入面板。会话代次与候选动作上下文在使用时读取，输入副作用沿既有队列交给唯一的 native owner。 | [48d8ed13b](https://github.com/SandyYuR/Zhongzhou-Goose/commit/48d8ed13b6c1c61207a116f5e86a1bc224007c28) · [71/71](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48639829659/job/149486394588) |
| P2 [#91](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91) | #90 | 方案 ZIP 在可中断的 IO 线程上暂存。控制面租约覆盖暂存与清理，提交前由 owner 复核状态，再发布目录、登记并激活方案。 | [2881a9339](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2881a9339fc25b708b9e1f80784ed27cc503a54d) · [71/71](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48639823945/job/149486362742) |
| P3 [#92](https://github.com/SandyYuR/Zhongzhou-Goose/pull/92) | #91 | 按写入完成、移动或删除事件刷新配置，切换布局时复用无关的目录监听。候选窗的动态偏好走局部更新，构造时读取的偏好和未知键触发重建。 | [599cee185](https://github.com/SandyYuR/Zhongzhou-Goose/commit/599cee1850f297c761a6bd138b5d14fbe1231010) · [71/71](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48639825534/job/149486369759) |
| P4 [#97](https://github.com/SandyYuR/Zhongzhou-Goose/pull/97) | #92 | 在输入视图、候选和键盘回调中采集热点。分析器核对实际监听注册时间，分别给出输入、视图 CPU 和帧的覆盖情况。 | [cc1f9cbfd](https://github.com/SandyYuR/Zhongzhou-Goose/commit/cc1f9cbfd7b7a1ba48615cdbc92b29b86ab39329) · [71/71](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48639826360/job/149486413336) |
| 诊断开销 [#108](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108) | #97 | 沿用 P4 的采样点，只有回调入口存在活动记录器时才计算接收器类名和视图标识。 | [2566d3ff8](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2566d3ff81ab0eddb119fdf922c43e5b641200f5) · [71/71](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48639825834/job/149486343652) |
| 主题目录 [#109](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109) | #108 | 由当前 Application 惰性缓存主题目录。全量 Robolectric 创建多个 Application 时，各自的主题读写落在对应沙箱。 | [2023bc08c](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2023bc08c6b66947a92a8b385d09c6709bb176bb) · [71/71](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48639828913/job/149486358661) |

## 审阅修正与整栈复核

按代码基底与栈顶计算的模拟合并内容树为 `3608c5c39d6ec30d23fa3c0106a86945df53b3fc`，与本次构建使用的树一致。原有 19 笔提交的 stable patch ID 逐笔核对一致，另有 5 笔提交处理审阅意见、独立审查发现和设备回归。

| 验证对象 | 结果 |
| --- | --- |
| 栈顶普通 Debug | x86_64 产品和 AndroidTest 均构建成功。应用 JVM 3,820 项、direct-rime JVM 15 项，失败、错误、跳过均为零。 |
| #108 诊断构建 | 23 项定向 JVM 测试全部通过。固定节拍、控制面和 P4 三种专用 AndroidTest 探针均编译成功。 |
| 工具与静态检查 | 性能工具 226 项、仓库工具 30 项通过。`lintFxDebug` 有 0 个错误、642 条警告。 |
| APK 与原生链接 | 使用 SDK 锁 `android-sdk-20261211-1`、本次构建目录和实际产品，通过 APK 白名单与链接审计。 |

本次产品 APK 的 SHA-256 为 `7467e4b1b29a6ae6a207f50b8fe0ad857d53671d37619cfd261172a4c2eb2030`，普通 AndroidTest APK 为 `123b638c9957e2c77c4e81ec39689358a7d07143d175d1312996adf6f3f7b27e`。[栈顶检查](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109/checks)

五条行内审阅意见集中在 #89 和 #91。#89 让控制面文件名和报告正文共用 `run_id`，在 P0 计划与摘要中标记固定采样顺序带来的混杂因素，并校验非负时长和带符号的计划偏差。重绑和后端回放的换签分支以模拟 adb 验证。[运行 ID](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89#discussion_r4878197384) · [采样顺序](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89#discussion_r4878197409) · [数值范围](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89#discussion_r4878197429) · [换签安装](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89#discussion_r4878197442)

#91 对文件及目录条目的正文逐块检查取消，共用 512 MiB 解压预算。回归覆盖预算临界值及读取目录条目途中取消后的暂存清理。[导入审阅意见](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91#discussion_r4877894409) · [导入事务契约](../implementation/correctness-contracts#方案-zip-导入)

## 热路径与帧覆盖

#90 在同一临界区发布展示帧，用局部变量保存变化标志。预编辑空值判断直接返回布尔值。普通产物 DEX 已核对这两处临时对象的消除。[发布实现](https://github.com/SandyYuR/Zhongzhou-Goose/commit/48d8ed13b6c1c61207a116f5e86a1bc224007c28)

#97 在同一个 `draw(Canvas)` 回调内计时，覆盖候选窗直接绘制和果冻变形绘制。键盘布局先取消失效的笔画手势，辅助栏按当前来源选取。分析器核对视图记录器的 `traceSections` 与样本模式，并用最早窗口的实际注册时间核对首显空窗。首绘标志缺失或不可用的帧标记为未知，稳态统计只接收明确的非首绘帧。[P4 采样协议](https://github.com/SandyYuR/Zhongzhou-Goose/blob/cc1f9cbfd7b7a1ba48615cdbc92b29b86ab39329/tools/input-perf/P4_PROTOCOL.md)

#108 将诊断标签和视图标识改为内联惰性参数。普通 Debug 包中，`InputBroadcaster` DEX 的接收器 `getSimpleName` 调用由两处降为零。诊断包把回调记入入口时捕获的采样轮次。测试覆盖轮次切换、业务回调只执行一次、异常和非局部返回。[诊断实现](https://github.com/SandyYuR/Zhongzhou-Goose/blob/2566d3ff81ab0eddb119fdf922c43e5b641200f5/app/src/main/java/org/fcitx/fcitx5/android/utils/P4ViewTiming.kt)

## 回归与修复

### 引擎管理页销毁

首批设备作业中，#89 和 #92 在暂存文件被移除后、主线程清理其目录前作了断言。公共用例现从主线程确认 `onDestroy()` 完成，再检查文件和目录，期限为原有的五秒。[#89 失败任务](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48636961967/job/149476002899) · [#92 失败任务](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48636960042/job/149475999107) · [公共用例修正](https://github.com/SandyYuR/Zhongzhou-Goose/commit/80116585dcc5ae66eddd58eb809a3c92ad30c361)

### 密码菜单回归

重排前，#92 的首轮远端测试在网页密码框失败。当时编辑器类型已经切到 225，输入法收到的初始选择位置仍为上一轮的 `[5,5]`。通过的相邻层随后收到了本轮四个字符的 `[4,4]`。修正后的夹具在触摸获得焦点、填写四个字符及设置光标后重建输入连接，并在主线程同一次观察中核对编辑器代次、字段、类型与初始选择。菜单关闭后仍等待原定的 750 ms，实际输入一次 `7`，核对原编辑框最终收到 `12377`。[首轮失败任务](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48605859704/job/149364647156) · [当时的夹具修正](https://github.com/SandyYuR/Zhongzhou-Goose/commit/707c20dc22d19bb203015a5f2f95342f66c4bb62)

### 配对主题回滚

Windows 全量 JVM 测试中，进程单例将前一个测试 Application 的外部目录交给下一个主题配对用例，两段含盘符的路径拼在一起，触发了 `IOException`。#109 将目录缓存归属到当前 Application，配对回滚断言在完整套件中通过。[原测试记录](./2026-12-11-theme-settings-ci) · [主题文件契约](../implementation/correctness-contracts#设置与主题)

## 候选布局对照

P5 在独立的历史诊断源码上试验了完整绑定时跳过等值 `LayoutParams` 更新。A 为基线，B 启用改动，A₂ 撤回改动。每批 18 个独立进程，首次显示、隐藏再显示及跨应用返回、连续输入三个场景各有 5 个无 trace 进程和 1 个单列的 trace 进程。表中为无 trace 样本的每进程中位数。

| 场景与指标 | A | B | A₂ |
| --- | ---: | ---: | ---: |
| 连续输入，热态候选栏布局线程 CPU 总和 | 32.823 ms | 28.444 ms | 33.500 ms |
| 连续输入，首轮候选栏布局线程 CPU 总和 | 13.216 ms | 13.963 ms | 14.861 ms |
| 首次显示，从启动到观测到几何就绪的经过时间 | 2,400.239 ms | 2,445.291 ms | 2,444.144 ms |

三批热态取值范围重叠，B 的首轮布局成本比 A 高 5.65%。A 和 A₂ 的首键预编辑各有 3/5 份有效观测。用修订前后的分析器复核 A₂，18 份输入与视图样本均符合统计条件，完整帧覆盖均为 0/18。候选布局改动留在实验记录中。

测量使用独立的历史 P5 诊断源码 `64b5facb4afc27634bb40c81bee0a56b2af0f1f0` 加冻结的八项覆盖，基线源码清单 SHA-256 为 `d58753603bd67b91b07ad2fd456df60f722c1cabd78b9e443b97c9269e817eca`。A/A₂ 产品摘要为 `e0a94d65a11d3184ed752f644fb6421fbe4c3fb1e0e90e6cb282e3e59b46aa8a`，B 为 `bb756cc93d117955c6e849d6e5c3705ce28975b4d63e02b2ea636cec44112ba5`。三者使用相同的测试 APK `a77a1d2fb301d1849d8edfc2d8ade7246ae2a63d153933276a37e7d6313eddf9`。这些数字只对应这组历史产物。

## 首次发布与验证

::: details 早期提交、APK 与设备恢复记录

修正后、重排前的集成提交 `8357a8e29fcb8087796dd85b3d482802eae70ea2` 在本机 API 35 上完成普通前端 71/71，失败、错误和跳过均为零。x86_64 产品与测试 APK 的 SHA-256 分别为 `5957b46daa286b8f44c344ffcc905b133b3aad52bd2d68861fc943ca2785fe14` 和 `42dec65fb5db589c347780b24a9247c898d17e0e269b817ea2e781cc36e14d57`。恢复普通数据时 ADB 在写回前断线。设备上线后用同一备份恢复，独立回读三个原 APK、九个数据根、九项设置，并核对应用进程读写能力。受保护方案的 380 个文件和 25 个目录均与测试前一致。

默认分支从 `04ba6d6c566863389532d698338d5d07dc647710` 重写到 `284ced4b239722fc63ced5bca922f679722a5a04` 后，七层按原顺序重放。新基底的打字特效监听注册和注销，以及堆栈中 `InputView` 的采样与生命周期改动均保留。首次发布的 19 个提交列在[当时的提交映射](https://github.com/SandyYuR/Zhongzhou-Goose/blob/9c24eba51e805d41c728f4f88f31bc3d4543bdfc/docs/maintainer/changes/commit-map-2026-12-11-input-stack.json)。

栈顶 `8abee1d03ac6b84db0f310ec67c87061845a90d2` 的 x86_64 普通 Debug 与 AndroidTest 构建成功。应用 JVM 3,820 项、direct-rime 13 项实际执行，失败、错误和跳过均为零。`lintFxDebug` 报告 0 个错误、642 条警告。性能工具 222 项、仓库工具 30 项通过。产品与测试 APK 的 SHA-256 分别为 `7c22455f0303a9026002d476533b97e23d7e115dc6ca74cb298a83ba230c4857` 和 `e8a0cb70fa930e255a15368b24fc805d0e38341d2e628d03132572534e257f43`。APK 白名单和原生链接审计绑定该产品、对应构建目录与固定 SDK。普通产品的 `InputBroadcaster` DEX 中接收器类名查询为零。

诊断开启的 #108 `36f4a6ef944e8a9bdb045d366f059dad85f868f9` 执行 23 项定向测试，固定节拍、控制面和 P4 三种专用 AndroidTest 探针编译成功。该轮 #92 与栈顶 #109 的远端 API 35 JUnit 各为 71/71，均包含网页密码框用例。[#92 设备复验](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48618217482/job/149409183987) · [#108 当次检查](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48618471803) · [#109 设备复验](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48618214411/job/149409123087)

:::

[12 月 8 日分支对照](./2026-12-08-input-control-plane) · [12 月 8 日性能观察](../perf/2026-12-08-input-control-plane) · [P0 采样协议](../perf/p0-baseline)
