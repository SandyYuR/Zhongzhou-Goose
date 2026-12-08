# 2026-12-08 虎鹅内联 PNG 图标兼容

本轮补齐虎鹅 JSON 内 data:image/png;base64,... 图标的解析，代码见 [PR #83](https://github.com/SandyYuR/Zhongzhou-Goose/pull/83)。基线为 130d14bc4631acc55663011d888833c73539f5f7，提交为 bde8e2554d2b4f46632af2185d06517f4194735e。本文记录待合入能力，不代表已发布；文档以 docs@c3f24f2aa 为基线。

## 行为

内联 PNG 接入功能键、组合字母、工具栏、符号面板、状态区和键盘预览；默认保留原色与透明度，tint=1 / tint=true 可让整枚图标跟随控件主题色。编辑器显示缩略图，直接确认保留原值，JSON／ZIP／二维码往返保持一致。

图片尺寸参与缓存；损坏 PNG 继续视为图形，不会把 Base64 载荷当成文本铺进界面。单枚载荷最多 2 MiB 字符，解码前校验 PNG 签名与 1,048,576 像素上限。用户格式说明见[图标主题](../../features/theme/icon-themes.md#内联-png)，整体入口见[用户手册](../../manual/DIRECT_RIME_USER_GUIDE_zh-CN.md)。

## 验证与边界

| 项目 | 结果 |
| --- | --- |
| JVM 专项 | 8 个测试类共 89 项通过，失败／错误／跳过均为 0。覆盖 PNG 原色透明、tint、损坏／超限数据、缓存替换、分类禁用、组合字母、编辑器和分享往返，并复测原有 SVG／符号面板／语言键回退。 |
| 构建 | Java 17、ARM64 的 FxDebug 和 FxDebugAndroidTest 成功。 |
| APK 门禁 | verify-direct-rime-apk.py 与 audit-direct-rime-link.py 通过。 |
| 模拟器 | 唯一 zhi_test 上 InlinePngIconDeviceTest 1/1 通过；真实 Android 解码与浅深色键面渲染通过，实际编辑器缩略图经截图核对。 |
| 收尾 | 卸载临时 Goose Debug／test 包，确认只保留 com.tigirl.android 0.4.8-slim（183002），默认输入法仍为 Tiger；保留本轮开始前已运行的模拟器。 |

首轮 5 个既有缓存用例受到 macOS /tmp 指向 /private/tmp 的路径别名影响，触发 Write path is redirected。显式设置 JAVA_TOOL_OPTIONS=-Djava.io.tmpdir=/private/tmp 后重跑上述 89 项全部通过；未修改业务路径校验以绕过失败。本次没有重跑全量 JVM 或完整前端回归，也没有实体手机验证。

验证 APK 从本提交对应的工作树构建，版本元数据仍为提交前基线 130d14bc4。APK SHA-256：39c64a4f20b2807ee4800f833e274ca2afaaf5cad8b67dd4a51ca1d2ff6fef44。源码与文档对应见[提交映射](./commit-map-2026-12-08-inline-png-icons.json)。
