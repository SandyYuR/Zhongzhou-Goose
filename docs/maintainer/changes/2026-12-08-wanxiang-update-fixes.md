# 2026-12-08 万象附加词库与文件下拉修复

代码提交 `130d14bc4` 的父提交为 `92f201891`。修复分支的 `354acfbe3` 和 `e1cdf6713` 合为一笔，九个改动路径的文件内容与修复分支一致。文档基线为 `docs@cd6e37fb5`。[代码提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/130d14bc4631acc55663011d888833c73539f5f7) · [提交映射](./commit-map-2026-12-08.json)

## 改动

- 上游加入「台风词库」时漏掉了「国内方言词库」之后的逗号，应用在解析清单时中断。按已知格式补充分隔符后执行原有的条目校验，成功时将规范 JSON 原子写入缓存。核对的上游清单有七项，仓库中都有对应词库文件。[上游提交](https://github.com/amzxyz/rime-wanxiang-data/commit/8c69c7731139618bfea5a9fab72c03de6d5c3872) · [词库目录](https://github.com/amzxyz/rime-wanxiang-data/tree/wanxiang/dicts)
- 「配置文件」下拉框承载完整名称的长按提示。点选文件名文字和右侧箭头都能打开菜单，切换文件时同步更新提示。[使用说明](/features/rime-scheme-updates#万象方案更新与高级设置)
- GitHub 语法模型的直链和发布元数据地址统一使用 `rime-wanxiang-data` 的 `LTS`。首次参考的源码提交、`wanxiang` 分支和 `tool` 标签下的 Android 更新器源码树已对照，三处内容一致。[模型发布页](https://github.com/amzxyz/rime-wanxiang-data/releases/tag/LTS)

## 验证

- 修复分支在 `e1cdf6713` 运行了 3,554 项 JVM 测试与 66 项 API 35 模拟器前端测试，均无失败、错误或跳过。AndroidTest 报告确认文件名与箭头点按、切换文件及长按提示用例实际通过。同一应用代码的 PR CI 通过了 Android lint 和 APK 校验。[Direct Rime CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48020833969) · [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48020658038)
- 默认分支的 `130d14bc4` 在本地重新执行了 182 项万象 JVM 测试，均通过。ARM64 Debug 应用与 AndroidTest 测试包完成构建，APK 白名单和原生链接审计通过。默认分支的完整验证记录见 [Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48051012146) 与 [Direct Rime CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48051015264)。
