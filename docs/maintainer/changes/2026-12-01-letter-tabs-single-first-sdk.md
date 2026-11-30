# 2026-12-01 字母音节栏、单字优先与 SDK 交付

## 来源与压缩合入

[librime PR #4](https://github.com/SandyYuR/librime/pull/4) 的标题和说明已按最终实现更新为“功能(音节栏): 支持字母输入与单字优先”，并以一个 squash 提交 [`3d94e2eee0c880eaea34f30b109262051b132de8`](https://github.com/SandyYuR/librime/commit/3d94e2eee0c880eaea34f30b109262051b132de8) 合入 `zhongzhou`。其唯一父提交是 `ed6623577d565fe9dc7c7aa271dbde6f18aeba2c`，源码树 `00c1be8c29a76bf756ce5a82bf790ab2db442f9c` 与最后审阅的 PR head `9998e0831bf2a4e99e8a57ffa6d34827baca7148` 一致。合入时间为 2026-12-01 04:39:26（UTC+08:00），GitHub API 的 UTC 时间为 2026-11-30 20:39:26。

Git 作者为 `sevengod007 <61374240+sevengod007@users.noreply.github.com>`；提交正文同时保留 `sevengod007` 和 `Sandy yu <159096699+SandyYuR@users.noreply.github.com>` 两条 `Co-authored-by`，分别登记原作者的功能贡献与原始提交、变基和复审修正。压缩合入后已从实际提交读回核对。

## 最终行为

- 字母输入恢复显示音节栏，同时保留字面拼写、连续尾部声调数字和无完整音节时的原始输入回退。九键的模糊关系、同码音节隔离、标签跨度排序以及简拼／原始按键标签约定继续保留。
- `_single_first` 默认关闭，开启时在 `Menu` 层按候选最终显示的文字稳定地把单字放到词前，保留全部词候选及同组原有顺序；组字结束后复位。
- `Menu` 保留源候选的历史下标和先入历史再推进翻译的顺序，使晚到的 `uniquifier` 合并、候选学习信息与逐页读取仍对应同一槽位。没有新增替代过滤器，也没有修改原有 `single_char_filter`。在先找单字的过程中可能继续读取后面的源候选，长候选流的额外扫描属于该选项的行为边界。

用户行为说明见[音节标签与模糊拼写](/features/rime-enhancements#音节标签与模糊拼写)，现行固定来源只在[引擎更新页](/maintainer/engine-update#两条链路)维护。

## 合并前验证与边界

最终 PR 源码在 Windows MSVC clean build 后，`rime_test` 实际运行 257 项、内部内存测试运行 53 项，共 310 项通过，失败和错误为零；上游预先禁用的 `RimeCorrectorSearchTest.DISABLED_CaseTranspose` 没有执行，不计入通过数。Android 构建脚本的 22 项测试通过。新增回归覆盖字母标签边界、单字优先与去重合并、逐页读取和候选全集完整性。

最终 PR head 的 [Commit CI](https://github.com/SandyYuR/librime/actions/runs/46481845588) 有 13 项成功；macOS arm64 的 `macos-26` 因托管 runner 容量不足被取消且没有执行 steps，因此源码 CI 的整体状态仍为 failure，不能写成全绿。[Android SDK](https://github.com/SandyYuR/librime/actions/runs/46481845821) 的主机测试、四 ABI 与打包成功，[ARM64 引擎构建](https://github.com/SandyYuR/librime/actions/runs/46481846083) 成功。

原作者报告过 Android arm64 的 `sf` 与九键单字优先行为；这是作者提供的验证范围，不能当作本轮重新执行的设备结果。本轮复审未重新完成该真机组合，也未覆盖所有 Android 版本。

## 新 SDK 发布与固定来源

合并提交的 [Android SDK CI](https://github.com/SandyYuR/librime/actions/runs/46508451460) 主机测试、四 ABI 和打包通过，[ARM64 引擎构建](https://github.com/SandyYuR/librime/actions/runs/46508451490) 通过。[源码 CI](https://github.com/SandyYuR/librime/actions/runs/46508451665) 在创建标签前已有 13 项成功，macOS arm64 的 `macos-26` 当时等待 runner，最终因未获分配而取消、执行步骤数为零，整体状态为 failure；按维护者已经允许的容量例外继续，未把该项记为通过。

随后在上述合并提交创建全新的 [`android-sdk-20261201-1`](https://github.com/SandyYuR/librime/releases/tag/android-sdk-20261201-1)，[标签 CI](https://github.com/SandyYuR/librime/actions/runs/46511171731) 的主机测试、四 ABI、打包与发布全部通过。Release 发布于 2026-12-01 05:01:01（UTC+08:00），即 GitHub 的 `2026-11-30T21:01:01Z`。

| 固定项 | 实际值 |
| --- | --- |
| librime 源码 | `3d94e2eee0c880eaea34f30b109262051b132de8` |
| 官方基线 | `492eec0fb6201fa0cf07fe0efd817398392525aa` |
| SDK ZIP 大小 | 22,660,449 字节 |
| SDK ZIP SHA-256 | `1f60fe270fe28401698b15d2088a1ade328f9cdd58b15e47d631d491d1b37e57` |
| 清单文件 SHA-256 | `65d8986dc55a899a74089a6b0ffc8c3bdbf8fcecf51a8856abd969a32aecdbab` |
| ABI | `armeabi-v7a`、`arm64-v8a`、`x86`、`x86_64` |

实际下载 ZIP 的摘要与 Release 资产摘要一致，归档中的清单与单独发布的清单摘要一致，源码、官方基线与四 ABI 都已读回核对。上一版 `android-sdk-20261125-4` 的 Release ID 和各资产的 ID、名称、大小、摘要逐项与发布前快照一致，没有改写旧标签或旧产物。

## 中州鹅消费与本地门禁

默认分支通过一个普通推送的提交 [`ab38ae67cca1032ac566ec4ed107840bac19d884`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/ab38ae67cca1032ac566ec4ed107840bac19d884) 更新 `native/rime-sdk.lock.json`，仅替换标签、ZIP 摘要、librime 源码和官方基线四个字段。为保护另一会话的未提交工具链修改，消费构建使用同仓库的独立 Git worktree。

- `RimeSdkArchiveTest` 实际执行 11 项，失败、错误、跳过均为零。
- `prepareRimeSdk --offline` 使用按摘要命名的已核验正式归档完成校验与展开；展开后的清单摘要与发布清单一致，没有使用开发 SDK。
- Windows 原生 `engine-contract`、`input-statistics-contract` 两项通过；它们是 JNI owner 契约测试，不能代替真实引擎设备运行。
- 四 ABI Debug APK 构建通过，每个 APK 的原生库白名单和本次构建链接映射审计均通过；七个固定静态组件齐备，旧 Fcitx C++ 符号为空。

本地 APK 构建在新锁提交前启动，版本标识仍包含基线 `8e4e0f712`；构建输入是该基线加这份新锁，与最终 `ab38ae67c` 的源码树一致。默认分支的[签名 Release CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/46514276734) 按最终提交执行，四 ABI 签名 Release 与应用单元测试全部成功；`nightly_release` 为 skipped，不计入通过项，也不声称本次发布了应用 Nightly。

同一提交的完整 [Direct Rime CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/46514404735) 四项全部成功：原型构建与原生契约、Android 烟测、完整前端 ARM64 APK／JVM 测试、完整前端触摸和引擎测试。设备门禁沿现有工作流在云端 API 35 x86_64 模拟器运行，没有安装、清空或替换本机长期 AVD 的数据。该回归不能替代所有 Android 版本、14／18 键方案或作者真机的逐项复测。

## 收尾范围

收尾只清理本次已被合入或替代的开发分支、独立 worktree、构建输出和撤回的实现草稿。原始构建日志、JUnit XML、原生测试词库 fixture、发布及 API 收据保留；共享工具缓存、其他会话修改和归属未明的旧基线 worktree不在清理范围。

作者 fork `sevengod007/librime` 的 `feat/letter-tabs-and-single-first`、`feat/letter-tabs-single-first` 两个分支内容已覆盖，但当前账号对该 fork 只有读取权限，缺少 push／maintain／admin 权限，因此保留，需原作者自行删除。
