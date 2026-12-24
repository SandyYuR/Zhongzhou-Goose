# EVO 单次编码筛选与主题图标恢复 · 2026-12-22

本轮在 PR #95 移植万象 IME 的一次点选编码筛选，并把亮暗主题按钮图标恢复为中州鹅默认分支原图。代码以默认分支 `da9ca7c5842d819e23635f6cc1ae865a6c5c883a` 为基线，最终代码头为 `3dbe40cf3d49b43a25efa73ebe6b7c32f50c883f`；文档基线为 `2f4784bec42bd8cfed49a422b1b60e1a5af18f86`。

## 单次编码筛选

- 移植 `amzxyz/wanxiang-ime@7cfe6d74`。编码图返回的最终拼写直接显示在左侧拼音选择器和候选下拉中。
- 点选一次即写入该音节的最终拼写，随后按新光标位置读取下一段编码。移除了两级筛选设置、搜索项和拍平关系缓存。
- 保留「可读标签／输入编码」显示开关；可读标签来自内核 `display_code`，提交的始终是替换后的真实编码。
- 网页编辑器文件没有随本次移植修改。语言键方案仍在另行比较，本轮没有改动语言键行为。

## 主题图标

- `ic_theme_light_dark_24.xml` 恢复为中州鹅默认分支的前景矢量图。
- 万象 IME 的太阳月亮线稿图标不再用于亮暗主题按钮；用户显式选择的图标主题和自定义槽位保持原规则。

## 验证

| 范围 | 结果 |
| --- | --- |
| 主机构建契约 | `engine-contract`、`input-statistics-contract`、`stroke-filter-contract` 3/3 通过 |
| 设置策略 JVM | `CandidatesViewRecreatePolicyTest` 4 项通过 |
| Android 构建 | Debug APK 与 AndroidTest Kotlin 编译通过 |
| APK 校验 | 原生库白名单、依赖、退休类与 16 KiB 对齐通过 |
| 链接审计 | `libdirect-rime.so` 构建 ID 与本次 linkmap 匹配，未发现 Fcitx C++ 依赖 |
| 最终 CI | [PR CI 51075378548](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/51075378548) 的 13 个实际执行任务全部通过，5 个条件任务跳过 |

用户说明见[候选窗口](../../features/candidate-window)。本页只记录 PR 分支状态，不代表已经合入默认分支。
