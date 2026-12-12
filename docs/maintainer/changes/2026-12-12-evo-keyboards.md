# 2026-12-12 万象 EVO 九键、数字盘与部署修正

> 后续复核中，文档分支已变基到 `docs` 提交 `cec5c691d71e406f00ff7cd139a51593339e5cb5`，合并导航、候选动效和引擎历史说明的冲突，并核对了两份版本锁。代码头仍为下文的 `06a2b039b`，对应 PR CI 已全部通过。

PR #95 在默认分支 `22f241b71b705d58620166214349691f5827aed2` 上重放原有改动。原 PR 提交为 `c7acba0a9643d8c752fe3b5c83433354d2836c05`，重放后的对应提交为 `39f20c7499b1fcde93312c7246a076eb21b27a89`。默认分支已包含笔画文件与词库测试夹具的换行修正。此次更新的代码为 `06a2b039b7efea71f469983bd719eb2d027741b0`。[代码 PR](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95) · [本轮提交映射](./commit-map-2026-12-12-evo-keyboards.json)

## 引擎及方案来源

| 万象 IME v0.1.20 正式构建 | 固定提交 |
| --- | --- |
| librime-evo | `1ca9aa0a02eb2add3a8ad5da2d7b7445bc1944d5` |
| EVO Lua（LuaJIT） | `a7d42f48b23ba86ae741e7bfec2bdbc834f95d48` |
| EVO Octagram | `35753590753a2ba686422ba7a3a37883f6a70bc2` |

EVO 更新了用户词库事务、组句权重、邻键纠错和小键盘识别。Android 依赖归档采用默认分支的 `android-sdk-20261211-1`。万象 IME 正式包的方案快照为 `48f7e10265acb00a93e6af5ccdbdf9c2d59fa4d0`。中州鹅的更新器从 EVO 方案分支取得九键规则、Lua 和词库。[正式构建](https://github.com/amzxyz/wanxiang-ime/actions/runs/48778516507/job/149960514125) · [核心差异](https://github.com/amzxyz/librime-evo/compare/bce79f0b...1ca9aa0a) · [方案差异](https://github.com/amzxyz/rime-wanxiang/compare/3809599f...e646dbba)

## 输入与部署

万象九键长按先显示该键的字母，然后显示数字预设或用户配置的弹出字符。左上分词键点击向当前方案发送普通 `1`，下滑直接输入 `1`。万象数字盘支持全局选择，EVO 套装内的「数字」条目可独立编辑。两处共用随包交付的数字布局。左侧运算符在组字时可用，单字符通过既有按键队列交给 Rime。已有套装按原版长度及 SHA-256 匹配升级。[布局与数字盘](/features/editor/layout-editor#内置布局) · [九键分词](/features/candidate-window#九键与-14-键拼音侧栏)

资源目录显式刷新失败后，普通重试重新扫描磁盘。普通部署发现配置内容改变且恢复时间早于或等于有源编译输出时，会清理有对应源文件的编译 YAML。源文件比上次记录及编译结果都新时由 Rime 进行增量部署，单纯修改时间戳会复用编译结果。[目录重试审阅](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95#discussion_r4896080379) · [部署时间戳审阅](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95#discussion_r4896080383)

资源管理的通用安装已接收 `resource_imports/manifest.json`。方案改名或移除构建资源后，词库管理顶部和工具栏资源库均可查看并解除失效挂载。部署事务会移除旧补丁列表中的对应引用并更新清单，保留导入文件及其他挂载，多项失效挂载支持逐个解除并在清完后恢复完整部署。部署失败时恢复补丁和清单。辅助码先核对现用数据，再还原原文件。[安装校验审阅](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95#discussion_r4896642409) · [失效挂载审阅](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95#discussion_r4896642413) · [资源管理契约](/maintainer/implementation/correctness-contracts#构建资源挂载)

## 验证

Gradle TestKit 检查已验证的发行 SDK 可离线复用，并拒绝摘要或构建输入有变化的目录。布局回归覆盖已保存套装的重载、共键字母和数字符号合并、显式长按动作及数字层顺序。[离线构建审阅](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95#discussion_r4855222360)

API 35 x86_64 的 13 项引擎测试和 77 项前端测试全部通过。设备验证包括小键盘数字进入命令识别、在组字时使用万象数字盘、按实际方案上屏运算符、小屏显示四项运算符、同一部署代次内修复清单后再次读取，以及方案移除构建资源后经工具栏和列表入口逐项解除两份失效词库挂载并恢复完整部署。九键手势用上游 Lua 与精简测试方案验证普通 `1`、符号轮换、组字分隔和下滑直输。密码框用例在设好输入类型与初始光标后等待本轮连接，再检查方案菜单关闭后仍可输入。[最终 CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48940780410)

对方案分支 `e646dbba1d3129edb9adef514dbc5986cb79a74e` 的主方案、九键方案、预编辑 Lua 和六份变更词库逐一核验 Git 对象。生产 `WanxiangPayload.extractEvo` 分别暂存方案和词库，九个文件的字节及分类均吻合。
