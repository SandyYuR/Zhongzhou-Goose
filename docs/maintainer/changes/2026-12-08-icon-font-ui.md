# 2026-12-08 虎鹅主题、图标与字体模块同步

本轮将 Tigcitr 当前的字体、图标模块和主题／图标／字体三处设置页布局同步到中州鹅。代码在[PR #80](https://github.com/SandyYuR/Zhongzhou-Goose/pull/80)，分支终点为 00b0700e7283199c38ab5ab7ac80e3f377668318，基线为 b65bdfcdac9a00048cbb889b9a0e23c1d9ffdf32。文档以 docs@652421b47b721bce1afab5cb76daabb467449cd7 为基线，单独提交到 docs 分支。本页记录的是待合入代码分支的行为，不代表中州鹅默认分支已经提供这些功能。

## 同步范围

| 模块 | 接入内容 |
| --- | --- |
| 字体 | 命名字体集的新建、复制、重命名、删除和全局选择；各用途的字体与字号；按 Unicode 范围回退字体；字体集 JSON／ZIP 导入、导出和分享；皮肤绑定字体集下正确读写私有字体，并在复制、重命名和导出时保留相关字体文件。 |
| 图标 | 图标编辑器按功能按键、工具栏、状态区和字母键分组；分类开关、槽位预览及 SVG／PNG 编辑与导入；保留关闭分类时已保存的槽位。 |
| 主题与页面布局 | 主题页分为实时键盘预览、主题家族和键盘样式；双模卡片并列展示浅／深外观；跟随系统或固定亮暗状态联动；卡片菜单集中编辑、创建配对主题、绑定资源、分享和删除操作。 |

代码改动集中在字体集与主题模型、三个设置页面和相关测试。没有把 Tigcitr 的皮肤图片、字体文件或 TigerClaw 后端数据加入中州鹅代码 PR。

## 验证

| 门禁 | 结果 |
| --- | --- |
| Goose 全量 JVM | 3,558 项通过，失败、错误、跳过均为 0。 |
| 字体集与主题绑定专项 | 字体集专项 7/7 通过（FontSetTest、FontSetIntegrationTest），失败、错误、跳过均为 0；覆盖命名配置、皮肤绑定和字体文件归档。 |
| FxDebug 构建 | :app:assembleFxDebug 成功。 |
| FxDebug lint | 单独以 4 GB Gradle 堆、最多 2 个 worker 运行 :app:lintFxDebug，通过。组合设备构建时曾因并行任务的堆压力触发 GC overhead；隔离重跑通过。 |
| zhi_test | Android 前端仪器测试 66/66 通过；检查了主题列表、图标分类编辑器和字体集编辑器。验收后卸载临时 Goose Debug 包，确认仅保留 com.tigirl.android，且 Tiger 输入法仍为默认；关闭了唯一 zhi_test AVD。 |
| PR #80 CI | JVM、Debug APK、Direct Rime 原型、冒烟及完整前端触摸／引擎测试均通过；全前端 ARM64 APK 按工作流条件跳过。 |

验证结果针对代码分支 00b0700e。双模主题行为和字体／图标编辑页面说明见[主题编辑器](../../features/theme/theme-editor)、[图标主题](../../features/theme/icon-themes)及[字体集编辑器](../../features/editor/fontset-editor)。完整提交与文件对应见[提交映射](./commit-map-2026-12-08-icon-font-ui.json)。

## PR 与文档对应

- 代码：[PR #80](https://github.com/SandyYuR/Zhongzhou-Goose/pull/80)，head 00b0700e7283199c38ab5ab7ac80e3f377668318。
- 用户说明：[主题编辑器](../../features/theme/theme-editor)、[图标主题](../../features/theme/icon-themes)、[字体集编辑器](../../features/editor/fontset-editor)和[用户手册](../../manual/DIRECT_RIME_USER_GUIDE_zh-CN)。
- 固定提交、功能文件与文档页面：[提交映射](./commit-map-2026-12-08-icon-font-ui.json)。
