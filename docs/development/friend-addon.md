# 910菜市场：主包与附属 mod 安装说明

`0.0.6-r15` 是包含 Friend API 1 的主线测试候选，「910菜市场-附属mod friend」是可选附属包，不是主包的必装依赖。本文沿用已发布 JAR 的原文件名与模组 ID。候选构建见 [GitHub Actions](https://github.com/Stars1eap/910townmarket/actions/workflows/build.yml)；旧正式版不会随源码更新而改变。

本修订主包文件名是 `townmarket910-neoforge-0.0.6-r15.jar`；替换旧主包，不要同时保留两件。已交付的 r1 和更早的独立 Friend 原件均与 r15 完成本地服务端启动、保存和停服验证；GitHub Actions 会另跑回归。

## 依赖与安装组合

| 组件 | 模组 ID / 版本 | 前置与限制 |
| --- | --- | --- |
| 910 菜市场主包 | `townmarket910` / `0.0.6-r15` | 声明 Minecraft `[26.3,26.4)`、NeoForge `[26.3.0.119,)`；启动验证使用 Minecraft 26.3、NeoForge 26.3.0.119、Java 25。可以单装。 |
| 910菜市场-附属mod friend（已交付） | `townmarket910_friend` / `0.0.6-special-friend-r1` | 必须安装同一个主包，要求 Friend API 1，加载器声明范围 `[0.0.6-r10,0.0.7)`。 |
| Friend 旧独立 JAR | `townmarket910_friend` / `0.0.6-special-friend` | 原始 JAR 未重编，已在 `r10` 启停验证；它仍可搭配原配 `0.0.6-r9-friendapi1`。不与新 Friend 同装。 |
| 可选 AE2 | `ae2` / `26.3.2-alpha` | 此 AE2 版本要求 GuideME `[26.3.7-alpha,)`；启动验证使用 `26.3.7-alpha`。两者都不是主包和 Friend 的必装前置。 |

- 客户端和服务端安装相同组合。只玩基础玩法放一件主包；想玩 Friend，再加一件附属包。一个实例不能同时装两个相同 ID 的 JAR。
- 原版 `0.0.6-r9`、正式版 `v0.0.6` 和旧整合版 Friend 不能代替 `r10` 主包。`r9-friendapi1` 是历史兼容包，升级到 `r10` 时移走，不要叠加安装。
- 版本区间是加载器的检查条件，不等于区间内每个版本都验证过。维护要求见[兼容准则](core-friend-compatibility.md)；下一次主包修订仍需测试已交付的 Friend 二进制。

## 旧档升级与验收范围

先关服、备份存档与原 `mods/`，在副本验收。升级不自动重铺旧城。旧整合版 `townmarket910-neoforge-0.0.6-special-friend` 与新版主包使用相同模组 ID，不能并装；切换为主包加独立附属包也不等于完成旧城原地迁移。r15 没有整城迁移入口。对于旧 Friend 存档，特别是有未结算交货、库存变更或日额度时，先用旧版本对账；不要在原档试装或随意关闭附属包。

Friend 默认配置只会写进当前世界的 `data/townmarket910/config/special-friend.properties`，变更启用状态后重启。专属配方、剧情定义在附属包；老物品 ID、共享结算和剧情执行仍由主包提供，避免旧物品注册缺失。

r15 本地启动验证覆盖主包单装、两份未重编的已发布 Friend、新构建 Friend，以及新构建 Friend 加 AE2/GuideME。r15 主包本地测试 JAR 的 SHA-256 为 `d11113018ceb54e987a58d9a264b2f1089a8460a81905cc815b63d54f605af68`。这些启动用例不等于客户端剧情、无线终端、真实库存交易或旧档整城迁移已验收。
