# 第一次使用中州鹅

完成“安装并启用 → 导入完整方案 → 部署 → 输入”四步即可开始。**APK 不预装中文方案、完整词典或语言模型**；已经使用过其他版本的用户，先[备份和迁移](/guide/migrate-from-upstream)。

## 第一步：安装并启用

按[安装说明](/guide/installation)下载完整主应用，打开后按引导启用并选择“中州鹅”。不要把仅用于测试的 `.lab` 引擎诊断 APK 当作输入法。
Debug 与 Release 是数据独立的两个应用；刚装 Debug 时也要重新准备方案。

## 第二步：导入 Rime 方案

**在线安装万象**。在「中州韵引擎 → 方案、资源与部署 → 万象更新」核对目标目录。首次打开默认选中「万象 EVO」及「方案」「词库」。使用普通内置引擎时，先把「方案版本」改成匹配的普通版万象。需要万象 EVO 时，请先[切换到外置 EVO](/features/rime-engine-variants#使用外置-evo)。需要时再勾选「DLM 模型」，点「下载并更新」。安装后自动部署。[万象 EVO 组合更新](/features/rime-scheme-updates#万象-evo-组合更新)

**导入方案 ZIP**。使用内置引擎时，打开「中州韵引擎 → 方案、资源与部署 → 导入中州韵方案 ZIP」，选择包含 `default.yaml` 或 `default.custom.yaml` 及完整依赖的压缩包。按提示选择应用目录或可访问的外部目录，导入后自动部署。[压缩包目录要求](/manual/DIRECT_RIME_USER_GUIDE_zh-CN#导入方案与万象)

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
- 为特定方案选用键盘时，到「输入方案」展开方案，点「键盘套装」。到“键盘”设置调整布局、分体、浮动或单手模式。
- 外观页调整主题和字体；设置界面配色修改即时生效，见[外观指南](/features/theme/settings-appearance)。

## 可选：使用万象方案

万象用户从[官方仓库](https://github.com/amzxyz/rime-wanxiang)按相应版本说明准备 base 全拼、词典、Lua 和所需模型。“启用简码”不等于“改用双拼”。
历史测试采用的固定版本和模型只用于复现实验，不是日常使用的强制版本；升级前保留个人补丁与用户词库。
更多说明见[用户手册](/manual/DIRECT_RIME_USER_GUIDE_zh-CN#导入方案与万象)。

## 接下来

[定制键盘](/features/editor/layout-editor) · [启用语音](/features/voice-input-js) · [符号面板](/features/symbol-panel) · [加密备份](/features/backup-restore) · [功能总览](/features/overview)
