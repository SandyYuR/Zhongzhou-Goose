# 2026-12-23 剪贴板字串提取、反向拖选与地址栏网址建议

本页对照[代码 PR #142](https://github.com/SandyYuR/Zhongzhou-Goose/pull/142)。代码基线为 [`9ad5b2ccf`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/9ad5b2ccf909b2cda1faf28312c27846a403aa54)，文档基线为 [`203f16133`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/203f16133021b8b8f0b8fcc376fd75dcd769bb5e)。改动文件见[提交映射](./commit-map-2026-12-23-clipboard-keywords-url-suggestion.json)。

本轮移植上游 fcitx5-android 的剪贴板相关改动，拆成四个提交，按功能分列于下。用户说明见[剪贴板与远端同步](/features/clipboard-sync)。

## 使用方式

- **字串提取**：在剪贴板窗口打开文本条目的操作菜单，条目里确实含可提取内容时出现「提取」（英文界面为 Extract）。面板按网址、电邮、IP 地址、手机号、数字分组；点某一项直接上屏，另一按钮把全部结果复制到系统剪贴板。是否另存为「关键词」历史条目由设置里的四个开关控制，默认关闭。
- **分词面板反向拖选**：进入分词后按住并拖动选择，拖回起点时途经的词元恢复成拖动前的选中状态。发送按钮文案改为「提交」（英文 Submit）。
- **地址栏网址建议**：复制含网址的文字后 15 秒内聚焦浏览器地址栏，工具栏的剪贴板建议直接给出该网址，点一下填入完整网址。
- **前台服务类型**：剪贴板同步的前台服务由 `dataSync` 改为 `remoteMessaging`，避开 Android 15 起 `dataSync` 每天约 6 小时的配额。此改动对用户不可见。

## 实现范围

- [ClipboardKeywords](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/ClipboardKeywords.kt) 用一组正则识别网址、电邮、IP、手机号与数字，按识别顺序占用区间避免重叠片段，并提供 15 秒窗口内的「最近网址」取值。[ClipboardManager](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/ClipboardManager.kt) 按偏好把结果另存为 `source='keyword'` 条目，[ClipboardDao](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/db/ClipboardDao.kt) 与 [ClipboardCategory](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/ClipboardCategory.kt) 增加「关键词」分类。被取代的 `ClipboardTextExtractor` 与其测试一并删除。
- [ClipboardExtractPopup](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/input/clipboard/ClipboardExtractPopup.kt) 负责提取浮动面板的分组、遮罩与上下择位；[ClipboardAdapter](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/input/clipboard/ClipboardAdapter.kt) 只在条目确有可提取内容时加入菜单项。设置里的 IP 与数字开关登记在 [AppPrefs](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/data/prefs/AppPrefs.kt) 与[设置搜索索引](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/ui/main/settings/search/SettingsSearchIndex.kt)。
- [TokenizedClipboardAdapter](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/input/clipboard/TokenizedClipboardAdapter.kt) 的 `applyDragSelection` 在拖动开始时记录每个词元的原始选中态，离开区间的词元据此恢复；刷新只覆盖真正变化的索引区间。
- [ClipboardUrlSuggestion](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/ClipboardUrlSuggestion.kt) 把地址栏判定、15 秒窗口与 42 字符预览做成纯函数，浏览器包名以回调注入；[KawaiiBarComponent](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/input/bar/KawaiiBarComponent.kt) 在输入连接变化与剪贴板更新时刷新建议，切换输入框即清除。
- [MainService](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed05e3fc7bcced8d9521f01e9a6db611af58759e/app/src/main/java/org/fcitx/fcitx5/android/clipboardsync/MainService.kt) 与清单改用 `remoteMessaging` 前台服务类型，补齐对应权限；WorkManager 的下载类前台任务仍用 `dataSync`。

## 本地验证

- Java 17、Gradle wrapper 9.9.3，`--offline -PbuildABI=x86_64` 编译通过。全量 `:app:testFxDebugUnitTest` 使用共享 Robolectric 缓存的根目录 init 脚本执行。
- 新增 `ClipboardKeywordsTest`、`ClipboardUrlSuggestionTest`、`TokenizedClipboardAdapterTest`；相关 `data.clipboard`、`input.bar`、`input.clipboard` 三个包合计 189 项通过。全量与 APK 结果见下节实测。
- Debug APK 分别以 x86_64 与 arm64-v8a 构建成功。清单核对：`MainService` 的 `foregroundServiceType` 为 `0x00000200`（`remoteMessaging`），`FOREGROUND_SERVICE_REMOTE_MESSAGING` 权限存在，WorkManager 的 `SystemForegroundService` 仍为 `0x00000001`（`dataSync`）。

## 设备验证

在 AOSP API 35 x86_64 模拟机（唯一本机 AVD，1080×2280，density 440）安装同签名 Debug 包，保留原有数据后实测：

- 复制一段同时含网址、电邮、IPv4 与手机号的文字，数据库新增原文条目与四条 `source='keyword'` 条目，四类切分正确；剪贴板面板「关键词」分类只列提取结果。
- 文本条目菜单出现「提取」，面板按四组显示；点电邮值立即上屏，未改动原条目。
- 分词面板用 `motionevent` 按住向右拖动，途经词元均进入深色选中；拖回起点后，未预选的词元恢复未选中（区域 RGB 均值约 237,237,238），预选过的词元恢复浅蓝选中（约 81,117,181）。
- 该模拟机没有第三方浏览器，用系统内置 WebView Browser 代替：复制后聚焦地址栏，工具栏剪贴板建议显示网址前 42 字符，点一下填入完整网址；复制后 17 秒再聚焦不再出现。
- 全程 logcat 无崩溃；演示后已恢复原默认输入法并保留用户原有剪贴板与设置。

边界：设备验证只在上述 AOSP 模拟机进行，未做实体机与国产 ROM 回归；`dataSync` 每日配额耗尽的场景未主动复现，仅按系统文档与清单核对；跨设备剪贴板推送需两台设备配对，本轮未验证。本地未执行依赖网络的 CI 任务。

## 文档验证

本轮更新[剪贴板与远端同步](/features/clipboard-sync)页，新增「文本条目字串提取」与「浏览器地址栏网址建议」两节，并把分词发送按钮的文案改为「提交」、前台服务说明改为 `remoteMessaging`。DOCS_GATE