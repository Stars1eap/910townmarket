# 服主指南

[项目首页](../../README.md) · [玩家手册](playing.md) · [市场与采购](market.md)

## 部署与升级

1. 使用 **Java 25、Minecraft 26.3、NeoForge 26.3.0.119**。服端和所有客户端安装同一个 Release 的 JAR，不装多个修订副本；可选联动不等于强制前置。
2. 升级前停服并备份世界与 `mods/`。第一次加载目标世界会生成该世界自己的数据和默认配置。
3. **不删已有世界、不用新版强制翻修旧城。** 想试新版布局，另开随机种子的结构生成测试世界。若需回滚整座城或剧情，恢复更新前的世界备份，不建议把新档直接交给旧 JAR。

布局 26 的新增床位、街坊和暗巷摊位只用于新生成的城镇。保留既有存档时，不修改其布局编号，也不自动重铺；终端、账目和委托可继续使用。

### 开启内置 Friend（`0.0.7-r3` 候选）

1. 先备份。客户端和服务端均使用以下目标版本组合：**Minecraft `26.3`、NeoForge `26.3.0.119`、Java `25`、`townmarket910-neoforge-0.0.7-r3.jar`** 组合。两端都移走旧主包、独立 Friend、`-friendapi1` 或旧整合包。
2. **仅使用 AE 仓储联动时**，客户端和服务端都加装 AE2 `26.3.2-alpha` + GuideME `26.3.7-alpha`。剧情、委托与夜市不需要这两项。
3. 启动一次以生成默认配置，再停服编辑 `<存档>/data/townmarket910/config/special-friend.properties`，设 `enabled=true` 后重启。新档默认关闭，已有显式设置保留。详见[依赖与启用步骤](../development/friend-addon.md)。

## 世界数据与权限

| 路径 | 用途 |
| --- | --- |
| `<world>/data/townmarket910/` | 团队市场、城镇登记、布局、个人剧情、工程与其他世界级数据。 |
| `<world>/data/townmarket910/teams.json` | 当前世界的团队数据；保存时保留 `teams.json.bak` 以便故障恢复。 |
| `<world>/data/townmarket910/config/` | 当前存档的经济、阶段、商品目录、图标、配置包和采购前瞻默认配置。 |

不再读取实例级 `config/910/`。请勿把另一存档的数据目录拷到新的正式世界当模板；配置和实际余额、关系不是同一类数据。交易时由服务端校验价格、授权、库存、余额、阶段和日额度。创造模式与 OP 权限不是一回事；管理节点须通过相应的服务器权限检查。

## 开启采购前瞻

1. 加载目标世界一次，然后退出该世界或关闭服务器。
2. 在该世界的 `data/townmarket910/config/910-procurement-preview.json` 将 `"enabled"` 改为 `true`，保存后重启世界。默认关闭；其他存档不受影响。
3. 进游戏，从阿玖的「城镇采购公函」确认本世界状态、里程碑和贡献。商品 ID 缺失会跳过，无须为了配置里的某个联动物品硬装其他模组。[资格与定价](market.md#采购前瞻的默认解锁条件)

## 常用命令

| 命令 | 用途 |
| --- | --- |
| `/910 guide` · `/910 team` · `/910 townmarket` | 指引、团队界面与市场入口。仍检查相应世界权限。 |
| `/910 team create <名称>` · `/910 team invite <玩家>` | 创建团队、邀请成员；被邀请者用 `/910 team accept` 接受。 |
| `/910 townmarket search <关键词>` · `/910 townmarket orders` | 搜索市场、查看订单。满权限和参数以服务端命令补全为准。 |
| `/910 admin status` | 检查管理状态。下列 `/910 admin` 子命令都只面向有相应权限的管理员。 |
| `/910 admin stall locate` · `/910 admin stall tp-structure` | 排查城镇选址、传送到有效结构。不会为没有合格选址的存档强造一座城。 |
| `/910 admin stall refresh` | 管理员刷新入口；不要用它试图重铺地形或迁移已有城镇。 |
| `/910 admin access grant <玩家>` · `/910 admin access revoke <玩家>` | 管理终端访问授权。 |
| `/910 admin team list` · `/910 admin team info <团队>` | 查当前世界的团队数据。 |
| `/910 admin config list` · `/910 admin config reload` | 查看配置项及在支持时重新加载。启用采购前瞻按上面停服后修改的步骤。 |

> **数据重置不是日常维护。** 数据重置会改动当前世界的数据，即使有自动备份也应先做整档备份。权限和操作结果有问题时，先查日志、命令提示和备份，不要反复尝试。开发与调试请用隔离存档。

## 服务器问题怎么报告

请提供 Minecraft、NeoForge、Java、模组版本、所在维度以及可重现的操作步骤；城镇生成问题再附结构生成开关、可分享的种子/坐标和相关截图。不要上传完整服务器存档、令牌、账户数据或含隐私的日志。[提交 Issue](https://github.com/Stars1eap/townmarket910/issues/new/choose)
