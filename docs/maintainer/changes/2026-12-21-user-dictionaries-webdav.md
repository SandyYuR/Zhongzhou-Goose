# 用户词管理与 WebDAV 同步 · 2026-12-21

本轮在 PR #95 加入用户词管理和更严格的 WebDAV 用户词库同步。代码以默认分支 `3f613198af3d6a969596c76b581c3485dcdb8c1f` 为基线，最终提交为 `3111c17e625b366b1f7a1a4ade7e56c9ce6cebfe`；文档基线为 `a1ae8ea3efcfce7a5d4d8d68a1669ab1fb51f7cf`。

## 用户词管理

- 设置首页“中州韵引擎”分组新增“用户词管理”直入口，旧“中州韵引擎设置”页仍保留同一入口。页面从当前 Rime 工作目录列出用户词典，显示引擎返回的同步 ID 与实际同步目录。
- 单个词典可备份、恢复、导入 TSV 或导出 TSV。恢复和导入交给 Rime 合并词条，不会清空整库。新旧 `.userdb.tsv`、`.userdb.txt` 快照都按同一组名称检查。
- 修改同步 ID 前检查空值、控制字符、路径分隔符和大小写冲突。完整快照的所有者标记与本机设备目录先迁移到暂存位置，再由 Rime 更新 installation ID；失败时恢复文件与目录。旧设备目录和远端旧目录保留。
- 备份、恢复、导入、导出和同步 ID 修改共用维护锁与控制面租约。页面只接受当前工作目录、同步目录和同步 ID 仍匹配的请求。

## WebDAV 同步

- 同步范围从整个 Rime sync 根目录收紧为“设备 ID 目录内的已完成用户词典快照”。临时文件、普通配置文件和更深层目录不进入清单。
- 下载快照后保存待合并标记并再次调用 Rime；合并成功后才清除。输入正在组字时，自动和手动任务都延期重试，延期不推进原有定时计划。
- 手动同步、自动同步和用户词典操作共用互斥锁。连接与控制面租约覆盖 Rime 同步、网络传输和下载后的合并。
- 连接表单拆分为协议、服务器、端口和远端目录，并预览最终地址。编辑地址或凭据不会重建已有定时任务；旧的完整服务器链接仍可读取。粘贴带完整路径的链接时，新路径可以替换旧配置中保存的服务器基路径。
- WebDAV 入口从“数据备份与恢复”移到“用户词管理”，设置搜索使用“中州韵引擎设置 → 用户词管理”面包屑。完整应用备份仍留在原页。

## 提交

| 提交 | 内容 |
| --- | --- |
| [5003fc5b0](https://github.com/SandyYuR/Zhongzhou-Goose/commit/5003fc5b09351e8083115c9ca8d060f112012b1c) | 用户词典页面、Rime 备份／恢复／导入／导出接口、同步 ID 事务和测试。 |
| [8c65b43b1](https://github.com/SandyYuR/Zhongzhou-Goose/commit/8c65b43b19ae7abbbd4a1bf1d830e537b77241d6) | WebDAV 快照过滤、下载后自动合并、输入空闲重试、配置页与调度保留。 |
| [0a244b27d](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0a244b27df814a8ad4466c0dc937d70bbbf0b0ac) | Android 11 测试目标与符号目录异步刷新回归。 |
| [195844e0b](https://github.com/SandyYuR/Zhongzhou-Goose/commit/195844e0bd4f050b36357ff26578fcc5329b8965) | WebDAV 移出后修正“数据备份与恢复”页面命名和说明。 |
| [1382e850a](https://github.com/SandyYuR/Zhongzhou-Goose/commit/1382e850a3ce41eac5d5aa2cc87420211462bf27) | 设备用例改用可前移的第 2 个候选，并声明 smoke 方案的 EVO 编辑绑定。 |
| [3111c17e6](https://github.com/SandyYuR/Zhongzhou-Goose/commit/3111c17e625b366b1f7a1a4ade7e56c9ce6cebfe) | 在中州韵引擎首页分组恢复用户词管理入口，补齐导航与搜索面包屑回归。 |

## 验证

| 范围 | 结果 |
| --- | --- |
| 应用 JVM 全量 | 4,307 项，零失败、零错误、零跳过。 |
| WebDAV 地址定向复跑 | 11 项，零失败、零错误、零跳过。 |
| 备份页命名与导航定向复跑 | 39 项，零失败、零错误、零跳过；Debug APK 和 AndroidTest 编译通过。 |
| build-logic | 29 项，零失败、零错误、零跳过。 |
| 原生契约 | 3/3 通过，含同步 ID 配置未生效时的回滚。 |
| 构建 | Debug APK 与 AndroidTest Kotlin 编译通过。 |
| 文档 | 8 项文档门禁测试通过；构建生成 357 个文档、410 个页面，53,461 条链接与 6,073 条附件链接均无错误；历史、目录、搜索、证据和源码覆盖检查通过。 |

未连接真实第三方 WebDAV 服务；本地网络回归使用 MockWebServer，设备端由 PR CI 验证。[最终代码 CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50790444713)中 13 个应执行任务全部通过，5 个未选中的条件任务跳过。全前端与引擎测试在修正候选菜单 fixture 后通过。

用户说明见[用户词管理](../../features/rime-user-dictionaries)、[WebDAV 用户词库同步](../../features/webdav-sync)和[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN)。行为边界同步到[正确性约束](../../maintainer/implementation/correctness-contracts)。
