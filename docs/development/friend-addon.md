# 910 菜市场：Friend 双包候选

## 依赖与安装组合

此表只适用于 Friend 分支的双包候选。客户端和服务端使用相同的 Minecraft、NeoForge 和模组版本；已验证的运行环境为 Minecraft **26.3**、NeoForge **26.3.0.119**、Java **25**。

| 组件 | 模组 ID / 版本 | 前置 | 安装位置 |
| --- | --- | --- | --- |
| 910 菜市场兼容主包 | `townmarket910` / `0.0.6-r9-friendapi1` | Minecraft `[26.3,26.4)`、NeoForge `[26.3.0.119,)`；运行环境用 Java 25。无需 Friend、AE2 或 GuideME。 | 客户端和服务端 |
| Friend 附属包 | `townmarket910_friend` / `0.0.6-special-friend` | `townmarket910`，加载器声明范围 `[0.0.6-r9-friendapi1,0.0.7)`，并且主包必须提供 **Friend API 1**。当前请使用同批产物里的兼容主包；版本落在范围内不代表已经验证。 | 加装时，客户端和服务端都装 |
| AE2（可选） | `ae2` / `26.3.2-alpha`（已做启动验证） | 此 AE2 版本要求 GuideME `[26.3.7-alpha,)`；已配套验证 `26.3.7-alpha`。两者都不是主包或 Friend 的启动前置。 | 启用 AE2 联动时，客户端和服务端都装 AE2 与 GuideME |

版本区间中，`[` 包含对应端点，`)` 不包含对应端点；没有写上限不代表所有未来版本都经过验收。正式的加载条件见[主包元数据](../../neoforge/src/main/resources/META-INF/neoforge.mods.toml)和[附属包元数据](../../friend/src/main/resources/META-INF/neoforge.mods.toml)。

| 想玩什么 | 放入 `mods/` |
| --- | --- |
| 基础城镇与市场 | `townmarket910-neoforge-0.0.6-r9-friendapi1.jar` |
| Friend 剧情、委托、循环夜市 | 兼容主包 + `townmarket910-friend-0.0.6-special-friend.jar` |
| Friend + AE2 团队公仓 | 上述两件 + AE2 + GuideME |

每个实例只能放一份 `townmarket910`。`main` 的原版 r9 不提供 Friend API 1，旧整合版 Friend 也不是本附属包需要的主包；改装双包时应从 `mods/` 移走旧包，而不是叠加安装。

## 旧档升级与配置

- 不自动修改既有城镇的布局编号。已玩过旧 Friend 的存档请先备份，在副本中验收；如有未对账的交货或 AE2 库存变更，应先在旧版本完成对账。
- 每份世界仍使用自己的 `data/townmarket910/config/special-friend.properties`；修改启用状态后重启服务器。

## 拆分边界

Friend 有独立 NeoForge 模组 ID，依赖 API 1 兼容主包，并负责注册剧情 JSON、默认开关和专属配方。未装 Friend 时主包不会加载 Friend 剧情账本或安排专属剧情居民。旧物品及客户端渲染资源仍在主包，以保留 `townmarket910:*` ID；剧情执行、共享结算、AE2 对账实现仍在兼容主包，不声称已完成全部玩法引擎迁移。

目前兼容主包从 Friend 分支产出，含 r9 更新。GitHub `main` 的原版 r9 尚不提供该接口，不可以跟此附属包混用。发布后续兼容主包时需保留 API 1，并分别验收单包、双包、旧存档和可选 AE2。

下载、校验值和验证范围见 [双包候选验收](friend-addon-verification.md)。
