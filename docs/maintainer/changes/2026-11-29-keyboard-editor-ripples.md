# 键面图标、布局编辑器与按键波纹 · 2026-11-29

[Issue #60](https://github.com/SandyYuR/Zhongzhou-Goose/issues/60) 对应显式宽 SVG 的键面尺寸；同轮还完善了双字母共键与数字槽。上下滑互换、宏键分组、编辑区滚动和三态波纹是独立改动。

代码从 `Zhongzhou-Goose@d9f53b63e955b151bb4ad981c5240a457e03f351` 到 `035920090e3fa4f9f4416901025eae435baee233`，六笔线性提交共变更 56 个路径。末提交的 Git tree `882514c6bba1e447aba95e8c28aeb0f90b048ccf` 与分类前记录一致。文档由 `docs@1d80893efd704327213702e77a02c7e92e862295` 到 `766243349d2364cf494c200bf58cfb3358d872a3` 的三笔功能说明覆盖；[逐提交映射](./commit-map-2026-11-29.json)登记每一笔的完整 SHA、真实改动路径与现行页面。本页不将提交整理视为重新构建、正式发布或远端 CI 的结论。

| 分类 | 代码提交 | 现行说明 |
| --- | --- | --- |
| 键面图标 | [`dfa108a35f`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/dfa108a35f30d410667ba2cf5de365ce0b34e747) | [图标主题](/features/theme/icon-themes)、[主题编辑器](/features/theme/theme-editor)、[正确性契约](/maintainer/implementation/correctness-contracts) |
| 三态波纹 | [`dc72e349aa`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/dc72e349aafd4fd2ddb6a5e045e1cb519cad744c) | [主题编辑器](/features/theme/theme-editor)、[设计契约](/maintainer/implementation/design-system) |
| 上下滑互换 | [`2ee1ddae33`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2ee1ddae33d55d64127096902ffa0b1d0429e850) | [布局编辑器](/features/editor/layout-editor)、[滑动操作](/features/keyboard/swipe-actions)、[正确性契约](/maintainer/implementation/correctness-contracts) |
| 宏键方向分组 | [`f43e40d266`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/f43e40d2668af78033f91d6ec6825bf9f63d4b62) | [宏键编辑器](/features/editor/macrokey-editor)、[布局编辑器](/features/editor/layout-editor) |
| 固定预览与标题栏 | [`dbf52cb253`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/dbf52cb25378124b81c4c69aee85e824f4b130ba) | [布局编辑器](/features/editor/layout-editor)、[正确性契约](/maintainer/implementation/correctness-contracts) |
| 编辑器设备回归 | [`035920090e`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/035920090e3fa4f9f4416901025eae435baee233) | [布局编辑器](/features/editor/layout-editor)、[宏键编辑器](/features/editor/macrokey-editor)、[正确性契约](/maintainer/implementation/correctness-contracts) |

## 验证范围

以下是分类提交**之前**的本机构建，均以 `d9f53b63e955b151bb4ad981c5240a457e03f351` 为起点。表中均为 `fx`、`x86_64`、Debug；APK 栏为 SHA-256。每行的数字只对应本行的构建，不相加，也不将旧包的截图当作后一个包的设备验收。

| 构建 | 主 APK / AndroidTest APK | 实际执行 |
| --- | --- | --- |
| 键面图标，早期组件 | `7a29c3d4d8909806664082bd1ea5b335376592cd29d8cf6c6c14b34255617857` / 未使用 | 14 类、163 项 JVM 通过；图形用例为 Robolectric，不是设备画面。 |
| 水彩键面，首轮设备 | `fc53e8def7c1278a5739a16903f3f25603f1572d7bec74f86c1c6d48a786c29c` / `728e3ba4c54bcccc00a660ec678e999a0d0344ed27f52e192686316a11fa8168` | 真实输入法用例 1 项通过。此时尚无副标签显隐对照。 |
| 水彩键面，审阅后复测 | `2f3a534ac8a56cd42d24cc80255a599e044a7b98b057dbcaac6934b39cb25855` / `c08d8b7882feb8f8f4f84a4a15829d42cb74e695513a443a2959558152af7bd1` | 14 类、170 项 JVM 通过；核对安装包字节后重新执行真实输入法用例，1 项通过。 |
| 布局编辑器及三态波纹 | `19f90b2e61f885db8f8685a022fa9126788cd9b6482e6ca004bb86f0ba780b18` / `f2416af06f9ef9aec06521424389046bea092e8e9363b7f2e060fb3f8e72efe5` | 24 类、350 项 JVM 通过；真实编辑器和真实输入法各 1 项通过。输入性能工具的 133 项 Python 单测通过，未做设备性能采样。 |

三轮目标 JVM 报告的失败、错误及跳过均为零。早期组件、水彩复测、编辑器及波纹的工作副本改动清单 SHA-256 依次为 `4b6fe85a25895f20d15e77dbe34157801fb4db3024632036bdc4983ebe24d256`（26 个文件）、`6069d5b3b6cfd39c5d094293a02889a306b2061b6273713affeef109e751210f`（28 个文件）、`70aba5886f6ff0e9cf34caa17f30bed6eaeafbceb87e4c663fc92d631a55b9b6`（56 个文件）。后两轮主包均通过 APK 白名单和匹配本次构建输入的链接审计。这些结果不代表其他 ABI、Android 版本或 Release 包已验收。

## 设备观察

设备为 AOSP API 35 模拟器，1080×2280、440 dpi，使用三键导航；未验证手势导航下的系统返回或取消。这里的「真实输入法」指系统实际展示的 `InputMethodService` 窗口，不是物理手机，也不是网页预览。

- **键面图标**：`ThemeLabelsDeviceTest#bundledKeyFaceIconsInTheRealIme` 对照大同 18 键和 Sandy 随包布局。大同八个共键的 16 个字母与 Sandy 同名单字母只做平移，不缩放；在三种深色阈值下，48/48 组主笔画边界与像素掩膜一致（如 `W` 44×39 px、`E` 24×38 px）。不将装饰点、键帽或副标签计算为字形。实际点按 Sandy 的 `?123` 后显示自定义数字盘；在顶行逐个隐藏 `1/7/8/9/0` 的副标签，变化像素数与对应字形掩膜逐项相符。
- **布局编辑器**：真实窗口中向上滑动属性列表，应用标题栏收起，编辑区在此设备多出 176 px（64 dp），系统状态栏保留；继续滚动时预览位置不变，仍可点选下一键。从列表中段反向滑动能重新看到保存入口。单键及整行菜单、上下划分组与动作摘要、一次撤销整行，以及未显式保存时原布局文件字节不变，在同一个用例核对。
- **按键波纹**：高对比测试主题将键内外区分开。每种模式均保留按压前样本及五帧；键外变化采样点的最大数分别为 `None=0`、`KeyOnly=0`、`Spread=14265`，其中指定键间空隙的最大值为 2430。`None` 仍有静态按压高亮。设置页的三项选择菜单也已实际打开。

## 限制与复核

第一次尝试在水彩最终包上复测时，前台窗口和默认输入法已改变；该次在安装和切换之前停止，未计为通过。待设备交回、重新记录基线后，才完成表中最后一次水彩验收。早期波纹夹具曾因临时主题未就绪失败，并短暂留下设备加密区的测试偏好；确认凭据加密区原选择仍在，按正常启动路径恢复，并加强夹具就绪和两处偏好的独立恢复。编辑器取图和短窗口测试修正后重新验证；未以失败样本或旧帧代替最终结果。最终两项用例前后，既有布局文件清单、六项系统输入法设置与 22 处所检凭据／设备加密偏好（含缺项）一致；未清空设备、覆盖用户方案或修改剪贴板。
