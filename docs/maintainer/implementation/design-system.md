# 界面设计与共用组件

中州鹅的设置、编辑器和辅助面板使用主界面的 Material 3 Expressive 体系。源代码分支根目录的 `DESIGN.md` 保存简明规则；本页记录应用位置、例外和验证方式。

设计方法参考 [awesome-design-md](https://github.com/VoltAgent/awesome-design-md)：把颜色角色、排版、间距、组件和交互状态写成可维护的规则。本次参考固定在 `fcc70284932276d085f01ef9f83edde90b1258cb`，阅读了 Linear、Raycast、Claude 的分析材料；具体颜色和实现仍使用项目已有的 Android 体系。

## 统一入口

| 区域 | 实现与规则 |
| --- | --- |
| 设置主界面与页面 | `SettingsUiActivity` 管理外观、系统栏与页面边距；分组卡片沿用 20 dp 圆角 |
| 布局、宏、字体等编辑器 | `EditorUi`、`MaterialSpinner` 和 `Widget.FcitxSettings.TextField`；输入框与默认下拉框使用 12 dp 圆角 |
| 方案与语音选择器 | 通过 `SettingsUiPreferences.themedContext` 创建 Material 对话框；保留各自选择、权限和回调流程 |
| AI / JS App 面板 | 同一外观入口，浮动面板 28 dp 圆角、16 dp 内边距；标题、内容与操作建立清楚层次 |
| 数据恢复进程 | `restoreUiContext` 仅使用资源主题与系统深浅，不读取正在替换的偏好、数据库或启动原生引擎 |
| 用户键盘画布 | 继续由用户键盘主题、布局和比例控制；辅助界面的一致性规则不能覆盖这些设置 |

`PopupComponent` 复用已挂载的按键气泡，按可见键帽调整气泡宽度和位置。相同尺寸的气泡复用布局，`AutoScaleTextView` 在固定边界内重算文字缩放并重绘。配置字体变化后刷新缓存，多指气泡按显示先后绘制。长按选项卡片共用布局，宏动作可作为首项。回归入口为 `PressPopupReuseTest` 和 `PopupKeyboardCapacityTest`。[气泡布局回放](../perf/input-fluency-2026-11-22/#气泡布局)

颜色从 `SettingsUiPreferences` 的选择和 Material 颜色角色读取。Monet、手动色板、对比度、纯黑及跟随键盘取色共用现有设置，不另增一套自动主题状态。

- 页面背景：`colorSurfaceContainer`；浮动面板：`colorSurfaceContainerHigh`。
- 描边输入框与下拉选择框：沿用所在页面、卡片或面板的底色；回复与次操作：`colorSecondaryContainer` / `colorOnSecondaryContainer`。
- 主操作：`colorPrimary` / `colorOnPrimary`；错误：`colorErrorContainer` / `colorOnErrorContainer`。
- 正文、辅助信息、边框：`colorOnSurface`、`colorOnSurfaceVariant`、`colorOutlineVariant`。

使用成对的背景与前景角色。主题颜色不直接从键盘的 `popupTextColor`、`accentKeyBackgroundColor` 等独立字段拼出第二套面板色板。

`Widget.FcitxSettings.TextField` 使用透明填充，使自定义更新任务等对话框中的输入区域与容器底色一致。AI 与剪贴板的 `JsAppDialog` 输入和选择框使用浮动面板的 `colorSurfaceContainerHigh`，保留描边与聚焦提示；AI 只读回复继续使用次级容器色。此规则同样适用于深色、Monet 和跟随键盘取色。

`SettingsKeyboardColors.wrapContext` 在资源加载器建立独立 Context 后，先显式应用完整的 Settings 浅／深基础主题，再应用键盘颜色 overlay。只复制配色层会丢失 `editTextBackground`、按钮样式或 TextAppearance；回归必须开启键盘取色并实际构造输入框和按钮。

## 设置页转场

SettingsPageMotion.kt 将设置页标题栏和正文作为一个转场单元。默认使用 Material 3 横向共享轴，前进与返回键沿 Material 标准缓动运行。只有系统实际开始边缘返回手势时才读取 AndroidX 的手势边缘与进度，让页面轮廓随手势线性变化；取消必须还原圆角、裁剪、透明度、阴影、缩放和位移。按键返回、手势提交或转场中断后要回到静止位置。

预测性返回使用 Fragment 的属性动画。手势进行中，进出两页的 `onCreateAnimator` 使用同一速度档位，FragmentManager 按系统进度定位动画，提交时从当前位置继续播放。普通转场仍使用 AndroidX Transition。Android 系统在提交前发送的滑动进度和取消时的回弹由系统控制。

可选全屏横向或纵向推拉样式，顶页滑动一整屏，底页最多随动四分之一屏并覆盖不透明度不超过 12% 的遮罩。纵向位移须扣除状态栏与刘海安全区，前后景相接处要保持裁剪连续。用户选择缩放、淡入淡出或无动画时也沿设置项生效。快速连按返回可能让系统提前移除上一页，只有新页进场的转场应立即呈现完整页面，避免空白闪现。

## AI 面板结构

本节描述工具栏的 [AI 文本助手](/features/ai-assistant)。应用内配置助手使用下节的原生设置页面结构。

`JsAppDialog` 负责原生展示，内置 `llm-assistant.js` 负责内容、用途和事件。显示顺序为标题、用途/服务、连接摘要、输入、回复、操作；HTTP 方法与完整路径放在连接摘要的长按说明中。

根列的首个 `header` 和末尾 `actions` 在正常空间下固定，中间内容滚动。显式 `scroll` 可为正文建立独立滚动区；根声明 `scrollable: false` 时，宿主为其保留前后固定控件的空间，标题拖动与正文滑动分别处理。高度不足以容纳固定控件时，面板回退为整体滚动。切换只移动现有视图；编辑器输入连接、脚本字段值和请求状态不能因此重新创建或丢失。新页面即使保持原窗口宽高，也必须落实新子视图的测量和布局；授权提示结束后恢复原表单及滚动范围。

`JsAppActionRow` 按完整按钮换行并靠末端排列，支持 RTL。按钮至少 48 dp 高；当前主要操作使用实色，重新生成使用次级色，清空与关闭使用轻量样式。图标按钮保留文字作为无障碍说明，未知图标不能留下空白按钮。

`JsAppDialog` 的普通按钮保留标签中的换行和空行，完整测量后居中绘制。`JsAppButtonLabelTest` 使用原版 2048 脚本检查空白格、数字居中、长数值及更新后的标签，并覆盖放大字号和 RTL。对话框 `buttonStyle` 或单个按钮 `style` 指定 `key`、`keyAccent`、`text` 时，正文键帽使用 36 dp 最小高度、6 dp 水平内边距和单行末尾省略。指定 Foxy 默认样式时，按权重排列的描边和实心文字键与键帽同高，长标签可撑高。显式 `actions` 与纯图标按钮保留 48 dp 最小高度。

显式布局中由宿主单独添加的工具切换栏在脚本 `maxHeight` 之外按实测高度计算。复用脚本的 `header` 时，标题只计算一次。整体受系统栏和键盘边界约束。按钮样板应同时检查所有样式下的末行可见范围和正文滚动状态。

`JsAppActionRow` 复用 `WrappingActionRow`，剪贴板编辑表单也使用这一组件；测量需保留子项的边距与高度约束。其余 XML 表单显式引用 `Widget.FcitxSettings.TextField`，避免局部指定默认样式而绕开共用圆角与背景。

授权提示显示期间隐藏原表单的固定标题与操作，避免背后按钮造成误导；结束后恢复原草稿。加载条不遮挡关闭入口，错误留在当前面板内。回复区可选择复制，仍不能接收键盘编辑。具体字段见 [JS 宿主协议](./js-voice-plugins)。

AI、剪贴板搜索和剪贴板编辑的共用 `JsAppDialog` 使用 IME 的 `TYPE_APPLICATION_MEDIA` 子窗口，位于父输入法窗口下方。真实编码区、辅助区和浮动候选继续由原视图更新并叠在面板上方，不按编码文本的宽高变化调整面板位置。下拉菜单使用两者之间的子窗口层级；用途和服务列表按紧凑要求采用 36 dp 普通行、上下各 4 dp 留白，整行可点，按实际文字测量弹出高度。大字号和长标签可增高。

面板内 `select` 的显示框设为不可获取编辑焦点，使用独立的 Material 自定义尾部箭头处理展开和收起。整个选择框保留点击入口。标题栏和固定操作区的留白由面板接收，当前文本编辑器保留焦点、选区及本地输入连接。`JsAppDialogTest` 与 `JsAppFloatingPanelTest` 覆盖选择框点击、箭头开关、禁用状态，以及打开并收起列表后的标题和底栏点击顺序。

菜单行使用容器承载 Material 文字，避免系统 `DropDownListView` 对作为根节点的 `TextView` 强制开启横向滚动，覆盖多行设置。普通行保持紧凑，长名称最多两行；真实下拉窗口验证换行和放大字号后的行高。

`JsAppEditText` 复用 Material `TextInputEditText` 的编辑、选区与输入连接，当前本地编辑器按实际 `Layout` 位置单独绘制光标，以 500 ms 周期闪烁。API 29 及以上使用主题光标 drawable，旧版本使用同一主色；空文本、换行、RTL 和滚动均按实际选区定位，不依赖平台私有的 `Editor.Blink`，也不伪造窗口焦点。切换输入框、忙碌、授权提示、选区、只读回复和关闭时释放旧编辑光标，恢复本地输入时立即显示；窗口隐藏、分离和屏幕关闭时取消闪烁任务。真实窗口焦点、系统 IME 目标、原应用会话及异步请求代次保持原归属。

`JsAppDialog` 仅在首次显示时等待键盘完成布局；已显示的面板在剪贴板／符号页面的短暂布局请求期间保留表面、触摸和本地输入连接，真实键盘隐藏时仍隐藏面板。`AiAssistantAction` 的点击通过 `JsApps.toggle` 关闭同一服务中的当前助手，授权或忙碌期间也走正常取消与预览恢复，不重开新会话。

宏步骤和万象值编辑器会在列表绑定、动作切换或结构化导航后创建文本框。它们在对话框内容安装后调用 `allowImeInput`，清除 `AlertController` 因初始视图无文本框而添加的 `FLAG_ALT_FOCUSABLE_IM`，同时使用 `SOFT_INPUT_ADJUST_RESIZE`。此规则用于 Activity 原生表单；输入法附着面板及选择菜单继续维持各自不抢焦点的策略。

## 应用内配置助手

两个助手共用 `AssistantDiffBlock`。普通回复里的 diff 围栏与结构化提案都按窗口高度的一半测量预览。超出时默认折叠，展开后收起按钮跟随可见区域。收起时先把滚动位置带回该块起点，保留原文、语法着色、横向滚动与选区复制。

`AssistantPanel` 复用设置页的 Material 3 配色、输入、按钮和反馈规则，由 `AssistantWorkspace` 提供当前目标、只读上下文、提案预览与确认后的应用能力。布局和 Rime 复用连接配置与会话界面，各自使用独立历史；模型连接摘要、授权目标、忙碌／取消状态和提案确认必须在所在页面内可见。 模型卡片显示供应商、模型和主机，点按打开共用的单选列表。列表项随名称和主机换行增高。添加连接时清空密钥框，编辑与删除只作用于当前项。中断状态和重发入口紧邻只读片段，底部继续保留新问题草稿。

布局编辑器的「键盘结构」按区段展示。普通行的标准键和网格单元格共用 48 dp 的基础边长和 4 dp 的间距，系统字号放大时同步放大键块。普通行横向排列，分三行显示键面、类型和权重。网格键块覆盖整个跨度，在键面下方标出类型或跨度。无标签的网格宏键用「无字」标记，空槽用 `+` 提供添加入口。结构页按行高比例放大较矮的轨道，保留最小触摸高度。

顶部预览按实际键盘的比例和行列边界命中。长按拖动普通行按键时显示插入线，整个网格区段和辅助选择栏都排除在插入范围外。跨行拖动时，目标行的权重规则与当前按键冲突会提示并恢复原排列。取消拖动也恢复原排列。辅助选择栏仅供点选编辑。

预览和结构页都可把整键拖到目标行，所覆盖各行的邻键实时横向让位，行尾不会自动换行。同排与跨排均按实际命中的键定位，大键之间的每一枚手势小键都可独立拖动、参与让位和作为插入目标。拖到目标键左侧插在键前，右侧插在键后。拖到中央时，同行向右拖插在键后，其余插在键前。右上角 `⋮` 菜单用「网格拖动时交换按键」的勾选状态区分交换与默认顺移。

横向放不下或拖动的键超出底边时，显示红色外框。横向挤出边界后松手，保留越界键和红框。预览和结构页按当前显示位置响应单击，允许选中同一网格的任意键并在「按键编辑」中修改键面和动作，越界键也可点选。长按仍可继续拖动。全部挪回后清除红框并恢复保存。拖动的键超出底边或手指移出可见区域时，松手取消本次拖动。

布局编辑器按预览中辅助栏的实际边界命中。T9 符号区整体高亮，功能键逐枚高亮。选中辅助栏后，下方先显示栏属性；选中符号区时，符号文本以及文字、背景和阴影色设置直接显示在同一编辑区，选中功能键时则继续显示该键的表单。「键盘结构」单独列出辅助栏，标题旁提供“+”添加功能键，更多按钮保留完整辅助栏设置入口。切换栏位置或 T9 模式时，普通与 T9 功能键分别读取各自列表。新列表没有对应按键时继续显示栏属性。

布局编辑器的「AI 助手」为第三个标签，与「按键编辑」「键盘结构」同级；进入后顶部固定一个等比缩放的原生键盘，标签、模型连接与历史操作随对话滚动。默认显示草稿，点提案中的「预览修改」临时显示候选，点「返回当前草稿」恢复。切回前两个标签恢复编辑区和原预览的滚动位置。两助手仅由正文的触摸上滑收起独立标题栏，下滑即展开；焦点滚动与程序滚动不触发标题折叠。输入与发送／取消保留在底部；接受发送后立即保存用户正文并清空本次输入，后续回复不覆盖等待期间起草的下一条问题。首次应用仅提供底部入口；应用后的状态说明最多两行，与右侧窄撤销按钮同排，布局回退草稿，Rime 通过反向事务恢复配置并部署。最后一条回复在成功撤销回原始状态后才可显示重新应用，旧回复不保留重复入口。

布局提案展示当前条目及关联元数据的局部 JSON diff 和两张原生键盘画布；草稿、撤销和原保存入口由布局编辑器持有，助手不另建文件保存入口。Rime 助手为引擎设置下的独立页面，显示锁定的工作目录、重新加载当前配置与 YAML diff，确认操作沿配置事务保存并部署。普通 Markdown 正文透明，文字使用 `colorOnSurface` 并沿用页面表面；引用使用 `colorSecondaryContainer`／`colorOnSecondaryContainer`，行内代码与代码块使用 `colorSurfaceContainerHigh`。diff 以红／绿整行背景和保留的 `-`／`+` 前缀表示删／增，容器开启圆角轮廓裁剪，整行背景不能越过圆角；语法角色单独使用前景色，文件与 hunk 头独立区分。原生词法着色仅支持 JSON／YAML，按实际主题表面计算文字对比度；超过 64 Ki 字符、4096 行或 4096 个 span 时整块回退纯文本，保留原文和复制能力，不把着色当作语法验证。

Markdown 表格以 `colorSurfaceContainerLow` 为连续整行底色，表头混合次级容器色，交替行轻混合 `colorSurfaceContainerHigh`；分隔线使用减弱的 `colorOutlineVariant`，宽 1 dp。单元格填满行高，底色由整行持有，避免长短内容下方透出网格背景；表内行内代码仅轻叠底色，文字统一使用 `colorOnSurface`。表格保留圆角裁剪、选择复制与横向滚动。

文字历史与待应用提案分别保存。恢复时先展示保存的摘要和 diff，重新捕获源并通过原工作区校验、重建预览后才显示首次应用入口；源或连接变化时维持只读，不自动应用。

原生页面中的问题与连接设置使用正常 Activity 输入连接，预览与历史保持只读。布局、Rime 和工具栏文本助手的工作区与窗口归属分别维护；配置提案不可借用文本助手的上屏操作。短窗口、大字号和 RTL 下需检查操作区换行、可滚动范围、取消与确认入口，真实设备验证结果单独记录。行为细节见[应用内配置助手](/features/configuration-assistants)，写入与失效边界见[正确性约束](./correctness-contracts#应用内配置助手)。

## 列表与任务状态

- 主题名称行按字号计算，图标视觉行收至 32 dp；`ThemeCardDetails` 向名称区扩展图标点击范围至 48 dp。随机按钮移到底部，与编辑按钮同排。需要验证真实触摸事件，不能只检查图标非空。
- 主题网格的纵向边距与行间距固定为 16 dp，独立于横向列宽；窄屏单列不会把较大的左右留白重复用作上下间距。
- 剪贴板 `ClipboardEditor` 复用 `JsAppDialog` 作为原生面板，不创建 JS 运行时、Activity 或新的系统 IME 目标。原应用连接与面板连接分离；会话过期拒绝新写入，已确认的 `ClipboardManager.saveEditedText` 仍由应用持有，写入成功后才复制。
- 剪贴板搜索的 `ClipboardSearchController` 同样复用 `JsAppDialog` 和本地输入连接。`ClipboardContent` 与普通剪贴板页共用卡片、分页、长按操作及撤销；空查询浏览当前分组全部历史，非空查询在 SQL 中筛选该分组，取消旧查询的收集任务。面板使用 8 dp 内边距，上方分页列表单独占据视口，下方固定搜索框、关闭按钮和分组；分组和关闭按钮保持 48 dp 触摸高度，极短窗口只滚动底部控件。列表不嵌入外层 `ScrollView`，工具栏与辅助栏继续承载键盘内容。`JsAppDialog` 为子视图设置自身的 `ViewTreeLifecycleOwner`，关闭时销毁生命周期，取消尚未触发的长按和连按任务。粘贴前恢复原应用连接，文件暂存后再次核对会话与连接。
- 搜索面板由 `ClipboardColors.panel` 读取已完成设置取色的 Context，共用组件只复用卡片与交互，颜色使用 Material 角色。卡片使用 `colorSurfaceBright` / `colorOnSurface`，媒体预览留白和占位符使用相同卡片底色与辅助图标色，避免内层色块和外层卡片形成色带。选中分组使用 `colorPrimary` / `colorOnPrimary`；撤销提示使用逆色表面、正文与主操作角色，不能套用固定浅色 Snackbar 主题。服务窗口为撤销按钮覆盖兼容的 Material 3 按钮样式，避免原生 Button 无法应用 Expressive 几何 overlay。长按菜单显式使用 Material 3 菜单样式，从同一 Context 读取菜单表面、文字与图标角色。普通键盘剪贴板仍由 `ClipboardColors.keyboard` 保留自定义主题及原有 30 dp 分组高度。搜索分组使用多行 `ChipGroup`，完整按钮换行并为面板圆角内缩；窄屏、字号放大与 RTL 均验证完整边界。
- 布局管理首次仅展开当前启用的 profile，`expanded` 集合只维护本页与旋转状态；折叠标题的高亮由整个卡片绘制，移除正文底部留白。
- 主题卡片将色彩预览和名称／操作区分离；预览子视图必须按卡片轮廓裁剪，选中标记独立于名称。主题列表使用名称身份保持当前、日间和夜间选择，增删、移动与重命名不能用过期位置推断状态。
- 支持自定义映射的 Monet 主题在预览起始侧上角保留星星标记，取主题自身的前景色；它只表示动态取色能力，不参与底部随机操作。选中／日间／夜间标记为星星预留宽度，RTL 时两者跟随布局方向；列表复用时分别更新星星与骰子的可见性。
- 插件页从原始字段的 `isSecret` 分组，沿用 `visibleWhen` 与依赖默认值；隐藏整个空分组时仍要更新其子项状态。密钥概况复用 IO 线程取得的 `SecretState`，列表不额外解密或探测网络，不能把“已保存”写成“服务可用”。
- `OperationStatusView` 只承载状态，任务与取消仍由调用方负责。失败详情明确展开，切换任务后清除旧内容；不显示没有实际依据的百分比。
- 更新项使用 Material 图标按钮与颜色角色，下载进度更新复用同一控件；主操作仍经过原有下载、校验与安装入口。
- 剪贴板保留主题色、分页、敏感内容遮盖及撤销逻辑；增加短条目触摸高度与置顶标记留白，不能改变上屏和复制时序。

输入统计的键面热力图采用固定字号例外：按屏幕密度绘制键名和百分比，不随应用或系统字体设置放大，收紧水平间距以优先展示完整键位。只有实际宽度不足才横向滚动并显示提示；完整展示时隐藏提示。例外仅限键面热力图，统计页普通文字、词云、分布图和按键频次条形图继续采用各自正常的字体缩放规则。几何比例仍来自实际键盘，不能为了凑宽度丢失分离键盘的空隙。

## 顶行和状态区按钮

状态区右上角的铅笔直达按钮编辑页，齿轮打开设置。位置选择和预览放在编辑页顶部，预览使用当前主题、两端系统按钮和草稿中的顶行。均分沿用原有布局，靠左、居中、靠右和自定按整组按钮定位。

拖动时高亮目标，达到建组停留时间后提示松手，松手时更新草稿。点按菜单也能排序、跨区移动和建组。管理文件夹时，每行同时显示图标、名称、排序和移出操作。图标与键盘上的文件夹面板共用 `bindFolderMemberIcon`，以当前键盘主题为背景，排序时随成员移动。键盘上的文件夹面板跟随锚点，按可用空间排布，每行最多五项，超过可见高度时纵向滚动。

## 浮动键盘控件

浮动卡片保留键盘主题背景、图片、圆角和工具栏配置。底栏把手用主题功能键文字色绘制短横，右侧重置复用现有图标；两者触摸高度为 48 dp，视觉尺寸保持紧凑。四角标记只在进入、唤醒和操作时显示，支持关闭动画；外侧触摸区随标记消失，卡片内部仅保留 10 dp 角区，避免覆盖普通按键。底栏控件隐藏后的首次触摸只唤醒。

首次进入和重置共用屏幕短边 80% 的默认宽度，并受当前窗口和最小尺寸限制。重置后角标须直接贴合实际卡片；透明时更新几何也须使绘制缓存失效，避免后续 alpha 动画重放旧位置。横竖屏仍分别保存用户调整值。

控件首次进入浮动时创建，停靠输入不创建新的浮动视图。移动按帧提交 translation，缩放按帧统一提交位置和宽高，不刷新工具栏配置、不重建键盘树、不破坏按键弹窗池；窗口隐藏与视图分离取消动画、延迟隐藏及未完成的回调。尺寸边界与分体判定继续读当前窗口和键盘实际宽度。设备触摸与帧耗时验收范围见[本轮记录](/maintainer/changes/2026-12-13-floating-keyboard-controls)。

## 键帽与按压高亮

`KeyView` 的高亮遮罩与键帽填充共用按键坐标，横纵间距只应用一次。`RippleDrawable` 的激活填充与遮罩采用 `PADDING_MODE_STACK`，避免激活层报告的 padding 再次内缩遮罩。普通键的高亮圆角服从全局边框设置和单键 `Border.On` / `Border.Off` 的最终判定；胶囊键及无边框空格保留自身的间距和圆角。尺寸变化与主题刷新后仍须满足同一几何约束，透明占位键继续没有键底和高亮。

图片键帽的上、下滑副标签按点九图内容边距布局。源图内容标记和编译图的 `npTc` padding 会按拉伸段投影到显示尺寸；图片未标记内容区时，根据键面中心边缘的透明度估算可用范围。文字键和图标键沿用相同的边界约束及 `AutoScaleTextView` 等比缩放，触摸边界和手势方向仍由 `KeyView` 的原有定义决定。`ToolButton` 的文字激活态在普通与按压主题图片上保留强调色底。

普通 PNG 键帽经 `ThemeSurfaceImage.ScaleMode.KEYCAP` 在首次绘制时按相邻行列像素差查找中段连续平坦区段，延迟生成内部 `NinePatch`：平坦区跨越中轴或仅单侧平坦时以单条承接伸长（保住大圆角及单侧斜笔），居中纹样两侧均平坦时拆分为上下/左右两条，无平坦区段时回退为连续中段；小尺寸按键按 `fitScale` 与 `patchScale` 取小值等比缩放圆角。真实 `.9.png`、编译 `npTc`、`preserveArt` 及候选/顶栏等非键帽槽位保持原绘制，且推断结果不注册 `isNinePatch` 或 `labelContent`。回归入口见 `NinePatchThemeTest`。

悬浮候选窗使用 `CandidateSurfaceDrawable.kt` 的 `floatingWindowNinePatch` 与 `applyFloatingCandidateWindowStyle` 统一绘制：开启「悬浮候选使用点九图」时依次尝试 `PREEDIT`、`CANDIDATE`、`TOOL` 和 `FUNCTION` 槽位的 `.9.png`，并通过 `ThemeSurfaceImage.keyLabelPadding(..., useVisibleEdges = true)` 测量可见实体边缘叠加候选内边距；未启用或缺少点九图时回退为 `barColor` 填充、1dp 描边和 `elevation` 卡片阴影。`PreeditUi` 文字与 `CursorSpan` 统一采用 `theme.candidateTextColor`。主题页与主题编辑页的顶部悬浮候选预览共用同一样式辅助，以保证编辑即所得。

`Theme` 的 `keyAltTextColor`、`keyIconColor`、`altKeyIconColor`、`accentKeyIconColor`、`spaceKeyTextColor` 和 `spaceKeyIconColor` 六个可选字段（及各自 `resolved*` 回退）经 `Theme.Monet.toCustom()`、`LayoutKeyColorResolver`、`KeyFaceIconLayer.resolveKeyFaceIconColor()` 和 `KeyView` 统一解析；普通贴图键（`ThemeSurface.LETTER`）遇到旧布局 `theme:altKeyTextColor` 时改用 `resolvedKeyAltTextColor`，与功能键底色解耦。

键盘样式的 `key_ripple_mode` 是唯一选择：`None` 保留静态按压，`Spread` 保留原有局部反馈与整盘扩散，`KeyOnly` 使用与键帽同轮廓的系统 `RippleDrawable`，不创建扩散层、不发送扩散请求。缓存行须区分完整模式；没有整盘层的文本编辑与符号面板保持原有局部反馈。旧布尔设置只在新选择缺失时迁移，不能覆盖用户的新选择。参见 `KeyRipplePreferenceTest`、`KeyRippleModeRenderingTest` 和 `KeyPressHighlightGeometryTest`。

普通候选项保持同一 `activeBackground`，高亮切换只修改透明度，避免背景替换触发布局或丢失移动后的高亮对象；有候选贴图时则保留同一状态背景并更新 `isSelected`。两条路径分别由 `CandidateRenderingStateTest`、`MovingCandidateBadgeTest` 和点九主题测试覆盖。

`KawaiiBarPages` 使用属性位移同时移动工具栏和候选栏的绘制位置与触摸坐标。过渡时只让当前页接收新触摸，切页取消旧手势并清理旧页。独立开关与全局禁用动画都在切换入口生效，标题页直接替换。`KawaiiBarPagesTest` 覆盖位移中点击、动画反向和标题页接管。

工具栏记录实际进入按压态的按钮，离开页面时清理这些按钮的手势和释放后的涟漪。浮动候选窗的连续位移共用一个动画，每帧取最新的位置变化，从当前的缩放和斜切继续过渡。皮肤配对通过主题列表变更通知刷新页面，当前选中项从该次分组结果取得。

浮动候选窗的展开和位移动效默认关闭，各自控制。`CandidateJellyEffect` 在触摸接收窗口既有可用区域内变换完整候选画面，点按从 `DOWN` 起使用对应逆矩阵直到手势结束。点九与普通样式各自保留原轮廓裁剪策略。`CandidateJellyEffectTest` 覆盖触摸映射与取消时的轮廓状态。按键柔性反馈仅变换单键的绘制，保留键盘布局与按键触摸坐标。

## 双模皮肤与资源绑定

`ThemeFamilyCardUi` 在同一组全宽键位上裁剪浅色与深色三角形，分别使用各变体的背景图。缩略图复用时按绑定代次接收解码结果。「全部皮肤」由 Material 弹窗测量标题和固定的单行操作区，双列 `RecyclerView` 可占满其余空间。短列表按内容高度显示，窗口变高后长列表可以继续增高。主题页顶部键盘按窗口配置高度和卡片宽度计算缩放，键盘测试弹窗改变滚动视口高度时沿用原比例。

签入 `assets/bundled/skins/` 的 `.tgskin` 同时作为内置皮肤来源和可分享的文件。新增 Braun Minimal、WeChat 双模包与既有的焦糖包各包含同一家族的浅深两份配色，水彩、普蓝保留各自的配套资源。`BundledPresets` 只提取每个内置包登记的条目，按固定路径先安装图标、字体文件及字体集，再发布主题定义。升级检查沿用原资源标识、旧字节数与 SHA-256。用户从文件导入走 `ThemeBundleArchive` 原有的重名分配与回滚路径。

`ThemeFamily` 按名称与明暗归组；同极性冲突保留为独立卡片。双模选择统一设置日间／夜间主题及随系统选项，列表用 `DiffUtil` 更新并保留选中标记、莫奈标记、编辑和导出入口。批量删除仍逐项调用 `ThemeManager.deleteThemeFromEditor()`，保留原文件事务与选择回退，不直接绕过主题管理器删除文件；字体和图标不随主题删除，防止破坏共用资源。

自定义皮肤配对在文件锁内为两个副本分配同一组名，并为贴图和背景建立独立文件。两个定义保存后统一更新主题列表，第二份失败会回滚本次已写的第一份。`ThemeFamilyTest` 检查暗色重名与规范化冲突，`ThemeBundleArchiveTest` 检查第二份失败后的文件和资源回滚。

重命名和解散共用 `ThemeFilesManager.renameDefinitions`，持锁复核源定义身份和目标名称。双模重命名保留两种极性与配对标记，解散为浅、深副本分配各自的独立名称并清除 `pairedFrom`。新定义沿用原有素材路径。`ThemeRenameTransaction` 暂存新旧定义和恢复记录，将当前、日间、夜间的名称引用与清除恢复标记一同提交，随后清理暂存文件。加载列表时处理未完成的事务，按恢复记录核对本次写入的定义，再撤回改名。`ThemeRenameTest` 覆盖名称冲突、确认后源定义变化、第二份发布失败及进程中断恢复。[皮肤管理](../../features/theme/theme-editor#重命名与解散皮肤对)

从单色皮肤生成另一种配色或复制主题时，`CustomThemeActivity` 接收带名称的草稿。草稿打开和窗口重建后都可直接保存，保存时由主题文件管理器再次核对目标文件名。编辑已保存主题时，保存操作继续取决于实际改动。[主题编辑器](../../features/theme/theme-editor)

背景的按键模板选择独立存于 `backgroundImage.darkKeys`，旧定义缺字段时按 `!isDark` 恢复开关。编辑已有变体时保留 `isDark`、`pairedFrom`、裁剪和背景模糊信息。`BackgroundKeyVariantTest` 覆盖保存与重新读取。

「随机选主题」默认关闭。`onStartInputView` 通过当前 `EditorSessionTracker.Token` 判断是否已为本会话选过，跳过重启回调。`ThemeManager` 按同一份家族列表识别当前项并排除它，再将选择交给 `selectThemeFamily` 应用对应亮暗。`RandomThemeSessionTest` 覆盖开关关闭时保持选择、同会话去重及缺少字段标识的连续编辑会话。

全局主题页在关闭跟随系统时隐藏日间和夜间选择项。`ThemeSurface` 的 `SPACE` 与 `SPACE_PRESSED` 按实际键帽边界绘制，`BAR` 独立顶栏仍保持原高度适配。

`ThemeBundleArchive` 读取 `tigcitr_theme_bundle` v1，支持一浅一深两份主题、内联图标及按用途配置的字体文件和字号。已解压主题交给 `ThemeFilesManager.importExtractedTheme()`，避免逐变体重新压缩解压；批量导入持有本批名称集合，重复名称分配新名字。集合包逐包回滚，新建资源失败时清理，复用的图标资源保留。原主题 ZIP 的导入流程继续独立使用。

集合包的根 `manifest.json` 可位于任意条目位置；只要清单存在，就交给集合包解析器校验，错误版本或损坏清单不会退回单主题解析。压缩输入上限 128 MiB，文件数含目录最多 512，单条目最多 64 MiB、JSON 最多 4 MiB、清单最多 1 MiB、解压合计最多 192 MiB；拒绝越界路径与规范化后重复的文件名。导出字体只打包配置实际引用的文件。

主题资源绑定由 `ThemeResource`、`ThemeManager` 与相应资源管理器维护，不能继续通过已删除的 `Theme.Custom.boundIconTheme` 字段推断有效选择。包默认、用户绑定和当前有效值分开；图标主题／字体集两类各自整体选取，显式解除采用最新全局选择，不覆盖全局也不逐槽／逐字号混合。布局与音效旧字段只作兼容数据，不再提供主题切换入口；`CustomThemeSerializer` 忽略旧图标绑定字段。

`disabled_categories` 在取文字或解析 SVG／文件图标前生效。绑定字体配置仍位于 `fonts/theme-fontsets/<name>/fontset.json`，文件优先本集目录、再回共享 `fonts/`；共享水彩字体不成为只能私用的附件。`ConfigProviders` 的有效文件入口用于读取、监听和刷新；`FontsetEditorActivity` 锁定打开时文件，防止换主题后写错。集合切换整体替换角色／字号并清理旧字体，不把上个主题空缺角色残留进来。字体集改名更新引用，被引用时拒绝删除；用户主动删改内置集合后不因下次安装擅自重建。相关入口与测试：`ThemeResourceBindingTest`、`FontSetTest`、`FontSetIntegrationTest`、`FontSets`、`BundledPresets`。

本轮未移植 Tigcitr 独立的布局／音效集管理与字符范围字体系统，因此相关集合包组件明确拒绝；`file:` 图标仍使用既有图标 ZIP 单独传递。没有将 TigerClaw 引擎、专有配置或第三方皮肤素材加入代码 PR。20 份来源皮肤只通过本地 `TIGCITR_SKINS_DIR` 参与兼容验收，不作为仓库 fixture。

顶栏的 `barBackgroundDrawable()` 优先使用启用的 `BAR` 整条贴图，再使用独立胶囊底色，否则沿用原背景；`joinLeft`／`joinRight` 控制逐键图片接缝。点九图片读取先检查 PNG IHDR 尺寸，按路径锁合并并发解码，批量读取像素；路径 stat 热缓存有效期 500 ms。以上是实现手段，不代表已在中州鹅测得来源报告中的导入耗时收益。

[2026-11-26 按压高亮轮廓验证](../audit/key-press-highlight-2026-11-26/)记录旧实现的重复内缩、像素回归和模拟器验证条件。

## 验证

先检查生产调用链，再运行相关 JVM 测试和 Debug 构建；窗口、键盘及触摸行为补实际设备或模拟器验证。

- `KeyPressHighlightGeometryTest`：SDK 28/35 的真实键视图布局后比较键帽填充、按压遮罩和激活高亮的 alpha 轮廓，覆盖描边、单键边框覆写、胶囊、空格及主题刷新；`WaterRippleOcclusionTest` 保证透明键仍不产生遮挡。
- `NinePatchThemeTest`：原始和 AAPT2 编译点九图、缺少内容区标记与大图缩放下的文字键及图标键副标签边界；验证激活文字工具按钮叠加普通和按压贴图、主题切换与粘滞键布局恢复；覆盖 `useVisibleEdges = true` 阴影留白测量、悬浮候选窗点九槽位顺序与开关回退、6 项独立配色与普通贴图键防撞色兼容以及 `PreeditUi` 采用 `candidateTextColor`；`ThemeSerializationTest` 补充 6 项独立配色往返、缺省回退与 `Theme.Monet.toCustom()` 透传用例。
- `ThemeBundleArchiveTest`、`ThemeFamilyTest`：双模与批内重名、绑定字体保存、嵌套字体格式、回滚、路径、清单顺序、错误清单、文件图标拒绝和导出回导；`IconThemeSlotCatalogTest` 覆盖分类关闭与重新启用，`SettingsUiPolishTest` 验证合并后的莫奈标记与卡片复用。
- `JsAppDialogAppearanceTest`：浅色、深色、窄窗口、大字号、按钮可见范围与图标。
- `JsAppFloatingPanelTest`：首次显示、键盘边界、移动、真实光标亮暗像素、暂停/恢复和菜单行高。
- `MacroEditorDialogLayoutTest`、`WanxiangAdvancedActivityTest`：动态表单的输入法窗口策略、动作切换及原始 YAML 输入与草稿边界。
- `ClipboardSearchDeviceTest`：真实软键输入三类弹框、编码区在重叠区域的实际合成像素、弹框位置稳定、无窗口焦点的光标闪烁及普通/大字号下拉行。
- `JsAppWorkflowTest`、`JsAppDialogTest`：真实脚本与原生按钮、输入分流、授权提示恢复和确认上屏。
- `RestoreUiThemeTest`、`UserDataRestoreStartupTest`：恢复 UI 不打开偏好，独立进程约束继续成立。
- `MaterialSettingsPagesTest`：在可丢弃设备上检查共用控件与实际页面。

Android 图形测试截图先附着窗口、解析布局方向，再测量和绘制；离屏视图未解析相对图标时可能出现假缺失。渲染图必须标为组件渲染，不能称作真机截图。实际图像还要检查文字、控件是否被裁切，不能仅凭测试退出码判断美观或可用。
