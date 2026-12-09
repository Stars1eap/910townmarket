# Friend 双包候选验收 · 2026-12-09

- 源码：[db180a1](https://github.com/Stars1eap/townmarket910/commit/db180a1f5ab7475ef27be1228247496f92d7663842a19d2eb02d968380683df7)，`feature/v0.0.6-special-friend`。未更新 `main`，未创建 Release。安装边界见 [Friend 双包说明](friend-addon.md)。
- 云端构建：[Actions 48324855380](https://github.com/Stars1eap/townmarket910/actions/runs/48324855380) 完整通过 `Build`、`Verify JAR separation` 和两件产物上传。下表 SHA-256 针对解压后的云端 JAR，下载后重新校验过。

| 用途 | 云端产物 | JAR SHA-256 |
| --- | --- | --- |
| 必装的 r9 兼容主包 | [townmarket910-neoforge](https://github.com/Stars1eap/townmarket910/actions/runs/48324855380/artifacts/16295577695) | `eff2f59dcb609d34e8f83fb6df46b6b30614f6a3ba566f21c1eab9dee392a97a` |
| 可选 Friend 附属 | [townmarket910-friend](https://github.com/Stars1eap/townmarket910/actions/runs/48324855380/artifacts/16296913691) | `655da15a704a19962af173b56d2480f01ef85109ddbc664d697a01ac68f3f151` |

## 本机运行验证

用同一提交的 Windows 本机构建 JAR，在 Minecraft 26.3、NeoForge 26.3.0.119、Java 25 专用服务器验证。三个隔离随机新档均开启原版结构生成，绑定回环地址、零玩家，未触碰正式目录或存档。

| 安装组合 | 启停与保存 | 世界内配置 |
| --- | --- | --- |
| 仅兼容主包 | 正常 | 未创建 Friend 和夜市配置，未创建剧情账本 |
| 兼容主包 + Friend | 正常 | 创建 Friend 和夜市配置 |
| 兼容主包 + Friend + AE2 26.3.2-alpha + GuideME 26.3.7-alpha | 正常，AE2 空间维度保存成功 | 创建 Friend 和夜市配置 |

本机 `specialFriendTest`、`serverStoryTest` 通过；后者覆盖 40 个任务定义、轮换收据、分批交付及写入失败后的重试。日志中的 `teams.json.tmp` 拒绝写入是该测试的故障注入。

**未验收**：实际客户端交互、门卫及区域铭牌显示、玩家游玩剧情、真实 AE2 库存对账、带未结挂账的旧 Friend 存档。旧版 Friend 的共享日限额采用运行时间，兼容候选沿用 r9 的世界时钟规则；不要把空服启停当成旧限额和跨日挂账已迁移。迁移前先在旧版完成对账，并用旧存档副本测试。
