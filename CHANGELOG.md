# Changelog

## [1.7.3]

### 新增

- `ooInfo` 新增五处反射注入，旧版 GT 缺类或缺字段时自动跳过、不影响原显示：
  - DTPF
  - LATEX
  - QFT
  - 神锻
  - 束流，LHC及其相关机器
  - BEC
- `@Mod` 增加 `acceptableRemoteVersions = "*"`：允许客户端与服务端版本不一致时完成握手
- 新增几处多方块运行时状态注入，读取 `writeToNBT()` 之外的数据，类名不匹配或旧版 GT 缺类时自动跳过：
  - 束流，LHC相关
  - BEC相关

### 修复

- 修复 WAILA 包体积超限导致掉线：NBT 超过 24 KB 时逐 key 打印体积，并裁掉 `mOutputItem*` / `mOutputFluids*`
- 缓存每行脚本的 MD5，避免每次 WAILA 请求重复计算，`initEngine()` 时一并清空
- `getBody()` 改用 `n.hashCode()`，省掉一次整棵 NBT 树的字符串化

## [1.7.2] - 2026-11-24

### 新增

- 反射读取 `goodgenerator` 的 `AntimatterForge` 私有字段 `modifiers` 与 `upgradeFluids`
- 合并 WailaAlignFix v1.0.5（作者 shinyashen，见 PR #1）：修复 Waila 多列 tooltip 的右对齐列偏移与宽度测量，粗体段、中英混排及 Angelica 字体度量现在与绘制一致

### 依赖

- 新增 `compileOnly` 依赖 Angelica 2.2.43，仅用于字体度量访问器，不打入 jar；未安装 Angelica 时自动回退原版度量

## [1.7.1]

### 新增

- `ooInfo` 新增 `IGregTechDeviceInformation#getExtraInfoData()` 条目。

## [1.7.0] - 2026-11-20

### 新增

- 支持读取 GT 机器的 `IGregTechDeviceInformation`：脚本可通过 `ooInfo`、`ooInfoMap`、
  `ooInfoDecodable` 访问 `writeToNBT()` 之外的信息（例如束流线、扫描仪面板上的数据）。
  全部通过反射实现并逐项探测能力，旧版本 GT 会自动降级，不影响 WAILA 显示。

### 修复

- 修正 NEI / waila / GT5U 的依赖版本：原版本已不在 GTNH Maven ，导致项目无法解析依赖、
  IDE 无法索引。
- 修复脚本合并时正则严重回溯的问题：`mergeConfig()` 中的变长 lookbehind 在长脚本上耗时约 9.6 秒，
  游戏内 `Initialization` 阶段约 23 秒；改为分组匹配后降至约 0.02 秒，输出与原实现完全一致。

### 变更

- 移除内置的 `GTNHScript`：默认不加载的历史实现，其显示内容已由 XML 脚本覆盖。

## 兼容性

| 环境 | GT 版本 | Waila | Nashorn 来源 |
| --- | --- | --- | --- |
| GTNH 2.8 | 5.09.51+ | 1.8.x | JDK 8 自带 |
| GTNH 2.9 | 5.09.54+ | 1.19.x | lwjgl3ify 提供 |
| 其他（Java 11+） | — | — | 首次启动自动下载 |
