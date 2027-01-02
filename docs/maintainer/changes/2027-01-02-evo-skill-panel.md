# 2027-01-02 EVO 助手输入面板与辅助候选示例

本轮从 [f849cd68f](https://github.com/SandyYuR/Zhongzhou-Goose/commit/f849cd68fc33c1af9fa7f8ff3130481a2a233d59) 更新到 [0e10adb13](https://github.com/SandyYuR/Zhongzhou-Goose/commit/0e10adb138bffdc308d1dbddc740b57d11f404e0)，文档基线为 [c24308678](https://github.com/SandyYuR/Zhongzhou-Goose/commit/c24308678853bbe07768f64c739c4e727a515906)。代码树、文件清单和对应手册见[提交映射](./commit-map-2027-01-02-evo-skill-panel.json)。

## 来源与内容

随包知识取自 [amzxyz/librime-evo 的 rime-evo 技能](https://github.com/amzxyz/librime-evo/tree/2073e667bdcdccf6cf7aaffb95aee791e42cd9ac/.agents/skills/rime-evo)。技能目录最近一次更新为 `2073e667bdcdccf6cf7aaffb95aee791e42cd9ac`，核对时上游主线 `9de1a889dc269c25e0ee14ddc696da19b33e8464` 的该目录内容与此提交一致。来源清单登记 25 个技能文件和仓库的 BSD-3-Clause 许可。

新增的 `references/panel.md` 分别说明预编辑、只读提示、辅助候选与主候选的处理。示例方案引用 `assets/example/shortcuts.txt`，演示用 `nihao` 查询辅助候选。助手按主题提供配置、Lua 接口和前端接入参考。实际面板能力取决于设备所用的引擎和前端。[应用内配置助手](/features/configuration-assistants#rime-ai-助手)

## 本地验证

- `verifyAssistantAssets` 校验了 26 个文件的路径和 SHA-256。知识索引核对了 12 份专题、11 份示例及类型资源的字节数、UTF-16 长度和分页数。输入面板专题按默认的 4096 个 UTF-16 单元分两页读取。
- 四个 Rime 助手测试类共 47 项通过，失败、错误和跳过均为 0。
- ARM64 Debug APK 通过原生库白名单和链接审计。解包比对的 29 个文件涵盖上述 26 个文件、宿主提示、索引和来源清单，内容与构建输入逐字节一致。验证范围为助手知识读取和打包，设备上的面板交互待实测。
