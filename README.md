<p align="center">
  <img src="docs/media/brand/townmarket910-seal.png" width="384" alt="910 菜市场：蓝金城门镇印与令牌">
</p>

<h1 align="center">910 菜市场</h1>

<p align="center">
  <strong>过了城门，才是故事的开始。</strong><br>
  一个关于城镇探索、镇民故事和朋友服共同经营的 Minecraft 模组。
</p>

<p align="center">
  <a href="https://github.com/Stars1eap/townmarket910/releases/latest"><strong>下载最新正式版</strong></a> ·
  <a href="docs/guides/playing.md">玩家手册</a> ·
  <a href="docs/guides/server.md">服主指南</a> ·
  <a href="docs/development/README.md">开发记录</a> ·
  <a href="CHANGELOG.md">更新日志</a>
</p>

<p align="center">
  <code>Minecraft 26.3</code> · <code>NeoForge 26.3.0.119</code> · <code>Java 25</code><br>
  当前正式版：<strong>v0.0.6「街巷有回声」</strong> · 单人世界 / 多人服务器
</p>

---

> **开发者与 AI 接手必读：** 先读 [AGENTS.md](AGENTS.md)；涉及主包、Friend 或发版时，再读[主包与 Friend 兼容准则](docs/development/core-friend-compatibility.md)。

## 来看看 910

![从空中俯瞰 910 菜市场的街区、工坊、农田与樱花绿地](docs/repairs/r3-media/civic-aerial.webp)

*市政街区实机画面（v0.0.5-r3）。城镇依存档种子与地形而建，不同世界的街区和岸线会不同。*

| 你可以做什么 | 在游戏里会看到什么 |
| --- | --- |
| **沿着地形找一座城** | 在主世界探索，循灯火、田带和哨塔走进城镇。市政厅与两座村民交易所围着广场，街道通往居民区、工坊和城内产业区。符合通航条件时，还能看到渔屋、码头、小灯塔和水门。 |
| **认识镇民，帮他们解决实际问题** | 从访客登记开始，和镇长、面包师、工匠、卫兵等交谈。把木料交给工匠后，隔天能见到他到工地施工；再回来，桥可以走了，街灯也会真的亮起来。 |
| **和朋友一起供货、一起采购** | 组建团队，共用钱包、阶段进度和市场额度。既可在城镇与各岗位商人做交易，也可按当前世界的规则取得终端，远程采购常用物资。 |

### 城镇怎么刷新？

- 开启**结构生成**的主世界按种子择址，最多一座。整个镇域的最外缘距离**初始世界出生点至少 4,000 格**，不是仅把中心放到 4,000 格外。普通玩家靠探索发现，没有面向普通玩家的找城或传送命令。
- 平原和条件合适的低丘都能入选；常见镇域边长 **1,900～2,100 格**。主路、支路、入户小路采用 **9 / 5 / 3 格**分级。「两层三环」描述市政、生活、产业、外田和入城道路，不是额外的领地权限系统。
- 港口优先通航海岸，开阔且足够深的大湖可以备选；没有合格水域就建内陆城，不拿小水潭冒充港口。找不到合格建城地形时不会硬生成。详情见[城镇区域与沿革](docs/town-territory.md)。

## 从访客开始

| 阶段 | 从哪儿开始 | 目标 |
| --- | --- | --- |
| **第一章 · 初识 910** | 找到城镇，到北门或南门外的边境哨塔登记，再去市政厅见阿玖。 | 拿到本世界的 910 菜市场终端。实际取得后，放进箱子也不影响手册记录。 |
| **第二章 · 街巷有回声** | 已登记并见过阿玖后，去旅店问玛拉。**不用先拿终端。** | 拜访镇民，帮忙修西市木桥、为东市布灯，完工后回市政厅归档。 |
| **自由游玩** | 查公告牌、打开手册，或找已熟悉的镇民聊聊。 | 体验「北门旧灯」、职业委托、城镇图鉴、职业交易和团队采购。 |

每项剧情工程每座城只收一份材料。过第一个**游戏内午夜**开工，第二个午夜完工；跨午夜的睡眠也算。成果由同城玩家共享，手册和个人好感各自记录。找到城而且备好材料后，第二章按自然昼夜预计 **1～1.5 小时**；是估算，不含早期探索和采集。

<details>
<summary><strong>查看实机画面：从开工到灯亮（有轻微剧透）</strong></summary>

| 西市木桥 · 方栎到工地 | 东市晚归道 · 暖灯亮起 |
| --- | --- |
| ![木作师方栎站在尚未铺完的桥面前](docs/repairs/v0.0.6-media/bridge-building.webp) | ![暖灯亮起，灯匠闻星沿照明步道到岗](docs/repairs/v0.0.6-media/lamps-lit.webp) |

[完整试玩路线与实机记录](docs/repairs/v0.0.6.md)

</details>

## 镇民图鉴

镇民不只站在柜台前。关键人物会按时段或工程进度走到工位，交谈时停步；有些人在完工后还会主动致谢。第一次见阿玖后可从生存背包打开城镇图鉴，尚未接触的人会显示为未知。

| 阿玖 · 镇长 | 玛拉 · 旅店老板 | 莉亚 · 面包师 | 赫尔曼 · 铁匠 |
| :---: | :---: | :---: | :---: |
| <img src="docs/media/residents/a-jiu.png" width="108" alt="阿玖，戴蓝金礼帽的镇长"> | <img src="docs/media/residents/mara.png" width="108" alt="玛拉，穿围裙的旅店老板"> | <img src="docs/media/residents/lia.png" width="108" alt="面包师莉亚"> | <img src="docs/media/residents/hermann.png" width="108" alt="铁匠赫尔曼"> |
| 在市政厅接待来访者，登记镇务。 | 从旅店的送餐簿讲起。 | 记得送面包和绕行的路。 | 知道桥口的木料和铁钉怎么修。 |

| 方栎 · 木作师 | 罗兰 · 卫兵队长 | 阿芙拉 · 园丁 | 闻星 · 灯匠 |
| :---: | :---: | :---: | :---: |
| <img src="docs/media/residents/fang-li.png" width="108" alt="木作师方栎"> | <img src="docs/media/residents/roland.png" width="108" alt="卫兵队长罗兰"> | <img src="docs/media/residents/afra.png" width="108" alt="园丁阿芙拉"> | <img src="docs/media/residents/wen-xing.png" width="108" alt="灯匠闻星"> |
| 到桥口看料、铺桥。 | 负责巡夜与城内值勤。 | 给花园留光，也惦记居民的窗。 | 在晚归路上装灯、验灯。 |

*肖像取自模组实际皮肤材质；上方可展开的画面是这些人物的游戏截图。*

## 标志性物品

| 910 菜市场终端 | 910 镇务手册 | 910 镇印令牌 | 910 北门提灯 |
| :---: | :---: | :---: | :---: |
| <img src="docs/media/items/market_terminal.png" width="108" alt="青色屏幕的 910 菜市场终端"> | <img src="docs/media/items/town_journal.png" width="108" alt="910 镇务手册物品图"> | <img src="docs/media/items/town_token.png" width="108" alt="金铜色 910 镇印令牌"> | <img src="docs/media/items/north_gate_lantern.png" width="108" alt="910 北门提灯物品图"> |
| 打开团队市场，按存档规则使用。 | 查剧情、委托和实际岗位坐标。 | 牌匾、城门镇印上的同款 910 标志。 | 「北门旧灯」的奖励，可摆放或悬挂照明。 |

城镇还有蓝金公告牌、可拼装的城镇标识、910 旗帜和商人库存箱。看到公告牌就可以右键查看城镇手册，不必在初访时记下每个地方。[物品获取与合成](docs/guides/playing.md#合成路线) · [图像来源](docs/media/README.md)

## 团队、交易与采购

- **团队市场**：朋友共用余额、订单和商品解锁进度，不提供个人转账。市场上的买卖有价差、日额度和波动边界；服务端重新校验余额、物品和权限。
- **城镇柜台**：职业商人经营各自的货架，按好感逐步提供货物；阿玖另有按游戏内日期轮换的限量杂货。市政厅和附近两座交易所不是同一个柜台，交易所里还有可正常交易的原版村民。
- **采购前瞻（可选，默认关闭）**：服主可按存档开启。团队先供货并达成里程碑，解锁制作终端与远程采购的资格；订单货款和贡献按存档规则结算，剧情好感不会替你攒采购贡献。若配好的第三方物品 ID 存在才接入，没有硬性模组前置。[查看采购、阶段与价格](docs/guides/market.md) · [怎么按世界开启](docs/guides/server.md#开启采购前瞻)

## 安装与开玩

1. 按页首版本安装 **Minecraft 26.3、NeoForge 26.3.0.119 和 Java 25**。多人游玩时，客户端和服务端都装同版模组。
2. 到 [Releases](https://github.com/Stars1eap/townmarket910/releases) 的 **Assets** 下载 [`townmarket910-neoforge-0.0.6.jar`](https://github.com/Stars1eap/townmarket910/releases/download/v0.0.6/townmarket910-neoforge-0.0.6.jar)，不是 `Source code`。把它放进 `mods/`，不要同时留多个版本。
3. 新建**随机种子、开启结构生成**的主世界。找到城后先去边境登记，再进城找阿玖；未登记闯入内城会先被警告，继续逗留会被城内卫兵视作敌对。

> **从旧版升级？** 先备份存档。模组不会重铺旧城；想完整体验第二章，需要 v0.0.6 新布局生成的镇。旧世界的传统委托和「北门旧灯」仍保留。

### 主模组与 Friend 附属模组依赖

以下是 `0.0.6-r15` **测试候选**，不是页首链接的正式 Release。使用 Minecraft **26.3**、NeoForge **26.3.0.119**、Java **25**。

| 想玩什么 | 装哪些 JAR |
| --- | --- |
| 基础城镇与市场 | 主包 `townmarket910-neoforge-0.0.6-r15.jar` 可以单装。 |
| Friend 剧情、委托、循环夜市 | 同一个 `r15` 主包，加 `townmarket910-friend-0.0.6-special-friend-r1.jar`。「910菜市场-附属mod friend」可选安装；r15 已用未重编的 Friend 原件验证服务端启停。 |
| Friend + AE2 联动 | 上述组合再加 AE2 `26.3.2-alpha` 与 GuideME `26.3.7-alpha`（启动验证用组合）。 |

r15 城镇规划（布局 25）用于新存档：中央十字保持直线，外围绕开市政建筑并保留原门廊；城内补双向连通的短巷。换包不会自动替换已建成的旧城。旧整合版 `townmarket910-neoforge-0.0.6-special-friend` 的整城原地迁移尚未提供，请保留备份。对照请另建同种子测试世界。

客户端与服务端用同一套。旧正式版 `v0.0.6`、原版 `r9` 不能直接加载独立 Friend。升级只保留一件主包，不要再叠加 `r9-friendapi1` 或旧整合版。详见[完整依赖与安装说明](docs/development/friend-addon.md)。

## 文档与开发

| 我想…… | 入口 |
| --- | --- |
| 查怎么进城、看手册、合成终端 | [玩家手册](docs/guides/playing.md) |
| 了解阶段、价格和可选模组接入 | [市场与采购](docs/guides/market.md) |
| 开服、改存档配置、查命令 | [服务器管理](docs/guides/server.md) |
| 看历代版本、实机证据和已知边界 | [版本归档](docs/releases/README.md) · [开发记录](docs/development/README.md) |
| 报告问题、提出建议或从源码构建 | [GitHub Issues](https://github.com/Stars1eap/townmarket910/issues) · [贡献与构建指南](CONTRIBUTING.md) |

项目入口：[文档总览](docs/README.md) · [完整更新日志](CHANGELOG.md) · [CC0-1.0 许可证](LICENSE)。

### r12 城镇布局

- 新存档使用布局 22，维持 r11 的城墙规模和中央布局。城内支路依墙线延伸，联络巷按地形错开，把中段及靠墙街坊串起来；巷旁也安排住宅、产业和院落。
- 中央市政厅、交易所和广场仍共用一张水平基座；标高按实际院落占地和四向接路地势选择，落差超过挖填或接路预算时换候选地，避免把中央埋进高地。
- 南北门外村田规划范围约为原来的三倍，村屋分组布置，田地穿插。外二环保留成对岗哨，外三环仅作道路通行；三环外不再生成本模组建筑，不影响原版生成。
- 修正碧蓝之家旧蓝图的倒置坐标，让实际前门靠地面接入；不改变飞艇的悬空设计。升级时移走旧的主包 JAR，不要叠装主包。
- 进入城门及各环会显示居中的区域牌匾。旧布局不会自动重铺；服务器升级先备份，在存档副本上验证。
