# 键编辑器动作分组与界面语言固定（2026-11-30）

对应 `SandyYuR/Zhongzhou-Goose` 默认分支 `Zhongzhou-Goose` 的提交：`100abcab5`（键编辑器分组）与 `aa8880e14`（界面语言固定为简体中文，含就地固定资源配置、键盘测试前提更新与删除无调用辅助函数）。语言相关改动先后经历 `9f211edae`、`8fda9175c`、`4fed5d4ed`、`6de259c4d`、`51e4c892c`，已压缩为单个提交 `aa8880e14` 并以 `--force-with-lease` 强推；重写前后树对象同为 `a1fb6155a8289d38454891de10c6457c664b40f4`。

## 背景

`f43e40d` 把宏键的上划、下划做成带底色的卡片，点击和长按仍是平铺按钮，同一屏里三种事件有、一种没有底色，用户无法判断哪些行属于同一组。同期要求界面只保留简体中文，并去掉除简体中文以外的语言资源。

## 改动

- 四种触发方式统一走 `KeyEditorForm.addMacroGroup`：竖直容器（12/8/12/4 dp 内边距 + TitleSmall 标题，可选 16dp 图标与无障碍标题）放进 `EditorUi.card`，卡片背景改为主题容器色 `colorSurfaceContainer`。
- 派生 `addMacroTapGroup`、`addMacroLongPressGroup`、`addMacroSwipeGroup`；长按组可携带标签输入框。宏键顺序为点击→长按→上划→下划，LayoutSwitch/Symbol/字母组/StickyModifier 也使用同一分组。
- 方向标签编辑框改为 `TextInputLayout`（`text_keyboard_layout_directional_label_hint` 作为占位提示）。
- 删除 `values-de/es/ja/ko/ru` 与 `values-zh-rTW`，`app/build.gradle.kts` 加 `localeFilters += "zh-rCN"`；`Locales.pinSimplifiedChinese` 就地更新资源配置（不替换 base context），`FcitxApplication` 与 `SettingsUiActivity` 在 `attachBaseContext` 中调用它，运行中系统语言变化时重新钉回。

## 关键结论

- 最初用 `ColorUtils.setAlphaComponent(colorOnSurface, 0x14)` 叠在分节卡片上，得到的是去饱和灰调，脱离莫奈调色板；改为主题容器色后才与主题一致。
- 最初用 `createConfigurationContext` 替换 Application/Activity 的 base context，会换掉测试注入的 `StorageContext`，导致 Direct Boot 停止拦截（`unlockReceiver` 为空），并让设置页不再遵循测试限定符；全量 JVM 因此出现 10 项失败。改为就地 `resources.updateConfiguration` 后恢复。
- 界面固定简体后，「文本/数字/密码/PIN」比英文更短，1.6 倍字号在 320dp 下仍单行，`KeyboardTestPanelTest` 原来断言必须两行，属测试前提失效，改为按简体中文断言单行。

## 验证

- 全量 JVM（`:app:testFxDebugUnitTest`）3172 项，失败／错误／跳过均为 0。
- Debug x86_64 出包成功，`io.github.sandyyur.zhongzhougoose-0.1.3-903-g51e4c892c-fx-x86_64-debug.apk`，`tools/verify-direct-rime-apk.py` 与 `tools/audit-direct-rime-link.py` 通过，APK SHA-256 `efabd0b24a8bc8a1e406293dfbf4ac3ad0e7b269b9b050d9d10b3ee8f1f22a42`。
- 设备 AOSP API 35 `rime`：系统语言覆盖为 en-US 后应用仍显示简体中文；键编辑器四个分组均为同色卡片。

## 限制

- 未跑 Android Lint 全量以外的其它门禁；`UnusedResources` 告警为动态引用误报，未清理。
- 界面固定语言后不再跟随系统语言，属于产品决定，不接受的语言配置由 `localeFilters` 在打包期裁掉。