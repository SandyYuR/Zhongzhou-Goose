# 2027-01-02 内置 EVO 变基复核

> **后续复核**　#148 已重放到按应用输入和辅助方式联动更新之后。新的代码提交、源码快照及导入验证见[2027-01-02 内置 EVO 与按应用输入、方案导入](./2027-01-02-builtin-evo-mobile-sync)。

[代码 #148](https://github.com/SandyYuR/Zhongzhou-Goose/pull/148) 以 [2128d9728](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2128d972824d03a956c04bc1528326834eac01d3) 为基线，变基后仅有一个独立提交 [9eb35339c](https://github.com/SandyYuR/Zhongzhou-Goose/commit/9eb35339c4574e016b8b756e87f83b43006ef758)，代码树为 `6e997daf552241b6c01f9ce7168a8abf2673b268`。[文档 #149](https://github.com/SandyYuR/Zhongzhou-Goose/pull/149) 基于 [290aebd97](https://github.com/SandyYuR/Zhongzhou-Goose/commit/290aebd9753ef1774536a4a852f3e4a2de33c0d6)。[逐提交对照](./commit-map-2027-01-02-builtin-evo-rebase.json)

## 与默认分支的分工

`git range-diff` 确认原提交 `e0adeb4bdf22e4ce54d5b761e338d0913a147311` 与首次变基的 `74f3be676f5388d9d4abd1746283231bb5bb671a` 补丁等价。随后为 4 份构建输入固定 LF 行尾，合回同一提交，最终涉及 42 个路径。PR 将默认引擎和最终回退引擎改为 librime-evo，并配套调整引擎标识、发行构建、源码记录、许可及设备测试。外置 EVO 授权、辅助候选显示、单行编码和同步改动已经进入默认分支。[外置引擎与辅助候选](./2027-01-01-external-evo-panel) · [键盘输入、候选显示与同步](./2027-01-02-input-and-sync)

默认分支仍内置定制 librime 1.19.2。PR 使用同一个 `android-sdk-20270101-1` 归档提供 LevelDB、Marisa、yaml-cpp 和 OpenCC 数据。EVO 核心、Lua 和 Octagram 的版本由本轮源码清单确定。[依赖归档](./2027-01-01-librime-sdk) · [构建与复建说明](../engine-update#内置-evo-与发布来源)

## 本轮在线构建

| 组件 | PR CI 解析的提交 |
| --- | --- |
| EVO 核心 | [`9de1a889dc269c25e0ee14ddc696da19b33e8464`](https://github.com/amzxyz/librime-evo/commit/9de1a889dc269c25e0ee14ddc696da19b33e8464) |
| EVO Lua | [`a763b84e73c853c65a83ba4ab715cc2dfc7f1b3c`](https://github.com/amzxyz/librime-evo-lua/commit/a763b84e73c853c65a83ba4ab715cc2dfc7f1b3c) |
| EVO Octagram | [`92ecea510ddf80db8aa12ccf667edaef7e10ffe3`](https://github.com/amzxyz/librime-evo-octagram/commit/92ecea510ddf80db8aa12ccf667edaef7e10ffe3) |

[首次变基的 PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53172005216) 解析到的核心已从上轮的 `bfab14dd8` 更新到 `9de1a889d`。复建时请使用相应 APK 的 `assets/bundled/evo-release.lock.json`。[上轮快照与验证](./2027-01-01-builtin-evo-snapshot)

两种 ABI 产出的 `evo-release.lock.json` 逐字节一致，SHA-256 为 `216b314a560db0701d02c885f2398f1812fd01f617fdb0c2a9207f97462de4e9`。分别检查每个 SDK 清单中的 120 份文件，摘要、引擎系列、核心提交和 ABI 均与本次构建一致。

## Windows 导入与离线复用

在开启 `core.autocrlf` 的 Windows 工作树导入 Linux SDK 时，首次执行 `prepareRimeSdk` 返回 `The source build inputs have changed`。Git 将锁文件和构建脚本检出为 CRLF，文件摘要与 Linux 生成的记录不同。

在 `.gitattributes` 中为两份锁文件和两份 Python 构建脚本指定 LF 后，核对工作树内容与 Git 对象逐字节一致。使用上表对应的两份 Linux SDK，`arm64-v8a` 和 `x86_64` 分别通过导入校验，随后分别仅用 `--offline` 复用已校验的 SDK。[Windows 操作步骤](../LOCAL_BUILD_ENVIRONMENT_zh-CN#引擎-sdk-与共享预设)

## 验证记录

本机的 29 项构建逻辑测试全部通过。仓库工具 38 项、输入性能工具 226 项、容器脚本 14 项和笔画工具 15 项测试通过，笔画源码检查覆盖 278 个 XML 文件。

本机使用已核验的 arm64-v8a SDK，在提交 `9eb35339c` 上以 `--offline` 完成 Debug APK 构建和 AndroidTest 编译。APK 的 SHA-256 为 `f879caea21c6936aad5079ce97c631e694249f55bf3ac81f3409386132c325c7`。源码快照、原生库白名单和链接审计通过，原生库满足 16 KiB 对齐要求。

首次变基时的 API 35 前端报告中，外置 EVO 设置与筛选、内置 EVO 辅助候选上屏、单行编码随光标滚动以及辅助栏高度与圆角用例均通过。推送行尾修正后，GitHub 取消了上一轮尚在运行的任务。最终提交解析到相同的三份源码，完整检查见[最终提交的 PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53173756281)。
