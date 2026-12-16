# 2026-12-16 设置页转场与返回手势

本轮在本地 Zhongzhou-Goose 代码分支上调整设置页动画，未提交或推送。代码基线为 e49adc1271ae5f06ac2d2c75f9572e395967f86a，文档基线为 afd8e63a8b126bbee2c00940def159c61e208140。验证记录位于工作区外的 .verify/motion-1216/。

## 交互与实现

- 新安装或没有保存过样式时默认使用 MD3 横向共享轴，返回跟随前进，标准时长 300 ms。另保留快速 200 ms 和舒缓 450 ms。预测性返回预览默认关闭。
- 样式选择中保留原有的横向与纵向全屏推拉作为可选的 B 风格。底页移动一屏的四分之一并加 12% 遮罩。缩放、淡入淡出和无动画也继续可选。已保存的 horizontal、vertical 值保持原样，呈现原来的全屏推拉行为。
- 设置页的标题栏和正文共用同一时间线。按键转场使用 Material 动画；边缘返回只从系统正在发送的导航事件读取方向并由系统手势进度控制。手势取消会恢复页面裁剪、位置、透明度、缩放和阴影。
- 快速连续返回时，AndroidX 可能已移除上一页。若当前转场树内没有配对的另一张设置页，只让目标页稳定显示，避免空白处重复淡入或推入。

实现参考 [MaterialSharedAxis](https://github.com/material-components/material-components-android/blob/1.14.0/lib/java/com/google/android/material/transition/MaterialSharedAxis.java)、[MaterialMainContainerBackHelper](https://github.com/material-components/material-components-android/blob/1.14.0/lib/java/com/google/android/material/motion/MaterialMainContainerBackHelper.java)、[Telegram ActionBarLayout](https://github.com/DrKLO/Telegram/blob/master/TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java) 与 AndroidX Transition 和 Navigation Event 的页面转场实现。继续沿用项目现有 AndroidX 与 Material 依赖。

## 验证

- 定向 JVM 测试通过 48 项，无失败、错误或跳过。覆盖默认与旧设置、MD3 按键转场、手势方向、前后页面裁剪、手势取消清理、快速中断接续、无配对出场页的快速返回，以及系统运动设置回归。
- SettingsNavigationGesturesTest 在唯一 AVD rime 的 API 35 模拟器验证左右边缘取消与提交、MD3 卡片与 B 风格推拉、其他旧样式、快速连续按返回、页面搜索、主题列表横滑以及取消和提交系统返回。设备日志与截图留在 .verify/motion-1216/。
- 最终 Debug APK 通过仓库 APK 文件白名单、DirectRime 链接审计和 16 KiB zip 对齐。APK SHA-256 为 a518a78fa06f55d8e0d7c5ae8c7264d50c716139d5e7037112a7798683d33975，已与 rime 模拟器内主包摘要核对一致。

未在 API 34 或 36、其他厂商系统和实体设备上验证，也没有触发远端 CI。
