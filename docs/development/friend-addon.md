# 910 菜市场：主包与 Friend 安装说明

`0.0.6-r10` 是包含 Friend API 1 的主线测试候选，Friend 不是主包的必装依赖。候选构建见 [GitHub Actions](https://github.com/Stars1eap/townmarket910/actions/workflows/build.yml)；旧正式版不会随源码更新而改变。

城市版主包文件名是 `townmarket910-neoforge-0.0.6-r10-city.jar`，内部版本仍为 `0.0.6-r10`；替换旧主包，不要同时保留两件。已交付的 r1 和更早独立 Friend 原件会分别与候选主包启动回归。

## 依赖与安装组合

| 组件 | 模组 ID / 版本 | 前置与限制 |
| --- | --- | --- |
| 910 菜市场主包 | `townmarket910` / `0.0.6-r10` | 声明 Minecraft `[26.3,26.4)`、NeoForge `[26.3.0.119,)`；启动验证使用 Minecraft 26.3、NeoForge 26.3.0.119、Java 25。可以单装。 |
| Friend 新候选 | `townmarket910_friend` / `0.0.6-special-friend-r1` | 必须安装同一个主包，要求 Friend API 1，加载器声明范围 `[0.0.6-r10,0.0.7)`。 |
| Friend 旧独立 JAR | `townmarket910_friend` / `0.0.6-special-friend` | 原始 JAR 未重编，已在 `r10` 启停验证；它仍可搭配原配 `0.0.6-r9-friendapi1`。不与新 Friend 同装。 |
| 可选 AE2 | `ae2` / `26.3.2-alpha` | 此 AE2 版本要求 GuideME `[26.3.7-alpha,)`；启动验证使用 `26.3.7-alpha`。两者都不是主包和 Friend 的必装前置。 |

- 客户端和服务端安装相同组合。只玩基础玩法放一件主包；想玩 Friend，再加一件附属包。一个实例不能同时装两个相同 ID 的 JAR。
- 原版 `0.0.6-r9`、正式版 `v0.0.6` 和旧整合版 Friend 不能代替 `r10` 主包。`r9-friendapi1` 是历史兼容包，升级到 `r10` 时移走，不要叠加安装。
- 版本区间是加载器的检查条件，不等于区间内每个版本都验证过。维护要求见[兼容准则](core-friend-compatibility.md)；下一次主包修订仍需测试已交付的 Friend 二进制。

## 旧档升级与验收范围

先关服、备份存档与原 `mods/`，在副本验收。升级不自动重铺旧城。对于旧 Friend 存档，特别是有未结算交货、库存变更或日额度时，先用旧版本对账；不要在原档试装或随意关闭附属包。

Friend 默认配置只会写进当前世界的 `data/townmarket910/config/special-friend.properties`，变更启用状态后重启。专属配方、剧情定义在附属包；老物品 ID、共享结算和剧情执行仍由主包提供，避免旧物品注册缺失。

基础 r10 的启动验证覆盖主包单装、未重编的旧 Friend、新 Friend、新 Friend 加 AE2/GuideME。城市版产物以该提交的 Actions 或对应的独立验证记录为准。它不等于实际客户端剧情、无线终端或真实库存交易、以及带未结订单的旧档迁移已经验收。
