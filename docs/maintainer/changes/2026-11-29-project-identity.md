# 仓库更名、独立包名与手动发布 · 2026-11-29

| 项目 | 变更后的入口 | 本轮开始时的提交 |
| --- | --- | --- |
| 主代码 | [`SandyYuR/Zhongzhou-Goose`](https://github.com/SandyYuR/Zhongzhou-Goose)，默认分支 `Zhongzhou-Goose` | `413ddec3cb64f54c0797d056c27a0ccefd09d037` |
| 文档 | [中州鹅手册](https://sandyyur.github.io/Zhongzhou-Goose/)，仍由主仓库 `docs` 分支部署 | `cb1a96bca19d15a3b02ba559e345bd034bb65007` |
| 网页编辑器 | [`SandyYuR/ZzG-see-me`](https://github.com/SandyYuR/ZzG-see-me)，`site` 分支部署[在线编辑器](https://sandyyur.github.io/ZzG-see-me/) | `171e0e15d711a72d4e45100f0edc987c0dec8ec0` |

改名不改写原有提交、历史发布或 APK。旧书签需换到新 Pages 地址，旧版应用的内置链接不会随 GitHub 设置自动更换。表中 SHA 是更名前的内容基线，不是包含本轮修改的发布版本。

- 主应用使用 `io.github.sandyyur.zhongzhougoose`，保留 `.debug` 和 `.lab` 变体。不能覆盖安装旧包，也没有自动迁移；见[换包迁移](/guide/migrate-from-upstream)。
- 默认分支的推送不发布 Release。手动发布的分支、选项、ABI 和验证条件见[维护手册](/maintainer/DIRECT_RIME_MAINTAINER_GUIDE_zh-CN#按改动选择验证门禁)。
- 文档同步更新了 Pages 路径、搜索和下载链接。源文件中保留旧版站点、固定提交和原始证据；渲染页面更新可点击的项目地址，不替换上游归属。

## 本轮验证与发布边界

- 工作树构建的 ARM64 Debug APK，SHA-256 为 `cda2398f4b1f8387dd68d502c9d6fea71380cc0d11b698bb1718a2a4620e2c4e`。AAPT2 核对包名为 `io.github.sandyyur.zhongzhougoose.debug`，原生库白名单与链接审计均通过。另核对 Release 和 `.lab` 合并清单的包名分别为 `io.github.sandyyur.zhongzhougoose` 和 `io.github.sandyyur.zhongzhougoose.lab`；AndroidTest APK 包名为 `io.github.sandyyur.zhongzhougoose.debug.test`，其 instrumentation 目标为新 Debug 包。未签名发布 Release，也未以工作树产物作为正式发行。
- 先执行备份、应用更新与局域网编辑器的 164 个目标 JVM 测试，再执行全量 3,091 个 JVM 测试；两轮的失败、错误、跳过均为零。发布条件另以 27 种事件、选项与 Git 引用组合离线核验，均符合预期；未派发外部工作流。
- 网页编辑器的 182 项 Node 测试有 181 项通过。未通过的是内置主题预设快照：同一份 Android 资源在更名前的生成器上也能复现水彩配色及图标数量差异，未将其记作更名引入的回归。
- GitHub 的 `github-pages` 部署环境没有随主分支自动改名。已将原白名单规则原位更名为 `Zhongzhou-Goose`，保留 `docs` 规则，没有增加可部署的分支；文档部署源仍是 `docs`。
- 文档验证覆盖站点构建、页面与附件链接、归档完整性、目录、搜索，以及证据目录和源码覆盖门禁。更名后实测两个旧 Pages 根地址都返回 HTTP 404，没有转址；新文档站仍需部署按新路径构建的资源。上述结果不代表新版已上线或设备数据已经迁移。
