# 开发记录与验收

> **接手与发版前必读：** [仓库开发准则](../../AGENTS.md) · [主包与 Friend 兼容准则](core-friend-compatibility.md)。

[项目首页](../../README.md) · [完整更新日志](../../CHANGELOG.md) · [版本归档](../releases/README.md) · [开发与贡献](../../CONTRIBUTING.md)

这里记录每次改动要解决的问题、选用的做法，以及它实际通过了什么验证。**Release 说明不等同于测试报告；自动化通过也不等同于已在新存档实机走完整流程。**

## 正在维护：朋友服专属篇

`feature/v0.0.6-special-friend` 从 `v0.0.6-r1` 分出。当前候选保留原 Boundless 任务链与奖励，新增独立的 `001–040`、夜市结算和可选 AE2 团队供货。它不是正式 Release，也不替换主线安装包。

| 要找什么 | 入口 |
| --- | --- |
| 玩家的开始路线、旧城替代路线、首单 | [玩家手册](../guides/playing.md#服务器专属篇开发候选) |
| 节点、前置、联动与无模组走法 | [001–040 任务索引](v0.0.6-special-friend-task-index.md) · [22 类兼容矩阵](v0.0.6-special-friend-compat.md) |
| 候选 JAR、构建及完整包证据 | [最新续验交接](v0.0.6-special-friend-followup-6.md) · [候选产物清单](../../release-manifest.json) |
| 权限、分批供货、对账与回滚 | [AE2 操作](v0.0.6-special-friend-ae-device.md) · [故障复跑](v0.0.6-special-friend-followup-3.md) |

最终候选已有 Java 25 构建、自动检查及完整包隔离服两次零玩家启动/正常停服的记录。**双人首单、真实 AE 网络、全 `001–040`、22 类实机联动和五人负载仍待验**；从上表的续验交接进入逐项复跑，不用早期分批记录替代最终候选证据。

## 迭代主线

| 阶段 | 项目重点 | 可查记录 |
| --- | --- | --- |
| `0.0.1–0.0.3` | 从团队共享市场发展到原版世界里的 910 城镇，再收紧世界配置、选址和存档边界。 | [早期版本文档](../releases/README.md#早期源码标签) |
| `0.0.4` | 麦田、城门、道路接入与夜间照明；形成「两层三环」的城镇概念，迭代手册、城防和北门提灯故事。 | [0.0.4 构建历史](../../.github/changelogs/v0.0.4.md) · [城镇区域沿革](../town-territory.md) |
| `0.0.5` 前瞻与修整 | 增加按世界启用的采购机制、登记与好感图鉴；放缓重复交付，再调整城镇尺度、台地、港口和选址。 | [采购前瞻沿革](../../.github/changelogs/v0.0.5.md) · [r3 城镇修复实录](../repairs/v0.0.5-r3.md) |
| `0.0.6`「街巷有回声」 | 用跨日施工让故事留在地图上：方栎修西市木桥，闻星在东市布灯；补上配套 NPC 作息、回访和内饰。 | [章节、缺陷和随机档验收](../repairs/v0.0.6.md) |
| `0.0.6-r1` 街巷与进路修整 | 路口与住宅按不同间距布置，支路优先顺坡；缩短外路，北门传送改从实际路尾走入。 | [修复与验证记录](../repairs/v0.0.6-r1.md) |

## 当前技术结构

| 子系统 | 设计边界与源码入口 |
| --- | --- |
| 世界生成 | 先选连续陆地，再定道路、墙体、台地和条件式港口。基本布局写入存档，旧城不因 JAR 更新重做。[城镇构建器](../../neoforge/src/main/java/com/starsleap/townmarket/TownMarketTownBuilder.java) |
| 访客与镇民 | 访客登记、个人关系和 NPC 职业分开；岗位由实际城镇生成位置决定，工作移动只在建筑或工地周边。[登记规则](../../neoforge/src/main/java/com/starsleap/townmarket/TownVisits.java) · [作息](../../neoforge/src/main/java/com/starsleap/townmarket/TownRoutines.java) |
| 剧情与工程 | 手册进度按玩家保存，工事按同城共享。施工修改限定在已校验的预留方块，区块未加载不强拉；遇到玩家改建就暂停。[章节流程](../../neoforge/src/main/java/com/starsleap/townmarket/TownChapter.java) · [剧情存档](../../neoforge/src/main/java/com/starsleap/townmarket/TownChapterStore.java) · [预留工地](../../neoforge/src/main/java/com/starsleap/townmarket/TownWorksPlot.java) |
| 团队采购 | 进度和货款随世界、团队记录；贡献递减、价格与方向边界由服务端计算。第三方目录按注册 ID 可选接入。[采购服务](../../neoforge/src/main/java/com/starsleap/townmarket/ProcurementService.java) · [价格](../../neoforge/src/main/java/com/starsleap/townmarket/ProcurementPricing.java) |
| 素材和验证 | `neoforge/src/main/resources/` 放资源，`tools/structure-gen/` 和 `tools/texture-src/` 放生成来源；`neoforge/src/test/` 包含地形、模板、采购与剧情回归。README 展示图来源见[素材说明](../media/README.md)。 |

## 正式版 v0.0.6 的历史实机验收

- **两份独立随机档**：先在 A 发现铁匠脚下地毯导致不刷新，补回归再修；在 B 的实际生成城镇完成登记、材料交付、桥与灯的跨日阶段、一次性致谢和归档。
- **世界改动有保护**：实机验证预留桥面被改时暂停、恢复后续建；关掉自动跳跃走过完成的桥，确认新灯在夜间实际照明。
- **还不当作实机通过**：采购前瞻开启的完整跑线、真实重启后的全程回测和多人同时交料；也没有覆盖全部可生成地形。详细条件见 [v0.0.6 实机记录](../repairs/v0.0.6.md)。

## 后续开发记录怎么写

每次记录写明目标版本或修订、问题/提案、实际修改、如何复现、测试证据、未覆盖边界及回滚方式。世界生成记录补充独立随机种子、坐标、布局年龄和是否启用结构；剧情记录补充 NPC、手册阶段、游戏时间及区块加载状态。版本概要进 [CHANGELOG](../../CHANGELOG.md)，完整的实机材料放在 [`docs/repairs/`](../repairs/)，只有正式发布或预发布时才将对应的 `.github/changelogs/<tag>.md` 同步为 GitHub Release 说明。

## 仓库维护 · 2026-12-08

仓库地址统一为 `Stars1eap/townmarket910`（原 `Stars1eap/910townmarket`）。README 展示项目现有的镇印、物品材质、NPC 肖像与实机图；原先放在首页的合成、配置与管理内容移到定向手册。五个历史 Release 使用同一文档结构，归档说明保留旧版规则。此次是文档与仓库维护，不新增游戏版本、不更新安装包。

专属分支文档整理：补齐玩家和验收入口，同步夜市与 AE2 实际规则；从当前分支根目录移除四个早期发行 JAR，[旧版按标签或 Git 快照取回](../releases/README.md#早期源码标签)。保留 Gradle Wrapper、离线编译依赖、素材、测试证据和本地回滚备份。没有更改候选清单、构建或存档。
