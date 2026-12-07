# 2026-12-07 剪贴板主线程通知与过期建议

> 合入记录：PR #77 已压缩合入为 [`2bdcd7a0c6e387a2e18deccd9216e182237649a3`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2bdcd7a0c6e387a2e18deccd9216e182237649a3)，唯一父提交为 `5659d312bf375d4c4ac174e89df3b093406027ed`。两条 PR 提交在默认分支只形成一个提交；结果树 `a4a03bdbcb63bf2ebf5560fc8429bfc739c5ba39` 与合入前计算的树一致。下文保留审阅与修复提交的原始验证来源。

[PR #77](https://github.com/SandyYuR/Zhongzhou-Goose/pull/77) 修复快捷剪切／粘贴触发剪贴板刷新时，后台回调直接访问键盘界面的线程问题；审阅期间补充发布身份校验，避免旧排队通知恢复已删除或已替换的建议。用户入口与设置不变。

## 来源与范围

| 对象 | 固定版本 |
| --- | --- |
| 审阅基线与原 PR 的分叉点 | `ba0b3c2ee13b9801b403dadc198cf5caf5037185` |
| 原提交 | `73810c7f0db51c499e2b10f98d4b5d94da7256c1` |
| 补充修复与正式回归 | `305ed71dc5b2a85e043514af33937d446295bd01` |
| 文档基线 | `docs@ef6f2340eb86954a42091882a125d9d02f8c5981` |

生产修改只涉及 `ClipboardManager.kt`，正式测试新增 `ClipboardNotificationTest.kt`。数据库格式、历史条目写入和输入事件链路沿既有实现处理。现行约束见[剪贴板建议通知](/maintainer/implementation/correctness-contracts#剪贴板建议通知)，精确回归入口见[维护手册](/maintainer/DIRECT_RIME_MAINTAINER_GUIDE_zh-CN#按改动选择验证门禁)。逐提交映射见 [JSON](./commit-map-2026-12-07-pr77.json)。

## 两个问题与最终行为

原实现从 `ClipboardManager` 的后台作用域同步调用监听器。`KawaiiBarComponent` 会先使预览代次失效并取消旧任务，再更新空闲界面，最后才启动预览任务；线程异常发生在启动新任务之前时，预览和界面状态可能脱节。原 PR 把通知改为 `Main.immediate`，解决 UI 回调线程问题。

只切换线程仍存在顺序窗口：后台先发布条目 A，通知排在主线程队列；主线程删除 A 后清空当前建议，空通知立即交付；旧的 A 通知随后到达，反而成为监听器眼中更新的预览。此时 `lastEntry` 已为空，界面却可能显示已删除的文字，点击不能粘贴。

最终实现将条目与每次发布的独立身份放入同一个原子状态。排队任务开始以及调用每个监听器之前都核对身份，已被后续更新、清空或直接赋值替换的通知退出；相同条目实例再次发布也取得新的身份。监听器仍在主线程运行，工具栏原有的预览代次与销毁取消边界继续生效。这里可以省略过期的显示建议，不代表丢弃数据库历史或输入副作用，也不承诺整个 UI 回调与后台写入构成原子事务。

## 验证

| 验证对象 | 结果与边界 |
| --- | --- |
| 同一临时探针对照基线与原 PR | 基线 12 项中 3 项主线程断言失败；原 PR 12 项中 6 项顺序断言失败，二者错误、跳过均为 0。API 23／28／35 上均复现对应差异。失败结果按原样保存，没有作为通过记录。 |
| 正式 `ClipboardNotificationTest` | 7 个场景 × API 23／28／35，共 21 项全部通过。覆盖主线程交付、更新与清空相互替换、同实例再次发布、监听器移除，以及真实 Room 复制／删除交错。 |
| 联合相关 JVM | 加上 `ClipboardUrlHistoryTest` 3 项、`ClipboardEditActivityTest` 28 项、`KawaiiBarAsyncInvalidationTest` 4 项，合计 56 项，失败、错误、跳过均为 0。 |
| ARM64 Debug 与 APK 门禁 | 构建、APK 白名单、链接审计通过。APK SHA-256 为 `762b052c6b1392eeaa1f9ad882767caae24885293b975d93aecac075830a44aa`；该 APK 在补充修复提交前以相同源码构建，版本名仍标记原 HEAD。 |
| 修复提交远端 CI | [PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47760703481) 的 JVM、Debug 通过；[Direct Rime CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/47760703451) 的原生原型、前端触摸／引擎测试及冒烟通过，ARM64 全前端打包按既有条件跳过。运行绑定上述修复提交。 |

新增三版本测试属于 Robolectric 覆盖；本机没有安装 APK 或执行此次快捷键场景的设备验收，远端既有前端回归也不等同于该手工场景已验收。以上修复提交的构建与测试结果不能自动解释为压缩合入 SHA 重新执行了同一套本机检查。

## 原始证据

[验证证据包](../audit/2026-12-07-pr77-clipboard/validation-evidence.zip) 保留原基线／原 PR 的失败 XML、原探针、正式回归 XML、构建与 APK 审计、修复补丁及合入接口回执；[摘要与逐文件 SHA-256 清单](../audit/2026-12-07-pr77-clipboard/manifest.json) 用于核对归档完整性。清理临时 worktree 和日志不会删除这份审计来源。本地代码审阅 worktree 与修复分支已删除，保留工作区的预设子模块登记和 SHA 均未改变；作者 fork 的 `fix/cand-block` 删除被远端以 `permission denied` 拒绝，复查仍保留在 `305ed71dc5b2a85e043514af33937d446295bd01`，未将它记作清理成功。
