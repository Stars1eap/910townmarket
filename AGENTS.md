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
