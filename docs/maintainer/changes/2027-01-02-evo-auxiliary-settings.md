# 2027-01-02 辅助方式联动与 EVO 助手

默认代码分支从 `c2b7f41a1584178cb4e979c0f5462e07d7ffe4ef` 前进到 `59516618f4685a7f2159efe66ccbacaba5d43d85`。前 11 个提交见[按应用输入、方案管理与网页互导](./2027-01-02-mobile-input-editor)。本页记录其后的设置排序和助手资料两个提交，文档基线为 `93c599195bf6d0a556e0bbf1572540384d221046`。文件清单、完整提交号和代码树见[提交映射](./commit-map-2027-01-02-evo-auxiliary-settings.json)。

## 输入方案卡片

[设置排序与联动测试](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0dc9bdddedab1c0d93b7525c65c69d7f0b83faed) 采用万象 IME 的显示顺序。辅助方式排在辅助码、直接辅助范围和出简让全之前。键盘套装仍位于输入方式之后。未列入优先级的设置按引擎返回顺序显示，各组内部的选项按方案声明排列。[上游 Android 改动](https://github.com/amzxyz/wanxiang-ime/commit/1e6ece0099fdd1eb01672ee01327fb4d96e2064a) · [输入方案](../../features/rime-enhancements.md#输入类型-evo-方案)

设置的可见性由 EVO 引擎和已部署方案共同决定。页面切换后重新读取设置组。设备测试使用以下组合核对多值 `visible_if`、固定设置和只读派生项。[引擎实现](https://github.com/amzxyz/librime-evo/commit/ecde9a7e6c980b8464c08d5a25d2d19d990677d9) · [万象 EVO 主方案](https://github.com/amzxyz/rime-wanxiang/blob/f9c328f8d0bbabefdd62ef55773888c59487e111/wanxiang.schema.yaml#L118)

| 切换操作 | 检查项 |
| --- | --- |
| 关闭 → 直接辅助 | 显示辅助码、直接辅助范围和出简让全。固定为词组辅的范围拒绝写入，派生的 `aux_mode` 不作为独立选项。 |
| 直接辅助 → 间接辅助 | 隐藏直接辅助范围，保留已选辅助码及出简让全。 |
| 间接辅助 → 关闭 → 直接辅助 | 关闭时收起三项，再打开时读回此前选择。候选数量继续使用切换前的值。 |

`SchemeSettingsFeedbackTest` 在 Robolectric 中驱动实际设置页面，使用可控的引擎回读结果。旧方案单独声明 `direct_aux_mode` 时，原「关闭」选项、当前值和未识别设置的相对顺序都要保留。设备上的 `RimeEngineVariantDeviceTest` 通过真实外置库和临时小方案核验原生接口。两项测试分别覆盖页面和引擎。完整万象方案的字表和输入效果取决于安装的词库与补丁。

## Rime 方案 AI 助手

[助手资料提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/59516618f4685a7f2159efe66ccbacaba5d43d85) 同步了上游 `references/configuration.md`，补充多值显示条件、`derive` 的分支覆盖与来源要求、`suffix` 规则及翻译器命名空间。配置专题随 EVO 系统提示加载，共 6,391 字节、3,609 个 UTF-16 代码单元，默认一页可读完。[上游 Skill](https://github.com/amzxyz/librime-evo/tree/a3c648249e71d29595b06c21307db2b45783b10f/.agents/skills/rime-evo) · [配置说明](https://github.com/amzxyz/librime-evo/blob/a3c648249e71d29595b06c21307db2b45783b10f/.agents/skills/rime-evo/references/configuration.md#L70)

上游 25 个技能文件及仓库许可与随包原件和工作区副本逐文件核对。两个 Debug APK 中的 26 份原件及宿主提示、资料索引、来源清单共 29 个文件均与源码逐字节一致。助手测试核对常驻文本、原始字节摘要和分页重组。[知识切换规则](../../features/configuration-assistants.md#rime-ai-助手)

## 外置测试库与复核

首轮设备任务下载 `v2027.01.01.12` 时收到 HTTP 404。原测试库 `ae848cc9` 早于多值显示条件和派生设置。联动测试改用同一发布仓库的 `v2027.01.02.13`，引擎源码为 `a3c648249e71d29595b06c21307db2b45783b10f`。下载文件与构建归档中的 x86_64 库均为 6,500,032 字节，SHA-256 同为 `cedcc5a11f8b44abdceecec6ba382e3ee003068b96578359b7d412c555f6fd4e`。传输前和探测前都要校验。应用内置 SDK 仍按 `native/rime-sdk.lock.json` 构建。[首轮检查](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53284474400) · [测试库发布页](https://github.com/SandyYuR/rime-plugin-template/releases/tag/v2027.01.02.13) · [构建归档](https://github.com/SandyYuR/rime-plugin-template/actions/runs/53274609587)

修复合入对应的设置提交，`1473a2cbe` 和 `38c378161` 分别更新为 `0dc9bddde` 和 `59516618f`。两版代码只相差外置设备用例及测试脚本。重排前后的修复树均为 `5a1ff6182af8c0b9f9196654100e8f2b2010892a`。[修复后检查](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53286735071)

## 验证结果

- 本机 8 个定向测试类共 95 项，应用 JVM 全量 5,141 项，失败、错误和跳过均为零。CI 选择器 10 项通过。修订后的 AndroidTest 编译通过。Lint 为零错误、873 项警告，警告的首个定位均在本次改动行之外。
- 远端 10 个任务成功，4 个条件任务跳过。核对 9 份归档和其中 603 份 JUnit XML，应用 JVM 5,141 项、构建逻辑 25 项、设备测试 159 项均通过，失败、错误和跳过均为零。[Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53286735071)
- API 35 在真实外置 EVO 上通过 1 项组合测试，覆盖辅助方式联动和原有的候选数量、辅助候选上屏、九键筛选。随后在内置引擎上通过 110 项前端测试，包括按应用设置、单手键盘与补充导入回滚。API 37 设置页通过 16 项，API 34、35、36、37 返回导航各通过 8 项。
- ARM64 和 x86_64 Debug APK 通过原生库白名单、16 KiB 对齐、链接和 EVO 资料校验。两个架构的签名 Release 构建通过，分别从 CI 归档取出 APK，逐一核对 29 个 EVO 助手文件的原始字节。

| 架构 | Debug APK SHA-256 |
| --- | --- |
| arm64-v8a | `e7ef67f431ee3c3e7292b5cd21d588d8fc53ddfd3e103182160ab7b8ea977099` |
| x86_64 | `34e88ff4a6a23f4ba67556db4e395464aaaa4600578ae6b8de4e985051ca0897` |
