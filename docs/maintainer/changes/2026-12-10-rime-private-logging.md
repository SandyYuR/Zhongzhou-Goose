# 2026-12-10 敏感输入学习与原生日志

默认分支通过 `b28240c0d9b76987c76d4b0839867cff6e75c6e1` 锁定正式 SDK `android-sdk-20261210-1`。定制 librime 为 `a0808155eac85ec6d573cc6b7691dc061d5fa091`，官方基线为 `f28b62310698ae07044892b21e35b19c227315a3`。前端审阅与回归对应 `#105` 的提交 `6659e346c7edee43c10a25a83aa0ac59c19a4b61`。[正式 SDK](https://github.com/SandyYuR/librime/releases/tag/android-sdk-20261210-1) · [默认分支版本锁](https://github.com/SandyYuR/Zhongzhou-Goose/commit/b28240c0d9b76987c76d4b0839867cff6e75c6e1) · [前端 PR #105](https://github.com/SandyYuR/Zhongzhou-Goose/pull/105) · [源码映射](./commit-map-2026-12-10-rime-private-logging.json)

密码框开关决定按键是否交给 Rime。关闭时直送编辑器，开启时可以组字和选择候选。密码、PIN 和请求禁止个性化学习的编辑器使用独立的敏感会话。前端把策略写入 `private_mode` 和 `_no_learning`，在方案切换后恢复保护。同一编辑器在普通和敏感策略之间切换时也会重建 Rime 会话。这样能同时隔离组字、提交历史和插件状态，并在普通绑定时尊重方案自身的隐私设置。标准用户词学习遵守 `private_mode`，第三方 Lua 或引擎自行写文件的行为由相应实现决定。

内置日志回调保留 INFO、WARNING、ERROR、FATAL 的级别。记录在 Android 日志与应用文件日志中使用 `rime.direct-android` 标签。默认门槛为 ERROR，开发者开启引擎日志并重启应用后包含 INFO 与 WARNING。敏感输入期间屏蔽记录正文，FATAL 使用固定提示。可通过独立 C 符号注册日志回调的外置引擎也能接入，其他变体沿用自身输出。

正式 Release 的 SDK ZIP SHA-256 为 `2ff8ab368100864ccef72d93e5629f9523362e5f0e3cc0d6a7483a93af4cf7e0`。预验用的分支工作流 ZIP 为 `cdb24efe9b0c3e76ede8308374a1b88fe710a76e2c0339cfc589366906e71723`。正式包内 881 个文件的摘要逐项通过，两份清单的文件摘要一致。四个 ABI 的 JNI 链接均包含 librime、LevelDB、Lua、Marisa、OpenCC 和 yaml-cpp；随 SDK 提供的 spdlog 兼容归档不参与新版引擎链接。ARM64 Debug APK 通过原生库白名单与链接审计。[标签构建、打包与发布](https://github.com/SandyYuR/librime/actions/runs/48544558628)

Windows 新旧 SDK 各通过三项原生契约。SDK 归档测试 11 项、输入绑定和输入统计 JVM 测试 29 项通过。Windows 真实引擎与 API 35 x86_64 模拟器使用独立词库，经前端原生 `Engine` 依次上屏普通、私密、普通三条测试词。重新打开词库后仅导出普通阶段的两条，私密阶段写入宿主日志回调的记录为零。模拟器运行的是原生探针，密码框按键路由另由 JVM 回归覆盖。

审阅时复现了普通绑定错误关闭方案隐私开关的问题。修正后，在同一编辑器依次上屏普通、私密和普通三条测试词，实际创建三个独立 Rime 会话。API 35 的真实引擎同步快照只含两条普通词，宿主日志只收到两条普通测试标记。`PluginSdkSmokeTest.privateCommitSkipsLearningAndHostLogsWithinOneEditor` 在 PR 设备回归中同时覆盖用户词库和 JNI 到 Kotlin 的日志交付。
