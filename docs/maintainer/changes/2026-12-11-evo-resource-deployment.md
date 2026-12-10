# 2026-12-11 万象 EVO 资源管理、部署与构建

PR #95 的原始提交 `f693e4966d6699c559ae65b2e50bf5d3d44a8032` 以 `ab47f1854bfcebd47697cdb58a14c56e2f9d37d6` 为基线。原来的 31 个提交已重放到 `284ced4b239722fc63ced5bca922f679722a5a04`，变基结束点为 `933696e059029aa6c7a9a5f4720cdf180b64de4d`。本轮核对的代码为 `c7acba0a9643d8c752fe3b5c83433354d2836c05`。[移植 PR](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95) · [本轮提交映射](./commit-map-2026-12-11-evo-resource-deployment.json)

## 内置引擎与日志

| 万象 IME v0.1.18 发布输入 | 源码提交 |
| --- | --- |
| librime-evo | `bce79f0b7ed124c3079364bcb13ac318efcbab49` |
| EVO Lua（LuaJIT） | `a7d42f48b23ba86ae741e7bfec2bdbc834f95d48` |
| EVO Octagram | `35753590753a2ba686422ba7a3a37883f6a70bc2` |

三个组件按正式发布任务的解析结果锁定。中州鹅以 `android-sdk-20261210-1` 作为 Android 依赖归档，SDK 清单声明内置日志后端。主机和 APK 根据实际头文件启用日志回调，敏感编辑器保留隐私学习策略，切换回普通编辑器时恢复其方案选项。[发布构建](https://github.com/amzxyz/wanxiang-ime/actions/runs/48580019785/job/149270899318) · [引擎维护](../engine-update)

## 安装与部署

资源页读取实际编译配置的类型和标签，管理词库、Rewrite 数据与辅助码的目录、挂载、启停和删除。EVO 附加词库原样安装，可选挂到 `$wanxiang` 的 `packs`。同名资源复用既有路径，在一笔事务内完成保护检查、安装、部署和结果核验。其他万象版本保留各自的转换规则。普通部署保留可复用资源，遇到时间戳未前进的配置改动时，按内容指纹失效有源的编译配置。显式干净部署单独确认目录。[使用说明](/features/rime-enhancements#词库管理与重新部署)

## 验证范围

本机分别使用锁定的 EVO 头文件和中州鹅开发 SDK 头文件运行原生契约。布局测试覆盖内置布局的复制保存，以及 18 键快捷键的保存重载。CI 在一次 PR 工作流内共享需要多次构建的 ABI，分别验证四种 ABI 的 APK 和链接，并在 API 35 x86_64 上验证引擎、日志和前端输入。[本轮代码检查](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95/checks)

API 35 的 12 项引擎测试和 73 项前端测试均通过，失败与跳过为零。测试核对了普通词的持久学习、敏感词的学习与日志屏蔽，以及附加词库挂载后出现候选、停用后候选消失、过期请求被拒绝的完整流程。[该提交的 CI 记录](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48621122375)
