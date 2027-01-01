# 2027-01-02 键盘输入、候选显示与同步

代码从 [895528003](https://github.com/SandyYuR/Zhongzhou-Goose/commit/895528003f84040b07c73c23294f70bbeb0423a5) 更新到 [2128d9728](https://github.com/SandyYuR/Zhongzhou-Goose/commit/2128d972824d03a956c04bc1528326834eac01d3)，文档基线为 [dd101bd7e](https://github.com/SandyYuR/Zhongzhou-Goose/commit/dd101bd7eab7000896edd222cbf0152660c0af7b)。七个提交涉及 62 个文件，代码树为 `7f51e266837ddb7f32ca61d4bf73942d948220d6`。逐项对应的代码、用户说明和维护约束见[提交映射](./commit-map-2027-01-02-input-and-sync.json)。

## 键盘与统计

- 长按退格删空编码时收起旧 Esc 提示，独立的新按压允许继续删除正文。系统取消滑动会撤回临时选区。符号、Emoji 和颜文字面板也传递按下与抬起边界。[退格键](/features/keys/backspace-key) · [符号面板](/features/symbol-panel)
- 单次层退出后先恢复原来的常驻层或自定义数字盘。切层、滑动中间选区和取消事件不会消耗单次层。[宏键](/features/keys/macro-key) · [布局切换键](/features/keys/layout-switch-key)
- 共键按实际键面生成热力图标签，跨行键保留网格内的高度。保留全部方案汇总和单方案筛选。[输入统计](/features/input-statistics)

## 同步与恢复

- 本机同步目录、ID、远端集合及账号共同确定比较记录。同 ID 冲突保护两份快照，逐文件保存核对结果和待合并状态。下载核对版本、长度及快照头，上传后再次查询，必要时回读比对。目录按路径段核对，属性可以来自多个成功响应组。[WebDAV](/features/webdav-sync)
- 剪贴板分来源与类型按最近使用时间保留历史。SyncClipboard 处理特殊文件名并跳过已失效的历史附件。ClipCascade 区分读取中断和永久失效，保留重试队列及重复复制的新记录。反向代理子路径贯穿登录、会话验证和握手。[剪贴板同步](/features/clipboard-sync)

## 候选和预编辑

默认保留中州鹅的编码区、外侧圆角、长编码换行和主题配色。EVO 接口提供的多项提示及辅助候选仍共用原栏，位置可选跟随编码或尾部紧凑。候选高亮可单独配色，辅助渐变、单行滚动、空闲日期分别默认关闭。日期仅在允许的空闲输入视图中提供，提交前复核当前编辑器及引擎状态。[候选显示](/features/candidate-window#编码区显示与候选高亮)

## 上游对照

- 退格与键盘层参考 [d3b488e7](https://github.com/amzxyz/wanxiang-ime/commit/d3b488e783bbce061212f03742e7955f2b722b15)、[14b31421](https://github.com/amzxyz/wanxiang-ime/commit/14b31421840e16aed2e7eaa785f930912c6ac31a)、[3b0eb939](https://github.com/amzxyz/wanxiang-ime/commit/3b0eb9397041df1f939812fb8ce930132f56c9a2)、[6e324318](https://github.com/amzxyz/wanxiang-ime/commit/6e324318c554ba66663b36ce3c0f1e155ddd5f0f)、[c785b4ac](https://github.com/amzxyz/wanxiang-ime/commit/c785b4acb13855c4fceeb40212b2a8e1c6fce93e)。[0fc749f7](https://github.com/amzxyz/wanxiang-ime/commit/0fc749f7cda1abd5c92c95dda8f070281b0f34cb) 改为直接上滑清空并重排 26 键上滑符号。中州鹅沿用长按进入连删后滑入提示区清空的手势及原键位，检查编辑器是否接受全选与清空。
- 同步参考 [aeeb0bb5](https://github.com/amzxyz/wanxiang-ime/commit/aeeb0bb5900808b7a68e625da7e39cd6b46f4976)、[383c299d](https://github.com/amzxyz/wanxiang-ime/commit/383c299dc9c86433183929c18a5bb3e3a216aa9c)、[5993910a](https://github.com/amzxyz/wanxiang-ime/commit/5993910a0ba38e08367091ddba3009a13fe00303)、[729111f2](https://github.com/amzxyz/wanxiang-ime/commit/729111f2ae305643a3168d48b69eff5a16d20782)。
- 剪贴板参考 [f2476dca](https://github.com/amzxyz/wanxiang-ime/commit/f2476dcaaf9b1351e31e80624c57c18a91ea9b42)、[12e919bb](https://github.com/amzxyz/wanxiang-ime/commit/12e919bb652fb5809770fbc82ee8360270f54223)、[e400f535](https://github.com/amzxyz/wanxiang-ime/commit/e400f5350e12fba06250135c832ed93221a98e53)、[654adccb](https://github.com/amzxyz/wanxiang-ime/commit/654adccbc0f6de8353978aead463f55d3fce01f5)、[9234b3e8](https://github.com/amzxyz/wanxiang-ime/commit/9234b3e8de9f84bcdc924a1090f1d9e9669c947e)、[22fce75c](https://github.com/amzxyz/wanxiang-ime/commit/22fce75c5cb268bd29298b0b0e53e4521d6a8770)。
- 热力图及候选参考 [b3d3d381](https://github.com/amzxyz/wanxiang-ime/commit/b3d3d381407232c4dd5b2e299f9560580f929839)、[50170407](https://github.com/amzxyz/wanxiang-ime/commit/50170407a88cccf9ad561cd28ab57dae1f435e6b)、[bf6d6129](https://github.com/amzxyz/wanxiang-ime/commit/bf6d6129c2735c6d4e0a84f91c556814a22f5c97)、[48603d14](https://github.com/amzxyz/wanxiang-ime/commit/48603d143c4414367139c9004438f155340cfe99)。[d6641f38](https://github.com/amzxyz/wanxiang-ime/commit/d6641f381a445de0ff0a40ea36b4c489d29e6fbe) 改用常驻行。中州鹅按编码文字实测高度排版，空闲时仅在开启日期后显示日期行。

## 验证

本机使用锁定的 `android-sdk-20270101-1` 归档构建。首轮定向复核通过 73 项 JVM 测试，覆盖连续追加末字、隐藏光标回移、辅助横滑与短码复位，以及反向代理子路径和同步身份隔离。补充空闲日期回归后，一次定向运行在 Robolectric 加载字体时出现 `FileSystemAlreadyExistsException`。单独重跑该类的 9 项测试通过，最终提交的全量 JVM 测试共 582 份报告、5,047 项，失败、错误和跳过均为零。

x86_64 Debug APK 构建、AndroidTest Kotlin 编译、APK 白名单和原生链接审计通过。APK 的 SHA-256 为 `5d7206957a39a0fe32a65209903ff1bbafd353a9bd35b16688e8bedbd54e1748`，原生库满足 16 KiB 对齐要求，链接审计未检出 Fcitx C++ 依赖。

默认分支的 arm64-v8a 和 x86_64 签名 Release 构建及审计通过。核对六份设备报告，API 35 和 37 各通过 16 项设置页测试，API 34、35、36、37 各通过 8 项返回导航测试，共 64 项，失败、错误和跳过均为零。这次推送按路径选择了设置页和返回导航。单行编码与辅助候选的设备用例属于完整前端测试。[Commit CI](https://github.com/SandyYuR/Zhongzhou-Goose/actions/runs/53169321765)
