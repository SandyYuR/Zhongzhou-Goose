# JS 面板多行按钮与 2048 显示

本轮于 2026-12-13（Asia/Shanghai）对照用户提供的 2048 `1.0.3` 脚本和 Foxy 反编译源码，排查空格子出现省略号、数字偏下及格子高度不足的问题。代码基线为 `6ce62f7065bd374510a5dbe5c8dabd608aacaa73`，文档基线为 `aee80afc7777a287ef9ae6a8223b3b800240054e`。修复提交 `76a84f9a2c7edd60b1c63f79e6bacc04b2b5cd42` 已推送到默认代码分支，设备验收待完成。[代码提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/76a84f9a2c7edd60b1c63f79e6bacc04b2b5cd42) · [Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/49032996897) · [来源与验证摘要](./commit-map-2026-12-13-js-button-labels.json)

## 标签截断原因

脚本为每个棋盘按钮构造三行标签，首尾为不换行空格，中间为数字或空白。该结构用原生文字内容撑高按钮，并让数字处于中央。中州鹅的共用按钮原先固定 `maxLines = 2` 与末尾省略号，两行限制同时存在于设置按钮主题中，因此空白标签也会被截断并产生省略号。

Foxy 的 `defpackage/hl1.java` 中 `c(JSONObject)` 创建 Material 按钮，设为 13 sp，并按内容测量高度。该路径保留完整多行标签。中州鹅本轮显式覆盖主题的行数限制，完整测量标签并居中绘制，继续使用现有 14 sp 文字和 48 dp 最小触摸高度。协议及行为见 [JS 宿主接口](../implementation/js-voice-plugins#js-app-与-ai-助手)和[设计契约](../implementation/design-system#ai-面板结构)。

脚本把标题放在首行的加权列容器中。宿主原先只处理根列直接包含的同名标题，本轮沿首部容器识别这一结构，仅移除重复标题文字。首行按钮、容器权重和正文状态保留。

## 验证范围

原版脚本作为测试资源，通过生产 QuickJS prelude 生成布局，再交给 `JsAppDialog` 渲染。API 28 与 35 检查三行完整、空格子无省略号、水平及垂直居中、一至六位数值、按钮状态与事件，以及棋盘重绘。另检查窄幅、1.5 倍系统字体和 RTL 的长标签换行。同名嵌套标题回归检查原按钮事件和不同标题、正文状态。

本轮实际执行 11 份 JVM 报告、98 项测试，失败、错误和跳过均为 0。包含真实 bundled 的 AI 助手、翻译、汉典、百度百科与 Today 脚本契约。ARM64 与 x86_64 Debug 构建、各自 APK 的原生库白名单和链接审计通过，摘要保存在配套数据中。两个本地 APK 的源码输入为代码基线加本轮补丁，提交前已核对文件摘要，版本信息仍来自基线。

组件截图由 Robolectric 原生图形渲染生成，结果与本地日志保存在工作区 `.verify/js-button-labels-20261213/`。真实设备的窗口边界、触摸和视觉验收待完成。
