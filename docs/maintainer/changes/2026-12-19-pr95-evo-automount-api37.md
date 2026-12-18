# 2026-12-19 PR #95 自动挂载修复与 API 37 适配

代码分支同步变基到默认分支 `a995a8f9240283f927326f2fe1094d6e849081ae`，本轮核对范围从 `7580b69da92ed562a47e18db1a321c402c06e46f` 到 `06cd654a40ab5e8f95d23a0ef4dda6a4aeb9aa0d`。文档在 `959816ac813025409170afab43baa228c6b9aabb` 上追加。[代码 PR #95](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95) · [提交映射](./commit-map-2026-12-19-pr95-evo-automount-api37.json)

## 万象 EVO 自动挂载事务策略修复

此前开启「下载后自动挂载」并更新万象 EVO 方案与附加词库时，`DirectRimeMaintenanceFiles.prepareWanxiangUpdate` 会将安装策略切换为 `CUSTOM_UPDATE`，导致底层事务改走 `RimeSchemePayload.resource` 校验。默认分支合并 PR #117 后，该规则对通用方案更新硬排除了 `wanxiang_abbrev.dict.yaml`，因此在全新目录中安装万象 EVO 附带的 `wanxiang_abbrev.dict.yaml` 模板文件并同时自动挂载附加词库时，会在 `WanxiangUpdateTransaction.install` 抛出 `IllegalArgumentException: Failed requirement.`。

现保持万象更新使用 `WANXIANG_UPDATE` 策略，在存在 `extraMount` 时由 `RimeProfileUpdateInstaller` 同时传入 `overrides = true` 与 `generic = true`。`WanxiangUpdateTransaction.allowed` 在该组合下按万象白名单放行全新目录模板文件，并仅额外允许 `resource_imports/` 下的清单与资源文件，不放宽通用方案更新与资源导入对 `wanxiang_abbrev.dict.yaml` 的硬保护，同时在校验失败信息中附带具体路径。[设置与资源更新](/maintainer/implementation/correctness-contracts#设置与资源更新)

## 引擎日志回调与 API 37 构建适配

- `direct-rime/src/main/cpp/rime-extensions.h` 与 `engine_test.cpp` 兼容中州分支 `RimeApi` 末尾新增的日志回调槽位。
- `Versions.kt`、`direct-rime/build.gradle.kts`、`.devcontainer/` 及性能工作流将 `compileSdk`/`targetSdk` 升级至 37，容器环境安装 `platforms;android-37.0` 并校验工具链。[云端环境](/maintainer/DIRECT_RIME_MAINTAINER_GUIDE_zh-CN#github-codespaces-云端开发)

## 验证

本机使用 x86_64 开发 SDK 完成 Debug 构建、AndroidTest 编译、APK 白名单与链接审计；7 份定向 JVM 报告共 134 项测试全部通过（零失败、零错误、零跳过），覆盖全新目录万象 EVO 自动挂载、中断日志恢复及非法路径拒绝。`DirectRimeFrontendTest.evoExtraMountAndDisableUseTheDeployedDictionary` 同步加入 `wanxiang_abbrev.dict.yaml` 场景。

提交 `06cd654a4` 的 [代码 CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50346049281) 完成，13 个自动任务全部成功，7 个条件任务按预期跳过。应用 JVM 4,541 项与工具／构建逻辑 28 项均零失败、零错误、零跳过。API 35 前端回归 97 项、引擎 11 项和插件 1 项通过；API 34、35、36 的导航测试各 8 项通过。Debug APK、四 ABI 构建与审计、原生 prototype 和 Android smoke 均通过。
