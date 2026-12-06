# 910mod development standards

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

- Every user-visible change must update `CHANGELOG.md` and create or update
  `.github/changelogs/vX.Y.Z.md` with scope, migration impact, verification, artifact
  hash, deployment target, and known limitations.
- User-visible fixes and behavior changes require a semantic version bump in
  `gradle.properties`; never ship different builds under the same version.
- After every successful mod build, copy the latest JAR to
  `C:\Users\Starsleap\Desktop\MC\.minecraft\versions\910 菜市场 v0.0.2 · 隔离测试\mods`
  and verify that its SHA-256 matches the build output.
- Remove obsolete or duplicate configuration files from that test instance so
  the current version can generate its world-scoped defaults. Never remove save
  worlds unless the user explicitly asks.
- After the build, deployment, and verification pass, commit the intended
  repository changes, push `main` to `origin`, and push the matching version tag.
