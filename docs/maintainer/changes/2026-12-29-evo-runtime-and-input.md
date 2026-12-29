# 2026-12-29 EVO 运行时设置与输入修正

> **后续复核 · 2026-12-30**
>
> [#156](https://github.com/SandyYuR/Zhongzhou-Goose/pull/156) 合入后，前八项提交已从 `3583698d2ccf8ac66b26f1e11b25f38ff2558c19` 重放到 `5f05af6137961579dbb31da0e10a6cd2d3473a34`。下方[提交映射](./commit-map-2026-12-29-evo-runtime-and-input.json)以实际推送的提交为准，`before_rebase` 记录重放前的 SHA。

12 月 30 日整理本地提交后，前八项的提交头为 `33b409638b0a0b02f4d99f0ee10216a47615192f`。下文保留当时的验证对象。提交映射的 `before_dedup` 记录整理前的提交，后续复核见[万象下载、WebDAV 与表情动作](./2026-12-30-wanxiang-tools)。

> **后续复核 · 2026-12-29**
>
> 远端默认分支合入 [#154](https://github.com/SandyYuR/Zhongzhou-Goose/pull/154) 后，本地将七项改动重放到 `a3d9822dac279b66bfc97f58fc2913915de63ba8`。六项补丁一致。引擎识别的四处冲突合并为一条状态发布路径，成功激活后才向助手公布引擎家族。连续切换测试覆盖普通外置、普通内置、EVO 内置三种来源。手动布局同步、用户词典同步和符号数据源分别处理各自的文件。
>
> Windows 上新增的工具栏图片删除回归在全量和单独运行时均失败。本地补充 `d282218b10a06f751627a55f1e3fd2e153829b0c`，用显式关闭的输入流解码贴图。归档、九宫格与导入安全测试共 32 项通过。当前代码树为 `8ceacef4ef7be8e75cacd903415cf0e59d0817f0`，重放前后的提交对应关系见[提交映射](./commit-map-2026-12-29-evo-runtime-and-input.json)。
>
> 变基后以普通 SDK 及两版 EVO 头文件复核主机原生契约，三组各通过 3 项。与 #148 的 `f6f14093b8433c69924ee78bd6d941d64b8cd38b` 进行只读合并预检，结果树为 `154031ade79ae0b593a66379dabb90dee305ee37`。
>
> `d282218b1` 的应用 JVM 共 563 份报告，4,802 项通过，失败、错误、跳过均为零。`verifyAssistantAssets`、`assembleFxDebug` 和 `compileFxDebugAndroidTestKotlin` 通过。锁定普通 SDK 的 x86_64 Debug 包通过 APK 白名单及原生链接审计，ELF 对齐为 16 KiB，SHA-256 为 `3d9a37bf853654e0cda07727fe6e88591013c5c285b16f5f5426f95cf2b25794`。本轮仅在主机验证，模拟器仍安装下文记录的 `d65b33dee`。

变基前，本地代码分支 `Zhongzhou-Goose` 从 `6c2b47cf46b2456f2bc86fb513ff4f507b1fe9d1` 到 `d65b33deeff2b8ca53cf31323e22f4b897aa0776`，文件树为 `d75b3ef1c510da548d4a870b2755e8486edf783f`。本地手册基于 `4f127a584c6476cf8fe038fd4111a6366507875d`。各提交修改的源码、测试和手册见[提交映射](./commit-map-2026-12-29-evo-runtime-and-input.json)。

## 引擎与方案

| 当前运行的引擎 | 方案助手知识 | 方案卡片 |
| --- | --- | --- |
| 普通内置 librime 或普通外置变体 | 通用 Rime | 按实际能力显示旧式输入类型或只读提示 |
| 内置 EVO 或外置 EVO | rime-evo | 优先读取引擎返回的运行时设置组，空组时再读取旧式输入类型 |

内置引擎从实际加载的扩展表识别，外置引擎优先使用本次加载报告的能力，并兼容旧导入记录和已授权插件身份。切换家族会让旧助手提案失效，执行保存和撤销的线程会再次核对。方案多选确认后只发送一次，写入前清理该方案的缓存，失败后重新读取引擎。新版 EVO 按候选的查询结果显示操作，旧短表在执行前校验候选。详见[引擎变体](/features/rime-engine-variants)、[方案卡片](/features/rime-enhancements)和[候选菜单](/features/candidate-window#evo-手动排序)。

辅助码按方案写入来源补丁，迁移旧物理挂载前核验原件和覆盖文件。未托管的同值手写补丁也受保护。[挂载与迁移](/features/rime-enhancements#方案词库与资源)

## 输入与设置

- 光标和滑动扩选使用完整字符边界，处理反向选区、坐标溢出和超长选区。剪贴板缺少 MIME 类型时按纯文本记录。[输入契约](/maintainer/implementation/correctness-contracts)
- 符号、Emoji 和颜文字可分别导入导出 JSON 和内置模板。长文件名在截断时保护 Unicode 代理对。[符号面板](/features/symbol-panel)
- 首页「关于」显示当前版本和缓存中的更新提示，点版本文字直达更新页。[应用内更新](/features/update-checker)

## 变基前的本地验证（`d65b33dee`）

锁定 SDK 的定向 JVM 测试通过 353 项。主机原生契约使用普通 SDK 及 EVO 的 `1ca9aa0a`、`b6b09345` 两版头文件，各通过 3 项。只读合并预检使用 #148 的 `f6f14093b8433c69924ee78bd6d941d64b8cd38b`。EVO 的验证范围为源码、模拟引擎及主机接口契约。

全量应用 JVM 测试共 556 份报告，4,711 项通过，失败、错误和跳过均为零。`assembleFxDebug` 与 `compileFxDebugAndroidTestKotlin` 通过。使用普通 librime 的 `android-sdk-20261224-1` 构建 x86_64 Debug，APK 白名单与原生链接审计通过，ELF 对齐为 16 KiB。

在 `rime` 模拟器（API 35、x86_64）覆盖安装 `io.github.sandyyur.zhongzhougoose.debug`，版本尾号为 `gd65b33dee`。设备上的 `base.apk` 与本机构建包的 SHA-256 均为 `d2c25202757384243126d07776e484bf0747472db30ac28feb80ac285ea2057f`。首次安装时间一致，冷启动后核对了设置首页的「中州韵引擎」分组。设备检查范围为本地默认分支的安装和首页，四种引擎之间的切换与选项写入仍待 Android 实机验证。
