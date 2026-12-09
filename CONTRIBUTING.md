# 贡献与构建

> **开始前必读：** [仓库开发准则（AGENTS.md）](AGENTS.md) · [主包与 Friend 兼容准则](docs/development/core-friend-compatibility.md)。这一要求也适用于只读分析与 AI 接手。

[项目首页](README.md) · [开发记录](docs/development/README.md) · [版本归档](docs/releases/README.md)

欢迎报告生成、通行、对话、交易和存档问题，也欢迎提出镇民故事、室内布置与长期经营的改进。先搜索 [现有 Issues](https://github.com/Stars1eap/townmarket910/issues)，然后使用[问题或提议模板](https://github.com/Stars1eap/townmarket910/issues/new/choose)。不要在公开附件里放个人账户、令牌、真实服务器备份或未脱敏日志。

## 本地构建

使用 **JDK 25** 和仓库内 Gradle Wrapper；联网时可用：

```sh
./gradlew :neoforge:build
```

Windows 使用 `./gradlew.bat :neoforge:build`。构建产物在 `neoforge/build/libs/`，v0.0.6 的文件为 `townmarket910-neoforge-0.0.6.jar`。[GitHub Actions](https://github.com/Stars1eap/townmarket910/actions/workflows/build.yml) 用 Java 25 构建，触发条件是 `main` 推送、`v*` 标签推送、PR 或手动运行。仅推送专属分支不自动触发该构建；CI 产物不是正式 Release。

已准备本地依赖的 Windows 环境可用离线脚本：

```powershell
./build-offline.ps1 -JavaHome "C:/path/to/jdk-25" -MinecraftHome "C:/path/to/.minecraft"
```

离线需要本地 Minecraft 26.3 客户端及依赖库；AE2 编译依赖置于 `libs/`，这不意味着玩家安装时有 AE2 强制前置。

专属篇候选在 `feature/v0.0.6-special-friend` 维护。用 `./gradlew :neoforge:check :neoforge:build`（Windows 用 `./gradlew.bat`）验证实际构建改动，文件名和基线见 [候选清单](release-manifest.json)。仅整理文档则检查链接和差异，不更新构建哈希。不要将发布 JAR 放在源码根目录；Wrapper JAR 和 `libs/` 的编译依赖是例外，应保留。

## 验证改动

- **地形与城镇**：用彼此独立的随机新档，启用结构生成；记录出生点、选址、布局与复现坐标。检查不同地形下入口、半砖坡道、跨水道路、城墙边坡与港口条件，不只用同一个固定种子。
- **故事与作息**：走真正的登记和 NPC 交互，验证材料足够/不足、重复交付、跨午夜、回访、暂停/恢复和保存。注明什么时候快进了游戏或用了管理命令。
- **市场与持久化**：在两份存档核对进度、权限、日额度和配置隔离。数据仅落当前 `<world>/data/townmarket910/`，不回读实例级 `config/910/`；需关注价格边界和跨渠道交易。
- **先隔离再测试**：不覆盖个人正在使用的存档。为团队并发、重启、区块卸载等场景单独留记录，不拿单人快进替代。

## 整理版本

专属候选只推自己的分支；不默认合并 `main`、部署、打标签或上传 Release。若维护者明确要求修复包，沿用 `v0.0.6-special-friend-rN` 和 `townmarket910-neoforge-0.0.6-special-friend-rN.jar`，不擅自升到下一个版本。

1. 版本由维护者决定。正式版使用 `vX.Y.Z` 与 `townmarket910-neoforge-X.Y.Z.jar`，同版本修整沿用 `vX.Y.Z-rN` 与 `townmarket910-neoforge-X.Y.Z-rN.jar`。例如历史修整 `v0.0.5-r3`；不要给新包随意添加 `playtest` 后缀。原有归档文件不为对齐命名而重传。
2. 同步 [CHANGELOG](CHANGELOG.md)、对应的 `.github/changelogs/<tag>.md` 和[开发记录](docs/development/README.md)。按照 [Release 模板](.github/changelogs/TEMPLATE.md) 分开写变化、安装与兼容性、实际验收和已知边界。
3. 主包、附属包或联动版本有变动时，同步更新 [README 依赖速查表](README.md#主模组与附属模组依赖)和 [Friend 安装依赖表](docs/development/friend-addon.md#依赖与安装组合)。以双方 `neoforge.mods.toml` 和实际扩展 API 为准，注明模组 ID、版本范围、客户端/服务端、必装或可选、已验证组合及旧版替换规则；将经过验证的组合和仅能被加载器接受的范围分开写。
4. 真正发布新包前构建、备份、校验构建与部署副本的 SHA-256。Release 的 tag、JAR 与清单对应；发布后既有标签和下载文件保持不动。仅更新 README、说明或 Release 排版时不升版本、不重建同名 JAR。

项目许可证见 [CC0 1.0](LICENSE)。
