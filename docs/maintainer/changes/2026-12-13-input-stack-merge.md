# 输入控制面堆栈 #96 合入记录（2026-12-13）

六个代码 PR 从基底 `fa8bf2bfbc9c5c4a2b3ecdb6e1322dfd99fbf2e7` 开始，依次各压缩为一笔提交进入 `Zhongzhou-Goose`。合入前按最新浮动键盘测试适配了即时展示读取接口，最终内容树 `e17503b55fa2015c7b7050764ce5ba6358832fa0` 与合入前验证的内容树一致。[代码堆栈 #96](https://github.com/SandyYuR/Zhongzhou-Goose/stack/96) · [合入提交映射](./commit-map-2026-12-13-input-stack-merge.json)

| PR | 默认分支提交 | 改动 |
| --- | --- | --- |
| [#89](https://github.com/SandyYuR/Zhongzhou-Goose/pull/89) | [`f7f3b88ac`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/f7f3b88ac39f728ee33e7a4eeaeb79475d3421d0) | 输入性能探针、证据校验与前端测试观察 |
| [#90](https://github.com/SandyYuR/Zhongzhou-Goose/pull/90) | [`742c970e7`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/742c970e73d1e3bd6b10326f823aaa779ce67bf8) | 限定即时读取，按一致展示帧恢复视图 |
| [#91](https://github.com/SandyYuR/Zhongzhou-Goose/pull/91) | [`6ab7a81b5`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/6ab7a81b506e00913ed4b9638fca4e5ab8cddd3c) | 将方案 ZIP 暂存和取消清理移出输入 owner |
| [#92](https://github.com/SandyYuR/Zhongzhou-Goose/pull/92) | [`0837e37fc`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0837e37fc293f8bcac1dba84e6b5c643e7320967) | 按写入完成事件刷新配置，按用途重建候选窗 |
| [#97](https://github.com/SandyYuR/Zhongzhou-Goose/pull/97) | [`96381ac54`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/96381ac5431340abef90fa63acd79bcbad6a8b98) | 记录视图热点并检查首显帧覆盖 |
| [#108](https://github.com/SandyYuR/Zhongzhou-Goose/pull/108) | [`c7cb869ff`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/c7cb869ff9e6496fb505635f466c033c916cdc0f) | 仅在活动采样时计算视图和候选元数据 |

主题目录缓存修复 [#109](https://github.com/SandyYuR/Zhongzhou-Goose/pull/109) 已随 [`b21eec564`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/b21eec5640de4e3de42305824200d9e58e73bdd4) 进入合入基底。[12 月 12 日变基复核](./2026-12-12-input-stack-rebase)

合入前，本机在相同内容树上执行了 4,096 项 JVM 测试和 226 项性能工具测试，Debug 构建、AndroidTest 编译、APK 与原生链接审计通过。最终提交的 GitHub Commit CI 通过单元测试和四 ABI 签名 Release 构建。[最终 Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/49070415255)

设备回归范围与 P5 候选布局实验的帧覆盖见各次验收。本次合入验证未重新采集 P5 性能样本。[七层改动与设备验证](./2026-12-11-input-stack) · [实现契约](../implementation/correctness-contracts)
