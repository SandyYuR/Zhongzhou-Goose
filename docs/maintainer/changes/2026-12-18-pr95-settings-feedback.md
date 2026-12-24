# 2026-12-18 PR #95 设置反馈与返回手势

代码从 `526b31162e06bc0fd489a27c0692226156f75b33` 核对到 `1ae2d1ce0a9c0183e9ba6531cce68c36f04bd850`，基于 `8c724066c963fcf5399062450066ae16a4d46f5b`。文档在 `2b11023475e347612b3e1a817e4dc78a7070c427` 上追加。[代码 PR #95](https://github.com/SandyYuR/Zhongzhou-Goose/pull/95) · [提交映射](./commit-map-2026-12-18-pr95-settings-feedback.json)

## 万象更新

「高级设置」由标题栏菜单打开。移除了表单中相同的按钮和相邻分隔线。标题栏空间不足时，Android 将操作收到菜单中。读取目录、提交更新或任务运行时，入口暂时禁用。[操作说明](/features/rime-scheme-updates#万象方案更新与高级设置)

## 输入方案

原先每次写入及回读运行时选项超过 200 毫秒就会显示「正在应用方案设置」对话框。万象 IME 使用组内进度。中州鹅也将保存进度放在编辑行右侧，使用页面已有连接，写入后读回整个方案的选项。所有写入和回读结束后可以继续启停方案。启停仍会重新部署。[方案卡片](/features/rime-enhancements#输入类型-evo-方案) · [万象 IME 实现](https://github.com/amzxyz/wanxiang-ime/blob/bb8484dfa8f367df404f551ca45ce0ea2afed7b8/platforms/android/app/src/main/java/org/fcitx/fcitx5/android/ui/main/settings/GenericMultiSelectFragment.kt#L330)

## 预测性返回

原先普通转场与手势预览都使用 AndroidX Transition。拖动时系统进度决定动画位置。松手后 Transition 1.7.2 使用固定弹簧参数处理收尾，改变总时长时，归一化后的运动速度十分接近。

现在只有边缘手势进行时，设置页让 Fragment 1.8.9 控制属性动画。当前页和目标页共用速度档位，从系统给出的进度继续播放或反向恢复。前进、标题栏返回和普通按键返回仍由 Transition 处理。系统先于提交或取消事件发出的进度由 Android 控制。[动画与返回手势](/features/theme/settings-appearance#动画与返回手势)

## 验证

本机使用 x86_64 开发 SDK 完成 Debug 构建、AndroidTest 编译、APK 白名单和链接审计。7 份 JVM 报告共 79 项测试，失败、错误和跳过均为零。测试覆盖万象高级设置的入口、禁用状态和启动目标，模拟保存挂起 350 毫秒时的行内进度及重复点击保护，并在相同的 40% 手势位置核对三档速度下再推进 60 毫秒的页面位移。

首次设备回归在 API 34、35、36 上都发现了取消手势后的残留变换。横向推拉留下 3.6 像素位移，MD3 预览的缩放也没有完全复原。FragmentManager 将手势动画的定位下限设为 1 毫秒，页面恢复时可能收不到子动画的结束回调。修复后，页面恢复交互时会重置位移、缩放、透明度和裁剪，并还原原先的轮廓和阴影。[首次设备回归](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50098567048)

提交 `1ae2d1ce0` 的 13 个自动任务全部通过。五份设备报告合计 134 项测试，失败、错误和跳过均为零。API 35 的 13 项引擎测试和 97 项前端测试覆盖方案卡保存候选数量、引擎回读和明暗主题下高级设置入口的唯一性。[修复后运行](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50106280927)

API 34、35、36 各通过 8 项导航测试，均使用系统手势导航和 1 倍动画缩放。测试通过返回事件分发器将快速和舒缓两档定位到 40%，检查进出两页的位移和时长，再提交并确认首页归位。另用左右边缘触摸验证五种动画的取消与完成。检查了 API 34 的 MD3 拖动画面和取消后画面。[API 34](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50106280927/job/154495824134) · [API 35](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50106280927/job/154495824223) · [API 36](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/50106280927/job/154495824124)
