# 2026-12-17 PR #95 方案设置与万象更新

代码核对从 `2802f304367c54616906e0db8f44cb67fa8397f4` 到 `526b31162e06bc0fd489a27c0692226156f75b33`，目标分支为 `8c724066c963fcf5399062450066ae16a4d46f5b`。文档分支基于 `3330500367945e8df923cf8cf2ec74e31cd4ba4c`，合并了「每次打开键盘默认中文」的手册与导航记录。[六个提交与页面映射](./commit-map-2026-12-17-pr95-scheme-settings.json) · [代码 PR #95](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95)

## 设置入口与运行时行为

| 项目 | 中州鹅接入方式 |
| --- | --- |
| 中州韵引擎 | 首页直接进入输入方案、词库管理、数据管理、中州韵方案更新和引擎变体。重新部署、同步用户词典和干净部署都在数据管理，搜索可定位各项。旧快捷方式仍可访问原聚合页面。[设置入口](/features/rime-enhancements) |
| 方案卡片 | 展开已启用的方案，按输入类型、候选数量、辅助码、模糊音和其他声明分组。单选和多选都通过 owner 写入并回读，固定项只读。启停方案后重新部署。原生列表用 2、3 标记引擎报告失败的已启用项和未启用项。[上游候选数量](https://github.com/amzxyz/wanxiang-ime/commit/ad5abe64905442ffaa4d7b7d18756897a26afb4d) |
| 键盘套装 | 独立映射按方案 ID 选择现有套装。切换到英文时仍保留方案 ID。缺失文件回退全局，首次解锁前使用全局快照。套装改名、删除及旧预设迁移同步处理关联。[布局说明](/features/editor/layout-editor#布局-profile-与切换) |
| 输入与候选 | 编辑器内预编辑沿用 `rime.conf`。单一会话、默认中文和密码框使用原来的偏好键。[输入与候选](/features/rime-enhancements#编辑器内预编辑) |
| 万象更新 | 首次打开选择 EVO，预选方案和词库，DLM 按需勾选。保留四种其他版本与自定义更新入口。旧 JSON 省略 `scheme` 时仍按 Base 解析，已有任务继续使用原目标和内容。[组合更新](/features/rime-scheme-updates#万象-evo-组合更新) |

## 万象 IME v0.1.29 核对

核对版本为 `bb8484dfa8f367df404f551ca45ce0ea2afed7b8`。上游在 `145c7aaa` 中为万象前端增加平台后缀。EVO 方案的 Lua 已将 `中州鹅` 登记为独立的移动端，`wanxiang-ime-android` 对应万象输入法。中州鹅沿用自身标识，并在启动和重新部署后分别校验名称、标识和 APK 版本。[前端标识提交](https://github.com/amzxyz/wanxiang-ime/commit/145c7aaadbc7e0c877461f3743d28068e1cafa73) · [方案识别表](https://github.com/amzxyz/rime-wanxiang/blob/c9104fab23ea1173a2cf096592bea80d5857c515/lua/wanxiang/wanxiang.lua#L21)

上游新版还增加了编辑器上下文传递、移动光标和重开键盘后的英文空格预读，以及按实际打包来源生成发行说明。上下文接入涉及编辑器代次、敏感输入和异步取消，应与前端输入链路一起验证。[上下文](https://github.com/amzxyz/wanxiang-ime/commit/a8304539) · [英文空格预读](https://github.com/amzxyz/wanxiang-ime/commit/e06b88bf) · [发行说明](https://github.com/amzxyz/wanxiang-ime/commit/2a8b5d38)

## 验证记录

本机使用 x86_64 开发 SDK 完成 Debug 构建、AndroidTest 编译、APK 白名单和链接审计。26 份 JVM 报告共 332 项测试，失败、错误和跳过均为零。原生契约分别在两次宿主构建中通过 3 项检查。

首次远端前端回归的 97 项测试通过，但收集更新页截图时，应用外部目录中的四个文件已不可用。设备测试改用独立的临时目录输出截图，收集脚本逐项检查截图。[首次运行](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50052541270)

修正后，提交 `526b31162` 的 13 个自动任务全部通过。五份设备报告共 131 项测试，其中 API 35 引擎 13 项、前端 97 项，API 34、35、36 的设置导航各 7 项。失败、错误和跳过均为零。前端回归覆盖方案卡保存、切换候选数量、重新部署和万象更新的选项联动。[修正后运行](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50068574301)

逐张核对了首页、展开的输入方案卡，以及万象更新在明暗主题下分别全选组件和单选 DLM 的画面，共六张。首页首栏显示五个入口，底部操作栏已移除。导航单测另行核对了「数据管理」内的操作顺序和部署、同步的搜索跳转。[Rime AI 助手位置](/features/rime-enhancements#rime-ai-助手)
