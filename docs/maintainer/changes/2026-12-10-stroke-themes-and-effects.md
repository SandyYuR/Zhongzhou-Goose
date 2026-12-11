# 2026-12-10 笔画筛选、主题与输入动效

> 后续复核见[键盘样式分组与光效调色盘](./2026-12-10-keyboard-style-follow-up)。工具栏与候选栏切换动画的默认值已改为关闭。
>
> PR #115 合入后，「解散皮肤对」会将浅深副本分别保留为独立皮肤。改名、选择引用与恢复验证见[2026-12-12 字母宏与皮肤库](./2026-12-12-letter-macros-and-theme-library)。

本轮补记已合入的笔画筛选，并同步主题、候选与按键动效。文档基线为 `f9058a5fb4a8805d5af50ca1b793a05e62477ac5`。代码核对固定到主线 [`4d3b340bd11123eb2099f6d692c7e81bfb808b95`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/4d3b340bd11123eb2099f6d692c7e81bfb808b95)。

| PR | 现行行为 | 验证的 PR 提交 | 合入提交 | CI |
| --- | --- | --- | --- | --- |
| [#93](https://github.com/SandyYuR/Zhongzhou-Goose/pull/93) | 首字笔画筛选与键盘划动 | 见合入提交 | [`ab47f1854`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/ab47f1854bfcebd47697cdb58a14c56e2f9d37d6) | [合入后的 Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48293638007) |
| [#102](https://github.com/SandyYuR/Zhongzhou-Goose/pull/102) | 外观设置可见性与空格贴图 | [`238e79462`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/238e794627128479d419c71a815c0022d682c641) | [`51954ff82`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/51954ff8211b59e6c7b54b590681d062458fe87c) | [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48531347597) |
| [#101](https://github.com/SandyYuR/Zhongzhou-Goose/pull/101) | 候选栏切换动画与独立开关 | [`d796d831d`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/d796d831daefa1d5ef04d669cfbef7a053c6231f) | [`ec0986adc`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/ec0986adc8e7e235d9bdb298366f7aaf20534950) | [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48542130245) |
| [#103](https://github.com/SandyYuR/Zhongzhou-Goose/pull/103) | 双模皮肤配对与事务回滚 | [`fe5a1cb76`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/fe5a1cb76fe65fb7aebe8461733c351d00271c14) | [`553392e6b`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/553392e6bacbf486a39220202922358d4466133c) | [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48542783931) |
| [#104](https://github.com/SandyYuR/Zhongzhou-Goose/pull/104) | 按键特效与私密输入隔离 | [`a2b56cf4e`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/a2b56cf4e4b4d5f75acf862a20918608b5088376) | [`b2f53582e`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/b2f53582e4ed4fd4c44b714cd572fb433066200c) | [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48544438005) |
| [#106](https://github.com/SandyYuR/Zhongzhou-Goose/pull/106) | 按键和浮动候选窗柔性形变 | [`3900a5afd`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/3900a5afdb0f50d4907f247c55640678d77d3a4e) | [`4d3b340bd`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/4d3b340bd11123eb2099f6d692c7e81bfb808b95) | [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48544621386) |

## 审阅修复

- #101 用真实视图位移同步候选命中，独立开关默认开启。全局禁用动画时立即切换。
- #103 对浅深副本分配同一名称，命名失败保留输入，第二份保存失败回滚第一份。解散报告逐项删除结果。
- #104 校验已受理的当前非敏感编辑器提交，限制轨迹与落字绘制，支持补充区汉字。
- #106 浮动候选窗展开与位移动效分别默认关闭。变换画面与手势坐标匹配，并保留点九图轮廓策略。
- #104 和 #106 都修复了 `SettingsSearchIndexCoverageTest` 报出的新偏好项缺少索引问题。

## 验证范围

- 本机组合内容 `ade94eb8f665208c964181f25d8b723efe445436` 与最后合入的内容树一致。组合定向 JVM 共 52 项，候选与索引分支共 19 项，主题配对分支共 27 项，三组均为零失败、零错误、零跳过。
- 同一组合内容的 ARM64 Debug 出包、APK 白名单与链接审计通过。APK SHA-256 为 `6b3e6a9b9497b473ac6031fef59129963bdfe1e717d408fe698bd9793a2b82ed`。
- #101、#102、#103、#104、#106 在各自已审阅 PR 提交上通过 JVM、Debug 构建与审计、前端设备套件及当次选中的其他检查。本轮本机模拟器未安装测试 APK。
- #93 的合入提交通过 Commit CI 的 JVM 与四 ABI Release 构建。用该提交的原始文件字节复跑笔画数据生成校验、15 项 Python 用例与源码检查，全部通过。[数据来源与许可](https://github.com/SandyYuR/Zhongzhou-Goose/blob/ab47f1854bfcebd47697cdb58a14c56e2f9d37d6/tools/stroke-data/NOTICE.md)

[逐提交映射](./commit-map-2026-12-10.json) · [现行功能和源码入口](./feature-coverage)
