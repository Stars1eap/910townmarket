# 910菜市场 · 内置 Friend 玩法

从 `0.0.7` 开始，所有玩家只安装一个 `townmarket910-neoforge-0.0.7-r1.jar`。Friend 剧情、专属委托及循环夜市已内置，不需要额外 JAR，也不会默认开启。候选构建见 [GitHub Actions](https://github.com/Stars1eap/910townmarket/actions/workflows/build.yml)。

## 依赖与安装组合

在打开存档开关之前，先安装所需组合。以下版本是本候选已做服务端启停验证的组合，不代表其他版本也已验证。多人服需在客户端与服务端使用同版模组。

| 组件 | 指定版本 | 何时安装 |
| --- | --- | --- |
| Minecraft | `26.3` | 必装 |
| NeoForge | `26.3.0.119` | 必装 |
| Java | `25` | 必需运行环境 |
| 910菜市场（内置 Friend） | `0.0.7`：`townmarket910-neoforge-0.0.7-r1.jar` | 必装；同一版本的主包两端各装一份 |
| Applied Energistics 2（AE2） | `26.3.2-alpha` | 可选：仅使用 AE 仓储联动时两端加装，与下列 GuideME 配套 |
| GuideME | `26.3.7-alpha` | 仅随上述 AE2 联动组合安装，不是 Friend 的前置 |

只玩 Friend 剧情、专属委托、循环夜市时，不需要 AE2、GuideME 或其他额外模组。Crop & Kettle、Pantry for Blockheads 等只涉及条件配方，不是开启 Friend 的前置，此处不承诺其联动版本已验证。

升级前备份并在副本验证。将旧主包、独立 `townmarket910_friend`、`-friendapi1` 或 `townmarket910-neoforge-0.0.6-special-friend` 旧整合包从两端 `mods/` 移走，别和新主包同时安装。

## 在当前存档启用

1. 用新版进入一次存档，让它生成配置，再退出或停服。单机的 `<存档>` 在 `saves/` 下，服务器的 `<存档>` 是 `level-name` 对应的世界目录。
2. 打开 `<存档>/data/townmarket910/config/special-friend.properties`，把 `enabled=false` 改成 `enabled=true`。
3. 重新进入存档或启动服务器。若要暂停 Friend，改回 `false` 再重启。不要手工删除账本。

已有 `enabled=true` 的存档会继续使用原设置。开关不会重铺旧城，也不会迁移旧整合版城镇。升级旧正式服前先备份并在副本验证，尤其要核对未结订单、日额度和仓储。启停检查不等于实际多人玩法、AE 库存交割或旧城原地迁移已验收。

## 夜市交货与查账

完成主线开市后，在镇务手册的 Friend 订单页顶部查看本轮主题、换轮日、收货岗和两条交货路线。只需选一条。已结单、待核对或用另一经营身份交过时，柜台只提供账单查看，不显示交货按钮。货款计入交货时的经营账户，组队与独行账目分开。
