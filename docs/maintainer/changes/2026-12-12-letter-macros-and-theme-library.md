# 2026-12-12 字母宏与皮肤库

PR #112–#115 按编号分别压缩合入默认分支 `Zhongzhou-Goose`。首个合入提交的父提交为 `015f4e413f21e2abecc23821b978731a0e0f972f`，最终内容树 `7e503e3109da78b98157d099cbd73ee239fa1b37` 与合入前按相同顺序叠加四个分支的结果一致。文档核对从 `992c6862365f9f9ddbfd8701aa7b2ded6089fb48` 开始。[提交映射](./commit-map-2026-12-12-letter-macros-and-theme-library.json)

| PR | 合入提交 | 回归行为 | 本机定向 JVM | PR CI |
| --- | --- | --- | ---: | --- |
| [#112](https://github.com/SandyYuR/Zhongzhou-Goose/pull/112) | [`747fffd2c`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/747fffd2c16e93a4868ae0f9e58b8e8073288234) | 字母宏按事件表达大小写，CapsLock 下的 Ctrl+A 保留物理修饰状态 | 44 | [通过](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48809113308) |
| [#113](https://github.com/SandyYuR/Zhongzhou-Goose/pull/113) | [`803da19f7`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/803da19f76c018c7b9f08194d2d64ad545635c92) | 图片主题保存「暗色按键」后可再次读回，保留配对归属和背景模糊 | 15 | [通过](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48809104377) |
| [#114](https://github.com/SandyYuR/Zhongzhou-Goose/pull/114) | [`9e4621b00`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/9e4621b00f577a6b2ac558920dd9a467ba4b17b6) | 「随机选主题」按新编辑会话抽选，跳过当前皮肤和同一会话的重启回调 | 17 | [通过](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48809108846) |
| [#115](https://github.com/SandyYuR/Zhongzhou-Goose/pull/115) | [`fc5a41cf5`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/fc5a41cf589e7d8463c9bdf151357f6ce57d554b) | 改名更新皮肤名称引用，解散后保留浅深两份，写入中断可恢复 | 40 | [通过](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48817438913) |

四个 PR 的上述定向 JVM 测试均为零失败、零错误、零跳过，各自的 ARM64 Debug APK 通过文件白名单与原生链接审计。PR CI 按各自分支头通过 JVM、Debug APK 及完整前端触摸与引擎检查。本轮设备自动化证据来自 PR CI。合入后的组合代码检查对应 `fc5a41cf589e7d8463c9bdf151357f6ce57d554b`。[默认分支 Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48823328888)

[宏键派发](../../features/keys/macro-key) · [主题编辑器](../../features/theme/theme-editor) · [界面设计契约](../implementation/design-system)
