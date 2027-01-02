# 2027-01-02 按应用输入、方案管理与网页互导

> **后续复核**　这批提交已进入代码默认分支。文中评估的辅助方式排序已在后续提交完成，复核见[辅助方式联动与 EVO 助手](./2027-01-02-evo-auxiliary-settings)。

本次核对使用本地代码分支 `feat/mobile-input-sync`。从 `c2b7f41a1584178cb4e979c0f5462e07d7ffe4ef` 到 `0dacf6078dec91a404b50015cbfd00a8c8bdb8d0` 共 11 个提交，涉及 136 个文件。代码树为 `877d3da2fa75819c605100cc9905999dd79dc7e3`，文档基线为 `4a97b0d472bdcbf9a96303f172aa5bd251debdc5`。每个提交的文件和说明页见[提交映射](./commit-map-2027-01-02-mobile-input-editor.json)。

## 输入与显示

- 按包名指定进入应用时的中英文、标点、字宽、预编辑和方案开关。最近包名与 EVO 编辑器上下文分别由用户开启。最近包名只存于进程内，敏感输入跳过。用户用语言键主动切换后，离开应用时尊重该次选择。实体 Delete 透传后即使光标未动，也会重新取样。[按应用设置](../../features/rime-enhancements.md#按应用设置输入方式) · [上下文契约](../implementation/correctness-contracts.md#按应用设置与编辑器上下文)
- 合成态切换时同步键面与滑动动作。单手键盘收窄整张卡片，留白侧只保留手柄的触摸区。常规边距按停靠容器全宽计算。[合成态按键](../../features/keyboard/compose-override.md) · [单手模式](../../features/keyboard/one-handed.md) · [上游单手键盘](https://github.com/amzxyz/wanxiang-ime/commit/d5d35dd18dda3b3d66d5046f565a6b4fbb29f7d5)
- 辅助栏的箭头与候选项共用底色。用户可以单独启用渐变配色、实体左 Alt 加主键区数字选词，并选择切换提示和时长。浮动候选窗支持滚轮翻页，完全不可见的编码首字符让位于光标定位。[候选窗](../../features/candidate-window.md)
- 主题库可检索并预览候选窗。候选配色可按六个颜色字段交换 YAML。注释字体缺失时，预览和键盘都先尝试候选字体，再用基础字体。[候选配色](../../features/theme/theme-editor.md#复制和粘贴候选配色) · [字体集](../../features/editor/fontset-editor.md) · [上游配色](https://github.com/amzxyz/wanxiang-ime/commit/8a04cf789c81a45049459301ccd53242344b8bc4)

## 方案与词典

- 向导根据引擎和已启用方案提供安装入口。向现有目录补充方案时，清单列出新增、同名跳过与排除项。仅剩编译配置的同名方案受保护。新增方案逐个调用 `deploy_schema` 核验，编译失败时回滚本批新增项。[方案导入](../../features/rime-enhancements.md#向当前目录补充方案)
- 运行时设置写入后重新读取当前方案，按新结果刷新关联项。词库管理按已部署方案展开资源。高级设置与资源挂载可以向仅含注释或 YAML 空值的 `patch` 添加配置，序列和字符串仍需用户处理。[运行时回读](https://github.com/amzxyz/wanxiang-ime/commit/5432bb0fcac591b1eab819e9883a08b2bd87e42f) · [按方案管理资源](https://github.com/amzxyz/wanxiang-ime/commit/e22c37a2ad962d7151612bb87d8993246da765b1) · [空补丁](https://github.com/amzxyz/wanxiang-ime/commit/5d23175e5e3142cf75cfff0e08c69abd66fb9e60)
- 万象更新先下载，输入结束后再核对安装目标。WebDAV 的本地导出和下载后合并都在拿到维护锁后复查目标和输入状态。恢复设置后补建缺失的周期任务。手动、定时结果按目标记录。[万象更新](../../features/rime-scheme-updates.md) · [WebDAV](../../features/webdav-sync.md)

## 网页编辑器互导核对

核对网页 `site@0e3f367ee9e8079d20c79500855700efb1a901ea`。手机通过 `iconThemeMetadata` 声明扩展字段，校验 `icons` 和 `_uploads`，为新图生成相对引用。撤销产生的失效路径会在写入前被拒绝。手机分享 ZIP 时，JSON 引用与实际文件条目使用同一路径。内联着色 PNG 及深色 SVG 分开保存。[上游图片引用修复](https://github.com/amzxyz/wanxiang-ime/commit/33379fdfd4f8d2e5546fc7a17cd3511ac21137a9) · [手机接口约束](../implementation/correctness-contracts.md#设置与主题)

用网页仓库的 DOM 测试环境模拟表单、配对响应和压缩包写入，核对到以下网页端差异。[互导操作说明](../../features/online-editor.md#和手机端互导)

| 操作 | 核对结果 | 建议网页处理方式 |
| --- | --- | --- |
| 打开已有图片槽后直接点保存 | 空文本框会同时清除基础图与深色覆盖 | 区分原图、替换和主动清空。撤销需能重新上传原图。[槽位保存](https://github.com/SandyYuR/ZzG-see-me/blob/0e3f367ee9e8079d20c79500855700efb1a901ea/js/app.js#L15152) |
| 保存图标主题后回读手机目录 | 自定义 ID 重新生成，预览可能回到手机当前主题，其他未保存项会被替换 | 按稳定身份更新目标项并保留本地绑定与草稿。[目录回读](https://github.com/SandyYuR/ZzG-see-me/blob/0e3f367ee9e8079d20c79500855700efb1a901ea/js/app.js#L14620) |
| 网页导出图标 ZIP | 首次使用时可能尚未加载压缩组件，带 `tint=1` 的 PNG 会遗漏，文件读取失败时包内可能只剩引用 | 导出前加载组件，保留内联 PNG 和着色参数，缺图时停止导出。[图标导出](https://github.com/SandyYuR/ZzG-see-me/blob/0e3f367ee9e8079d20c79500855700efb1a901ea/js/app.js#L14713) |
| 编辑省略 `composeOverride.type` 的退格键 | 预览能识别退格键，进入嵌套编辑却按字母键清理上下滑配置 | 在编辑草稿中继承外层键型。显式写入 `BackspaceKey` 的对照保留动作与标签。[编辑入口](https://github.com/SandyYuR/ZzG-see-me/blob/0e3f367ee9e8079d20c79500855700efb1a901ea/js/app.js#L10313) |
| 导出独立字体集 ZIP | 嵌套 `fonts` 与 `sizes` 被直接写进 `fontset.json`，手机独立导入可能忽略这些值 | 导出时转为根级角色与 `*_size` 字段。整套皮肤使用单独的解析器。[字体导出](https://github.com/SandyYuR/ZzG-see-me/blob/0e3f367ee9e8079d20c79500855700efb1a901ea/js/app.js#L3760) |

网页读写六个候选颜色字段时保留了透明度。注释字体回退、共键小写图标和单手卡片预览可继续对齐手机。应用规则、包名历史和光标上下文只由手机处理。[字体预览](https://github.com/SandyYuR/ZzG-see-me/blob/0e3f367ee9e8079d20c79500855700efb1a901ea/js/app.js#L6574) · [共键图标](https://github.com/SandyYuR/ZzG-see-me/blob/0e3f367ee9e8079d20c79500855700efb1a901ea/js/app.js#L5701)

## 辅助方式排序的后续评估

本地代码在保存后会按引擎回读结果更新可见设置组。`SchemeSettingsList.inSchemeDisplayOrder` 当前优先排列 `input_types`、`page_size`、`aux_types` 和 `fuzzy_types`，辅助方式可能排在它控制的辅助码之后。上游 `1e6ece00` 的 Android 改动将辅助方式移到辅助码前面，并把直接辅助范围和出简让全排在同一区域。该顺序是本次核对后的移植建议。[上游排序及测试](https://github.com/amzxyz/wanxiang-ime/commit/1e6ece0099fdd1eb01672ee01327fb4d96e2064a)

所查万象 EVO 主方案及 14、17、18 键方案均由 `aux_input` 控制子项。直接辅助显示辅助码、直接辅助范围和出简让全。间接辅助隐藏范围，关闭后隐藏三个子项。九键方案没有这组声明。应按活动引擎返回的设置组排序，旧方案可能只有独立的 `direct_aux_mode`。[主方案声明](https://github.com/amzxyz/rime-wanxiang/blob/f9c328f8d0bbabefdd62ef55773888c59487e111/wanxiang.schema.yaml#L118) · [九键方案](https://github.com/amzxyz/rime-wanxiang/blob/f9c328f8d0bbabefdd62ef55773888c59487e111/wanxiang_9key.schema.yaml)

新版方案使用 `derive` 派生辅助表、范围与英文棱镜，`visible_if` 允许多个父项值。引擎提交 `ecde9a7e` 增加了这两项能力。前端继续通过 `get_settings` 获取可见项，已隐藏的用户选择由引擎保留。本次主机契约使用的 EVO 头文件来自其父提交 `9de1a889`。新版方案联动需要另用匹配的引擎验证。[引擎变更](https://github.com/amzxyz/librime-evo/commit/ecde9a7e6c980b8464c08d5a25d2d19d990677d9) · [运行时示例](https://github.com/amzxyz/librime-evo/blob/a3c648249e71d29595b06c21307db2b45783b10f/docs/deployment.zh-CN.md#L195)

## 验证记录

- 应用全量 JVM 共 592 份报告，5,139 项通过，失败、错误、跳过均为零。定向混跑时曾有两个图标预览用例继承上一测试的普蓝绑定。补充测试清理后，同批 171 项通过。`BridgeThemePrefsTest` 通过本机配对 HTTP 请求核对了 PNG、JPEG、WebP、损坏批次、旧文件引用与 ZIP 字节。
- 使用锁定的普通 SDK 和 EVO `9de1a889d` 头文件分别执行原生主机契约，各 3 项通过。两种 Debug APK 均用锁定的普通 SDK 构建，原生库白名单、16 KiB 对齐和链接审计通过。两个打包清单均只含原有的四个查询意图，按应用设置页仅供应用内部打开。
- 网页的 356 项 Node 测试分别对照代码基线和本地提交，各通过 356 项。另将 8 份内置布局送入网页读取和传输流程，固定网页版本接受 7 份，`cc_grid_4` 在 `numpad` 处报格式错误。本机同期网页开发稿已能读取全部 8 份。
- AndroidTest 已编译。Lint 报告有 873 项警告，错误为零。核对警告的首个定位，均在本次新增和修改行之外。单手触摸、实体键盘、外置 EVO 实际输入、方案补充部署、WebDAV 换机恢复及浏览器与手机联调仍待设备验证。
- 部分 Robolectric 报告含 SQLite `CloseGuard` 资源释放提示，堆栈尚未定位到具体测试。文档的 8 项门禁单测、VitePress 构建、链接、历史、目录、搜索和证据检查通过。源码覆盖检查的现行问题为零，历史记录中保留一条 `tools/resolve_evo_sources.py` 路径提示。

| Debug 产物 | APK SHA-256 |
| --- | --- |
| arm64-v8a | `b86ef1e4a536c7a725e2ef6ada7af4c0ae7870461193e866944dd795a25c19d7` |
| x86_64 | `e654e8561fb287f0ae12d922f2246396c98e74f523a614900bfeac0ab2737c93` |
