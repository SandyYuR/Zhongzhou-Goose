# 2027-01-01 外置 EVO 与辅助候选回归

> **后续复核**　这次验证使用的外置样本已从发布页移除。新版测试库、摘要与联动用例见[辅助方式联动与 EVO 助手](./2027-01-02-evo-auxiliary-settings)。

默认代码从 `2db69329bb6ab42eca8cd8117316dc68075d0765` 更新至 `0bdb6e98981ece0a10beab7e0c2981b293e72485`，文档基线为 `532273dbaa0d61367da827b7dc311c1dc04a0195`。本次将 [#148](https://github.com/SandyYuR/Zhongzhou-Goose/pull/148) 原提交 `f1c999cb7c614a619648835217a25df078a64213` 和 [#149](https://github.com/SandyYuR/Zhongzhou-Goose/pull/149) 原提交 `43bae06e7c361ad77875f72377aaf7d2717aea65` 中可共用的部分移入默认分支。[逐提交对照](./commit-map-2027-01-01-external-evo-panel.json)

## 分支与使用条件

- 默认 APK 使用 `SandyYuR/librime` 的 `android-sdk-20261230-1`。已授权的外置 EVO 可使用相同的前端。引擎需要提供相应接口，方案需要声明设置或提供辅助内容。[引擎变体](/features/rime-engine-variants#使用外置-evo)
- 辅助候选和只读提示支持跟随编码或尾部紧凑。候选栏跟随编码区高度，连接处保持直边，外侧按预编辑圆角裁剪。点击前核对候选上下文、面板修订和索引。[候选栏](/features/candidate-window#evo-辅助候选栏)
- 万象高级设置按各个方案支持的简码与提示模式读写。更新器按 YAML 引用核对归档资源。WebDAV 增加 NAS 地址、中文路径和转义测试。[万象更新](/features/rime-scheme-updates) · [WebDAV](/features/webdav-sync)
- 默认分支和内置 EVO 分支共用触摸回归、设置页矩阵和外置引擎测试。内置引擎的构建来源、许可和依赖该引擎的集成测试随 #148 单独审阅。

## 外置样本和验证范围

`tools/test-external-evo.sh` 在 API 35 x86_64 隔离设备上使用 `librime-evo-ae848cc9-x86_64.so`，SHA-256 为 `891a02aa0a03a162154b9026a4b563d9802ae1823e56bee9f82577f270fb6f1f`。脚本在传输前校验文件，设备用例在探测前再次核对。[引擎发布页](https://github.com/SandyYuR/rime-plugin-template/releases/tag/v2027.01.01.12)

用例在临时工作目录部署两套最小方案，检查候选数量从 6 改为 3 并回读，输入 `ni` 后点选「你好吗」上屏，输入 `986` 选择 `zuo` 后原码变为 `zuo'` 并筛出「做」「左」。个人工作目录、完整万象方案、授权提供 APK 和其他 CPU 架构需要各自验证。[设备检查入口](../DIRECT_RIME_MAINTAINER_GUIDE_zh-CN)

## 验证记录

本地普通 SDK 下 4,886 项应用 JVM 测试及 3 项原生契约测试通过。x86_64 Debug 对应 `0bdb6e989`，通过 APK 白名单与链接审计，AndroidTest Kotlin 编译通过。仓库工具测试 35 项通过。

默认代码的 10 项自动任务通过，含两种 64 位 ABI 的签名 Release 构建。设备报告共 150 项，失败、错误和跳过均为零。API 35 单独运行 1 项真实外置 EVO 测试，随后执行 101 项前端测试，覆盖辅助候选高度、外侧圆角、只读提示和九键触摸。API 37 另有 16 项设置页测试，API 34、35、36、37 各有 8 项返回导航测试。

[默认代码 Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53157612639) · [内置 EVO PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53157837415)
