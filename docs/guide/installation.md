# 安装

## 下载主应用

日常安装从 [Releases](https://github.com/SandyYuR/Zhongzhou-Goose/releases) 选择新包名的中州鹅 Nightly，或从成功的 [Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/workflows/ci.yml) 下载签名主应用。默认分支每次推送只构建、验证并保留 Actions 产物；维护者手动发布后，Releases 和应用内更新器才会看到对应版本。
Actions 产物需要登录 GitHub，且有保留期限。仓库改名不会重打包已发布的 APK；更名前的 Release 附件仍使用旧包名。安装时核对提交、包名与签名，不要只看仓库的新名称。

日常使用完整 `:app` 主应用。名称为“中州鹅引擎诊断”、包名带 `.lab` 的 APK 用于引擎诊断。
按设备 ABI 选择安装包，常见设备使用 arm64-v8a，模拟器可用 x86_64。Nightly 同时提供 `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64` 四种资产，文件名形如 `zhongzhoue-<版本>-<abi>.apk`；四个 ABI 须全部构建成功才会发布。Commit CI 的对应产物名为 `direct-rime-frontend-<abi>-release`。最低 Android 6.0/API 23。
应用内更新器会优先显示适合本机的 APK。需要其他架构的安装包时，可展开列表。找不到匹配项时会显示全部附件，请先核对文件名中的 ABI。[选择安装包](/features/update-checker#选择安装包)

## 升级前备份

Release 主包名为 `io.github.sandyyur.zhongzhougoose`。Android 将它与旧包 `org.fcitx.fcitx5.android.fx.rime` 视为两个应用，即使签名相同也不会覆盖安装或自动迁移数据。
请先在旧应用导出完整备份到应用目录以外，在新应用恢复、重新启用输入法并验证数据后，再决定是否卸载旧包。旧直连测试包也按[迁移说明](/guide/migrate-from-upstream)恢复。

## 启用与首次输入

1. 安装后打开应用，按首次引导在系统中启用并选择“中州鹅”。
2. 按需授予存储、振动、通知或剪贴板相关权限。
3. 在设置首页的「中州韵引擎」栏中，点「中州韵方案更新 → 万象更新」安装万象，或点「数据管理 → 导入中州韵方案 ZIP」导入完整方案。手动安装可从「数据管理」打开用户数据目录。
4. 手动安装时，设置 `schema_list` 后点「中州韵引擎 → 数据管理 → 重新部署」。部署完成后，在「输入方案」里核对已启用的方案并测试中文输入。

本版不预置中文方案、完整词典或语言模型。键盘能弹出但没有中文候选时，先检查是否已导入并部署。
多个 Rime 输入法分别使用独立工作目录，参见[构建版本与数据共存](/guide/builds-and-plugins)。

键盘无法保持运行时，查看 [OEM 自启动与后台限制](/troubleshooting/oem-startup)。


## Debug 与 Release 共存

Debug 完整主应用使用 `.debug` 包名后缀，与 Release 独立安装、独立保存数据。首次启用 Debug 也需重新导入方案并部署；不能把它当成会共享 Release 数据的覆盖升级。
