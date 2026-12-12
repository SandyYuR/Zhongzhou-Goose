# 2026-12-10 默认内置 librime-evo 与万象输入

> 后续复核（2026-12-11）：PR #95 已变基并切换到万象 IME v0.1.18 的正式引擎组合。新版词库管理、部署、日志及 CI 结果见[后续记录](./2026-12-11-evo-resource-deployment)。

代码 PR #95 的核对提交为 `f693e4966d6699c559ae65b2e50bf5d3d44a8032`，分支基线为 `ab47f1854bfcebd47697cdb58a14c56e2f9d37d6`，文档基线为 `f9058a5fb4a8805d5af50ca1b793a05e62477ac5`。本页记录该 PR 对应版本。[代码 PR](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95) · [31 项提交映射](./commit-map-2026-12-10-builtin-evo.json)

## 引擎来源与使用入口

| 组件 | 万象 IME v0.1.17 发布构建的源码提交 |
| --- | --- |
| librime-evo | `967b62dc14db3ca77d70d222c36efcda839cb504` |
| librime-evo-lua（LuaJIT） | `a7d42f48b23ba86ae741e7bfec2bdbc834f95d48` |
| librime-evo-octagram | `a7113fe0a5302e06ff04da3623b8191468d193d3` |

内置槽随 APK 更新。用户可在「引擎变体」核对实际打包的来源，外部引擎仍使用其授权和绑定的工作目录。万象 EVO 方案、主词库、附加词库与 DLM 由升级器按需安装。[上游发布构建](https://github.com/amzxyz/wanxiang-ime/actions/runs/47621280330/job/145992692759) · [引擎维护](../engine-update#两条链路) · [组合更新](/features/rime-scheme-updates#万象-evo-组合更新)

键盘增加九键与 14 键的左侧拼音续筛和预编辑分段着色。共键支持左右划与长按滑选，符号盘记住来源键盘和最近使用记录。方案设置按行读取，过期操作会提示重开列表。EVO 原生候选操作分别处理手动排序和自动调频。[候选与拼音侧栏](/features/candidate-window) · [共键](/features/keys/macro-key#共键字母) · [方案设置](/features/rime-enhancements#输入类型-evo-方案)

## 验证记录

- GitHub PR CI 通过 3,764 项应用 JVM 测试和 25 项构建逻辑测试，完成 ARM64 Debug、AndroidTest 编译、lint、APK 白名单与链接审计。32 位专用检查另验证 `armeabi-v7a` 和 `x86`。[PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48459959461) · [32 位检查](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48459959453)
- 锁定 EVO SDK 在 API 35 x86_64 上通过 10 项引擎与输入连接测试、72 项前端测试，涵盖真实 Prism 连续选拼音及明暗主题的预编辑分段。[设备与原生检查](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48459959445)
- 输入路径加入可取消的资源预热和相同原码、光标下的 Graph 查询复用。首键或候选延迟的收益仍待同方案、同设备的 A/B 测量。[上游直连与方案切换](https://github.com/amzxyz/wanxiang-ime/commit/29d9fb0902a4c850fe7a1c3ab2f6b42d9cac9041)
