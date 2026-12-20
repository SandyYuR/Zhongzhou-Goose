# 2026-12-20 PR #132 外部 URI 剪贴板标签异常兜底

本轮对照代码 PR #132 的提交 [`c499a870b`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/c499a870b6f2d0348ea9989a41d4036ab53a9c57)，基线为 [`a995a8f92`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/a995a8f9240283f927326f2fe1094d6e849081ae)，文档基线为 [`959816ac8`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/959816ac813025409170afab43baa228c6b9aabb)。逐提交映射见[commit-map](./commit-map-2026-12-20-pr132-clipboard-uri.json)。

## 用户可见行为

- 剪贴板历史中暂存失败后保留的外部 `content://` / `file://` 条目，以及同步导入的 URI 条目，仍会进入列表。非图片条目优先使用内容提供方返回的显示名。
- 内容提供方未导出、授权已撤销、进程不可用或查询返回异常时，列表标签回退到 URI 路径末段，仍没有可用名称时显示“文件”。查询异常不会穿透 `RecyclerView` 绑定主线程。
- 图片条目在生成标签前直接保留空标签，避免为媒体卡片进行无意义的显示名查询。普通文本、搜索、长按菜单和打开条目的动作保持原路径。

用户说明见[应用内剪贴板](/features/clipboard-sync#应用内剪贴板)和[当前用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN)。实现入口为[`ClipboardAdapter`](https://github.com/SandyYuR/Zhongzhou-Goose/blob/c499a870b6f2d0348ea9989a41d4036ab53a9c57/app/src/main/java/org/fcitx/fcitx5/android/input/clipboard/ClipboardAdapter.kt)、[`ClipboardEntry.isUriEntry`](https://github.com/SandyYuR/Zhongzhou-Goose/blob/c499a870b6f2d0348ea9989a41d4036ab53a9c57/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/db/ClipboardEntry.kt)与[`queryFileName`](https://github.com/SandyYuR/Zhongzhou-Goose/blob/c499a870b6f2d0348ea9989a41d4036ab53a9c57/app/src/main/java/org/fcitx/fcitx5/android/utils/ContentResolver.kt)。

## 回归覆盖

`ClipboardAdapterUriLabelTest` 覆盖外部 provider 抛出 `SecurityException`、图片条目不查询 provider、可读 provider 返回中文显示名，以及没有路径末段的 URI。PR #132 的[PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50495229657)中 JVM 单测、Debug APK 和 Direct Rime 前端触摸与引擎检查均成功，CI 报告为 505 个 suite、4,425 个测试，失败、错误和跳过均为 0。

本轮没有在设备上准备含外部 `content://` 历史条目的数据并重新打开剪贴板面板，真机或模拟器回归仍以 PR 描述中的未验证范围为准。

## 文档验证

- `npm --prefix docs run build` 生成 349 篇目录正文、46 条保留路由和 3,185 个下载附件，退出码为 0。
- `check-links.py` 检查 402 页、50,654 个页面链接和 5,959 个资源链接，错误为 0。
- `check-legacy-docs.py` 核对 64 个恢复页面、13 份维护报告和 83 个原始文件，错误为 0。
- `check-doc-catalog.mjs` 核对 349 篇目录正文、227 篇维护正文、46 条保留路由、316 个基线提交映射和 314 个后续提交映射，错误为 0。
- `check-doc-search.mjs` 完成 8 项查询和 5 项范围检查，索引包含 3,320 个文档记录，错误为 0。
- `check-evidence-index.py` 核对 59 个附件根目录、60 个逐文件小节和 26 个表格行，错误为 0。
- `check-coverage-sources.py --code-dir D:/GitHub/fx2-rime/fx-rime-only --ref c499a870b6f2d0348ea9989a41d4036ab53a9c57 --require` 对照 2,033 个代码路径和 167 个源码引用，现行与历史问题均为 0。
- `git diff --check` 通过。
