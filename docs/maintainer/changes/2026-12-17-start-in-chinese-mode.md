# 2026-12-17 每次打开键盘默认中文

本轮在默认分支加入「每次打开键盘默认中文」开关，并同步中州韵引擎设置、用户手册与正确性约束。代码基线为 `bb40a7307e31f5e56c8a402f24b168129d399104`，后续提交为 `8c724066c963fcf5399062450066ae16a4d46f5b`（内容树 `103ce2d453a6f37b999db712e84f24a05ea85b92`），文档基线为 `c2ff1bd055181d2938a556f9f741777706cf5165`。逐项映射见[commit-map](./commit-map-2026-12-17-start-in-chinese-mode.json)。

## 行为与实现

- 中州韵引擎设置页在「使用单一 Rime 会话」之后新增「每次打开键盘默认中文」，默认关闭。开启后 `DirectRimeBackend` 在每次开始输入绑定或复用会话时传入 `resetAscii`，native 在方案与已保存开关恢复后、读取最终快照前将 `ascii_mode` 切回中文。
- 普通会话通过 `Engine::setOption` 重置；当 `ascii_mode` 位于已部署 `default.yaml` 的 `switcher/save_options` 时，同步将 `var/option/ascii_mode: false` 写回 `user.yaml`，清理卡住的持久英文状态。未列入白名单时只影响当前会话。
- 密码、PIN 或禁止个性化学习等敏感会话（`noLearning=true`）只在当前会话内重置 `ascii_mode`，不写 `user.yaml`，保持敏感输入不写用户配置的既有边界。
- 默认关闭时行为不变：仍按 Rime 的 `reset`、`switcher/save_options` 和单会话复用规则恢复方案与中英文模式。

用户操作见[中州韵引擎设置](/features/rime-enhancements#方案与开关)与[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN)；维护契约见[正确性约束](/maintainer/implementation/correctness-contracts)。

## 审阅与修复

- 审阅确认并修复 3 项问题：原生契约测试 `testStartInChineseResetsRestoredAscii` 引用不存在的 `f.reused`，改为既有 `created`/`destroyed` 计数断言；搜索索引中密码框开关的既有迁移注释错挂到新条目，已移回原条目上方；敏感会话重置原先经 `setOption` 写盘，改为仅会话内 `api_->set_option`，并补充 `userConfigWrites` 不变断言。
- 审阅期间撤销了未采纳的主题布局修改，本轮提交只包含 `start_in_chinese_mode` 开关、JNI/native 重置链路、设置页与搜索入口、回归测试。

## 验证

- 当前环境没有 Android SDK/NDK，且 `native/rime-sdk` 未准备，未执行 JVM 与原生契约测试，也未构包或进行设备验证；本轮不把静态核对表述为测试通过。
- 文档在 docs worktree 中通过下列检查：
  - `npm --prefix docs run build`：生成 348 篇目录正文、46 条保留路由与 3,184 个下载附件，构建退出码为 0。
  - `check-links.py`：检查 401 页、50,264 个链接与 5,945 个资源链接，错误为 0。
  - `check-legacy-docs.py`：核对 64 个恢复页面、13 份维护报告与 83 个原始文件，来源归档及可见入口通过。
  - `check-doc-catalog.mjs`：核对 348 篇目录正文、226 篇维护正文、46 条保留路由、316 个基线提交映射、313 个后续提交映射与 49 个当前功能页，错误为 0。
  - `check-doc-search.mjs`：完成 8 项查询与 5 项范围检查，索引包含 3,316 个文档记录，其中现行范围 773 个，错误为 0。
  - `check-evidence-index.py`：核对 59 个附件根目录、60 个逐文件小节与 26 个表格行，未登记目录与错误均为 0。
  - `check-coverage-sources.py --code-dir /workspace --ref 8c724066c963fcf5399062450066ae16a4d46f5b --require`：对照固定代码树的 2,031 个路径与 166 个源码引用，现行与历史问题均为 0。
  - `git diff --check` 通过。
