# Today 内置工具与插件面板下拉框

## 本轮范围

本轮于 2026-12-12（Asia/Shanghai）核对 Today 工具、默认及水彩图标，并排查 Android 17 手机上点击插件面板标题栏和底栏留白后意外展开下拉列表的问题。

代码基线为 `22f241b71b705d58620166214349691f5827aed2`，文档基线为 `cec5c691d71e406f00ff7cd139a51593339e5cb5`。本轮两个分类提交已推送到默认分支 `Zhongzhou-Goose`，完整路径与文档映射保存在配套数据中。[提交映射](./commit-map-2026-12-12-today-and-panel-select.json)

| 分类 | 提交 |
| --- | --- |
| Today 插件、默认图标及水彩图标 | [3e489d7db](https://github.com/SandyYuR/Zhongzhou-Goose/commit/3e489d7db38fc3e42d906fcf873a27b775137e86) |
| JS 面板选择框焦点与误展开修复 | [6ce62f706](https://github.com/SandyYuR/Zhongzhou-Goose/commit/6ce62f7065bd374510a5dbe5c8dabd608aacaa73) |

## 工具与图标

- 用户提供的 Today `1.0.7` 脚本逐字节内置为 `bundled/js-apps/today-foxy.js`，注册身份为 `js:today-foxy` / `today`，只声明 `network.request` 和 `api.ankio.net`。脚本 SHA-256 为 `8e877fd8b918760b525f68416311d071df52ca0e0722be886fadebc574a000cf`。
- Today 沿用现有稳定 App 按钮绑定、插件设置、主机授权和会话切换入口，工具图标槽位为 `toolbar.js_app.today`。用户操作见 [JS 工具](../../features/voice-input-js#js-工具、翻译与字词查询)。
- 默认工具图标由用户确认的黑色 SVG 转为 Android 矢量资源，保留原日历轮廓、字形与变换。水彩图标主题和 `watercolor.tgskin` 使用用户原红色 SVG，SHA-256 为 `df34398c99d1fe10d7e37fe488f99a4babeaabd177a64e395e6b492fac0edc0a`。槽位说明见[图标主题](../../features/theme/icon-themes#常用图标槽位)。
- 水彩升级登记上一版资源的实际长度与 SHA-256，回归夹具来自旧 Git 对象。JSON 与主题包内的图标定义一致，用户修改资源继续由既有摘要校验保护。

## 下拉框处理

连接的 OnePlus PJD110 手机运行 Android 17，所装应用版本为 `0.1.3-1006-g5960d40c1`。在原版本的 AI 助手中，先关闭服务商列表、激活文本框，再点击标题栏留白或固定操作区留白，均会弹出服务商列表。中间内容区的留白未触发同一现象。原始窗口信息确认该面板使用 `TYPE_APPLICATION_MEDIA` 子窗口。

修订后的选择框设为不可获取编辑焦点，尾部箭头使用独立点击处理。整个选择框保持点击入口，箭头可展开或收起列表，禁用状态拒绝展开。正文编辑器继续持有自己的焦点和选区，标题及底部操作区的空白点击由面板处理。实现约定见[设计契约](../implementation/design-system#ai-面板结构)与 [JS 宿主协议](../implementation/js-voice-plugins#js-app-与-ai-助手)。

## 验证记录

| 范围 | 本轮结果 |
| --- | --- |
| JVM 与真实 bundled 脚本契约 | 11 份 JUnit 报告、131 项测试，失败、错误、跳过均为 0 |
| 选择框与面板 | 覆盖整框点击、独立箭头、禁用、API 23／35 面板边界，以及打开并收起列表后的标题栏与底栏点击。断言编辑器焦点、选区和本地连接 |
| Today 脚本 | QuickJS 执行真实脚本，覆盖元数据、设置、两个页签、同日缓存恢复、过期、跨日、禁用缓存、损坏缓存和请求失败后重试。网络使用受控响应 |
| 图标与资源升级 | 默认图标及红色 SVG 渲染、槽位目录、App 绑定、水彩旧资源升级、用户修改保护和主题包导入回归通过 |
| ARM64 Debug | 构建通过，APK 原生库白名单与本次静态链接输入审计通过 |
| 原版本真机问题 | ADB 在连接手机上复现标题和底栏的误展开，完成后恢复关闭列表、文本框激活的状态 |
| 修复后的真机验证 | 已安装独立包名的 ARM64 Debug 版，用户在同一台 Android 17 手机上确认下拉框问题修复 |
| 真实 Today 在线接口 | 待验证 |

本轮手机测试 APK 为 `Zhongzhou-Goose-today-plugin-arm64-v8a-debug.apk`，26,743,359 字节，SHA-256 为 `336d560ccbf4e634717c8df9a8e3e56b4ec3c2743261ed8ee1ebf8231c162945`，包名为 `io.github.sandyyur.zhongzhougoose.debug`。构建输入为代码基线加本轮两项补丁，提交后逐文件核对 Git 换行归一化后的对象一致。APK 版本信息仍记录构建时基线。

本机 APK、JUnit、构建与审计日志保存在工作区 `.verify/today-bundled-20261212/`。手机截图和原始窗口信息仅保存在本机验证目录。远端运行绑定本轮代码 HEAD，可查看每项任务的最终结果。[Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48988883273)
