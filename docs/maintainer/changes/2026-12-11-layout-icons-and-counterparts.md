# 手机布局编辑器的图标槽位与配对配色

2026-12-11，默认代码分支合入手机逐键选择图标槽位 `d3a458690` 和配对配色草稿保存 `695795043`。本地两份 Debug APK 在前一提交 `499359934787d010a5dc28a7903bb63b1e56bad2` 上携带完整改动构建；文档基线为 `a1eecb36913e7cd5ae8c365cf24036ab0c9061c4`。[代码改动](https://github.com/SandyYuR/Zhongzhou-Goose/compare/499359934787d010a5dc28a7903bb63b1e56bad2...695795043c76b5ff80152b1c46b4ddc8eb114d8e) · [来源与产物摘要](./commit-map-2026-12-11-layout-icons-and-counterparts.json)

| 核对项 | 本地验证 |
| --- | --- |
| 按键属性 | `KeyEditorFormTest` 在 14 种键型上填写与清空自定义槽位，检查窗口重建后保留输入，仅修改 `iconSlot`。另检查合成态覆盖独立取值及主空格键的首项 `keys.space`。 |
| 实际键视图 | `TextKeyboardCapsIconRefreshTest` 切换 Shift、语言模式和回车动作，核对主题图案像素。换成缺图的主题后检查空格文字、Shift 和语言键回退，并检查回车能再次接收动作图标。`ConfiguredTextEditingUiTest` 检查选择锁定后的自定义图案。 |
| 配对草稿 | `ThemeEditorStateTest` 从 `Industrial Orange Light` 生成 `Industrial Orange·深色`，重建编辑器后直接触发「保存」。从文件重新加载后两种配色在同一张卡片。另一个草稿若已占用目标文件名，文件保持先保存的内容。`ThemeFamilyTest` 覆盖双向命名与重名后缀。 |

18 个定向 JVM 测试类共执行 173 项，失败、错误、跳过均为零。ARM64 与 x86_64 两份 Debug APK 均通过 APK 白名单与原生链接审计。[本次代码 CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48755460019)

API 35 模拟器 `rime` 通过同签名覆盖安装 x86_64 包，安装后的 APK 摘要与构建产物一致。在主键盘底行点空格键，下拉首项为 `keys.space`，选取后属性栏显示该值。随后清空测试输入，布局保持原配置。[手机布局编辑器](../../features/editor/layout-editor#给按键指定图标)

在同一台设备的「全部皮肤」中，`Industrial Orange Light` 的「添加深色版」自动填入 `Industrial Orange·深色`。「保存」在打开时即可点按；点按后列表显示 `Industrial Orange` 亮/暗双模卡片。随后通过深色版编辑器删除本次生成的变体，原浅色主题的文件摘要与操作前一致。[主题编辑器](../../features/theme/theme-editor#用两款已有皮肤配对)
