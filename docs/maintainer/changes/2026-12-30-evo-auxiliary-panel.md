# 2026-12-30 EVO 辅助候选与万象方案

> 后续复核见 [2027-01-01 外置 EVO 与辅助候选回归](./2027-01-01-external-evo-panel)。本页保留拆分前的提交和验证范围。

代码以本地默认分支 `f45ea714c0de11fe8fc1d91ad12fac1dd637029c` 为基线，文档以 `6727ab90b3293e564494ddb86e70c700857d4ca1` 为基线。本轮代码在 `5ef68472b1b89468a94c3d4996ce472b5a143065` 上增加三项提交，核对到 `ccaea144b889399a81becba6b014b5fc75f300ef`。文档在 `c2fe6801d67db8542d36488f92ebd2c38aa96eda` 上更新。[逐提交对照](./commit-map-2026-12-30-evo-auxiliary-panel.json) · [代码 CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/52761286148) · [编码区光标样式](./2026-12-30-preedit-cursor-style)

## 对照与验证

- 对照万象 IME 的 Android 实现及 EVO 面板定义，使用独立辅助栏显示可选词和只读提示。Kotlin 的 `AuxiliaryStrip` 负责横滑与点选，`PreeditUi` 负责跟随编码或尾部对齐，`DirectRimeBackend` 和原生 `Engine` 复核选择目标。[上游改动一](https://github.com/amzxyz/wanxiang-ime/commit/ffc761195bb19a9a0ff461e599e4bf846a03e996) · [上游改动二](https://github.com/amzxyz/wanxiang-ime/commit/6b52e68298c498c7d652333be61cd0b6b567fdb3) · [接口基线](https://github.com/amzxyz/librime-evo/commit/eab6b401caa59b66347dcab54c282b466563c849) · [使用方法](/features/candidate-window#evo-辅助候选栏)
- `WanxiangCommonSettings` 按方案分别处理新旧简码和提示配置。`WanxiangPayload` 用本次归档内的文件校验依赖。使用万象主方案、符号和 Emoji 三份真实 YAML，以及三份单字节占位数据，测试完整归档和分别去掉五项引用的归档。完整包通过，五个缺件包均报告对应路径。[方案来源](https://github.com/amzxyz/rime-wanxiang/tree/746e968e2da9d114c30f64a8d4a166ed1b0d35c7) · [配置与更新](/features/rime-scheme-updates#万象-evo-组合更新)
- `WebDavConfigTest` 覆盖 NAS 自定义端口、中文与空格、路径转义大小写和目录大小写。现有 URL 处理已满足这些场景。[连接示例](/features/webdav-sync#配置与运行)

## 本机验证

- 定向 JVM 测试 27 份报告、355 项通过，失败、错误、跳过均为零。Robolectric API 30 和 35 覆盖辅助候选位置、摘要和持久化。
- 应用全量 JVM 的 568 份报告共 4,857 项通过，包含候选分发和渲染状态用例。Direct Rime 原型 JVM 的 2 份报告共 16 项通过。两次检查均为零失败、零错误、零跳过。应用和原型的 AndroidTest 均编译通过。
- 使用普通开发 SDK 构建 x86_64 Debug，APK 白名单、16 KiB 对齐与原生链接审计通过。APK 的 SHA-256 为 `c09f38519b10518368793e4f8f2ff64b238e470f4107f2a32c5180645e9134ef`。
- 普通开发 SDK、两版早期 EVO 头文件（`1ca9aa0a`、`b6b09345`）与面板版 EVO 头文件分别执行原生契约测试，每组 3 项通过。主机夹具覆盖旧引擎降级、原始序号、过期点击、切换会话与外置扩展异常。
- 笔画工具 15 项测试通过，源码检查解析 277 份 XML 并验证 JNI 快照签名和笔画数据可复现性。

实际 Android EVO 输入待设备核对。使用支持辅助栏的方案，检查自然码开启简码后的 `sm`、全拼 `hao` 的关联表情，以及 `N2999` 的只读日期提示。在主键盘和浮动候选窗分别切换两种位置及三种光标样式。[候选契约](../implementation/correctness-contracts#候选目标、坐标与展示快照)
