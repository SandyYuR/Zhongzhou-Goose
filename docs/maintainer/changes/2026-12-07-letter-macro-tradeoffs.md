# 2026-12-07 字母宏路径和候选交付复测

代码 PR 将普通文本中的单字母主键宏改走现有 `AlphabetKey` 派发路径。万象对照中，这一路径减少了引擎按键调用，两轮的服务排队与键抬起到匹配候选绘制 P95 也都低于物理基线。两条候选交付试验留在独立实验分支。对应[代码 PR #75](https://github.com/SandyYuR/Zhongzhou-Goose/pull/75)及[文档 PR #76](https://github.com/SandyYuR/Zhongzhou-Goose/pull/76)。

## 实验身份与口径

- 基线 `81497d9c0688f2a743a4d7187b1e0046a810eae0`。四条路线共用实验提交 `d670011bfb73feb3afba5140f41951919b2afa34` 的 x86_64 诊断 APK，在同一 Android API 35 CI 模拟器上切换。顺序为物理基线、虚拟字母、批次队列、帧内合并、帧内合并、批次队列、虚拟字母、物理基线。
- 固定万象方案和模型、布局及注入协议，确认模型已映射。八轮各跑短串、长串、ASCII 和一次性 Shift 两种节拍。64/64 次最终结果匹配，输入代次均稳定。布局 SHA-256 为 `c315462af68dfd0398569deda11a1c7fac0cd80d309194cd76c41d5e88d584c4`。
- 使用真实触摸和窗口收到的抬起时间。候选绘制记录按本次输入和候选版本匹配。绘制 P95 只统计成功匹配版本，样本数量和未匹配部分一起报告。它测到 IME 内的绘制时刻，屏幕实际呈现时间需要另外测量。
- 原始试验 JSON、APK／测试 APK／SDK 锁／fixture 的摘要、触摸日志与独立 CPU 采样在 [Direct Rime CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47723325136) 的[结果附件](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47723325136/artifacts/16019018125)。附件 ZIP SHA-256 为 `a7587ef8f7eda442b2b3fc700015ab301f25e12735f063fbac9f1b2d2592f369`。汇总入口是实验提交的 [`summarize-pr75-tradeoffs.py`](https://github.com/SandyYuR/Zhongzhou-Goose/blob/d670011bfb73feb3afba5140f41951919b2afa34/tools/input-perf/summarize-pr75-tradeoffs.py)。

## 万象长串触摸对照

以下为 35 ms 节拍，每轮 76 次触摸。各格的两个数按该路线在这次实验中的运行次序列出。

| 路线 | 每轮引擎 DOWN / UP | 服务排队 P95（ms） | 抬起到匹配候选绘制 P95（ms） | 匹配绘制 / 76 | 视图交付次数 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 物理宏基线 | 76 / 68 | 17.77、26.00 | 61.31、60.16 | 68、67 | 76、76 |
| 虚拟字母 | 76 / 0 | 11.88、16.51 | 52.38、55.28 | 70、65 | 76、76 |
| 批次流与后台队列 | 76 / 68 | 27.40、16.41 | 61.82、60.76 | 68、66 | 76、76 |
| 帧内合并 | 76 / 68 | 11.17、14.99 | 55.16、61.53 | 67、72 | 67、72 |

长串同时包含字母和退格，基线的 76 次 DOWN 已经包含 8 次虚拟事件。虚拟字母试验将 68 次物理释放从该工作负载移除，调用总数从 144 降至 76。匹配绘制次数随轮次波动，收益适用于这批样本。服务排队与绘制 P95 各自统计，不能相减成某段耗时。

批次流多一条收集和排队路径，两轮仍各向视图交付 76 次，候选绘制 P95 与基线相近。帧内合并实际跳过了一些中间交付，两轮绘制 P95 一次下降，另一次接近较慢的基线。当前样本支持优先缩短按键链路，两条候选方案继续留作独立试验。12 月 6 日的外围帧对照按当时源版本保留。 [上一轮 ABBA 复核](./2026-12-06-app-perf-review)

## 引擎侧的后续切入点

用独立 `simpleperf` 运行对长串做符号化采样，共 2,001 个样本。热点包括 `rime::Table::Query` 18.29%、`rime::TableQuery::Access` 7.75%、`rime::GramDb::Lookup` 3.85%。各组长串 API 输入的 `process_key` CPU P95 约 29.91–34.33 ms，删除约 31.90–38.83 ms，组间重叠。采样份额用于判断长串优先查看字典查表路径，三项份额无需相加，也不用于推算一次按键的耗时。本轮产品变更的可重复机制收益是少发 68 个 UP。 [CPU 采样与逐轮汇总](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47723325136/job/146315797997)

## 产品分支的启用边界

`TextKeyboard` 当前键位的主点击必须是单一步骤、单个 Fcitx ASCII 字母，`label` 与实际显示文本指向该字母，忽略大小写。仅在 Android 的普通文本会话中启用，要求当前编辑器和连接有效，且没有已按住的宏键、模拟修饰键、粘滞修饰键或大小写状态。专用文本变体、关闭建议的文本框、数字和电话等继续各自的派发方式。`displayText` 留空时取 `label`。这使已有普通字母布局可以使用快路径，同时保留用于合成快捷键的其他宏行为。

派发前先释放前一枚瞬时 Tap；虚拟字母复用现有 ticket、队列、引擎 owner 和 `KeyboardWindow` 单次层消费。显式 Down、Shift／Caps、长按、滑动、弹窗及不匹配的键名沿原入口处理。用户布局格式无需增加字段。 [MacroKey 行为](../../features/keys/macro-key) · [正确性契约](../implementation/correctness-contracts)

## 修复 CI 与验证范围

- 旧版 [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47640732475) 红在 JVM 的 `MovingCandidateBadgeTest` 两条断言，API 23 和默认配置共 4 次失败。断言仍把高亮背景当作 `ColorDrawable`，局部颜色更新改为保留背景对象并切换透明度。`81497d9c` 同时把高亮快路径限于测量不变的颜色更新，并隔离各枚瞬时宏键的释放异常，确保其余键继续释放。该修复的 [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47664941515) 与 [Direct Rime CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47664941489) 均通过，含 3,498 个 JVM、64 个前端模拟器用例。
- 字母路径的 JVM 用例覆盖单个虚拟下行事件、编辑器只提交一次、显式持有及 Shift、显示标签不匹配、弹窗和专用编辑器。前端设备用例用内置水彩布局输入 `ni`，检查预编辑、匹配候选以及点击后只提交一次 `你`。
- 产品提交 `a53b4fe62098532be91af983915cd7ac661df633` 的 45 项本地定向 JVM 测试和 AndroidTest Kotlin 编译通过。远端全量 JVM 3,502 项通过，API 35 x86_64 前端回归 65 项通过，含新加的水彩字母宏用例。两套测试报告的失败、错误、跳过均为 0。Debug APK 构建及 lint、Direct Rime 原生契约和引擎冒烟均通过。 [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47726795005) · [Direct Rime CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47726795071)
- 表中 P95 来自专用实验源版本；产品提交用于验证实际入口和正确性。12 月 6 日本机门禁中的重绑失败仍留在旧报告，12 月 7 日的 CI 成功也不能替代高频 `restartInput` 压力用例、真机呈现及 Release 性能对照。

代码分支 `perf/app-input-candidate-20261206`，本轮文档基线 `8e309ae95eeae1ec52c128e20512735b509c32db`。发布前待代码与文档 PR 合入。 [新增代码提交与文档映射](./commit-map-2026-12-07.json)
