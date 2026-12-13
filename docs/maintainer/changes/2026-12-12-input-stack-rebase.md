# 输入控制面堆栈 #96 变基复核（2026-12-12）

> **2026-12-13 后续复核。** 六个代码 PR 已依次压缩合入 `Zhongzhou-Goose`。本页记录 12 月 12 日的依赖和验证。默认分支的提交与 CI 见[合入记录](./2026-12-13-input-stack-merge)。

本轮将堆栈的六个活跃代码 PR 变基到默认分支 `22f241b71b705d58620166214349691f5827aed2`，栈顶为 `5960d40c13066ddf33d5f1b9323663302a3a356d`。其中包括默认分支新增的文字处理、主题库、水波纹遮挡和弹出字符拖动调整。文档从 `cec5c691d71e406f00ff7cd139a51593339e5cb5` 重新变基。23 笔堆栈提交逐笔映射到原提交和对应文档。[代码堆栈 #96](https://github.com/SandyYuR/Zhongzhou-Goose/stack/96) · [提交映射](./commit-map-2026-12-12-input-stack-rebase.json)

## 当前依赖与变基范围

| 代码 PR | 直接基底 | 本层提交数 | 当前 HEAD | 本层职责 |
| --- | --- | ---: | --- | --- |
| P0 [#89](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89) | `22f241b71` | 11 | [0bf2cbcde](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0bf2cbcde0ab7667bf2cb0d171b02379617af9db) | 输入采样、证据校验和前端测试夹具 |
| P1 [#90](https://github.com/SandyYuR/Zhongzhou-Goose/pull/90) | #89 | 2 | [eea767814](https://github.com/SandyYuR/Zhongzhou-Goose/commit/eea7678143a645d29bd1e795ebad47a33794197e) | 即时读取边界和一致展示帧 |
| P2 [#91](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91) | #90 | 2 | [b2c2e2b3e](https://github.com/SandyYuR/Zhongzhou-Goose/commit/b2c2e2b3eee5ec843bc92ef6e86912c1186ade10) | 可取消 ZIP 暂存、解压预算和控制面租约 |
| P3 [#92](https://github.com/SandyYuR/Zhongzhou-Goose/pull/92) | #91 | 3 | [a4b214c67](https://github.com/SandyYuR/Zhongzhou-Goose/commit/a4b214c671e49be55b7b31b7eaa1df4a04f613b7) | 配置完成事件和候选窗重建分类 |
| P4 [#97](https://github.com/SandyYuR/Zhongzhou-Goose/pull/97) | #92 | 4 | [051c6a6f1](https://github.com/SandyYuR/Zhongzhou-Goose/commit/051c6a6f1d7cc0b17ab9147345de4bfea6eef61b) | 视图热点、首显监听空窗和帧覆盖校验 |
| 诊断开销 [#108](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108) | #97 | 1 | [5960d40c1](https://github.com/SandyYuR/Zhongzhou-Goose/commit/5960d40c13066ddf33d5f1b9323663302a3a356d) | 活动采样期间才求值诊断元数据 |

原主题目录层 #109 的补丁与默认分支 `b21eec5640de4e3de42305824200d9e58e73bdd4` 等价。该修复由当前 Application 持有目录缓存，已属于本轮基底，#109 当前已关闭。23 笔活动堆栈提交和这一笔默认分支修复共同覆盖原七层职责。[主题目录修复](https://github.com/SandyYuR/Zhongzhou-Goose/commit/b21eec5640de4e3de42305824200d9e58e73bdd4) · [#109](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109)

## 冲突与接口适配

P0 的万象附加词库夹具与默认分支都已加入 CRLF 归一化，保留默认分支的写法。P1 将默认分支新增的 `enqueueInputEventBarrier()` 放在 `FcitxAPI`，会话失效入口同样由该接口提供。`FcitxImmediateState` 继续用于即时展示读取。

默认分支新增的 `TextProcessingActionTest`、`JsTextProcessingCaptureOrderTest`、`JsTextProcessingChooserTest` 和 `JsTextProcessingCursorExitTest` 同步采用 `FcitxImmediateState.() -> T` 的 `runImmediately` 签名。输入事件屏障的实现继续沿既有 owner 和事件 FIFO，确认 Main 已处理先前事件后才推进文字处理。该适配已包含在 P1 的重放提交中。

以 `cadbe5c031c4606ce82bb35c4c1a3c638ba8ef4a` 为基底的上一轮先完成 CI，随后默认分支又加入水波纹和弹出字符拖动两笔提交。本轮把六层继续重放到 `22f241b71`，`git range-diff` 对照这 23 笔补丁全部一致。模拟合并树与最终栈顶内容树均为 `256aaf36fd2f8b073cf4faaa1365817a87a02018`。

## 验证与证据归属

各层重新触发 PR CI，当前运行入口列在下表。本轮记录会在作业完成后登记实际结论和 JUnit 计数。

六个 PR 的选择器、JVM 单元测试、Debug APK 构建和适用的 API 35 前端作业均完成且通过。每份 JUnit 报告均逐个读取，失败、错误和跳过为零。

| 代码 PR | JVM JUnit | API 35 前端触摸与引擎检查 | Debug APK | CI |
| --- | ---: | --- | --- | --- |
| #89 | 4,007 | 通过 | 通过 | [运行记录](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48946552466) |
| #90 | 4,019 | 通过 | 通过 | [运行记录](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48946552456) |
| #91 | 4,046 | 通过 | 通过 | [运行记录](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48946552658) |
| #92 | 4,060 | 通过 | 通过 | [运行记录](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48946551959) |
| #97 | 4,066 | 通过 | 通过 | [运行记录](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48946644237) |
| #108 | 4,069 | 通过 | 通过 | [运行记录](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48946552606) |

CI 选择器纳入仓库工具。#89 不适用的 prototype 和 smoke 作业按选择结果跳过；各层的 Debug 和 JUnit 作业均运行。前一轮以 `cadbe5c03` 为基底的本机验证包括 AndroidTest Kotlin 编译及 226 项性能工具测试。本轮记录以上表中的新基底 CI 作为最终结论。

12 月 11 日的应用 JVM 3,820 项、direct-rime JVM 15 项、APK 摘要与 P5 A/B/A₂ 对照继续见原报告。P5 的完整帧覆盖仍为该历史实验的观测范围，本轮变基未重新采集性能样本。[原七层验收与历史测量](./2026-12-11-input-stack)

[实现契约](../implementation/correctness-contracts) · [维护手册](../DIRECT_RIME_MAINTAINER_GUIDE_zh-CN#按改动选择验证门禁)
