# 图标槽位预览、水彩 Shift 与笔画灵敏度

PR #116 已于 2026-12-11 合入 `e7a5935eabfe19320b4c3c57ee0087ed7dc685eb`。划动笔画筛选仍需手动开启；高、中、低三档触发距离为 25、50、75 dp，默认中档。已保存的有效档位继续生效，各档仍受系统触摸容差约束。[PR #116](https://github.com/SandyYuR/Zhongzhou-Goose/pull/116) · [划动操作](../../features/keyboard/swipe-actions#键盘划动笔画筛选)

默认分支在 `a77bd6f38` 加入槽位预览，在 `015f4e413` 恢复水彩普通 Shift。槽位列表用当前图标主题绘制缩略图，复用行会清除上个槽位的图案，并取消待完成的加载。AndroidSVG 绘制时会更新文档内的路径边界与渐变引用。后台预览和键盘同时使用同一份已解析 SVG 时，渲染按文档串行。回归测试用不同尺寸并行绘制同一渐变，逐个核对像素。[两项代码改动](https://github.com/SandyYuR/Zhongzhou-Goose/compare/e7a5935eabfe19320b4c3c57ee0087ed7dc685eb...015f4e413f21e2abecc23821b978731a0e0f972f) · [给按键指定图标](../../features/editor/layout-editor#给按键指定图标)

逐字节比较 `b73552da2` 的父提交 `c1307b794` 后，确认 `once`、`lock` 已是原图，本轮恢复 `none`。三枚 Shift 的 SVG 摘要均与原件一致，独立图标主题和内置水彩包内的 126 项槽位一致。包内其余四个条目的内容逐字节一致。安装测试分别用上一版 LF 和 Windows CRLF 原件验证替换，并用等长的用户改图验证保留。[历史原图](https://github.com/SandyYuR/Zhongzhou-Goose/tree/c1307b794f6376977e17145c0a24b433f952e0bc/app/src/main/assets/bundled/icon_themes) · [来源与校验](./commit-map-2026-12-11-slot-previews-and-strokes.json)

API 35 模拟器 `rime` 已覆盖安装来自 `015f4e413` 的 x86_64 Debug 包，安装后的 APK 摘要与构建产物一致。在水彩布局点选主空格键，实际下拉窗口显示空格、退格和三种 Shift 缩略图。普通态为浅紫月牙，单次大写为深紫月牙，锁定态多一条下划线。设备上的水彩图标定义由旧版的 272801 字节更新为 272705 字节。[图标主题](../../features/theme/icon-themes#在布局里指定槽位)

16 个定向 JVM 测试类共执行 221 项，失败、错误和跳过均为零。ARM64 和 x86_64 两份 Debug APK 均通过白名单与原生链接审计。推送触发的完整 JVM 测试及四种 ABI 的签名 Release 构建均成功。[默认分支 CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48790615821)
