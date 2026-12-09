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

## Branch and release workflow

- This checkout tracks `feature/v0.0.6-special-friend`. Keep candidate commits on
  that branch. Do not push `main`, merge the branch, move tags or create a
  GitHub Release unless explicitly requested.
- Keep `0.0.6-special-friend` until the maintainer requests a version change.
  When asked to ship a repair, append `-rN` to the candidate version and JAR
  filename. Do not add `playtest` or rename previously published packages.
- For a new artifact, record the source commit, SHA-256 and separate build,
  runtime and human acceptance evidence. Documentation-only changes do not
  require packaging, deployment or updates to the recorded artifact hash.
- Deploy only to the confirmed test instance when requested. Keep its previous
  JAR as a rollback copy and verify deployed SHA-256 against the build output.
  Never change a live save, production configuration or rollback backup as
  part of repository cleanup. Do not delete saves without explicit permission.
- Keep playtests isolated. For worldgen checks use independent random worlds
  with structures enabled. Record the setup and do not treat automatic checks
  or zero-player launches as multiplayer acceptance.
- See [contributor workflow](CONTRIBUTING.md) and the [evidence index](docs/development/README.md).
  The earlier `0.0.4` stabilization workflow is historical; its records remain
  under [.github/changelogs](.github/changelogs/).
