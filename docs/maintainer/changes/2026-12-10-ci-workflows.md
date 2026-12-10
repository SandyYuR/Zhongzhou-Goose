# 2026-12-10 代码与文档 CI 按改动验证

代码草稿基于 `ab47f1854bfcebd47697cdb58a14c56e2f9d37d6`，验证选择器与工作流的提交为 `55b1df711138fc28ded132fe0eb1441635161acd`。文档基线为 `0699593526af22fa4efd717026d01558be792781`。合入状态与运行结果以对应 PR 为准。[代码草稿 #98](https://github.com/SandyYuR/Zhongzhou-Goose/pull/98) · [提交映射](./commit-map-2026-12-10-ci-workflows.json)

## 重复运行样本

复核时最近 35 次 PR CI 运行中，15 个源码 SHA 同时有 push 和 pull_request 两条运行。万象移植 #95 的 `f693e4966` 在 push 上使用了 827 秒的 JVM runner 和 1,119 秒的 Debug runner，同一提交另有一轮 PR 构建。删除这份重复工作对应 32 分 26 秒 runner 占用。两个任务并行执行，页面上的等待时间取决于排队和最长的任务。[push 运行](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48459950155) · [PR 运行](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48459959461)

## 门禁与核验

- 代码 PR 共用一个自动入口，堆叠 PR 以其目标分支为基线。应用 JVM、Debug、原生诊断、引擎设备和前端设备五类检查按实际消费路径选择，未知路径或基线异常触发全套。本地测试覆盖混合变更、目标分支前进，以及从 JVM 路径重命名到工具路径。[选择器](https://github.com/SandyYuR/Zhongzhou-Goose/blob/55b1df711138fc28ded132fe0eb1441635161acd/tools/ci_pr_checks.py)
- `55b1df711` 在 GitHub 触发一次 PR CI，6 个自动任务通过。应用 JVM 3,740 项、构建逻辑 24 项、诊断 JVM 12 项、引擎与输入连接设备测试 13 项、前端设备测试 71 项均为零失败、错误和跳过。ARM64 Debug、节拍探针编译、lint、APK 与链接审计通过。完整前端 ARM64 诊断 APK 属于手动任务。[PR CI 运行](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48468568772)
- `git merge-tree` 已核对与 #95 `f693e4966` 的三方合并。合并结果包含 EVO 原生源码、32 位宿主编译器和独立的 32 位 SDK 检查。签名 Release 矩阵与 Nightly 发布 job 已和代码基线逐项比较。
- 本地运行了 30 项仓库工具与路径选择测试、133 项输入性能工具测试和 15 项笔画数据测试，全部成功。文档 PR 构建站点并检查证据索引、源码路径、链接、历史、目录与搜索。工作流复用完整 checkout 中默认分支的 Git 树，`docs` 分支的推送或手动运行负责 Pages 产物与部署。[文档维护约定](../documentation)
