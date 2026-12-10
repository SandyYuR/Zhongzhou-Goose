# 2026-12-11 键盘样式测试隔离与 CI 复验

> **后续更正** 本页的 `04ba6d6c5` 已与特效修复合并整理为七笔提交，当前系列及验证见[键盘特效绘制与设置联动](./2026-12-11-keyboard-effects)。

默认分支的键盘样式提交由 `c007a2d115184bd38a1f670e328dcef921a82461` 重写为 `04ba6d6c566863389532d698338d5d07dc647710`。共同父提交为 `bfcdc416c4bfc6ed023a4ef04bb481a60ee6d8a8`，文档基线为 `88fb7d919bf30e28b62289b0bddf0619af271b91`。旧提交对象保存在本机验证检出的 `refs/verify/keyboard-style-before-ci-fix`。[旧提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/c007a2d115184bd38a1f670e328dcef921a82461) · [现行提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/04ba6d6c566863389532d698338d5d07dc647710)

原 Commit CI 的四 ABI 签名构建通过。应用 JVM 执行 3753 项，其中 `ThemeSettingsFragmentTest.allKeyboardStylePreferencesAreGrouped` 在第 92 行失败。用例将「固定皮肤亮暗」预期为隐藏，但全量套件中已有用例把「跟随系统夜间模式」设为关闭。[原 JVM 日志](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48564646323/job/149215963433#step:6:2932)

修订涉及 `ThemeSettingsFragmentTest.kt`。用例显式设置跟随系统与固定亮暗两种状态，分别核对八组设置的完整性和皮肤选项可见性。取色用例显式设置自定义颜色开关的初始值，测试结束后恢复所用偏好。

## 复验

- 修订后本机 29 项定向 JVM 测试通过，零失败、零错误、零跳过。
- Windows 全量运行 3753 项。原来失败的分组用例通过。`ThemeBundleArchiveTest.pairFailureOnSecondVariantRemovesCopiedDefinitionAndAssets` 在旧、新提交均出现路径规范化的 `IOException`，修订后的全量结果有这一项失败。
- 远端全量 JVM 与四 ABI 签名构建的结果对应 `04ba6d6c566863389532d698338d5d07dc647710`。[修订后的 Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48590742319)

[逐提交映射](./commit-map-2026-12-11.json) · [原功能与验证记录](./2026-12-10-keyboard-style-follow-up)
