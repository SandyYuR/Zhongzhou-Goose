# 2026-12-31 网格键盘布局与键盘结构

[代码 PR #157](https://github.com/SandyYuR/Zhongzhou-Goose/pull/157) 从辅助选择栏预览直选提交 `bf344edcc08876ca57f652b3463109c058160fe8` 开始，网格功能提交为 [`556cb05b8`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/556cb05b815a38ac8a693fcd575567b06d669b5a)。首轮和实际布局复测使用功能提交前的本地工作树。

[文档 PR #158](https://github.com/SandyYuR/Zhongzhou-Goose/pull/158) 的初始工作树基于辅助选择栏手册 `7e2e4391966cca4f2904f66aef36a0d35ad68d83`。开 PR 前变基到 `docs` 的 `6482694265a1a8aaf4b0896faa69b1f6d9a9c688`，保留辅助栏合入记录，网格说明提交为 [`43a1f8622`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/43a1f86222d49858aac192c7cfd24e900313f19c)。

## 行为核对

- 普通键盘、数字层和分体排列可混用普通行与显式网格。布局读取、编辑预览和导出共用区段转换。文件格式与示例见[网格键盘布局](/features/editor/layout-editor#网格键盘布局)。
- 每个跨格按键对应一个实际视图，预览沿用源按键索引。侧栏容量按主键区的物理行数计算，T9 功能键默认高度取末行实际占比。辅助栏沿用独立的选择位置和草稿。
- 结构页保留普通行的平移、排序和行设置，网格按空位放置或交换按键。对象行按原始份数编辑，自动键分享剩余份数。输入统计的热力图保留网格中各按键的纵向位置。

## 首轮本地验证

- `:app:testFxDebugUnitTest` 生成 571 份 JUnit 报告。`tools/check-junit-results.py` 核对 4,894 项测试，失败、错误、跳过均为 0。覆盖混排预览、跨格命中、侧栏功能键与热力位置、结构页拖动和取消、行权重以及布局导入和重载。
- `:app:lintFxDebug` 完成，0 个错误，864 个警告。`:app:assembleFxDebugAndroidTest` 构建通过。新增的 `AuxBarT9SettingsUiTest.gridAndAuxiliaryKeysKeepSeparateSelectionAndDraftState` 覆盖跨行键与辅助功能键之间切换、编辑后撤销的场景，待设备执行。

`:app:assembleFxDebug` 生成两个架构的调试包。两个包均通过 `tools/verify-direct-rime-apk.py` 和 `tools/audit-direct-rime-link.py`，链接审计使用此次构建的 `app/.cxx` 与 `native/rime-sdk`。

| 架构 | APK SHA-256 |
| --- | --- |
| arm64-v8a | `a23d17cd9d24356f04a27cf59535d5f3f8487f327f945d6f93af74d5b75c419f` |
| x86_64 | `f3b156ae9c476ff59e918c3f97bb201cf6acc0883ce0a677c5ada474fc5ec904` |

## 实际布局与结构页复测

Foxy 的 `cc_grid_4` 主键盘为 48 列 15 行。将 `ascii_mode` 条件展开为 `rime.default` 和 `rime.abc`，逐键核对两个模式的 194 个按键，各自覆盖 720 格。数字盘为 5 列 4 行，共 19 键，回车跨两行。Foxy 文本编辑底栏用普通行表示，含七个等宽位置。收起键使用 `hide_keyboard`，语言键点按使用内置中英文切换，上划保留原快捷键。「小狐狸」把按住和松开的选行动作合并为一次长按宏。

- 真实样本经严格导入、编辑器导出和重载后，布局项一致。Robolectric 以 1080 × 682、2280 × 529 两种键盘尺寸切换中英文，逐格验证 2,880 个中心点均命中预期按键。
- 转换件的 SHA-256 为 `aba7874c25d23d1026862926a0f3a540423fc7d1ebf6a01553a9785fabe58ad0`，与模拟器文件一致。首次在单个用例内连续创建所有按键表单时，测试 JVM 堆内存耗尽。改按每批 12 个键分别释放页面后，核对了注音层 79 个、英文层 120 个无字宏键的表单保存值，位置、跨度、点击和上下划动作均保留。底栏隔位的文字、背景和阴影透明，点击宏为空。包含本地样本用例的定向测试共 177 项，失败、错误和跳过均为 0。引用本机样本的测试单独保存。
- 在 API 35 的 x86_64 模拟器上，用应用内键盘测试面板实测中英文切换、`qQ1!qQ`（含无字窄键点击与上划）、数字输入 `159`、ABC 返回、下划进入文本编辑、长按选行与收起键盘。未切换注音方案验证组字，剪贴板写入动作未执行。
- 结构页普通键与网格单格均以 48 dp 为基础边长。复测时在 1080 像素宽、默认字号的竖屏上，普通行可完整显示 Q 到 Y 六个键的标签、类型和权重。网格核对了横向滚动、无字键跳转、数字盘五列和跨行回车，文本编辑底栏核对了预览。辅助栏设备用例、拖动取消及保存重开仍待单独设备验收。
- 修复结构页按文字基线排列造成的 3 像素偏差。最终包按网格顶边排列，模拟器上前两组 3×3 按键与相邻三枚单格键的上下边界分别为 1349–1767、1778–2196 像素，两侧一致。
- 复测工作树的 `:app:testFxDebugUnitTest` 生成 571 份报告，4,898 项通过，失败、错误和跳过均为 0。Lint 为 0 个错误、864 个警告。Debug 和 AndroidTest APK 构建通过，两个架构的 Debug 包均通过 APK 与链接审计。模拟器覆盖安装后核对了 x86_64 包摘要。

| 架构 | 复测 Debug APK SHA-256 |
| --- | --- |
| arm64-v8a | `b992fb58892a24c1d79e1913073e3d07a02d40291c4206b1436661da14db5f37` |
| x86_64 | `37118b6209bc43ee19bb1cdb3daaa73672cb3d2a0b99bfb0ecea2a3f8d37e973` |

## 布局 skill 与混排示例

[`691068d38`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/691068d38555c621a790e524edda5d68c9c41cad) 更新[随包布局 skill](https://github.com/SandyYuR/Zhongzhou-Goose/blob/691068d38555c621a790e524edda5d68c9c41cad/app/src/main/assets/assistants/layout/SKILL.md)、系统提示和示例回归。手册的[混排示例](/features/editor/layout-editor#混排示例)与 [`05-mixed-grid.json`](https://github.com/SandyYuR/Zhongzhou-Goose/blob/691068d38555c621a790e524edda5d68c9c41cad/app/src/main/assets/assistants/layout/examples/05-mixed-grid.json) 的 JSON 逐字一致。示例包含普通数组行、4 列 2 行的显式网格和对象行，覆盖跨行回车、跨列退格、可点击的无字键、空槽及自动权重。

- 本机 skill 与仓库清单的 15 个文件按统一换行后计算的 SHA-256 一致。`tools/sync-layout-assistant-skill.py --check` 和指定技能源的核对均通过，同步工具的 16 项测试通过。
- 本机脚本校验了 9 篇 Markdown、226 个链接、166 个锚点和 6 份 JSON。前 5 份示例通过网页编辑器函数检查，第 6 份单独检查网格占位、动作和权重。
- 布局助手相关定向测试 197 项通过。`LayoutAssistantWorkspaceTest` 对六份示例执行严格导入、条目校验和导出重载，并按示例名读取新文件。更新网格中 `keys[0]` 的回车底色时使用 `row: 1, column: 0`，保留文件中的坐标 `(3,0)` 和跨行高度。用 `replace_rows` 从普通行创建网格的提案被拒绝。
- 最终资源通过 `:app:verifyAssistantAssets`。`:app:testFxDebugUnitTest` 生成 571 份报告，`tools/check-junit-results.py` 核对 4,898 项测试，失败、错误、跳过均为 0。`:app:assembleFxDebug` 和 `:app:assembleFxDebugAndroidTest` 构建通过。

打包时 HEAD 为 `556cb05b8`，工作树包含上述 skill 提交的改动。两个 Debug 包均通过白名单和链接审计，解包核对的 17 个布局助手资源（15 个清单条目、清单文件和系统提示）与仓库逐字节一致。模拟器上的输入与结构页验证使用上一节列出的 x86_64 包。

| 架构 | 更新 skill 后的 Debug APK SHA-256 |
| --- | --- |
| arm64-v8a | `86f9e1c4ba84b610ce159e70e97613db3c05ab7fcf14292a9f8c2ee87353fc8f` |
| x86_64 | `ac2907d7e8074411709e7f36f468006a1570098a30941eec1ae99fef6b56b484` |

## 顶部预览拖动网格键

[`163c5793a`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/163c5793a0b7b5fbf7dbb84cc1e0fcd8c00e7ac6) 让[顶部预览与结构页](/features/editor/layout-editor#网格键盘布局)共用网格落点判定。该版预览按渲染后的行列边界定位，在同一网格内高亮能放下整枚按键的空位或可以交换的目标键。移动和交换只改左上角坐标，保留各键跨度、动作与数组下标。各次代码提交与对应手册页见[提交映射](./commit-map-2026-12-31-grid-keyboard.json)。

- 加入拖动逻辑和回归测试后，`:app:testFxDebugUnitTest` 生成 571 份报告，4,900 项测试通过，失败、错误和跳过均为 0。`:app:lintFxDebug` 报告 0 个错误、864 个警告。
- 补齐工作区与随包 skill 的预览操作说明、系统提示后，资源校验与 94 项定向 JVM 测试通过，失败、错误和跳过均为 0。两份 skill 的 15 个清单条目摘要一致，链接、锚点、6 份 JSON 示例和同步工具 16 项测试通过。
- `:app:assembleFxDebug` 和 `:app:assembleFxDebugAndroidTest` 构建通过。打包时 HEAD 为 `691068d38`，工作树包含本次拖动提交的改动。两份 Debug APK 均通过白名单和链接审计，包内 17 个布局助手资源与仓库逐字节一致。

| 架构 | 预览拖动复测 Debug APK SHA-256 |
| --- | --- |
| arm64-v8a | `335fa1c9697c36fcc973e80995653f11e6cb2e20a93f6c7db215c53012550e00` |
| x86_64 | `66c9cc0af0db333521a23bb6e389861169a5b982bc580286d32fe1a88d62415f` |

在 API 35 的 x86_64 模拟器覆盖安装并核对包摘要后，用 `cc_grid_4` 验证了以下操作。

- 英文层长按 W 拖到 Q，两键交换位置。撤销后，拖到夹在两键之间的无字窄键或移出预览再松开，均保留原布局。
- 数字盘草稿从 5 列临时扩到 6 列。把回车拖到第 3 行第 6 列后，预览和结构页都显示回车跨第 3、4 行，第 5 列原位出现两个空槽。撤销、重做均生效。将回车的左上角拖到最后一行时，越界放置被取消。
- 撤销全部临时修改并退出后，布局文件 SHA-256 与上文转换件一致。本轮设备复测覆盖编辑草稿和撤销，保存后重开及 AndroidTest 设备用例仍待验证。

## 2027-01-01 横向让位与越界暂存

[`63140e636`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/63140e636e6812196162e404756c607db17def4d) 将[网格拖动](/features/editor/layout-editor#拖动网格按键)的默认操作改为横向插入。顶部预览和键盘结构页共用一套占格计算。提起的按键保留跨度，在它覆盖的各行推开邻键。横向越界时，编辑器把临时坐标与可写入文件的布局分开保存。右上角的「网格拖动时交换按键」可以切换为两键交换。

- `:app:testFxDebugUnitTest` 生成 571 份报告，4,917 项通过，失败、错误、跳过均为 0。覆盖拖动过程、无字窄键、跨行推移、同排回填、越界恢复和历史记录预算。`:app:lintFxDebug` 报告 0 个错误、869 个警告。
- `:app:verifyAssistantAssets`、工作区与随包 skill 的 15 个清单条目、227 条链接、167 个锚点、6 份 JSON 示例和 16 项同步工具测试均通过。
- `:app:assembleFxDebug` 和 `:app:assembleFxDebugAndroidTest` 构建通过。构建时 HEAD 为 `163c5793a`，工作树包含 `63140e636` 的改动。两个架构均通过 APK 白名单和链接审计，各包内 17 份布局助手资源与代码树逐字节一致。

| 架构 | 横向重排复测 Debug APK SHA-256 |
| --- | --- |
| arm64-v8a | `f1b8e7194835e9bdf396f2111c0954cc79133ee5a1ceb38ddeac4afbea6ab2ae` |
| x86_64 | `082428fba26a5d9a08590c95065971ddc1afae88c5794960820e92f4923e3739` |

在 API 35、x86_64 模拟器上覆盖安装并核对 APK 摘要，使用 `cc_grid_4` 的临时编辑草稿复测。

- 英文层将 Q 拖到 R 中央，`Q W E R` 变为 `W E R Q`。逐键比较 194 枚键的预览位置，只有这四枚移动。勾选交换选项后，同一手势只交换 Q 与 R。将 `24×3` 空格拖到左端，只移动空格、收起键和语言键。
- 数字盘将跨两行的回车拖到 `9` 左侧，`9` 和小数点同时向右让位。将回车拖入第一行，松手前已出现整圈红框，斜杠和退格键分别挤出第一、第二行。先拖回斜杠时红框仍在，再把退格键放回空槽，红框消失，保存按钮启用。
- 分别从预览和结构页把 `1` 拖到 `5` 前，退格键留在第二行的临时第六列。把它拖入第一行的空槽后，两条操作路径得到相同的 19 枚键位置。撤销和重做能往返越界状态。
- 撤销全部操作后，原文件 SHA-256 仍为 `aba7874c25d23d1026862926a0f3a540423fc7d1ebf6a01553a9785fabe58ad0`。本轮设备验证覆盖编辑草稿，保存重开、旋转重建和 AndroidTest 设备执行仍待验证。

## 2027-01-01 同排大小键让位与越界点选

[`2dbd6f16b`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2dbd6f16bbce10978df7937128efc94a27a44866) 取消了同排拖动时只移动等大字母键的特殊处理。现在[拖动网格按键](/features/editor/layout-editor#拖动网格按键)时，夹缝里的小键逐枚参与让位。出现红框后，顶部预览和结构页均可按显示位置点选当前网格中的按键，修改键面和动作。越界键也能作为插入目标。多出来的列只供调整，空白处不接受放置。

在 API 35、x86_64 模拟器上覆盖安装本次 Debug 包并核对摘要。使用 `cc_grid_4` 的临时草稿复测了以下操作。

- 默认层将「ㄆ」拖到「ㄐ」中央，英文层将 Q 拖到 R 中央。逐键对比两层各 194 枚按键的屏幕位置，两次均移动了 4 枚大键与 9 枚夹缝小键。英文层的字母顺序为 `W E R Q`。
- 将「ㄆ」拖到同排夹缝中间的小键上，起始行下移一格，预览出现红框。单击右侧越界区的第 84 键（无字）和第 60 键（`]`），都打开了对应的宏键表单。临时修改第 60 键的标签后，将「ㄆ」拖回空位。194 枚键恢复原位，标签保留，红框消失，保存按钮启用。撤销可分别恢复越界位置和原标签，重做能重新应用标签。
- 连续移动「ㄆ」、窄键 Q 和「ㄧ」，在预览中选中越界的第 108 键，再从结构页点选第 51 列的第 72 键。继续将 Q 拖到该越界键后方，撤销每一步都能回到相应的 194 枚键位置。退出测试时已恢复默认层、无未保存修改，布局文件与上批摘要一致。

全量 JVM 测试共 571 份报告，4,921 项通过，失败、错误、跳过均为 0。Lint 为 0 个错误、869 个警告。`:app:verifyAssistantAssets` 通过，工作区与随包布局 skill 的 15 项清单一致，检查了 227 条链接、167 个锚点、6 份 JSON 示例和 16 项同步工具测试。

构建时 HEAD 为 `63140e636`，工作树包含 `2dbd6f16b` 的改动。Debug 与 AndroidTest APK 均构建通过。两个架构的 Debug 包通过白名单与链接审计，每包的 17 份布局助手资源与代码树逐字节一致。本批设备操作使用编辑草稿，保存重开、旋转重建及 AndroidTest 设备执行待验证。

| 架构 | 大小键重排复测 Debug APK SHA-256 |
| --- | --- |
| arm64-v8a | `e1c2ee86f7db7eb9450d7b29ba2ec7ff280156492db218c9e24ac7a1c12af4be` |
| x86_64 | `c190af1791065535a8ee65500e77488b69ce8926f9441bbf57382738ed7d93a1` |

## 内置套装复测

2027-01-01，[`a915a2df5`](https://github.com/SandyYuR/Zhongzhou-Goose/commit/a915a2df519a2831d08856c57c073241cafbc1bd) 加入[内置套装 cc_grid_4](/features/editor/layout-editor#cc-grid-4-网格套装)，同步[布局 skill](https://github.com/SandyYuR/Zhongzhou-Goose/blob/a915a2df519a2831d08856c57c073241cafbc1bd/app/src/main/assets/assistants/layout/SKILL.md) 和提案校验。构建时 HEAD 为 `2dbd6f16b`，工作树包含本次提交的改动。[布局原件](https://github.com/SandyYuR/Zhongzhou-Goose/blob/a915a2df519a2831d08856c57c073241cafbc1bd/app/src/main/assets/bundled/keyboard_layouts/TextKeyboardLayout.cc_grid_4.json) 的 SHA-256 为 `aba7874c25d23d1026862926a0f3a540423fc7d1ebf6a01553a9785fabe58ad0`。

- Robolectric 在 API 30 和 35 验证首次补装、同名且等长的用户改版文件保护与套装选择。内置套装通过严格导入、导出和重载。默认层和英文层各 194 键、720 格，数字盘 19 键，文本编辑底栏 7 键。
- 审阅修复了错误嵌套的网格被当作普通行、空对象行阻断回退、删除高度来源键后丢失区段高度、普通行拖动取消与权重冲突等问题。对象行提案按最终整行校验剩余权重。热力布局超出 128 键或 32 个逻辑行时改用频次图。
- API 35、x86_64 模拟器已有同名套装。首包首次打开英文层时发生输入分发超时，主线程栈显示逐个键面解析字体目录。改为每批键盘初始化一次字体环境，并移除重复的预览重建。`TextKeyboard.reloadLayout` 首次构建的单次日志分别为修复前 5,400 毫秒、修复后定向构建 738 毫秒、最终包 349 毫秒。最终包首次打开仍记录到 39 帧跳帧，本次复测未再触发无响应。
- 最终包覆盖安装后，当前套装仍为 `cc_grid_4`。在 `rime.abc` 将 Q 拖到 R 中央，逐键比对确认 4 枚字母键和 9 枚小键移动，撤销后 194 枚键全部回位。将 Q 分别拖到零基坐标 `(3,10)` 和 `(23,10)`，底栏超出 6 列和 14 列。红框内保存禁用，单击右侧越界的「小狐狸」打开第 194 键的宏键表单。两次将 Q 拖回 `(0,3)` 后，红框均消失，全部按键位置与测试前一致。退出编辑器后文件摘要一致。
- 定向 JVM 测试 401 项通过。全量 571 份报告、4,937 项测试，失败、错误、跳过均为 0，含 `CandidateBroadcastTest`、`CandidateRenderingStateTest`、密集网格字体目录查询及宽键回位回归。Lint 为 0 个错误、869 个警告。`:app:verifyAssistantAssets`、Debug 与 AndroidTest APK 构建通过。
- 工作区与内置布局 skill 的 15 项清单一致。9 篇 Markdown、238 条链接、178 个锚点、6 份 JSON 示例和 16 项同步工具测试通过。两个架构的 Debug 包均通过 APK 白名单与原生链接审计，每包 17 份助手资源和内置布局与代码树逐字节一致。
- 本机设备验证使用已有数据和临时编辑草稿。前端 AndroidTest 设备套件、保存重开、旋转重建、注音方案组字及剪贴板写入仍待独立验证。

| 架构 | 内置套装复测 Debug APK SHA-256 |
| --- | --- |
| arm64-v8a | `76d444b7a88ab4a9e495fd129df541cf873fd8ed7da7a6f673d9a1afeecd1fb0` |
| x86_64 | `cf8f86cdb481089f1e1fc112e1f2fd777db10172381aac7996dbc03640f31d37` |
