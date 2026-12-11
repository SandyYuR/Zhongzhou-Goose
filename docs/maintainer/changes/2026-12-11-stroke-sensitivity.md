# 2026-12-11 划动笔画灵敏度与慢划识别

> 后续复核：PR #116 将高、中、低三档调整为 25、50、75 dp，默认值和无效偏好的回退值改为中档。下方的审阅回归表记录 PR #111 当时的结果。[PR #116 合入提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/e7a5935eabfe19320b4c3c57ee0087ed7dc685eb) · [现行划动距离](../../features/keyboard/swipe-actions#键盘划动笔画筛选)

PR #111 的最终分支头为 `4aa4fd540a1646b137fa85efde56fbb5fcde258b`。默认分支在 `d44b9bbccd1c07fd28cbe89197f8d104840bf3df` 上压缩合入为 `03132859cabe4323e52e0382d323ba1738056100`，内容树与 PR CI 的合并版本一致。[合入提交](https://github.com/SandyYuR/Zhongzhou-Goose/commit/03132859cabe4323e52e0382d323ba1738056100) · [提交映射](./commit-map-2026-12-11-stroke-sensitivity.json)

「键盘 → 按键行为」新增高、中、低三档划动笔画灵敏度。开启划动笔画后可选择档位，设置搜索可以直接定位到该项。布局编辑页移除了辅助选择栏下方重复的笔画类别提示。[划动距离与使用方法](../../features/keyboard/swipe-actions.md#键盘划动笔画筛选)

## 审阅回归

原投稿 `a2515d96f2a1ae9704cff5647ced15376640027b` 与修订版使用相同的 Robolectric 场景。手势用例在 API 35 向同一排字母键派发触摸事件，设置用例在 API 23 先执行迁移，再直接打开「按键行为」页。

| 场景 | 原投稿 | 修订后 |
| --- | --- | --- |
| 高档，250 ms 越过所选距离 | 输入一笔横 | 输入一笔横 |
| 高档或低档，50 ms 已移动 20 dp，320 ms 才越过所选距离 | 两档都没有输出 | 两档都输入一笔横 |
| 迁移版本 2，旧滑杆整数为 0 | 页面显示低档 | 页面显示低档 |
| 迁移版本 3，再次读到旧滑杆整数 0 | 打开页面时抛出 `ClassCastException` | 页面显示低档 |
| 迁移版本 2，恢复出异常布尔值 | 打开页面时抛出 `ClassCastException` | 页面显示高档 |

本机 147 项定向 JVM 测试全部通过，包含上述六个场景。固定来源的笔画表生成检查和 15 项数据与打包用例通过。ARM64 Debug APK 通过白名单、笔画表摘要和原生链接检查。Windows 构建时按 Git 原始字节还原了检出时被转换为 CRLF 的笔画数据和许可文件。

PR CI 的 Debug APK 构建通过。JUnit 报告记录了 3,789 项应用测试、24 项构建逻辑测试和 71 项前端设备测试，失败、错误、跳过均为零。[PR CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/48697673170)
