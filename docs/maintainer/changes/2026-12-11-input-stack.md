# 输入性能堆栈与候选诊断开销（2026-12-11）

代码堆栈以 `284ced4b239722fc63ced5bca922f679722a5a04` 为基底。#89 至 #97 延续原 PR 编号，#108 和 #109 各自追加一个提交。下表从底层到栈顶排列。12 月 8 日的测量仍采用当时的源码、覆盖文件、APK 与采样协议。[GitHub 堆栈 #96](https://github.com/SandyYuR/Zhongzhou-Goose/stack/96) · [12 月 8 日的分支和验证记录](./2026-12-08-input-control-plane) · [逐提交映射](./commit-map-2026-12-11-input-stack.json)

| PR | 内容 | 此次推送的 HEAD |
| --- | --- | --- |
| [#89](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89) | P0 触摸与负载采样 | `bc6b8a9947a3b4ba71571972f0a8f0a32c31433d` |
| [#90](https://github.com/SandyYuR/Zhongzhou-Goose/pull/90) | P1 即时读取和展示帧 | `682d803695023c21a8ba6059fd24ee2480019eea` |
| [#91](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91) | P2 导入暂存与提交 | `3a32284661df1d1082cfb5309ad580a3d880786d` |
| [#92](https://github.com/SandyYuR/Zhongzhou-Goose/pull/92) | P3 配置监听与候选窗 | `707c20dc22d19bb203015a5f2f95342f66c4bb62` |
| [#97](https://github.com/SandyYuR/Zhongzhou-Goose/pull/97) | P4 视图和帧取证 | `7d9e6cd354f671467dd4dae1bf30ffd05ab5949e` |
| [#108](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108) | 诊断元数据按需计算 | `36f4a6ef944e8a9bdb045d366f059dad85f868f9` |
| [#109](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109) | 主题目录缓存归属 | `8abee1d03ac6b84db0f310ec67c87061845a90d2` |

## 热路径与帧覆盖

候选列表、分页接收器、候选绑定，以及输入视图和键盘的布局与绘制回调，会为诊断生成类名或视图标识。调用普通 Kotlin 函数时实参先于函数内的构建开关求值。#108 将这些元数据改为内联惰性参数。普通 Debug 包中，`InputBroadcaster` DEX 的接收器 `getSimpleName` 调用由两处降为零。诊断包只在回调入口有活动 recorder 时求值。即使元数据求值期间结束旧采样并开启新采样，旧回调也不会记入新一轮。原业务回调执行一次，异常和非局部返回均经过测试。[诊断实现](https://github.com/SandyYuR/Zhongzhou-Goose/blob/36f4a6ef944e8a9bdb045d366f059dad85f868f9/app/src/main/java/org/fcitx/fcitx5/android/utils/P4ViewTiming.kt)

#97 在当前候选窗的同一个 `draw(Canvas)` 内计时，覆盖直接绘制和果冻变形绘制。键盘布局仍先取消失效的笔画手势，辅助栏仍按当前来源选取。P4 分析器以发现起点、首个窗口的实际监听注册时间和覆盖标记交叉核对首显空窗。矛盾数据将帧覆盖标为不完整，同时保留有效的触摸与 CPU 记录。[采样协议](https://github.com/SandyYuR/Zhongzhou-Goose/blob/7d9e6cd354f671467dd4dae1bf30ffd05ab5949e/tools/input-perf/P4_PROTOCOL.md)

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

## 最终发布与验证

默认分支从 `04ba6d6c566863389532d698338d5d07dc647710` 重写到 `284ced4b239722fc63ced5bca922f679722a5a04` 后，七层按原顺序重放。新基底的打字特效监听注册和注销，以及堆栈中 `InputView` 的采样与生命周期改动均保留。19 个提交逐项列在本页的[提交映射](./commit-map-2026-12-11-input-stack.json)。

栈顶 `8abee1d03ac6b84db0f310ec67c87061845a90d2` 的 x86_64 普通 Debug 与 AndroidTest 构建成功。应用 JVM 3,820 项、direct-rime 13 项实际执行，失败、错误和跳过均为零。`lintFxDebug` 报告 0 个错误、642 条警告。性能工具 222 项、仓库工具 30 项通过。产品与测试 APK 的 SHA-256 分别为 `7c22455f0303a9026002d476533b97e23d7e115dc6ca74cb298a83ba230c4857` 和 `e8a0cb70fa930e255a15368b24fc805d0e38341d2e628d03132572534e257f43`。APK 白名单和原生链接审计绑定该产品、对应构建目录与固定 SDK。普通产品的 `InputBroadcaster` DEX 中接收器类名查询为零。

诊断开启的 #108 `36f4a6ef944e8a9bdb045d366f059dad85f868f9` 执行 23 项定向测试，固定节拍、控制面和 P4 三种专用 AndroidTest 探针编译成功。最终 #92 与栈顶 #109 的远端 API 35 JUnit 各为 71/71，均包含网页密码框用例。GitHub 按各层 HEAD 执行对应检查。[#92 设备复验](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48618217482/job/149409183987) · [#108 检查](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108/checks) · [#109 设备复验](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48618214411/job/149409123087)
