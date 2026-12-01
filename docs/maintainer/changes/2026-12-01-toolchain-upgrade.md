# 2026-12-01 工具链升级与本机验证

> 后续同步（2026-12-01）：工具链改动已提交并推送至默认分支 `Zhongzhou-Goose`，提交为 `b9d4763f105e3157773daa6bbe3233409a01614e`；已线性整合期间新增的 WebDAV 与引擎 SDK 提交。以下保留整合前本地验证的原始基线、产物和范围，推送后的远端结果见文末。

## 来源与范围

- 代码基线：`2c3e5d4896b293f1d52c369c439ae78c9cbd0b8e`；文档基线：`06281c794e8c1a632ab2fdc8176b2d7c5d12e317`。本地验证时源码尚未提交，另保存逐文件 SHA-256 清单；推送提交的 9 个任务文件与当时 Git 规范化内容相同。原已跟踪文件差异归档 SHA-256 为 `1815c6d835db66deb2399a52c70736cc151af1cb40f5dc032763b553febd68ab`，新增裁图测试 SHA-256 为 `dad93b242c511681440c4bcb511a66c276b7327bc624b824e42e935906965b9b`。
- 对照 [fcitx5-android/fcitx5-android 的依赖升级提交](https://github.com/fcitx5-android/fcitx5-android/commit/467cbb2f083bc84c16b14f0ee44788f1d948f966)，仅映射当前工程实际使用的依赖与构建约定。
- 保留本地 ZXing、QuickJS、Room/KSP、`fx` flavor、独立包名与原有签名、四 ABI 分包及版本码、JNI 压缩与链接审计、发行 SDK 固定校验和仅 Debug 可用的开发 SDK 入口。
- Java 主版本仍为 17；最低 Android API 23，compile/target SDK 36，NDK `28.0.13004108`、CMake `3.31.6`、Build Tools `36.1.0` 的项目固定值未变。

## 版本映射

| 项目 | 升级前 | 本轮 |
| --- | --- | --- |
| Gradle Wrapper | 9.6.1 | 9.9.3 |
| Android Gradle Plugin | 9.3.1 | 9.5.3 |
| Kotlin | 2.4.10 | 2.4.21 |
| KSP | 2.3.10 | 2.3.14 |
| Lifecycle | 2.11.0 | 2.11.1 |
| Room | 2.8.4 | 2.8.5 |
| Arrow | 2.2.3 | 2.3.0.1 |
| ConstraintLayout | 2.2.1 | 2.2.2 |
| Paging | 3.5.0 | 3.5.3 |
| KotlinPoet KSP | 2.3.0 | 2.4.0 |
| git-version 插件 | 5.0.0 | 5.2.0 |

上游提交使用 KSP `2.3.13`，本轮采用其修复并发库符号丢失的 [2.3.14 补丁](https://github.com/google/ksp/releases/tag/2.3.14)，对应 [问题 #3286](https://github.com/google/ksp/issues/3286)。`build-logic` 的 `kotlin-dsl` 与 serialization 编译插件继续使用 `embeddedKotlinVersion`；上游该提交的 `kotlinx-serialization-json` 实际也仍为 `1.11.0`，新增 `serialization = "1.13.0"` 键未被其依赖引用；本轮保持相同的实际 JSON 版本，不引入闲置版本键。

构建约定仅移除已稳定 Base64 API 的实验标记，并将资产路径测试夹具根改为 `File("/assets").absoluteFile`。原夹具在 Windows 上把根相对路径当成绝对路径，真实红测为 24 项中 2 项失败；修正后同一完整测试集 24 项全部通过，资产描述符生产逻辑未修改。

新版完整 lint 首次实际检出 `CropImageActivity` 在主线程执行 PNG 压缩和文件写入的 `ThreadConstraint` 错误。裁图控件访问及裁剪矩形、角度快照继续留在主线程；压缩与原图缓存移入生命周期协程的 IO 段，结果仍在主线程返回，取消或失败时清理尚未交付的临时文件。补充真实 PNG 成功、空图失败和 IO 期间结束页面的 SDK 28/35 回归，6 项失败/错误/跳过均为 0。取消用例用受 latch 控制的真实源图输入流，先稳定复现 finish 与 onDestroy 之间仍交付成功结果的竞态（两组 SDK 均红测），再以 IO 返回后的结束状态保护修复，保留取消结果并清理两份临时文件；没有用固定 sleep 或模拟裁图实现。首次夹具加载因 Robolectric 缺少 legacy EGLContext 失败，测试仅以 Native Canvas 能力初始化裁图库的尺寸上限缓存并在结束恢复，未替换文件选图、解码、裁剪或编码流程，也未延长等待期限；未关闭检查或增加忽略基线。首次 21 分 3 秒的 lint 失败记录保留供对照。

## 本机工具与下载校验

本机 `D:/GitHub/tools/jdk-17` 已更新为 Microsoft OpenJDK `17.0.21.1+2-LTS`（发行包 `17.0.21.1-1`）。替换前核对已有 Gradle/Kotlin 任务结束，使用同一稳定目录；`tools-env.ps1` 与工作区外 `AGENTS.md` 同步事实，工具清单 `D:/GitHub/tools/fx2-rime-toolchain.json` 重算摘要。工具链升级本身没有修改系统环境、签名密钥或 SDK 锁；推送整合的 SDK 变化来自另一项已存在的引擎交付提交。

| 归档 | SHA-256 |
| --- | --- |
| Microsoft JDK Windows x64 | `364901796b376c427b4a0ff1caebc7ed37c0b055d6a1846b2e2258fc3b166683` |
| Gradle 9.9.3 bin | `4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b` |

Gradle 官方下载重定向至 GitHub 后直连超时，改用用户指定代理下载同一归档、核对官方摘要后，交由 Wrapper 自行校验与解压。仓库保留官方分发 URL 和 `distributionSha256Sum`；未伪造缓存标记，也未更换版本或校验。实测 Wrapper 为 `9.9.3`，嵌入 Kotlin `2.4.21`，启动与 daemon 使用新 JDK。

已在核对绝对路径、无链接和无进程占用后，清理旧 JDK 暂存、空解压目录、本次 JDK/Gradle 重复归档及裁图库检查临时 JAR，共回收 639633221 字节；保留删除结果日志。其它项目仍引用的 Gradle `9.6.1`、性能 workflow 仍使用的 Build Tools `36.0.0`，以及 Android/Gradle/Robolectric/npm 共享缓存、唯一 `rime` AVD 均保留。未为其它项目重建其已停用的 Java 25/26 或旧 NDK/CMake。

## 本地验证结果（整合远端前）

| 验证 | 本轮结果 |
| --- | --- |
| 旧工具链 x86_64 Debug 基线 | 构建成功，保存原 APK、签名及 assets/native 摘要 |
| 新工具链 x86_64 Debug | 构建成功；包名、API 23/36、版本码 114 与原 Debug 证书一致 |
| 构建约定全量 JVM | 4 份报告、24 项，失败/错误/跳过均为 0 |
| NDK 准备及资源打包 Python | 5 + 4 项通过 |
| 输入性能工具 Python | 133 项通过；未据此宣称输入性能提升 |
| 应用全量 JVM | 最终源码完整复验 387 份报告、3186 项全部通过，失败/错误/跳过均为 0；包含最终裁图 6 项回归 |
| AndroidTest 编译、lint | 最终源码的 AndroidTest Kotlin 编译及完整 Debug lint 均通过；组合构建复验 11 分 32 秒，原错误及红绿记录保留 |
| 四 ABI 签名 Release | 按最终源码构建成功；armeabi-v7a、arm64-v8a、x86、x86_64 四包均按原密钥签名，版本码 111/112/113/114 保持 |
| APK 白名单与原生链接审计 | 新 x86_64 Debug 与四 ABI Release 均逐包通过，Release ART profile/DEX 与目标方法检查也通过 |
| 模拟器 | 原 API 35 `rime/emulator-5574`，同签名 `adb install -r` 成功；主页与键盘测试正常，原万象方案输入 `ni` 出现“你”等候选，组合串取消后关闭测试面板；最终包再次同签名覆盖安装并启动。与安装前 6 份偏好设置比对仅 PID 改变，原方案绑定配置逐字节一致；安装/停止导致的系统 LatinIME 回退已恢复原输入法 |
| 文档站五项门禁 | 构建、链接、历史完整性、目录、搜索五项均通过 |
| 远端 CI | 本地验证阶段尚未运行；提交推送后的执行情况单独记录于文末 |

设备运行验证限定于原 API 35 x86_64 模拟器；API 23 和其它 ABI 的运行时行为未另作真机验证。本轮没有实际覆盖用户方案或执行备份恢复，未把入口预检或 JVM 测试描述为设备恢复成功。上述设备与产物证据对应整合远端前的快照。随后按用户推送授权保留并整合了 WebDAV 与 SDK 文档，不把整合前的设备结果描述为新 SDK 的运行验证。

Debug 基线 SHA-256 为 `be038f0bd0b74f55db5ffbd7f9b651a818ff0ea41a8e5fcd46b256b744016b01`；首个升级 Debug SHA-256 为 `db2c632f149f7030d22c3a415c2b6a11b7e0f7f64d31f24629fbb028fd286c54`；加入裁图线程和取消保护修复后的最终 Debug 为 `0898483e114d0e75606b030df20a8f7f637457f5c394151d79beb025aeb2506e`（24423986 字节）。最终包与基线的 90 个 assets 与 3 个 native 条目集合一致，全部 assets、QuickJS 与 C++ 共享库字节一致。`libdirect-rime.so` 有重新链接产生的字节变化，已按新包与本次构建目录完成链接审计，不能描述为全部 native 字节相同。

本机原始记录位于工作区 `.dsh-tmp/toolchain-upgrade/`，含原失败、修复后 JUnit、构建日志、产物摘要、逐 ABI 签名与审计、设备设置备份及界面证据；未上传本机设置、密钥或设备数据。

## 四 ABI 发行产物

以下四包是整合远端前保存的本地产物，版本名均为 `0.1.3-901-g2c3e5d489`，包名为 `io.github.sandyyur.zhongzhougoose`，最低 API 23、target API 36；证书 SHA-256 均为原发行密钥的 `ba43006e1bfa3f60f46b2a9056f593a3a61445bd2571319fb1869e49cc36b1fe`。每包分别通过签名验证、ABI/版本码核对、APK 白名单、链接输入审计和 ART profile/DEX 匹配检查。

| ABI | 版本码 | 字节数 | APK SHA-256 |
| --- | --- | --- | --- |
| armeabi-v7a | 111 | 8747590 | `0f7fae077a4211b6823db880c689a120b050b4eefcea7e21cf457075d92974e3` |
| arm64-v8a | 112 | 9085230 | `8660d5329b075f27e65e32eeea9f17f9e9dcda07cdeeafec3f056b84b313be8a` |
| x86 | 113 | 9253030 | `22f9eab13e9cdd2d3625c824bbb6ce8ef6dfc5c1484398b4761973579ca0f2d5` |
| x86_64 | 114 | 9197182 | `1f5e9a4c470244d71c24a1d5832792dade7a2757d405f39a348b5a54cd6458fa` |

## CI 与复现入口

Commit CI 与 PR CI 改为执行完整 `:convention:test`，并显式使用 `tools/check-junit-results.py build-logic/convention/build/test-results/test/` 检查 included build 报告，避免因默认报告范围遗漏而误判。PR 分支工作流的路径过滤补入 catalog/Wrapper、根 Gradle 脚本及 properties；原发布条件、四 ABI 矩阵和签名入口保持。

具体构建与验证命令见[维护手册](../DIRECT_RIME_MAINTAINER_GUIDE_zh-CN#按改动选择验证门禁)，本机路径、共享缓存及代理校验方法见[本机构建环境](../LOCAL_BUILD_ENVIRONMENT_zh-CN#工具链与一键脚本)。

## 推送与整合（2026-12-01）

- 工具链代码已提交并推送为 [`b9d4763f105e3157773daa6bbe3233409a01614e`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/b9d4763f105e3157773daa6bbe3233409a01614e)，默认分支为 `Zhongzhou-Goose`。
- 代码整合基线为 `ab38ae67cca1032ac566ec4ed107840bac19d884`，保留期间新增的 WebDAV 同步及 `android-sdk-20261201-1` 锁更新；文档整合基线为 `09c66e054980ae61e0386db85b998f578d601068`，保留对应功能页、SDK 交付页及映射。均为线性整合，无强制推送。
- 本次提交的 9 个任务文件与本地验证时的 Git 内容一致；Windows checkout 对新增测试进行了 LF/CRLF 转换，未改变 Git 规范化后的源码。
- 本次提交触发 [Commit CI #46546821919](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/46546821919)，已于 2026-12-01 08:49（UTC+8）成功结束：`unit_test`、`armeabi-v7a`／`arm64-v8a`／`x86`／`x86_64` 四 ABI 签名 Release 构建全部通过，包含原生依赖、ART profile 与签名相关门禁，四份 Release 构建产物均已上传。此结果覆盖整合后的 WebDAV 与 `android-sdk-20261201-1`，产物以本次 CI 为准，不沿用整合前本地包的摘要。
- `nightly_release` 按既有发布条件跳过：本次为 push 验证，未额外创建 Nightly Release；发布仍需默认分支上的手动工作流及 `publish_release` 输入。
- 首次文档同步提交 `ab19b7a0eae06abca974e7c02376762c9a83d3a0` 的 [Docs #46547484847](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/46547484847) 构建、部署均成功，线上升级页已确认包含代码提交与整合记录。
- 本次代码与现行文档的逐文件对应关系追加到 [2026-12-01 提交映射](./commit-map-2026-12-01.json)，原 WebDAV 与引擎 SDK 条目保持。
