# Veyra

A minimal, compact, open-source launcher for Minecraft: Java Edition.

[**Download for Windows**](https://github.com/gitzetazero/Veyra/releases/latest)

## What it does

- **VEYRA**, the official version: Minecraft 26.3 with Fabric, the VEYRA mod and mods that make it run faster (Sodium, Lithium, Iris, FerriteCore, EntityCulling and ImmediatelyFast). Always first, one click to install.
- **Minecraft** on its own, from 1.7.10 to the newest version.
- **Modpacks from Modrinth**: search, paste a link or open a `.mrpack` file. Fabric, Quilt, Forge and NeoForge.
- **[Horizon](https://playhorizon.dev)**, Minecraft rewritten in Rust by the Horizon Team. It is not installed unless you want it.
- **Mods**: turn them on and off, add them and update them.
- **Accounts**: switch between Premium and No Premium ones. Adding a No Premium account needs a Premium one first.
- **Updates**: it tells you when there is a new version and installs it when you say so.
- **Its own folder**: it never touches `.minecraft`. Everything is in `%LOCALAPPDATA%\dev.veyra.launcher`.

No telemetry, no ads, no paid features. When it opens, it asks GitHub whether there is a new version.

Veyra is not affiliated with or endorsed by Mojang Studios, Microsoft, Modrinth or the Horizon Team. "Minecraft" is a trademark of Mojang Synergies AB.

## How it is made

Everything is done in Rust; the window is [Tauri](https://tauri.app) with a small React UI that only draws what Rust tells it.

| Path | What | Licence |
|---|---|---|
| `crates/launcher-core/` | What the launcher does: downloads, Java, loaders, mods, accounts, starting games | GPL-3.0-only |
| `apps/launcher/` | The desktop app: Tauri in `src-tauri/`, UI in `src/` | GPL-3.0-only |
| `client/` | The VEYRA mod (Java). It does nothing visible yet | GPL-3.0-only; `client/api` Apache-2.0 |

- Every file is checked against the hash its author publishes.
- New versions of the launcher are only installed if they are signed with VEYRA's key.
- Sign-ins are encrypted with a key kept in the system's password store.
- Your Microsoft password is only typed on Microsoft's page.

## Building

You need Rust (the version in `rust-toolchain.toml`), Node.js LTS and pnpm. The VEYRA mod also needs JDK 25.

```bash
cargo test
```

```bash
cd apps/launcher && pnpm install && pnpm tauri dev
```

```bash
cd client && ./gradlew build
```

`VEYRA_HOME` keeps everything in another folder, to try things out. Forks must register their own Microsoft Entra application and set `VEYRA_MSA_CLIENT_ID` when building, and put their own key and address for updates in `tauri.conf.json`.

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md). Report security issues privately, as [SECURITY.md](SECURITY.md) says.

## Licence

[GPL-3.0-only](LICENSE), except for what the table above says. Documentation is CC-BY-4.0. [REUSE.toml](REUSE.toml) has the details. The VEYRA name and logo are not licensed: forks are welcome, with their own.
