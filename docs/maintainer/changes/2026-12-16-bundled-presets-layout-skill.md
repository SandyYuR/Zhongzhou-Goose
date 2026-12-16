# 2026-12-16 内置资源与布局 skill 收尾

本轮在 PR #119 合入后调整新装内置资源，并将布局 skill 与应用内置助手资料同步。代码基线为 `d024eac8c86a571bcc755ed42c1330c662329f86`，后续提交为 `0aa7859c9546256bc268ee8c3ee166ec735ed2d9`，内容树为 `cda6f3cd414541f63a06f81a9b950b3d7160634b`。代码已推送，并核对远端默认分支与本地一致。文档基线为 `d54f9bb649271fb88ee910bfb8d7a363f51768ff`。逐项映射见[commit-map](./commit-map-2026-12-16-bundled-presets-layout-skill.json)。PR #119 自身的来源与验证见[独立记录](./2026-12-16-pr119-t9-aux-bar)。

## 内置资源

- Braun Minimal 和 WeChat 的亮暗配色分别合入 `.tgskin` 双模皮肤包。新安装沿用已有的焦糖包，亮暗配色可在同一家族卡片内使用，并可整包导出。
- 新装布局加入 `Z-新万象9键+26键`，移除 `九键布局`、`行之-26键`、`行之-万象九键v2`。新装图标主题移除「无题」。升级保留用户目录中已有的这三份布局和「无题」图标主题，原文件继续可选和可编辑。
- 移除 Caramel Dawn 和 Caramel Ember 的自动删除逻辑。用户目录中的旧主题文件和当前选择继续保留，旧文件仍在时继续使用原选择。当前内置资源的安全更新仍按已知原版长度与 SHA-256 校验处理。
- `Z-新万象9键+26键` 在 `.gitattributes` 中固定为 LF，保留所引入资源的字节摘要。三份退役布局与「无题」图标的压缩 fixture 仅供升级保护测试使用。

用户操作见[内置布局](/features/editor/layout-editor#内置布局)、[内置主题](/features/theme/theme-editor#内置主题)与[图标主题](/features/theme/icon-themes)。

## 布局 skill 与应用内置资料

布局 skill 源文件位于本机工作区的 `.dsh/skills/`，属于仓库外资料。应用内置 bundle 与 `system.md` 随本轮代码提交。工作区源文件与 App bundle 的 14 个对应文件已逐字节核对一致。skill 指引涵盖 T9 独立符号、功能键、配色与网页编辑器兼容范围，并保持布局助手现有提案白名单。

本轮已通过 16 项同步工具测试、193 个链接、142 个章节片段、5 个 JSON 文件、5 个示例，以及 manifest 中 14 个文件的摘要校验。`verifyAssistantAssets` 通过，核对了 14 份布局助手资料与 25 份 Rime 助手资料。

## 代码验证

- `BundledPresetsUpgradeTest`、`ThemeBundleArchiveTest` 与 `BundledThemeLayoutTest` 共 60 项定向 JVM 测试通过，失败、错误和跳过均为 0。
- x86_64 Debug 使用固定 SDK 构建成功，APK 白名单与 DirectRime 链接审计通过。APK SHA-256 为 `b9a8df2bfef996131c57f2889bd71295d788a2bcdd8251d35de2682dfff3192d`。
- APK 检查确认 8 个移除资源均未打包，Braun Minimal、WeChat、焦糖三个皮肤包及新增 Z 布局共 4 个文件与源码逐字节一致。

构建基于提交前最终代码与资源工作树，随后只添加了 `.gitattributes` 的 LF 约束，代码与资源内容对应本轮提交。APK 内版本仍显示前一提交 `d024eac8c`。本轮没有进行本机设备验证。推送已自动触发[主线 CI 49810763343](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/49810763343)，远端 JVM 与四 ABI 签名 Release 的执行结果见该工作流。

## 文档验证

在文档 worktree 中完成以下检查，均通过。

- `npm --prefix docs run build` 生成 347 篇目录正文、46 条保留路由及 3,183 个下载附件。构建保留大于 500 kB 的 chunk 提示，构建退出码为 0。
- `check-links.py` 检查 400 页、49,875 个链接和 5,931 个资源链接，错误为 0。链接检查在构建完成后执行。
- `check-legacy-docs.py` 核对 64 个恢复页面、13 份维护报告和 83 个原始文件，来源归档及可见入口校验通过。
- `check-doc-catalog.mjs` 核对 347 篇目录正文、225 篇维护正文、46 条保留路由、205 个原页面、316 个基线提交映射、312 个后续提交映射及 49 个当前功能页，错误为 0。
- `check-doc-search.mjs` 完成 8 项查询与 5 项范围检查，索引包含 3,312 个文档记录，其中现行范围 773 个，错误为 0。
- `check-evidence-index.py` 核对 59 个附件根目录，未登记目录与错误均为 0。
- `check-coverage-sources.py --code-dir D:/GitHub/fx2-rime/fx-rime-only --ref 0aa7859c9546256bc268ee8c3ee166ec735ed2d9 --require` 对照固定代码树的 2,031 个路径，检查 166 个源码引用，现行与历史问题均为 0。
- `git diff --check` 通过。
