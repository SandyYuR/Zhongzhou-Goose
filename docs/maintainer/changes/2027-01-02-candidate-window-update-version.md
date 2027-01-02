# 候选空窗与短版本识别 · 2027-01-02

代码从 [2128d9728](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2128d972824d03a956c04bc1528326834eac01d3) 更新到 [f849cd68f](https://github.com/SandyYuR/Zhongzhou-Goose/commit/f849cd68fc33c1af9fa7f8ff3130481a2a233d59)，文档基线为 [290aebd97](https://github.com/SandyYuR/Zhongzhou-Goose/commit/290aebd9753ef1774536a4a852f3e4a2de33c0d6)。本轮修正「始终」候选窗在主题重建后的空显示，以及 CI 中短提交号被更新器误判为版本号的问题，逐项来源见[提交映射](./commit-map-2027-01-02-candidate-window-update-version.json)。

## 候选窗口

`InputDeviceManager` 在「始终」模式下保留候选事件订阅，由 `CandidatesView` 根据预编辑区、主候选和提示等内容决定显隐。切换深浅色主题会重建候选窗口并回放当前帧，空缓存页不再强制显示或留下翻页按钮。空菜单分页统一为 `PagedCandidateEvent.Data.Empty`，语音输入时的光标变化也不会移动空窗。该问题在此前版本已存在，与 librime SDK 更新无关。[候选窗口](/features/candidate-window)

## 更新检查器

CI 的浅检出没有版本标签时，`git describe` 可能返回纯数字短提交号。更新器现在只比较三段版本号和可选的提交计数，忽略提交哈希、日期和 ABI 后缀。无法取得可比较的版本号时，继续按发行时间与本机构建时间判断；本次 SDK 锁和归档校验正常。[更新检查器](/features/update-checker)

## 验证

| 范围 | 结果 |
| --- | --- |
| 相关 JVM 回归 | 144 项通过，包含主题重建空窗、空分页、有内容显隐和短版本时间判断 |
| 完整 JVM 测试 | 5051 项通过，失败、错误和跳过均为 0 |
| Android 构建 | Debug APK、AndroidTest Kotlin 编译通过，APK 原生库白名单与链接审计通过 |
| 文档门禁 | VitePress 构建、链接、历史完整性、目录、搜索与差异检查通过 |

本轮未安装到设备验证；维护约束同步见[正确性契约](/maintainer/implementation/correctness-contracts#候选目标、坐标与展示快照)。
