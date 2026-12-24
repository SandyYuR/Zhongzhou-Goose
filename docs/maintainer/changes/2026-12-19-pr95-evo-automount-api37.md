# 2026-12-19 PR #95 自动挂载修复与 API 37 适配

代码分支同步变基到默认分支 `a995a8f9240283f927326f2fe1094d6e849081ae`，本轮核对范围从 `7580b69da92ed562a47e18db1a321c402c06e46f` 到 `d5193a7a317125d04f68c1a66fce995d730247e6`。文档在 `959816ac813025409170afab43baa228c6b9aabb` 上追加。[代码 PR #95](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95) · [提交映射](./commit-map-2026-12-19-pr95-evo-automount-api37.json)

## 万象 EVO 自动挂载事务策略修复

此前开启「下载后自动挂载」并更新万象 EVO 方案与附加词库时，`DirectRimeMaintenanceFiles.prepareWanxiangUpdate` 会将安装策略切换为 `CUSTOM_UPDATE`，导致底层事务改走 `RimeSchemePayload.resource` 校验。默认分支合并 PR #117 后，该规则对通用方案更新硬排除了 `wanxiang_abbrev.dict.yaml`，因此在全新目录中安装万象 EVO 附带的 `wanxiang_abbrev.dict.yaml` 模板文件并同时自动挂载附加词库时，会在 `WanxiangUpdateTransaction.install` 抛出 `IllegalArgumentException: Failed requirement.`。

现保持万象更新使用 `WANXIANG_UPDATE` 策略，在存在 `extraMount` 时由 `RimeProfileUpdateInstaller` 同时传入 `overrides = true` 与 `generic = true`。`WanxiangUpdateTransaction.allowed` 在该组合下按万象白名单放行全新目录模板文件，并仅额外允许 `resource_imports/` 下的清单与资源文件，不放宽通用方案更新与资源导入对 `wanxiang_abbrev.dict.yaml` 的硬保护，同时在校验失败信息中附带具体路径。[设置与资源更新](/maintainer/implementation/correctness-contracts#设置与资源更新)

## 引擎日志回调与 API 37 构建适配

- `direct-rime/src/main/cpp/rime-extensions.h` 与 `engine_test.cpp` 兼容中州分支 `RimeApi` 末尾新增的日志回调槽位。
- `Versions.kt`、`direct-rime/build.gradle.kts`、`.devcontainer/` 及性能工作流将 `compileSdk`/`targetSdk` 升级至 37，容器环境安装 `platforms;android-37.0` 并校验工具链。[云端环境](/maintainer/DIRECT_RIME_MAINTAINER_GUIDE_zh-CN#github-codespaces-云端开发)
- Material settings UI 的导航矩阵增加 API 37.0，并将 Material 页面测试扩展为 API 35、37.0；两个矩阵逐版使用独立产物名。
- API 37.0 模拟器启动前先通过仓库复合 action 安装当前 Android 命令行工具并校验主版本至少为 22。运行器预装的旧 `avdmanager` 会把 `android-37.0` 镜像记录为 `target=android-0`，导致 SurfaceFlinger 崩溃或模拟器无法完成启动。

## APK 体积核对

`compileSdk`/`targetSdk` 从 36 切换到 37 本身不会扩大包体。使用同一 x86_64 开发 SDK 隔离构建相邻提交时，Debug APK 从 27,680,878 字节变为 27,682,456 字节，Release APK 从 11,227,604 字节变为 11,227,405 字节。提交 `06cd654a4` 的 `arm64-v8a` Release APK 实际为 11,580,973 字节。

最低版本提升至 API 30 后，Android Gradle Plugin 按 `minSdk >= 28` 的默认规则将主 `classes.dex` 从 Deflate 压缩改为无压缩存储。当前 `arm64-v8a` APK 为 15,762,802 字节，其中 `classes.dex` 从压缩后的 4,101,197 字节变为直接存储的 8,714,052 字节，单此项增加 4,612,855 字节。无压缩 DEX 可由运行时直接映射，减少安装后解压和启动读取开销，因此保留该默认策略。若以后以下载包体优先，可在 `packaging.dex` 显式设置 `useLegacyPackaging = true`，但这会放弃上述加载优化。

## 验证

本机使用 x86_64 开发 SDK 完成 Debug 构建、AndroidTest 编译、APK 白名单与链接审计；7 份定向 JVM 报告共 134 项测试全部通过（零失败、零错误、零跳过），覆盖全新目录万象 EVO 自动挂载、中断日志恢复及非法路径拒绝。`DirectRimeFrontendTest.evoExtraMountAndDisableUseTheDeployedDictionary` 同步加入 `wanxiang_abbrev.dict.yaml` 场景。

最终代码头 [d5193a7a3 的 PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50458662621) 完成，13 个自动任务全部成功，5 个条件任务按预期跳过。API 37.0 的 Material 页面测试通过 14 项，四版系统返回手势测试各通过 8 项；另核验 API 37.0 的 6 张明暗界面截图。应用 JVM、Debug APK、共享 EVO SDK、原生 prototype、Android smoke 和完整前端设备任务均通过。文档构建 407 页、52,470 条链接及历史、目录、搜索、证据和源码覆盖检查均无错误。
