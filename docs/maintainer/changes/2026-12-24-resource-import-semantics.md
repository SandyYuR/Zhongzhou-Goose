# 2026-12-24 区分资源移除挂载与永久删除

> **后续更正（2026-12-24）** 代码 PR #95 已变基到默认分支 `eede72024`，资源提交重写为 [`ed36b87ca`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/ed36b87ca965e7f405dd97fe4f4eb0d6d89dfbf7)，文档基线更新为 [`de187f774`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/de187f774ea27b568f9d96868e2f1bd20935eb00)。下方本地构建、设备用例与远端 CI 数字对应重写前的提交 `ce01ed72c` 与基线 `9ad5b2ccf`，作为当时验证的历史记录保留；提交映射已对齐重写后的提交与基线。

本页对照[代码 PR #95](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95) 的提交 [`ce01ed72c`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/ce01ed72c9195ba89cbef15f4c184d6ca38c8eb1)。代码基线为 [`9ad5b2ccf`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/9ad5b2ccf909b2cda1faf28312c27846a403aa54)，文档基线为 [`2ccc2228b`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2ccc2228b50bf93054fe06dfd21a5b4433ad54d0)。改动文件见[提交映射](./commit-map-2026-12-24-resource-import-semantics.json)。

## 来源与行为

移植万象 IME 提交 [`89fbe1104`](https://github.com/amzxyz/wanxiang-ime/commit/89fbe1104191d4f0b488d6ed757842561a7d300a) 的 Android 资源挂载语义。上游同时统一 Windows 的对应行为，本仓库只包含 Android 直连前端。

在「词库管理」中移除挂载只解除方案绑定。资源清单继续保留条目，导入文件与其他挂载不变；之后可以重新挂载，或确认没有挂载与引用后在资源库永久删除。通过万象更新下载的附加词库在绑定列表标记为「方案附加包」，解除挂载后保留文件与来源标记。

仅修改挂载清单且不需要重新部署时，直接原子保存清单。加载编译配置、挂载验证或事务检查不满足条件时回退完整安装、部署与回滚流程。

用户说明见[词库管理](/features/rime-enhancements#方案词库与资源)、[万象方案更新](/features/rime-scheme-updates)与[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN)。实现边界见[正确性契约](/maintainer/implementation/correctness-contracts#设置与资源更新)。

## 实现范围

- [RimeResourceImports](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ce01ed72c9195ba89cbef15f4c184d6ca38c8eb1/app/src/main/java/org/fcitx/fcitx5/android/data/RimeResourceImports.kt) 将 `Action.DELETE` 限制为编辑方案挂载清单。只有显式 `Action.DELETE_ASSET` 才在无挂载、无方案或补丁引用时永久删除资源文件。
- `commitCatalogOnly` 只在变更计划没有删除文件、payload 唯一文件是 `resource_imports/manifest.json`、不存在待恢复的 `.wanxiang-update` 事务且当前部署核验通过时直接写入清单。核验因过期编译结果或挂载不一致抛出 `IllegalArgumentException` 时返回 `false`，由调用方执行完整部署事务；其他异常继续传播。
- [DirectRimeBackend](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ce01ed72c9195ba89cbef15f4c184d6ca38c8eb1/app/src/main/java/org/fcitx/fcitx5/android/core/DirectRimeBackend.kt) 的 `resource-imports-apply` 接入清单快捷路径，并保留停止引擎、重新部署、核验失败恢复及已有的降级放行条件。[WanxiangUpdateTransaction](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ce01ed72c9195ba89cbef15f4c184d6ca38c8eb1/app/src/main/java/org/fcitx/fcitx5/android/data/WanxiangUpdateTransaction.kt) 提供待恢复事务检查。
- [RimeResourceImportsActivity](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ce01ed72c9195ba89cbef15f4c184d6ca38c8eb1/app/src/main/java/org/fcitx/fcitx5/android/ui/main/settings/im/RimeResourceImportsActivity.kt) 将绑定菜单改为「移除挂载」，确认操作仍提交 `DELETE`；绑定列表为下载的附加资源显示「方案附加包」。资源库的永久删除保留独立入口与确认。

## 本地验证

- `RimeResourceImportsTest` 定向执行 27 项，失败、错误和跳过均为 0。新增 `removingADisabledAttachmentCommitsOnlyTheCatalog` 覆盖启用的挂载必须部署、过期编译结果回退、待恢复事务拒绝快捷路径，以及成功时只更新清单且不重建编译文件。
- 使用 Java 17 执行 `:app:testFxDebugUnitTest :app:assembleFxDebug :app:compileFxDebugAndroidTestKotlin`，产物为 x86_64 Debug。全量应用 JVM 共 4,604 项，失败、错误和跳过均为 0；Debug APK 与 AndroidTest 源码编译成功。本机未重跑原生主机测试，本轮未修改原生代码。
- 本次 APK 通过 `tools/verify-direct-rime-apk.py` 白名单与退役前端检查，以及 `tools/audit-direct-rime-link.py` 的原生库链接、build ID 和 16 KiB 页大小审计。
- `DirectRimeFrontendTest.evoExtraMountAndDisableUseTheDeployedDictionary` 已扩展为真实执行移除挂载与永久删除：分别检查清单与文件、绑定清空、资源标签保留、编译文件未重建、候选消失及显式删除后的文件清理。该设备用例随最新 PR CI 验证，结果见文末。

## 文档验证

本轮同步功能说明、用户手册、维护契约与提交映射。VitePress 构建成功并发布 3,197 个下载附件；链接检查覆盖 416 页、57,474 条站内链接与 6,154 条资源链接，错误为 0。8 项文档门禁单测通过；历史完整性、目录（363 篇正文、316 条已映射提交）、搜索、证据索引及源码入口（2,193 条路径，错误 0）检查全部通过。

## 远端验证

[代码 PR CI 51496069801](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/51496069801) 全绿：13 个实际执行任务通过，5 个条件任务跳过。下载并核对 API 35 设备完整前端报告，99 项全部通过，其中 `evoExtraMountAndDisableUseTheDeployedDictionary` 通过并耗时 2.673 秒；android_smoke 报告共 13 项全部通过。提交 `ce01ed72c` 与默认分支 `9ad5b2ccf` 可直接合并，PR 保持打开审阅。