# 输入性能堆栈与候选诊断开销（2026-12-11）

代码堆栈以 `d44b9bbccd1c07fd28cbe89197f8d104840bf3df` 为基底。#89 至 #97 延续原 PR 编号，#108 和 #109 各自追加一个提交。下表从底层到栈顶排列。12 月 8 日的测量仍采用当时的源码、覆盖文件、APK 与采样协议。[GitHub 堆栈 #96](https://github.com/SandyYuR/Zhongzhou-Goose/stack/96) · [12 月 8 日的分支和验证记录](./2026-12-08-input-control-plane) · [逐提交映射](./commit-map-2026-12-11-input-stack.json)

| PR | 内容 | 此次推送的 HEAD |
| --- | --- | --- |
| [#89](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89) | P0 触摸与负载采样 | `80116585dcc5ae66eddd58eb809a3c92ad30c361` |
| [#90](https://github.com/SandyYuR/Zhongzhou-Goose/pull/90) | P1 即时读取和展示帧 | `48d8ed13b6c1c61207a116f5e86a1bc224007c28` |
| [#91](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91) | P2 导入暂存与提交 | `2881a9339fc25b708b9e1f80784ed27cc503a54d` |
| [#92](https://github.com/SandyYuR/Zhongzhou-Goose/pull/92) | P3 配置监听与候选窗 | `599cee1850f297c761a6bd138b5d14fbe1231010` |
| [#97](https://github.com/SandyYuR/Zhongzhou-Goose/pull/97) | P4 视图和帧取证 | `cc1f9cbfd7b7a1ba48615cdbc92b29b86ab39329` |
| [#108](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108) | 诊断元数据按需计算 | `2566d3ff81ab0eddb119fdf922c43e5b641200f5` |
| [#109](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109) | 主题目录缓存归属 | `2023bc08c6b66947a92a8b385d09c6709bb176bb` |

## 热路径与帧覆盖

候选列表、分页接收器、候选绑定，以及输入视图和键盘的布局与绘制回调，会为诊断生成类名或视图标识。调用普通 Kotlin 函数时实参先于函数内的构建开关求值。#108 将这些元数据改为内联惰性参数。普通 Debug 包中，`InputBroadcaster` DEX 的接收器 `getSimpleName` 调用由两处降为零。诊断包只在回调入口有活动 recorder 时求值。即使元数据求值期间结束旧采样并开启新采样，旧回调也不会记入新一轮。原业务回调执行一次，异常和非局部返回均经过测试。[诊断实现](https://github.com/SandyYuR/Zhongzhou-Goose/blob/2566d3ff81ab0eddb119fdf922c43e5b641200f5/app/src/main/java/org/fcitx/fcitx5/android/utils/P4ViewTiming.kt)

#97 在当前候选窗的同一个 `draw(Canvas)` 内计时，覆盖直接绘制和果冻变形绘制。键盘布局仍先取消失效的笔画手势，辅助栏仍按当前来源选取。P4 分析器以发现起点、首个窗口的实际监听注册时间和覆盖标记交叉核对首显空窗。矛盾数据将帧覆盖标为不完整，同时保留有效的触摸与 CPU 记录。[采样协议](https://github.com/SandyYuR/Zhongzhou-Goose/blob/cc1f9cbfd7b7a1ba48615cdbc92b29b86ab39329/tools/input-perf/P4_PROTOCOL.md)

#109 将主题目录的惰性缓存放到当前 `FcitxApplication`。Windows 全量 JVM 测试中，进程单例曾把前一个测试 Application 的外部目录交给后一个主题配对用例，两段含盘符的路径合在一起后触发 `IOException`。现有主题名、目录结构及回滚断言仍适用。[主题测试的上游记录](./2026-12-11-theme-settings-ci)

## 候选布局对照

另一次试验比较了完整绑定时跳过等值 `LayoutParams` 更新。A 为基线，B 启用试验，A₂ 撤回该改动。每批 18 个独立进程，首次显示、隐藏再显示及跨应用返回、连续输入三个场景各有 5 个无 trace 进程和 1 个单列 trace 进程。下面是连续输入无 trace 样本的每进程候选栏布局线程 CPU 总和中位数。

| 场景 | A | B | A₂ |
| --- | ---: | ---: | ---: |
| 热态候选栏布局 | 32.823 ms | 28.444 ms | 33.500 ms |
| 首轮候选栏布局 | 13.216 ms | 13.963 ms | 14.861 ms |
| 启动至首次观测到几何就绪 | 2,400.239 ms | 2,445.291 ms | 2,444.144 ms |

最后一行来自首次显示场景。三批热态取值范围重叠，B 的首轮布局比 A 高 5.65%。A 和 A₂ 的首键预编辑只有 3/5 份有效观测。18/18 份 A₂ 都有首显监听前空窗，缺失帧保留为未知。本次栈只采用已验证的诊断调用消除，候选布局试验继续留作对照。

测量使用独立的历史 P5 诊断源码 `64b5facb4afc27634bb40c81bee0a56b2af0f1f0` 加冻结的八项覆盖，基线源码清单 SHA-256 为 `d58753603bd67b91b07ad2fd456df60f722c1cabd78b9e443b97c9269e817eca`。A/A₂ 产品摘要为 `e0a94d65a11d3184ed752f644fb6421fbe4c3fb1e0e90e6cb282e3e59b46aa8a`，B 为 `bb756cc93d117955c6e849d6e5c3705ce28975b4d63e02b2ea636cec44112ba5`。三者使用相同的测试 APK `a77a1d2fb301d1849d8edfc2d8ade7246ae2a63d153933276a37e7d6313eddf9`。这些数字只对应这组历史产物。

## 密码菜单回归

#92 首轮远端测试在网页密码框失败。当时编辑器类型已经切到 225，输入法收到的初始选择位置仍为上一轮的 `[5,5]`。通过的相邻层随后收到了本轮四个字符的 `[4,4]`。修正后的夹具在触摸获得焦点、填写四个字符及设置光标后重建输入连接，并在主线程同一次观察中核对编辑器代次、字段、类型与初始选择。菜单关闭后仍等待原定的 750 ms，实际输入一次 `7`，核对原编辑框最终收到 `12377`。[首轮失败任务](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48605859704/job/149364647156) · [本层修正](https://github.com/SandyYuR/Zhongzhou-Goose/commit/707c20dc22d19bb203015a5f2f95342f66c4bb62)

修正后、重排前的集成提交 `8357a8e29fcb8087796dd85b3d482802eae70ea2` 在本机 API 35 上完成普通前端 71/71，失败、错误和跳过均为零。x86_64 产品与测试 APK 的 SHA-256 分别为 `5957b46daa286b8f44c344ffcc905b133b3aad52bd2d68861fc943ca2785fe14` 和 `42dec65fb5db589c347780b24a9247c898d17e0e269b817ea2e781cc36e14d57`。恢复普通数据时 ADB 在写回前断线。设备上线后用同一备份恢复，独立回读三个原 APK、九个数据根、九项设置，并核对应用进程读写能力。受保护方案的 380 个文件和 25 个目录均与测试前一致。

## 首次发布与验证

默认分支从 `04ba6d6c566863389532d698338d5d07dc647710` 重写到 `284ced4b239722fc63ced5bca922f679722a5a04` 后，七层按原顺序重放。新基底的打字特效监听注册和注销，以及堆栈中 `InputView` 的采样与生命周期改动均保留。首次发布的 19 个提交列在[当时的提交映射](https://github.com/SandyYuR/Zhongzhou-Goose/blob/9c24eba51e805d41c728f4f88f31bc3d4543bdfc/docs/maintainer/changes/commit-map-2026-12-11-input-stack.json)。

栈顶 `8abee1d03ac6b84db0f310ec67c87061845a90d2` 的 x86_64 普通 Debug 与 AndroidTest 构建成功。应用 JVM 3,820 项、direct-rime 13 项实际执行，失败、错误和跳过均为零。`lintFxDebug` 报告 0 个错误、642 条警告。性能工具 222 项、仓库工具 30 项通过。产品与测试 APK 的 SHA-256 分别为 `7c22455f0303a9026002d476533b97e23d7e115dc6ca74cb298a83ba230c4857` 和 `e8a0cb70fa930e255a15368b24fc805d0e38341d2e628d03132572534e257f43`。APK 白名单和原生链接审计绑定该产品、对应构建目录与固定 SDK。普通产品的 `InputBroadcaster` DEX 中接收器类名查询为零。

诊断开启的 #108 `36f4a6ef944e8a9bdb045d366f059dad85f868f9` 执行 23 项定向测试，固定节拍、控制面和 P4 三种专用 AndroidTest 探针编译成功。最终 #92 与栈顶 #109 的远端 API 35 JUnit 各为 71/71，均包含网页密码框用例。GitHub 按各层 HEAD 执行对应检查。[#92 设备复验](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48618217482/job/149409183987) · [#108 检查](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108/checks) · [#109 设备复验](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48618214411/job/149409123087)

## 审阅修正与整栈复核

默认分支更新内置引擎后，七层代码在 `d44b9bbccd1c07fd28cbe89197f8d104840bf3df` 上形成 24 个线性提交。栈顶是 `2023bc08c6b66947a92a8b385d09c6709bb176bb`。Git 按默认分支和栈顶计算的合并内容树为 `3608c5c39d6ec30d23fa3c0106a86945df53b3fc`，与本次构建的源码树一致。[完整提交映射](./commit-map-2026-12-11-input-stack.json)

- #89 将控制面运行 ID 写入报告正文，P0 计划及摘要登记固定顺序的混杂因素。耗时与计数按非负值校验，计划偏差可以有符号。重绑和后端回放都依据 APK 清单处理临时模拟器上的签名冲突。[运行 ID](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89#discussion_r4878197384) · [采样顺序](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89#discussion_r4878197409) · [数值校验](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89#discussion_r4878197429) · [换签安装](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89#discussion_r4878197442)
- #91 逐块处理文件和目录条目的正文，统一检查中断并累计解压预算。回归覆盖临界字节数及目录条目读取途中取消后的暂存清理。[审阅意见](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91#discussion_r4877894409)
- #90 的展示帧在同一临界区内发布，变化标志直接保存在局部变量中。预编辑空值判断返回布尔值。普通产品 DEX 已核对这两处临时对象的消除。[发布实现](https://github.com/SandyYuR/Zhongzhou-Goose/commit/48d8ed13b6c1c61207a116f5e86a1bc224007c28)
- #97 校验视图记录器的实际 trace 开关与样本模式。帧的首绘标志缺失或不可用时，分析器将该帧标为未知。历史 A₂ 的 18 个进程在修订前后均保留输入与视图重复样本资格，具有完整帧覆盖的进程数两次均为 0。[分析器修订](https://github.com/SandyYuR/Zhongzhou-Goose/commit/cc1f9cbfd7b7a1ba48615cdbc92b29b86ab39329)

本轮首批设备作业中，#89 和 #92 在引擎管理页销毁测试观察到相同的竞态。主线程清理暂存文件与目录时，测试线程在文件被移除后提前检查了目录。公共用例现从主线程确认销毁回调完成，随后检查文件和目录，期限为原有的五秒。[#89 首次失败](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48636961967/job/149476002899) · [#92 首次失败](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48636960042/job/149475999107) · [回归修正](https://github.com/SandyYuR/Zhongzhou-Goose/commit/80116585dcc5ae66eddd58eb809a3c92ad30c361)

整栈使用锁定 SDK `android-sdk-20261211-1`。普通 Debug 与 AndroidTest 构建成功，应用 JVM 3,820 项、direct-rime JVM 15 项、#108 诊断定向 JVM 23 项均已执行，失败、错误和跳过均为零。三种专用探针编译成功。性能工具 226 项、仓库工具 30 项通过。lint 有 0 个错误、642 条警告。产品 APK 的 SHA-256 为 `7467e4b1b29a6ae6a207f50b8fe0ad857d53671d37619cfd261172a4c2eb2030`，普通 AndroidTest APK 为 `123b638c9957e2c77c4e81ec39689358a7d07143d175d1312996adf6f3f7b27e`。APK 白名单及原生链接审计均使用本次构建输入。[栈顶检查](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109/checks)
