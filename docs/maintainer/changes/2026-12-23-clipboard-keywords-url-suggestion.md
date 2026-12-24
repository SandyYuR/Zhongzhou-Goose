# 2026-12-23 剪贴板字串提取、反向拖选与地址栏网址建议

本页对照[代码 PR #142](https://github.com/SandyYuR/Zhongzhou-Goose/pull/142)。代码基线为 [`9ad5b2ccf`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/9ad5b2ccf909b2cda1faf28312c27846a403aa54)，现行代码头为 [`ed1d9a7ce540c5de07d04d73f0c8151442f1225b`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/ed1d9a7ce540c5de07d04d73f0c8151442f1225b)，文档基线为 [`203f16133`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/203f16133021b8b8f0b8fcc376fd75dcd769bb5e)。改动文件见[提交映射](./commit-map-2026-12-23-clipboard-keywords-url-suggestion.json)。

> 后续修复（2026-12-24）
>
> 代码提交 [`ed1d9a7ce540c5de07d04d73f0c8151442f1225b`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/ed1d9a7ce540c5de07d04d73f0c8151442f1225b) 修正了提取结果的原文顺序、中文网址边界、Unicode 主机名、关键词搜索收藏边界、关键词配额和完整网址重复入库。地址栏建议增加设置开关、条目代次和过期校验，普通剪贴板提示不再回读变化后的全局条目。提取扫描移到后台线程，并校验列表条目重新绑定状态。
>
> 本次复核使用 x86_64 Debug APK。相关剪贴板与菜单测试失败、错误、跳过均为 0，APK 白名单与 native 链接审计通过。完整 JVM 套件的一次运行有两个状态相关失败，受影响的菜单测试已在修复后重跑通过，另一个设置测试单独运行通过，完整套件没有重新宣称全绿。

本轮移植上游 fcitx5-android 的剪贴板相关改动，拆成四个提交，按功能分列于下。用户说明见[剪贴板与远端同步](/features/clipboard-sync)。

## 使用方式

- **字串提取**：在剪贴板窗口打开文本条目的操作菜单，含有数字、网址、电邮或地址分隔符等候选特征的文本条目提供「提取」（英文界面为 Extract）。扫描在后台执行，条目换绑后不会打开旧结果。面板按网址、电邮、IP 地址、手机号、数字分组；点某一项直接上屏，另一按钮把全部结果复制到系统剪贴板。是否另存为「关键词」历史条目由设置里的四个开关控制，默认关闭。
- **分词面板反向拖选**：进入分词后按住并拖动选择，拖回起点时途经的词元恢复成拖动前的选中状态。发送按钮文案改为「提交」（英文 Submit）。
- **地址栏网址建议**：复制含网址的文字后 15 秒内聚焦浏览器地址栏，工具栏的剪贴板建议直接给出该网址，点一下填入完整网址。
- **前台服务类型**：剪贴板同步的前台服务由 `dataSync` 改为 `remoteMessaging`，避开 Android 15 起 `dataSync` 每天约 6 小时的配额。此改动对用户不可见。

## 实现范围

- [ClipboardKeywords](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/ClipboardKeywords.kt) 用一组正则识别网址、电邮、IP、手机号与数字，按原文位置排序并用有序区间避免重叠片段，恢复中文边界和 Unicode 主机名，并提供 15 秒窗口内的「最近网址」取值。[ClipboardManager](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/ClipboardManager.kt) 按偏好把结果另存为 `source='keyword'` 条目并过滤完整网址重复项，[ClipboardDao](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/db/ClipboardDao.kt) 与 [ClipboardCategory](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/ClipboardCategory.kt) 增加「关键词」分类。被取代的 `ClipboardTextExtractor` 与其测试一并删除。
- [ClipboardExtractPopup](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/input/clipboard/ClipboardExtractPopup.kt) 负责提取浮动面板的分组、遮罩与上下择位；[ClipboardAdapter](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/input/clipboard/ClipboardAdapter.kt) 在菜单点击后后台提取，并校验条目仍绑定在原位置。设置里的 IP 与数字开关登记在 [AppPrefs](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/data/prefs/AppPrefs.kt) 与[设置搜索索引](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/ui/main/settings/search/SettingsSearchIndex.kt)。
- [TokenizedClipboardAdapter](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/input/clipboard/TokenizedClipboardAdapter.kt) 的 `applyDragSelection` 在拖动开始时记录每个词元的原始选中态，离开区间的词元据此恢复；刷新只覆盖真正变化的索引区间。
- [ClipboardUrlSuggestion](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/data/clipboard/ClipboardUrlSuggestion.kt) 把地址栏判定、15 秒窗口与 42 字符预览做成纯函数，浏览器包名以回调注入；[KawaiiBarComponent](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/input/bar/KawaiiBarComponent.kt) 在输入连接变化与剪贴板更新时刷新建议，尊重剪贴板提示开关，并在点击前校验条目代次和有效期。
- [MainService](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ed1d9a7ce540c5de07d04d73f0c8151442f1225b/app/src/main/java/org/fcitx/fcitx5/android/clipboardsync/MainService.kt) 与清单改用 `remoteMessaging` 前台服务类型，补齐对应权限；WorkManager 的下载类前台任务仍用 `dataSync`。

## 本地验证

- Java 17、Gradle wrapper 9.9.3，`--offline -PbuildABI=x86_64` 编译通过。相关剪贴板与菜单定向测试合计 11 项，失败、错误、跳过均为 0；另行运行的设置测试通过。
- x86_64 Debug APK 构建成功，`verify-direct-rime-apk.py` 与 `audit-direct-rime-link.py` 通过。最终 APK SHA-256 为 `e0b88c0761e69b623767a6505bf0d37df80cae659e5c0f50abdc1e0c3f4f8c4f`。
- 清单核对：`MainService` 的 `foregroundServiceType` 为 `0x00000200`（`remoteMessaging`），`FOREGROUND_SERVICE_REMOTE_MESSAGING` 权限存在，WorkManager 的 `SystemForegroundService` 仍为 `0x00000001`（`dataSync`）。

## 设备验证

在 AOSP API 35 x86_64 模拟机（唯一本机 AVD，1080×2280，density 440）安装同签名 Debug 包，保留原有数据后实测：

- 复制一段同时含网址、电邮、IPv4 与手机号的文字，数据库新增原文条目与四条 `source='keyword'` 条目，四类切分正确；剪贴板面板「关键词」分类只列提取结果。
- 文本条目菜单出现「提取」，面板按四组显示；点电邮值立即上屏，未改动原条目。
- 分词面板用 `motionevent` 按住向右拖动，途经词元均进入深色选中；拖回起点后，未预选的词元恢复未选中（区域 RGB 均值约 237,237,238），预选过的词元恢复浅蓝选中（约 81,117,181）。
- 该模拟机没有第三方浏览器，用系统内置 WebView Browser 代替：复制后聚焦地址栏，工具栏剪贴板建议显示网址前 42 字符，点一下填入完整网址；复制后 17 秒再聚焦不再出现。
- 全程 logcat 无崩溃；演示后已恢复原默认输入法并保留用户原有剪贴板与设置。

边界：设备验证只在上述 AOSP 模拟机进行，未做实体机与国产 ROM 回归；`dataSync` 每日配额耗尽的场景未主动复现，仅按系统文档与清单核对；跨设备剪贴板推送需两台设备配对，本轮未验证。本地未执行依赖网络的 CI 任务。

## 文档验证

本轮更新[剪贴板与远端同步](/features/clipboard-sync)页，补充后台提取、条目代次校验、原文顺序、网址边界和关键词历史边界，并同步前台服务说明为 `remoteMessaging`。文档门禁在推送前执行。
