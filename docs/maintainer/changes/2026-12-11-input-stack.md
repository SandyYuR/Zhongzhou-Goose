# 输入性能堆栈与候选诊断开销（2026-12-11）

代码堆栈以 `04ba6d6c566863389532d698338d5d07dc647710` 为基底。#89 至 #97 延续原 PR 编号，#108 和 #109 各自追加一个提交。下表从底层到栈顶排列。12 月 8 日的测量仍采用当时的源码、覆盖文件、APK 与采样协议。[GitHub 堆栈 #96](https://github.com/SandyYuR/Zhongzhou-Goose/stack/96) · [12 月 8 日的分支和验证记录](./2026-12-08-input-control-plane) · [逐提交映射](./commit-map-2026-12-11-input-stack.json)

| PR | 内容 | 此次推送的 HEAD |
| --- | --- | --- |
| [#89](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89) | P0 触摸与负载采样 | `f694509663dd262ca7edd3d0cafbb5f29f59844d` |
| [#90](https://github.com/SandyYuR/Zhongzhou-Goose/pull/90) | P1 即时读取和展示帧 | `4320c9b7968f0673fdd68dba88b9a71bb4b82832` |
| [#91](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91) | P2 导入暂存与提交 | `ccc7b4e625e9f84943966e88224e0690606604b2` |
| [#92](https://github.com/SandyYuR/Zhongzhou-Goose/pull/92) | P3 配置监听与候选窗 | `c43f40c4b82f942dd005a9d3d13567d9aebd9c32` |
| [#97](https://github.com/SandyYuR/Zhongzhou-Goose/pull/97) | P4 视图和帧取证 | `ba9ab41f2ed89acb42b0be11b5b0d2408a665feb` |
| [#108](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108) | 诊断元数据按需计算 | `571e56922f6dafa5f4a213fdab53fde7c608b34b` |
| [#109](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109) | 主题目录缓存归属 | `3c35514f5d6ec700b7116b65d2b31a28be6bcbbf` |

## 热路径与帧覆盖

候选列表、分页接收器、候选绑定，以及输入视图和键盘的布局与绘制回调，会为诊断生成类名或视图标识。调用普通 Kotlin 函数时实参先于函数内的构建开关求值。#108 将这些元数据改为内联惰性参数。普通 Debug 包中，`InputBroadcaster` DEX 的接收器 `getSimpleName` 调用由两处降为零。诊断包只在回调入口有活动 recorder 时求值。即使元数据求值期间结束旧采样并开启新采样，旧回调也不会记入新一轮。原业务回调执行一次，异常和非局部返回均经过测试。[诊断实现](https://github.com/SandyYuR/Zhongzhou-Goose/blob/571e56922f6dafa5f4a213fdab53fde7c608b34b/app/src/main/java/org/fcitx/fcitx5/android/utils/P4ViewTiming.kt)

#97 在当前候选窗的同一个 `draw(Canvas)` 内计时，覆盖直接绘制和果冻变形绘制。键盘布局仍先取消失效的笔画手势，辅助栏仍按当前来源选取。P4 分析器以发现起点、首个窗口的实际监听注册时间和覆盖标记交叉核对首显空窗。矛盾数据将帧覆盖标为不完整，同时保留有效的触摸与 CPU 记录。[采样协议](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ba9ab41f2ed89acb42b0be11b5b0d2408a665feb/tools/input-perf/P4_PROTOCOL.md)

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

## 发布前验证

栈顶 `3c35514f5d6ec700b7116b65d2b31a28be6bcbbf` 的 x86_64 普通 Debug 与 AndroidTest 构建成功，应用 JVM 3,815 项、direct-rime 13 项全部实际执行，失败、错误和跳过均为零。`lintFxDebug` 有 0 个错误、642 条警告。性能工具 222 项和仓库工具 30 项通过。APK 白名单和原生链接审计使用本次产品 `b1b0aa60bc231e70ec69d8a8c8b7f365502a2ab1f1a30dfc0624159b86b8302c` 与对应的固定 SDK 和链接目录。

诊断构建在 #108 的 `571e56922f6dafa5f4a213fdab53fde7c608b34b` 执行 23 项定向测试，覆盖普通候选分发、字体渲染、元数据求值次数、采样轮次更换和回调控制流。固定节拍、控制面、P4 三个专用探针均编译成功。公开 PR 的远端自动检查跟随各自的 HEAD 展示。[#108 检查](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108/checks) · [#109 检查](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109/checks)
