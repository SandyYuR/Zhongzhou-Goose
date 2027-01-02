# 2027-01-02 万象更新的 GitHub 前缀代理

代码从 [0e10adb13](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0e10adb138bffdc308d1dbddc740b57d11f404e0) 更新到 [c2b7f41a1](https://github.com/SandyYuR/Zhongzhou-Goose/commit/c2b7f41a1584178cb4e979c0f5462e07d7ffe4ef)，手册基线为 [603b9a59b](https://github.com/SandyYuR/Zhongzhou-Goose/commit/603b9a59b4a80f9410307b92f744da4af566bf7b)。代码树、文件清单和对应说明见[提交映射](./commit-map-2027-01-02-wanxiang-github-proxy.json)。

## 下载范围

万象更新默认直连。用户可以输入 HTTPS 前缀，也可从应用更新镜像中选取能保留完整 GitHub 链接的规则。确认后的前缀随万象任务保存，后台重试沿用该值。更换前缀后，新任务与原任务分开保存续传数据。[设置与使用](/features/rime-scheme-updates#github-前缀代理)

代理用于解析后的 GitHub 文件链接、EVO 分支归档和附加词库目录刷新。模型从 CNB 回退至 GitHub 时使用该前缀。CNB 和 GitHub API 直连，令牌仅随指定万象仓库的 GitHub API 请求发送。[维护约束](/maintainer/implementation/correctness-contracts#万象方案更新与配置编辑)

## 本地验证

- 万象、镜像规则、续传、自定义更新和设置导航共 22 个测试类，315 项通过，失败、错误和跳过均为 0。模拟请求覆盖发布链接解析、前缀拼接和附加词库目录刷新。
- Robolectric 检查了浅色、深色、大字号和从右到左布局。代理选择、无效地址提示、保存与清空操作通过测试。
- ARM64 Debug APK 构建、AndroidTest Kotlin 编译、原生库白名单和链接审计通过。设备交互和真实代理下载待实测。
