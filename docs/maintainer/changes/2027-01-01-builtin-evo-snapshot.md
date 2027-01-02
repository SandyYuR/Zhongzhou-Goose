# 2027-01-01 内置 EVO 与源码快照

> 后续复核见 [2027-01-02 内置 EVO 变基复核](./2027-01-02-builtin-evo-rebase)，其中列出了新的代码基线、源码提交和对应的验证范围。

[代码 #148](https://github.com/SandyYuR/Zhongzhou-Goose/pull/148) 在 `0bdb6e98981ece0a10beab7e0c2981b293e72485` 上保留一个内置引擎提交 `29528b442475390f8c337c3e19a85d6dc401368d`。配套[文档 #149](https://github.com/SandyYuR/Zhongzhou-Goose/pull/149) 基于 `88cc7273e076c498a00c1fd1174c6fcfbaf7aaad`。[逐提交对照](./commit-map-2027-01-01-builtin-evo-snapshot.json)

## 安装与使用

应用默认引擎和最终故障回退改用 librime-evo。首次解锁前使用内置引擎。「中州韵引擎变体」显示「内置 EVO」和本次打包的核心提交。首次安装万象 EVO 时，在「方案、资源与部署 → 万象更新」下载方案、词库和可选的模型。[快速上手](/guide/quick-start) · [引擎变体](/features/rime-engine-variants)

辅助候选、只读提示、运行时选项与九键筛选沿用已接入默认分支的界面，实际可用项由当前引擎接口与方案决定。外置引擎继续单独授权和绑定工作目录。[外置 EVO 与辅助候选回归](./2027-01-01-external-evo-panel)

## 本轮源码与复建

核对 PR CI 产出的 `arm64-v8a` 和 `x86_64` SDK，两份 `evo-release.lock.json` 完全一致。两份 SDK 清单均声明 EVO，核心提交与源码快照一致。[PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53157837415)

| 组件 | 源码提交 |
| --- | --- |
| [amzxyz/librime-evo](https://github.com/amzxyz/librime-evo/commit/bfab14dd85f647cf7907725db9a709be09ae240a) | `bfab14dd85f647cf7907725db9a709be09ae240a` |
| [amzxyz/librime-evo-lua](https://github.com/amzxyz/librime-evo-lua/commit/a763b84e73c853c65a83ba4ab715cc2dfc7f1b3c) | `a763b84e73c853c65a83ba4ab715cc2dfc7f1b3c` |
| [amzxyz/librime-evo-octagram](https://github.com/amzxyz/librime-evo-octagram/commit/92ecea510ddf80db8aa12ccf667edaef7e10ffe3) | `92ecea510ddf80db8aa12ccf667edaef7e10ffe3` |

Android 依赖归档由 `native/rime-sdk.lock.json` 固定。复建这次的引擎时，使用对应应用提交、构建脚本和随包源码快照。下次在线构建会重新解析三个仓库的 `main`。[构建、校验与复建](../engine-update#内置-evo-与发布来源)

## 验证记录

本机执行的 15 项 SDK 归档测试通过。远端 4,886 项应用 JVM 测试和 29 项构建逻辑测试通过。API 35 运行 1 项独立外置 EVO 测试、106 项前端测试、12 项引擎与输入连接测试。引擎报告中的输入连接用例有两份相同记录，此处仅计一次。覆盖 Lua、Rewrite、用户词典持久化、敏感输入、方案设置保存、附加词库挂载、辅助候选选择和九键筛选。

API 37 另执行 16 项设置页测试，API 34、35、36、37 各执行 8 项导航测试。核对全部 XML，去除重复报告后共 167 项设备测试，失败、错误和跳过均为零。[设备测试入口](../DIRECT_RIME_MAINTAINER_GUIDE_zh-CN#按改动选择验证门禁)
