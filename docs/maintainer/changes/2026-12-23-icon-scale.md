# 2026-12-23 图标大小与一键重置

本页对照[代码 PR #139](https://github.com/SandyYuR/Zhongzhou-Goose/pull/139) 的提交 [`5d9da14f8`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/5d9da14f84a540df0aa77d9d9625c7cecf6a3a5f)。代码基线为 [`5c433d2ee`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/5c433d2ee03307de9ef579e53496e0d93e5127d5)，文档基线为 [`d996b4b86`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/d996b4b86188962ed61eb9255cd31d13aa0f3365)。改动文件见[提交映射](./commit-map-2026-12-23-icon-scale.json)。

## 使用方式

在「外观 → 图标主题」拖动滑块，图标大小可从 70% 调至 160%，每档相差 5 个百分点。拖动期间显示当前值，松手后保存。点「重置」回到 100%，保留所选主题。用户说明见[调整图标大小](/features/theme/icon-themes#调整图标大小)和[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN)。

## 实现范围

- [IconThemeListActivity](https://github.com/SandyYuR/Zhongzhou-Goose/blob/5d9da14f84a540df0aa77d9d9625c7cecf6a3a5f/app/src/main/java/org/fcitx/fcitx5/android/ui/main/settings/icon/IconThemeListActivity.kt) 将比例保存在本机的 `icon_scale_percent` 偏好里。[IconScale](https://github.com/SandyYuR/Zhongzhou-Goose/blob/5d9da14f84a540df0aa77d9d9625c7cecf6a3a5f/app/src/main/java/org/fcitx/fcitx5/android/data/theme/IconScale.kt) 将越界值限制到有效范围，取最近一档。导出图标主题时保留作者原有的尺寸设置。
- [IconScaling](https://github.com/SandyYuR/Zhongzhou-Goose/blob/5d9da14f84a540df0aa77d9d9625c7cecf6a3a5f/app/src/main/java/org/fcitx/fcitx5/android/input/IconScaling.kt) 在布局后缩放图形，按键、工具栏和文本编辑按钮保留原有触摸范围。[StatusAreaEntryUi](https://github.com/SandyYuR/Zhongzhou-Goose/blob/5d9da14f84a540df0aa77d9d9625c7cecf6a3a5f/app/src/main/java/org/fcitx/fcitx5/android/input/status/StatusAreaEntryUi.kt) 在每次绑定时根据图案尺寸限制放大幅度。
- [BaseKeyboard](https://github.com/SandyYuR/Zhongzhou-Goose/blob/5d9da14f84a540df0aa77d9d9625c7cecf6a3a5f/app/src/main/java/org/fcitx/fcitx5/android/input/keyboard/BaseKeyboard.kt) 在单字母和共键完成尺寸协商后，按最窄的可用空间统一限制放大幅度。文字标签和工具栏高度保持原样。

## 本地验证

- 使用 Java 17 构建 arm64-v8a 的 `:app:assembleFxDebug`。定向执行 `:app:testFxDebugUnitTest`，共 18 组、194 项，失败、错误和跳过均为 0。macOS 的临时目录路径包含符号链接，首次测试触发文件路径保护。将测试 JVM 的 `java.io.tmpdir` 指向真实目录后重新执行，保留原路径校验。
- [IconScaleTest](https://github.com/SandyYuR/Zhongzhou-Goose/blob/5d9da14f84a540df0aa77d9d9625c7cecf6a3a5f/app/src/test/java/org/fcitx/fcitx5/android/input/IconScaleTest.kt) 在 API 28、35 检查档位、异常值、重置、工具栏空间、编辑与状态区、宽图标和共键。相关回归还覆盖图标主题解析、缓存和双模皮肤导入。
- 在 Android 15 模拟器的专用测试输入框检查默认与「水彩」图标的 70%、100%、160% 和重置。默认图标重置后，键盘区域与初始 100% 画面逐像素一致。从「水彩」切回默认时仍保留 160%。覆盖安装后冷启动保留已保存的 70%。
- 首次选用「水彩」时工具栏已切换，部分键面仍显示普通字母。调整比例后显示水彩图标，重置后保留「水彩」并回到 100%。尚未确定首次切换现象的原因。

模拟器未部署中文方案，本轮只检查设置和显示。本地未执行全量 JVM 测试或实体机回归。

## 文档验证

本地构建生成 351 篇目录正文、46 条保留路由和 3,187 个下载附件。链接检查覆盖 404 页，历史完整性、目录、搜索与证据索引检查通过。源码入口分别对照本页所列代码提交和代码基线检查。
