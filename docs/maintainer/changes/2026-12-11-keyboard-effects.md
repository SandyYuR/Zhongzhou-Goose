# 2026-12-11 键盘特效绘制与设置联动

代码基线为 `bfcdc416c4bfc6ed023a4ef04bb481a60ee6d8a8`，文档基线为 `3feb11e2889959d5220281401b2bb7bd205785d4`。原提交 `04ba6d6c566863389532d698338d5d07dc647710` 与本轮修复共同整理为七笔线性提交。验证检出中的 `refs/verify/before-keyboard-effects-series-20261211` 保存了重写前的分支头。最终内容树为 `d8072a331c24b73df0fdcbfd79a13c9a962a3fea`。[代码差异](https://github.com/SandyYuR/Zhongzhou-Goose/compare/bfcdc416c4bfc6ed023a4ef04bb481a60ee6d8a8...284ced4b239722fc63ced5bca922f679722a5a04) · [逐提交映射](./commit-map-2026-12-11-keyboard-effects.json)

| 提交 | 内容 |
| --- | --- |
| `7585f2b19` | 工具栏切换动画默认关闭，退出时只清理实际按过的按钮 |
| `62e5151d8` | 轨迹按需排帧，粒子位置直接计算，按动画进度调制所选透明度 |
| `c2ceb4dc3` | 浮动候选窗共用位移动画，从当前画面衔接最新方向和强度 |
| `ad25d1142` | 键盘样式分为八组，设置搜索定位到分组内的可见行 |
| `8c395bd4f` | 光效调色盘实时预览，打字特效开关控制自定义颜色开关及取色入口 |
| `e1f1ed9e2` | 更新光效参数时清理当前特效，下一次触发读取新参数 |
| `284ced4b2` | 使用主题列表通知刷新配对结果，选中项复用该次分组 |

相对发行标签 `0.1.3` 的提交距离由 950 增至 956。CI 签名 APK 的版本名为 `0.1.3-956-g284ced4b2`，版本码为 `112`。

## 组件验证

对照使用原提交和最终提交的 API 35、mdpi Robolectric 组件，按 16 ms 步进。轨迹到达端点的那一帧计入停留样本。

| 场景 | 原提交 | 本次修订 |
| --- | --- | --- |
| 星轨或龙游首个落点 | 62 次回调，0 个图元 | 0 次回调 |
| 龙游静止到淡出前 | 32 帧，224 次路径绘制 | 到达时 1 帧，7 次路径绘制 |
| 浮窗连续移动 60 次，每次 3 dp | 60 个动画对象 | 1 个动画对象 |
| 星尘和落字采样，所选 alpha 依次为 0、127、255 | 三组最高像素 alpha 都为 255 | 最高像素 alpha 依次为 0、127、255 |
| 星尘 200% 密度，20 次连续触发 | 一帧最多 384 个点 | 一帧最多 384 个点 |

另在已附着到窗口的浮窗上由框架派帧，两种绘制模式下均有 59 个采样显示形变，停止移动后均恢复原形并结束动画。工具栏保留了同尺寸连续切页 10 次时向父布局发起 0 次重新布局请求的行为。宽度连续变化 10 次时，两个隐藏页共执行 20 次布局。真实设备的帧时、耗电和首候选延迟待采样。

## 构建与发行包核对

本机在最终提交上通过 57 项定向 JVM 回归和 7 项组件探针。ARM64 Debug 的 APK 白名单及原生链接审计通过。Commit CI 的 3,758 项应用 JVM 测试、24 项构建逻辑测试全部通过，失败、错误、跳过均为零。四个 ABI 的签名 Release 全部构建成功。[本次 Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48615810802)

校验 CI 产物摘要后，对比两个 ARM64 签名 APK 的 DEX。旧版 `KeyEffectView.onDraw` 有三处调用 `particlePos`，该方法每次构造一个 `Pair` 并装箱两个浮点坐标。新版绘制直接使用浮点乘加，`KeyEffectView` 中的 `Pair` 引用和 `onDraw` 中的 `Float.valueOf` 调用均为零。[ARM64 签名构建](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48615810802/job/149400246920)

| 核对的 APK | SHA-256 |
| --- | --- |
| 原提交 ARM64 签名 Release | `f13ce0046896097ee217450fcc704fd3af680dd63cfa385063e10e0294e963f6` |
| 最终提交 ARM64 签名 Release | `df44c518496b1424a3a1e50bfd1c6f9e83d3b7ba56b6389ee079806bdbe9bf13` |
| 最终提交本机 ARM64 Debug | `c0b9fd20351fe98d6fd1d84f92a3f08b0ab28367804da61e8fa622d276a1cf26` |

使用说明见[键盘样式与调色盘](../../features/theme/theme-editor.md#按键打字特效与落字特效)和[候选窗柔性形变](../../features/candidate-window.md#候选窗柔性形变)。
