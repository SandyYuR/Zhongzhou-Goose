# 2026-12-30 万象下载、WebDAV 与表情动作

> **后续复核 · 2026-12-30**
>
> 代码基于 [#156](https://github.com/SandyYuR/Zhongzhou-Goose/pull/156) 重放，文档基于 [#155](https://github.com/SandyYuR/Zhongzhou-Goose/pull/155) 合入后的 `823d3902d18a3bb8dd110e6a8ce2bd0aea6b784b`。四项改动的实际范围为 `5f05af6137961579dbb31da0e10a6cd2d3473a34..6c94bec8d6fe67c3ca0b3cc8e33fa8665bbf914f`。布局助手清单按合并后的文件重新生成，最终代码树 `6f580e9906339ecbea17973bdc2017ef33fbd19f` 与下文通过 279 项定向测试的预演树一致。提交映射中的 `before_rebase` 对应下文的原始提交。
>
> 本次推送的四项提交依次为 `4cfa3d28c`、`8d5c411d7`、`47f27e1d3`、`6c94bec8d`。

本次从 `33b409638b0a0b02f4d99f0ee10216a47615192f` 到 `1905d472095b62f8ef80c1e886263f2f51ad12e7`，代码树为 `dde5efcc319a4d621242294c6f7f7b446d103c2f`。手册基于 `4f127a584c6476cf8fe038fd4111a6366507875d`。完整路径见[提交映射](./commit-map-2026-12-30-wanxiang-tools.json)。

## 四项改动

| 提交 | 行为与入口 |
| --- | --- |
| `38d9a62c4` | [WebDAV 下载](../../features/webdav-sync)先核对词典名称、类型和 EVO 记录数，兼容旧快照的注释终止标记。校验失败保留本地副本。 |
| `ecf48c90f` | WebDAV 端口留空时按协议提示 80 或 443。粘贴完整网址后保留服务路径。 |
| `c6dbcbc61` | [万象下载页](../../features/rime-scheme-updates)用二进制单位显示进度、总量和速度，最多保留一位小数。 |
| `1905d4720` | [工具栏](../../features/kawaii-bar)可添加表情按钮，支持宏动作 `emoji` 和图标槽 `toolbar.emoji`。面板沿用已有的高度和返回路径。 |

## 与作者提交的交叉核对

布局模板、主题资源和手动布局快照由[文档 PR #155](https://github.com/SandyYuR/Zhongzhou-Goose/pull/155)记录。本轮的 WebDAV 校验只处理用户词典快照。布局助手补充表情动作、直连传输校验和网页引用。引擎助手在写入时检查运行家族，配合[代码 PR #156](https://github.com/SandyYuR/Zhongzhou-Goose/pull/156)对具体引擎身份的核验。

- 本地代码 `1905d4720` 的 253 项定向 JVM 测试通过。x86_64 Debug 的 APK 白名单及原生链接审计通过。
- 在隔离目录向 `984741d114d0411645eb61596679e7395d26787a` 重放本地十二项提交。布局清单由合并后的文件重新生成，结果树为 `6f580e9906339ecbea17973bdc2017ef33fbd19f`。279 项定向 JVM 测试通过。两次测试的失败、错误、跳过均为零，助手资产校验、Debug 构建及 AndroidTest 编译均通过。设备交互待实测。
- [网页编辑器 PR #2](https://github.com/SandyYuR/ZzG-see-me/pull/2) 的 `447f939fdec51937338045c8e59840544e18523c` 已包含小写字母图标槽。手机端新加的表情动作与图标槽尚未出现在网页动作列表中。Windows 默认检出通过 355/356 项，预置校验受中文 ZIP 路径和换行影响。隔离复测用 Python 的 zipfile 读取同一压缩包，并按 Git 原始字节检出 12 份 JSON 后，原有 356 项断言全部通过。
