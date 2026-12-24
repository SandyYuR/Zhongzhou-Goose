# 2026-12-24 Direct Boot 锁屏键盘默认回退

本轮将 PR [#22](https://github.com/SandyYuR/Zhongzhou-Goose/pull/22) 与 [#128](https://github.com/SandyYuR/Zhongzhou-Goose/pull/128) 中的 Direct Boot 自定义布局、弹出预设设备保护快照读取回退到应用内置定义。代码提交为 [`eede72024`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/eede72024cdfe20ca4d31a3f1754d0397dbb7852)，基线为 [`c3fb5cc98`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/c3fb5cc9879c4dafc56eec2cd7b7ac06dfe060a3)，文档基线为 `docs@31ce17fd5`。逐文件映射见[提交映射](./commit-map-2026-12-24-direct-boot-keyboard-rollback.json)。

## 首次解锁前的行为

- 锁屏阶段不读取外部布局、弹出预设、工具栏、字体、图标或符号表配置。旧版本留下的 `direct_boot_keyboard` 文件也不会成为读取入口。
- 文字密码使用应用内置 QWERTY，数字密码使用内置数字盘。按键直接发送到编辑器，不要求已加载中文方案，且继续关闭学习和输入统计。
- 内置字母键仍携带长按弹出定义。没有可用的 `PopupPreset.json` 时，弹出组件从源码或 APK bundled asset 加载内置预设。
- 首次解锁后的正常进程重新加载用户配置。JS 应用、外部文件图标和其他 Direct Boot 存储隔离仍按原边界拦截。

## 本轮变更

移除 `DirectBootLayoutStore`、`DirectBootLayoutSync` 及其测试，恢复 `ConfigProvider`、`UserConfigFiles` 和应用生命周期中的普通配置路径。Direct Boot 下保留 JS 配置、外部文件图标和直接输入的安全边界，避免整提交回退重新开放受保护存储访问。

## 验证范围

- `DirectBootStartupTest` 与 `InputBindingStartupTest` 共 29 项，失败、错误和跳过均为 0。输入回归覆盖 `a`、`7`、`#` 的按下和抬起顺序。
- ARM64 Debug APK 构建通过，并通过 `verify-direct-rime-apk.py` 与 `audit-direct-rime-link.py`。
- 文档构建、链接、历史完整性、目录、搜索、覆盖表源码入口和 `git diff --check` 通过。

本轮没有进行真实设备冷重启后的锁屏操作。定向 JVM 测试、生产调用链审阅和 Debug 构建支持内置密码键盘的弹出与输入，OEM 实机窗口时序仍需设备验收。
