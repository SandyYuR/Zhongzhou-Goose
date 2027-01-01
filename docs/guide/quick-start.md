# 第一次使用中州鹅

第一次输入中文时，先启用中州鹅，安装或导入一套方案，再勾选方案并部署。中文方案、完整词典和语言模型需要另外下载或导入。已有输入数据的用户可先[备份和迁移](/guide/migrate-from-upstream)。

## 第一步：安装并启用

按[安装说明](/guide/installation)下载完整主应用，打开后按引导启用并选择“中州鹅”。不要把仅用于测试的 `.lab` 引擎诊断 APK 当作输入法。
Debug 与 Release 是数据独立的两个应用；刚装 Debug 时也要重新准备方案。

在向导第二步选中中州鹅后，如果当前目录还没有启用的方案，会显示「添加中文方案（可选）」。点「完成」可跳过，稍后从设置首页继续。已有待启用的方案时，先点「输入方案」勾选并部署。

使用内置 EVO 时，可在向导中打开「万象更新」下载万象 EVO 方案，也可直接导入方案 ZIP。需要切换引擎时，点「中州韵引擎变体」。有整包备份时，点「从备份恢复」，再选「导入用户数据」。[备份与恢复](/features/backup-restore)

## 第二步：导入 Rime 方案

**在线安装万象**。在「中州韵引擎 → 方案、资源与部署 → 万象更新」核对目标目录。首次打开默认选中「万象 EVO」及「方案」「词库」。使用内置 EVO 时可直接沿用这些选项。若已切换到[外部引擎](/features/rime-engine-variants)，请确认方案与当前引擎匹配。需要时再勾选「DLM 模型」，点「下载并更新」。安装后自动部署。[万象 EVO 组合更新](/features/rime-scheme-updates#万象-evo-组合更新)

**导入方案 ZIP**。使用内置引擎时，打开「中州韵引擎 → 方案、资源与部署 → 导入中州韵方案 ZIP」。含 `default.yaml` 或 `default.custom.yaml` 及完整依赖的方案包可以新建工作目录。含新 `.schema.yaml` 的包也可以只补充当前目录缺少的文件，确认清单后部署，再到「输入方案」勾选启用。[两种导入方式](/manual/DIRECT_RIME_USER_GUIDE_zh-CN#从方案-zip-导入)

**手动安装**。在「中州韵引擎 → 方案、资源与部署 → 用户数据目录」打开当前目录，放入方案、词典、Lua 和模型等文件。只放一个 `.schema.yaml` 通常不足以运行复杂方案。

在 `default.custom.yaml` 中指定方案：

```yaml
patch:
  schema_list:
    - schema: your_schema
```

把 `your_schema` 改成真实 `schema_id`。如果导入的配置已经包含正确方案列表，不需要重复添加。
多个输入法不要共用正在写入的 Rime 工作目录，参见[数据共存](/guide/builds-and-plugins)。

## 第三步：部署后测试输入

手动放置文件后，点「中州韵引擎 → 方案、资源与部署 → 重新部署」。部署完成后，在「中州韵引擎 → 输入方案」核对勾选的方案。点已启用的方案名称可调整候选数量、辅助码等选项。回到普通输入框，输入编码，确认能选中中文候选并上屏。[方案设置](/features/rime-enhancements#输入类型-evo-方案)
修改 YAML、词典或 Lua 后重新部署；部署期间等待引擎恢复，不继续按键。
没有候选时先核对方案列表、依赖和部署日志，再查看[常见问题](/troubleshooting/faq)。

## 第四步：切换语言和调整键盘

- 语言键短按发送独立 Shift，由方案的 `ascii_composer` 决定中英文切换；长按打开 Rime 方案选单。
- 展开状态区管理方案开关；候选注释由方案本身决定。
- 想让某个应用默认使用英文，可到「输入、预编辑与候选」填写应用包名并设置初始状态。[按应用设置输入方式](/features/rime-enhancements#按应用设置输入方式)
- 为特定方案选用键盘时，到「输入方案」展开方案，点「键盘套装」。在「键盘布局与操作」调整布局、分体、浮动或单手模式。
- 在「主题、图标与字体」调整外观和字体。设置界面配色修改后即时生效。[外观指南](/features/theme/settings-appearance)

## 可选：使用万象方案

万象用户从[官方仓库](https://github.com/amzxyz/rime-wanxiang)按相应版本说明准备 base 全拼、词典、Lua 和所需模型。“启用简码”不等于“改用双拼”。
历史测试采用的固定版本和模型只用于复现实验，不是日常使用的强制版本；升级前保留个人补丁与用户词库。
更多说明见[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN#导入方案与万象)。

## 接下来

[定制键盘](/features/editor/layout-editor) · [启用语音](/features/voice-input-js) · [符号面板](/features/symbol-panel) · [加密备份](/features/backup-restore) · [功能总览](/features/overview)
