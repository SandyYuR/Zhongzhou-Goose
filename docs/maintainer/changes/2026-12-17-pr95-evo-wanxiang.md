# 2026-12-17 PR #95：EVO 引擎、万象资源与构建

本页按主题归并 PR #95 在 2026-12-10 至 12-17 的引擎、万象资源、部署、键盘与构建核对；输入外观、更新页和 CI 验证见[预编辑、外观、更新页与 CI](./2026-12-17-pr95-input-ci)。各轮原始来源提交、文件清单与阶段基线保留在[合并提交映射](./commit-map-2026-12-17-pr95.json)。页面在文档分支 `docs` 提交 `c2ff1bd05` 之后整理收拢。[代码 PR](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95)

## 提交演进

| 日期 | 核对分支头 | 基线与变化 |
| --- | --- | --- |
| 2026-12-10 | `f693e4966d6699c559ae65b2e50bf5d3d44a8032` | 基线 `ab47f1854bfcebd47697cdb58a14c56e2f9d37d6`，文档基线 `f9058a5fb4a8805d5af50ca1b793a05e62477ac5`；31 个提交。 |
| 2026-12-11 | `c7acba0a9643d8c752fe3b5c83433354d2836c05` | 原 31 个提交重放到 `284ced4b239722fc63ced5bca922f679722a5a04`，变基结束点为 `933696e059029aa6c7a9a5f4720cdf180b64de4d`。 |
| 2026-12-12 | `06a2b039b7efea71f469983bd719eb2d027741b0` | 基线 `22f241b71b705d58620166214349691f5827aed2`；`c7acba0a9` 对应重放提交 `39f20c7499b1fcde93312c7246a076eb21b27a89`。 |
| 2026-12-13 | `b51adbccf5df8090aac761af3ac61ec08c509b2d` | 从 `22f241b71` 变基到 `c7cb869ff9e6496fb505635f466c033c916cdc0f`；45 个提交重放后为 `0b17433c512bda253527a15793015a3d1f740062`，随后调整构建来源。 |
| 2026-12-14 | `9bb17a5a81a44b9524c69e46ad06868cf1c911ec` | 基线 `c7cb869ff`；47 个提交归并为 9 个，再单独增加 APK 筛选状态恢复。 |
| 2026-12-15 | `f84326c7d35235dc81edcc69e81eb1bb167cca71` | 核对区间 `934029fda9585bbafc3b299036bb54c85acc597d` 至 `f84326c7d`；验证范围见[界面与 CI 记录](./2026-12-17-pr95-input-ci)。 |
| 2026-12-17 | `f1ba7cccd4e365e7245cc49c7de25b7f0dd7feb6` | 从 `f84326c7d` 变基到默认分支 `bb40a7307e31f5e56c8a402f24b168129d399104`；17 个原提交中 1 个变空丢弃，16 个重放后新增 4 个万象移植提交，共 20 个。 |

## 引擎、方案与构建来源

| 阶段 | 万象 IME 版本 | librime-evo | lua（LuaJIT） | octagram | Android 依赖归档 |
| --- | --- | --- | --- | --- | --- |
| 2026-12-10 | v0.1.17 | `967b62dc14db3ca77d70d222c36efcda839cb504` | `a7d42f48b23ba86ae741e7bfec2bdbc834f95d48` | `a7113fe0a5302e06ff04da3623b8191468d193d3` | 未在本页记录 |
| 2026-12-11 | v0.1.18 | `bce79f0b7ed124c3079364bcb13ac318efcbab49` | `a7d42f48b23ba86ae741e7bfec2bdbc834f95d48` | `35753590753a2ba686422ba7a3a37883f6a70bc2` | `android-sdk-20261210-1` |
| 2026-12-12 | v0.1.20 | `1ca9aa0a02eb2add3a8ad5da2d7b7445bc1944d5` | `a7d42f48b23ba86ae741e7bfec2bdbc834f95d48` | `35753590753a2ba686422ba7a3a37883f6a70bc2` | `android-sdk-20261211-1` |
| 2026-12-13 本轮 | v0.1.22 | `898ec5c95d60891ed41ee8957a2bc5989503e1cd` | `a7d42f48b23ba86ae741e7bfec2bdbc834f95d48` | `35753590753a2ba686422ba7a3a37883f6a70bc2` | `android-sdk-20261211-1` |

- 内置槽随 APK 更新；用户可在「引擎变体」核对实际打包的来源，外部引擎仍使用其授权和绑定的工作目录。万象 EVO 方案、主词库、附加词库与 DLM 由升级器按需安装。万象 IME 正式包方案快照为 `48f7e10265acb00a93e6af5ccdbdf9c2d59fa4d0`，中州鹅更新器从 EVO 方案分支取得九键规则、Lua 和词库。[上游构建](https://github.com/amzxyz/wanxiang-ime/actions/runs/48580019785/job/149270899318) · [引擎维护](../engine-update) · [组合更新](/features/rime-scheme-updates#万象-evo-组合更新)
- 2026-12-11 起 SDK 清单声明内置日志后端，主机和 APK 根据实际头文件启用日志回调；敏感编辑器保留隐私学习策略，切换回普通编辑器时恢复其方案选项。
- 2026-12-13 起在线源码构建在开始时读取 `amzxyz/librime-evo`、`amzxyz/librime-evo-lua`、`amzxyz/librime-evo-octagram` 的 `main`，同一次 CI 的各个 ABI 共享一份提交清单，后续在线构建会重新查询上游。复建时从 APK 提取 `assets/bundled/evo-release.lock.json`，传给相应代码版本的 `-PevoSourceLock`；专用性能对照使用仓库内固定的参考清单。[解析脚本](https://github.com/SandyYuR/Zhongzhou-Goose/blob/b51adbccf5df8090aac761af3ac61ec08c509b2d/tools/resolve_evo_sources.py) · [在线构建、离线复用与复建方法](/maintainer/engine-update#内置-evo-与发布来源)
- v0.1.20 更新用户词库事务、组句权重、邻键纠错和小键盘识别；2026-12-13 核心进一步更新组句次选评分、邻键纠错升首和多会话共用用户词库的造词行为。[核心差异](https://github.com/amzxyz/librime-evo/compare/1ca9aa0a02eb2add3a8ad5da2d7b7445bc1944d5...898ec5c95d60891ed41ee8957a2bc5989503e1cd)

## 资源、安装与部署

- 资源页读取实际编译配置的类型和标签，管理词库、Rewrite 数据与辅助码的目录、挂载、启停和删除。EVO 附加词库原样安装，可选挂到 `$wanxiang` 的 `packs`。同名资源复用既有路径，在一笔事务内完成保护检查、安装、部署和结果核验；其他万象版本保留各自的转换规则。
- 普通部署保留可复用资源，遇到时间戳未前进的配置改动时按内容指纹失效有源的编译配置；普通部署发现配置内容改变且恢复时间早于或等于有源编译输出时，会清理有对应源文件的编译 YAML。源文件比上次记录及编译结果都新时由 Rime 进行增量部署，单纯修改时间戳会复用编译结果；显式干净部署单独确认目录。[使用说明](/features/rime-enhancements#词库管理与重新部署)
- 资源目录显式刷新失败后，普通重试重新扫描磁盘。通用安装已接收 `resource_imports/manifest.json`；方案改名或移除构建资源后，词库管理顶部和工具栏资源库均可查看并解除失效挂载。部署事务移除旧补丁列表中的对应引用并更新清单，保留导入文件及其他挂载；多项失效挂载支持逐个解除并在清完后恢复完整部署，失败时恢复补丁和清单。辅助码先核对现用数据，再还原原文件。[失效挂载审阅](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95#discussion_r4896642413) · [资源管理契约](/maintainer/implementation/correctness-contracts#构建资源挂载)

## 输入、键盘与万象移植

- 默认分支切换为内置 librime-evo 后，键盘增加九键与 14 键的左侧拼音续筛和预编辑分段着色；共键支持左右划与长按滑选，符号盘记住来源键盘和最近使用记录；方案设置按行读取，过期操作会提示重开列表；EVO 原生候选操作分别处理手动排序和自动调频。[候选与拼音侧栏](/features/candidate-window) · [共键](/features/keys/macro-key#共键字母) · [方案设置](/features/rime-enhancements#输入类型-evo-方案)
- 万象九键长按先显示该键的字母，然后显示数字预设或用户配置的弹出字符；左上分词键点击向当前方案发送普通 `1`，下滑直接输入 `1`。万象数字盘支持全局选择，EVO 套装内的「数字」条目可独立编辑，两处共用随包交付的数字布局。左侧运算符在组字时可用，单字符通过既有按键队列交给 Rime；已有套装按原版长度及 SHA-256 匹配升级。[布局与数字盘](/features/editor/layout-editor#内置布局) · [九键分词](/features/candidate-window#九键与-14-键拼音侧栏)

对照 `amzxyz/wanxiang-ime` 近期提交，2026-12-17 新增以下四项移植，各为独立提交：

| 上游提交 | 本分支提交 | 适配内容 |
| --- | --- | --- |
| [`bcaa9aeb6`](https://github.com/amzxyz/wanxiang-ime/commit/bcaa9aeb6a244978dd010db7fa66d63cce1640c3) | `cf7a34c8a` | 虚拟大小写由输入法服务保存一次/锁定状态，键盘挂载时恢复；切换 Rime 中英状态复位虚拟大小写和宏锁，物理 Caps Lock 不变；一次 Shift 跨布局保留。本仓库 `InputMethodEntry` 没有 `schemaId`，`KeyboardLanguageModeTracker` 以子模式图标的 `fcitx-rime:` 前缀区分占位符，并同步更新删除 `clearCapsStateOnAll` 后的性能测试。 |
| [`55bb9e1f6`](https://github.com/amzxyz/wanxiang-ime/commit/55bb9e1f6c6e0dee12f4bdfca800ff47abffd4fc) | `e25ef1ae8` | EVO 模型优先从 CNB 发布地址下载，失败回退 GitHub LTS；两来源使用独立续传检查点，禁止跨来源拼接。下载后先校验 DLM 文件头，失败时清理不兼容文件并转为不可复用错误。 |
| [`3140a9347`](https://github.com/amzxyz/wanxiang-ime/commit/3140a9347081256e436abf5e0e3ac8ca14430a6f) | `3f4609d62` | 续传前校验已保存字节和总大小，未校验完整文件只重验末字节；验证器或总大小变化时重新下载；同源瞬时中断优先重试，后台任务最多重试 5 次；Android 31+ 前台提升受限时保留分片重试；失败任务仅在目标与选择完全一致时复用检查点，空间不足保留已下载分片。 |
| [`cb61d76f5`](https://github.com/amzxyz/wanxiang-ime/commit/cb61d76f5623f9e72d5c2fc4a3ef87dfc20ea222) | `f1ba7cccd` | 词库管理一次选择最多 128 个资源文件，校验重复名称（不区分大小写）后整批暂存；同一请求生成一个 payload 与 manifest，统一挂载和部署；辅助码仍限一个文件，替换现有资源时保持单选。 |

## 变基与冲突取舍

2026-12-14 将原有 47 个提交归并为 9 个，依次覆盖 EVO 引擎、分段预编辑、方案切换与设置、符号面板、键盘布局、组合更新、资源安装事务、部署和 CI；第 10 个提交单独处理应用更新页的 APK 筛选。

| 阶段 | 分支头 | PR 提交数 | 全部历史 / 第一父链 | 距最近标签的提交数 |
| --- | --- | ---: | ---: | ---: |
| 整理前 | `b51adbccf5df8090aac761af3ac61ec08c509b2d` | 47 | 3014 / 2939 | 57 |
| 按功能归并 | `de125b0e2c9d0a694a342ed28dfca2da33c97adc` | 9 | 2976 / 2901 | 19 |
| 增加筛选状态恢复 | `9bb17a5a81a44b9524c69e46ad06868cf1c911ec` | 10 | 2977 / 2902 | 20 |

整理前和归并后的 Git 树均为 `5afff074c72cd28ef4027c0fe9b7035cacdb3b0a`，`git diff --exit-code` 返回 0；第 10 个提交只改动 `UpdateCheckActivity.kt` 和 `MaterialSettingsPagesTest.kt`，文件树为 `b2593463164ab15a32b7a59ce4a6e2f8bce81280`。归并改变了 `git describe` 的版本名距离和提交号，但三个阶段提取的首个版本段均为 `0.1.3-983-g22f241b71`，更新器数字比较结果相同；四种 ABI 的 `versionCode` 为 111 至 114。[版本比较](https://github.com/SandyYuR/Zhongzhou-Goose/blob/9bb17a5a81a44b9524c69e46ad06868cf1c911ec/app/src/main/java/org/fcitx/fcitx5/android/ui/main/update/UpdateRepository.kt#L279)

2026-12-17 变基以默认分支为基准；键盘层功能冲突按既有约定适配：

- **默认分支 T9 与 PR 九键侧栏**：默认分支 `d024eac8c`（#119）的独立 T9 配置 `AuxBarT9Config`、T9 符号/配色/水波纹、滚动显示和设置页作为基准。PR 的 `codeChoiceFullWidthBottomRow`、`fixedSymbols` 与 `code_choices` 解析保留为兼容层，`AuxBarConfig` 字段并集，统一由 `AuxBarConfig.fromJson(bar, mode, t9)` 读取；默认 T9 开关 `pin_last_key` 开启时优先走默认 T9 内容路径，未开启的布局（如内置万象 EVO 九键与 14 键）继续使用 PR 的选择栏与运算符列。布局编辑器同时保留两侧开关，保存 `code_choices` 时回读已有 `t9` 配置。
- **弹窗与输入法交互**：保留默认分支 `PopupComponent` 的容器显示/关闭路径，再接入 PR 的显式候选、`digitPreset`、`sharedLetters` 候选生成与去重；`TextKeyboard` 同时保留默认的 `schema`/`shifted` 变换与 PR 的共键字母变换。
- **资源与测试**：`BundledPresets`、符号配置、测试与前端脚本按并集保留；`GenericMultiSelectFragment` 采用 PR 的设置页加载结构并移除默认分支重复的内联加载；保留默认分支的新日志和 `DirectRimeAssetPrewarmer` 的结束清理。
- **空提交**：原 `934029fda 测试(设置): 在横向皮肤库验证列表滑动与系统返回手势` 在合并默认分支后内容已由同名测试与共享测试入口覆盖，重放为空，已丢弃。

| 旧提交（重放前） | 新提交（重放后） |
| --- | --- |
| `60a2a4ee5` 构建(EVO): 内置 librime-evo 并记录三库源码快照 | `9cc76107b` |
| `095bd01e7` 功能(预编辑): 按选区分段着色并保护 Unicode 边界 | `7e4441197` |
| `6daeccac4` 功能(方案): 按稳定 ID 切换并按需读取运行时设置 | `06866363b` |
| `003563a05` 功能(符号): 实时刷新最近使用并返回来源键盘 | `105e9f20f` |
| `c80c2497e` 功能(键盘): 加入万象拼音侧栏、共键手势和数字盘预设 | `ae2749b7b` |
| `7cc184f47` 功能(万象): 校验 YAML 补丁并组合下载方案、词库和 DLM | `4457244c1` |
| `c31aecdeb` 功能(资源): 建立词库挂载清单与可回滚的安装事务 | `d6f510db2` |
| `b297fa90c` 功能(部署): 支持词库管理、自动挂载、增量部署和干净部署 | `3097b2e30` |
| `de125b0e2` 优化(CI): 跨任务复用 EVO SDK 并核验四种 ABI | `591cd4a95` |
| `9bb17a5a8` 修复(应用更新): 屏幕旋转后保留 APK 筛选状态 | `82797abd3` |
| `aae8d3cf1` 优化(CI): 按改动选择设置导航测试并复用前端页面回归 | `09e1a1e14` |
| `934029fda` 测试(设置): 在横向皮肤库验证列表滑动与系统返回手势 | 丢弃（空提交） |
| `60625c1cd` 改进(预编辑): 按行绘制活动选区下划线并避开下伸笔画 | `c97d93d10` |
| `0d8de9118` 功能(图标): 内置八套森林系主题和日月线稿并校验全量 SVG | `7660c5b52` |
| `c4168cda4` 修复(键盘): 返回缓存键盘时同步图标并匹配标准功能键 | `3e7867f43` |
| `4021277c2` 优化(CI): 按路径选择工具检查并合并两种触摸探针编译 | `964f3bdbc` |
| `f84326c7d` 改进(CI): 共用设置页设备入口并校验笔画与预编辑契约 | `f66415dff` |

## 验证记录

- **2026-12-10**：PR CI 通过 3,764 项应用 JVM 测试和 25 项构建逻辑测试，完成 ARM64 Debug、AndroidTest 编译、lint、APK 白名单与链接审计；32 位专用检查验证 `armeabi-v7a` 和 `x86`。API 35 x86_64 通过 10 项引擎与输入连接测试、72 项前端测试。首键或候选延迟的收益仍待同方案、同设备的 A/B 测量。[PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48459959461) · [32 位](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48459959453)
- **2026-12-11**：本机分别使用锁定的 EVO 头文件和中州鹅开发 SDK 头文件运行原生契约；布局测试覆盖内置布局的复制保存及 18 键快捷键保存重载。API 35 的 12 项引擎测试和 73 项前端测试通过，核对普通词持久学习、敏感词学习与日志屏蔽、附加词库挂载后出现候选、停用后消失及过期请求拒绝。[CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48621122375)
- **2026-12-12**：Gradle TestKit 验证发行 SDK 可离线复用并拒绝摘要或构建输入变化的目录；布局回归覆盖已保存套装重载、共键字母与数字符号合并、显式长按动作及数字层顺序。API 35 的 13 项引擎测试、77 项前端测试通过，设备验证覆盖小键盘数字、组字时使用万象数字盘、实际方案上屏运算符、小屏运算符、部署代次内修复清单、解除两份失效挂载并恢复部署。[CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48940780410)
- **2026-12-12 来源核验**：对方案分支 `e646dbba1d3129edb9adef514dbc5986cb79a74e` 的主方案、九键方案、预编辑 Lua 和六份变更词库逐一核验 Git 对象；`WanxiangPayload.extractEvo` 暂存的九个文件字节及分类吻合。
- **2026-12-13**：本地构建逻辑测试 28 项通过，工具测试 34、输入性能 226、笔画 15 项及笔画数据检查通过；Windows 使用 x86_64 开发 SDK 验证 Debug、AndroidTest 编译、APK 白名单和原生链接。PR CI 的 JVM 报告 4,193 项（应用 4,165、构建逻辑 28），API 35 x86_64 含 13 项引擎测试和 77 项前端测试，失败、错误、跳过均为零。默认分支签名发布、Codespaces 容器、性能实测、独立万象方案的新版 Lua 预测和历史用户数据迁移需另行验证。[PR CI 与产物](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/49092187863)
- **2026-12-17**：代码分支本地环境缺少 JDK 17、Android SDK、Gradle 缓存与 `native/rime-sdk`，未执行 JVM 测试、Debug 构建或设备回归；本页只登记变基、移植和接口核对结果。代码 PR 的 CI 与设备验证需以新分支头 `f1ba7cccd` 的实际结果为准，不继承旧提交的通过记录。文档侧执行构建、链接、历史完整性、目录与搜索检查，命令见[文档维护约定](../documentation.md)。
