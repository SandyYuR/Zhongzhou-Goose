# 2026-12-10 敏感输入学习与原生日志

本轮验证基于中州鹅前端 `f56d81e4db157d9327550b0c34ce0fc5abd1d2f3` 和定制 librime `a0808155eac85ec6d573cc6b7691dc061d5fa091`，官方基线为 `f28b62310698ae07044892b21e35b19c227315a3`。记录时前端处于 PR 审阅阶段，默认分支仍使用 `android-sdk-20261207-1`。[前端 PR #105](https://github.com/SandyYuR/Zhongzhou-Goose/pull/105) · [源码映射](./commit-map-2026-12-10-rime-private-logging.json)

密码框开关决定按键是否交给 Rime。关闭时直送编辑器，开启时可以组字和选择候选。密码、PIN 和请求禁止个性化学习的编辑器使用独立的敏感会话。前端把策略写入 `private_mode` 和 `_no_learning`，在方案切换后恢复保护。同一编辑器重新允许学习前，先丢弃私密组字。标准用户词学习遵守 `private_mode`，第三方 Lua 或引擎自行写文件的行为由相应实现决定。

内置日志回调保留 INFO、WARNING、ERROR、FATAL 的级别。记录在 Android 日志与应用文件日志中使用 `rime.direct-android` 标签。默认门槛为 ERROR，开发者开启引擎日志并重启应用后包含 INFO 与 WARNING。敏感输入期间屏蔽记录正文，FATAL 使用固定提示。可通过独立 C 符号注册日志回调的外置引擎也能接入，其他变体沿用自身输出。

验证使用四 ABI 工作流的 SDK ZIP，SHA-256 为 `cdb24efe9b0c3e76ede8308374a1b88fe710a76e2c0339cfc589366906e71723`。核对了 881 个文件的摘要。四个 ABI 的 JNI 链接贡献均包含 librime、LevelDB、Lua、Marisa、OpenCC 和 yaml-cpp。SDK 继续提供旧清单所需的 spdlog 归档。ARM64 Debug APK 通过原生库白名单与链接审计。正式版本锁以新发布资产的校验值为准。[SDK 工作流](https://github.com/SandyYuR/librime/actions/runs/48532983056)

Windows 新旧 SDK 各通过三项原生契约。SDK 归档测试 11 项、输入绑定和输入统计 JVM 测试 29 项通过。Windows 真实引擎与 API 35 x86_64 模拟器使用独立词库，经前端原生 `Engine` 依次上屏普通、私密、普通三条测试词。重新打开词库后仅导出普通阶段的两条，私密阶段写入宿主日志回调的记录为零。模拟器运行的是原生探针，密码框按键路由另由 JVM 回归覆盖。
