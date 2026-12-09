# 910 菜市场：Friend 双包候选

使用相同 Minecraft 26.3 / NeoForge 26.3.0.119 客户端和服务端。

- 仅基础玩法：安装 `townmarket910-neoforge-0.0.6-r9-friendapi1.jar`。
- 朋友服剧情、委托、循环夜市：在上一个 JAR 的基础上安装 `townmarket910-friend-0.0.6-special-friend.jar`。两端均安装。
- 不要同时安装旧的全量 Friend 或旧的 r9 主包。它们与兼容主包使用相同的模组 ID。
- 不自动修改既有城镇的布局编号。已玩过旧 Friend 的存档请先备份，在副本中验收；如有未对账的交货或 AE2 库存变更，应先在旧版本完成对账。
- 每份世界仍使用自己的 `data/townmarket910/config/special-friend.properties`；修改启用状态后重启服务器。

## 拆分边界

Friend 有独立 NeoForge 模组 ID，依赖 API 1 兼容主包，并负责注册剧情 JSON、默认开关和专属配方。未装 Friend 时主包不会加载 Friend 剧情账本或安排专属剧情居民。旧物品及客户端渲染资源仍在主包，以保留 `townmarket910:*` ID；剧情执行、共享结算、AE2 对账实现仍在兼容主包，不声称已完成全部玩法引擎迁移。

目前兼容主包从 Friend 分支产出，含 r9 更新。GitHub `main` 的原版 r9 尚不提供该接口，不可以跟此附属包混用。发布后续兼容主包时需保留 API 1，并分别验收单包、双包、旧存档和可选 AE2。

下载、校验值和验证范围见 [双包候选验收](friend-addon-verification.md)。
