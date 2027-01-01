# 2027-01-01 librime 1.19.2 与 Android SDK 发布

`android-sdk-20270101-1` 对应中州鹅定制提交 `68b247a1cdb84b80458a98619e2bd51001b1fd81`。正式包 `rime-android-sdk.zip` 共 22,714,510 字节，SHA-256 为 `5298dbb6df2353e675724e5dbd334c38534490e46ad7a258b40efa6ec7da0fd8`。[正式 SDK](https://github.com/SandyYuR/librime/releases/tag/android-sdk-20270101-1) · [标签构建](https://github.com/SandyYuR/librime/actions/runs/53158835772)

## 引擎变化

并击方案遇到未处理的功能键时，旧版可能把键码当作字符上屏。新版只提交可打印字符及小键盘上对应的字符。部署时，配置缓存保留文件系统的时间精度，可识别同一秒内的多次修改。音节查找、纠错补全、候选分页和用户词典读写也有优化。[上游版本差异](https://github.com/rime/librime/compare/1.19.1...1.19.2)

从上一版的上游基线 `5365634b` 到本版的 `4e056fe1ee3bf55b92c53835f661919c499e98c2` 共 11 个提交。随后重放的 9 条定制补丁中，8 条与上一版等价，重复音节查询缓存适配了上游的前缀长度限制和匹配结果复用。[引擎提交映射](./commit-map-2027-01-01-librime-sdk.json)

标签注释记录了实际 Git 基线。打包器读取的 `downstream/manifest.json` 仍声明 `upstream_commit` 为 `7dc0efbcd7b920affda3f922822dd46cdbdc6b03`。输入法锁沿用清单值，供 Gradle 校验。[来源清单](https://github.com/SandyYuR/librime/blob/68b247a1cdb84b80458a98619e2bd51001b1fd81/downstream/manifest.json)

## 发布验证

Android SDK 工作流通过了主机回归、四种 ABI 编译与链接、打包和发布。独立源码 CI 的 macOS 任务被取消。引擎 Android 构建脚本的 22 项本地测试通过。[分支构建](https://github.com/SandyYuR/librime/actions/runs/53015030502) · [源码 CI](https://github.com/SandyYuR/librime/actions/runs/53015030631)

正式 ZIP 的摘要与 GitHub 发布资产和 `SHA256SUMS` 一致。包内清单的摘要与独立发布的清单一致，所列 881 个文件逐项通过 SHA-256 校验。用标签对应的 `package.py` 复核架构、公共接口、工具链、依赖锁与 OpenCC 数据。四种 ABI 的来源清单均记录 librime 1.19.2，源码树均为 `21e4d7f24b9463475cab215f704bf3da8241fa00`。

## 输入法接入

中州鹅默认分支提交 `895528003f84040b07c73c23294f70bbeb0423a5` 将内置引擎从 `android-sdk-20261230-1` 升级至 `android-sdk-20270101-1`，更新了 `native/rime-sdk.lock.json` 的标签、ZIP 摘要和 `librime_commit`。[应用提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/895528003f84040b07c73c23294f70bbeb0423a5) · [版本锁](https://github.com/SandyYuR/Zhongzhou-Goose/blob/895528003f84040b07c73c23294f70bbeb0423a5/native/rime-sdk.lock.json) · [提交 CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53163321263)

本地验证使用父提交 `015de95fb773aadcf255b32da321e1ab74dbcb30` 和新版锁文件，代码树对应 `ade3d38383d37bb57d7045af27a9daaf68d75ac8`。文档基线为 `718b0018f9e468f29d8cb17e7c1bee44f25a18d4`。

`prepareRimeSdk` 按锁提取 `arm64-v8a` 和 `x86_64`，465 个文件的摘要与正式包逐项匹配。提取后清单的 SHA-256 为 `b02b8a2c429ee56fc303b73b489add94a0e4a305da13c6275ae67ad83059aaca`。`RimeSdkArchiveTest` 通过 11 项，原生契约 `engine-contract`、`input-statistics-contract` 和 `stroke-filter-contract` 全部通过。

两种架构的 Debug APK 均通过原生库白名单、16 KiB 对齐与链接审计。两包的 `assets/bundled/rime-sdk-manifest.json` 均与提取后的清单逐字节一致。

| 应用 Debug APK | SHA-256 |
| --- | --- |
| `arm64-v8a` | `b7117cab96eb122386ca4dca29b9dc2665a63e047aaf29b6cc2cc00129c58263` |
| `x86_64` | `1de0d6d836060418eccb0f35041262d888d17e8768ac9b11d66588cea031eb2d` |

应用 JVM 测试通过 4,978 项，包含 `BundledRimeSdkMetadataTest` 的 14 项。诊断模块的 16 项 JVM 测试通过，Debug 与 AndroidTest 构建成功。连同 SDK 下载器，共 576 份 JUnit 报告、5,005 项测试，失败、错误和跳过均为零。

本轮未安装诊断包，设备上的 `PluginSdkSmokeTest` 与输入回归待验证。
