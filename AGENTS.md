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
