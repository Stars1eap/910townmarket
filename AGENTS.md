# 910mod development standards

## 首次接手必读（AI、自动化代理与人工贡献者）

1. 无论任务是只读分析、改文档还是改代码，接手本仓库或切换分支后的第一步都要读取本文件；不能用上一轮对话、其他分支的规则或历史交付记录替代。
2. 涉及主包、Friend、版本、依赖、构建、发版或存档迁移时，在提出方案或修改前读完 [主包与 Friend 兼容准则](docs/development/core-friend-compatibility.md)。实际支持状态以目标分支的源码、构建产物和验证证据为准。
3. 修改子目录前再检查该目录适用的 `AGENTS.md`。更新本兼容准则时，同步维护当前开发中的主线与 Friend 分支。

## 兼容红线

- 主线是唯一长期维护的主包。`townmarket910` 可以单装；`townmarket910_friend` 只单向依赖主包，不得要求另装第二份主包，不得把 Friend 变成主包的硬依赖。
- 从首个通过验证并交付的 Friend API 兼容主线修订起，同一版本系列的 `-rN` 更新必须保持已发布 Friend 二进制可用。修订号不是破坏 API 的理由；不要用每次重编 Friend 或放宽依赖区间掩盖不兼容。
- 发版前必须用候选主包验证主包单装及与**已经发布、未重新编译的 Friend JAR**的组合；当次另有 Friend 候选时同样验证新组合。未通过或未验证不得宣称兼容，不得把候选当正式包发布。
- 版本或依赖变动时同步 README、安装说明和发版说明中的依赖表，区分加载器允许的范围、实际验过的组合和不兼容的历史版本。不要重发同名 JAR、移动历史标签或在原始存档上试迁移。

## World-scoped persistence

- Every persistent gameplay value must be stored under the current save at
  `<world>/data/townmarket910/`.
- Runtime state, economy parameters, stage rules, item catalog, stage icons,
  configuration packs, town registrations, and player/team data belong to that
  save only.
- Do not read gameplay settings from the instance-wide `config/910/` directory
  or any other path shared by multiple worlds.
- Bundled defaults may ship in the JAR, but they must be copied into each
  world's own `data/townmarket910/config/` directory before use.
- A new world must start from bundled defaults, never from another save or from
  legacy global configuration.
- Any change to persistence must include a cross-world isolation check before it
  is considered complete.

## Release workflow

- For every completed change, run the relevant checks, commit the intended
  changes, and push them to the repository requested by the maintainer:
  `https://github.com/Stars1eap/910townmarket.git`. Verify the remote branch
  points to the pushed commit. Never force-push over another change.
- For current `x.x.x-rX` local test builds, deploy the verified JAR to the
  explicitly requested Minecraft instance without modifying any save worlds.
- The following historical stabilization rules apply to `0.0.4` only:
- During the current stabilization phase, keep the mod at `0.0.4` until the user
  explicitly asks to begin `0.0.5` development.
- Every stabilization build must increment `buildRevision` in
  `release-manifest.json`, append a build-history entry to
  `.github/changelogs/v0.0.4.md`, and update `CHANGELOG.md` without changing the
  mod version.
- After the user approves the stabilized release, resume semantic version bumps
  for subsequent user-visible feature versions.
- After every successful mod build, copy the latest JAR to
  `C:\Users\Starsleap\Desktop\MC\.minecraft\versions\910菜市场mod-test\mods`
  and verify that its SHA-256 matches the build output.
- Remove obsolete or duplicate configuration files from that test instance so
  the current version can generate its world-scoped defaults. Never remove save
  worlds unless the user explicitly asks.
- After each stabilization build, deployment, and verification pass, commit the
  intended repository changes and push `main` to `origin`. Do not move the
  published `v0.0.4` tag during stabilization unless the user explicitly asks.
- For local worldgen playtests, set server and client view distance to 32 chunks
  and verify that the dedicated test account `TownTester` has level 4 operator
  access. Local test servers may disable the whitelist and online authentication.
