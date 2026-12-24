# VEYRA

VEYRA is an open-source launcher and client for Minecraft: Java Edition.

> **Status: early development.** Nothing is playable yet.

VEYRA is not affiliated with or endorsed by Mojang Studios or Microsoft. "Minecraft" is a trademark of Mojang Synergies AB.

## Components

| Path | What | Language | Licence |
|---|---|---|---|
| `client/` | The VEYRA client (`api`, `core`, `modules`) | Java | GPL-3.0-only; `client/api` Apache-2.0 |
| `crates/launcher-core/` | Launcher core: install, Java runtime, instances, integrity, launch, accounts | Rust | GPL-3.0-only |
| `crates/manifest/` | Release manifest schema and signature verification | Rust | Apache-2.0 |
| `tools/release/` | Release tooling: builds and signs the manifest | Go | GPL-3.0-only |
| `apps/launcher/` | Desktop launcher: Tauri 2 (Rust in `src-tauri/`) with a React UI in `src/` | Rust, TypeScript | GPL-3.0-only |

## Technical decisions

- **The client is VEYRA, not a mod players install.** It runs on Fabric underneath, but players never see or install Fabric: they pick the official VEYRA instance and a Minecraft version.
- **Minecraft 1.20 and newer.** One codebase: a shared core (modules, HUD, settings) plus a thin layer per Minecraft version. Today the build covers 26.3; more versions are added one by one. Mojang mappings throughout. Rendering goes only through Minecraft's rendering abstractions; direct OpenGL calls are forbidden and fail the build, because Minecraft is moving to Vulkan.
- **Instances.** The official VEYRA instance is always listed first, cannot be deleted and can be reset. Players add their own custom instances (a copy of VEYRA, vanilla, Fabric, or an imported modpack), which are labelled Custom.
- **One language for launcher and game.** The launcher offers every language Minecraft supports, using Minecraft's own codes, and writes the choice to each instance's `options.txt` before launch. The launcher UI is translated into English and Spanish so far; other languages fall back to English in the launcher only.
- **Signed releases.** Each release publishes a `manifest.json` with SHA-256 hashes of every file and a detached Ed25519 signature. The launcher verifies both before every launch.
- **Microsoft login.** VEYRA uses its own Microsoft Entra application, with the client ID taken from `VEYRA_MSA_CLIENT_ID` at build time; forks must register their own. Tokens are encrypted with a key held in the OS credential store and are never written in plain text. Releases with Microsoft login need Mojang/Microsoft to approve the application first.
- **Official and custom modes.** Official instances must match the signed manifest. Custom instances can run anything and are labelled "Custom", with no penalty.

## What VEYRA does not do

- **It is not anti-cheat.** Signing and integrity checks prove you run the files VEYRA published. They cannot stop anyone from modifying software on their own computer, and servers must not treat VEYRA as a guarantee about a player's client.
- No kernel drivers, process scanning or obfuscation.
- No telemetry.
- No paid features.

## Building

Requirements: JDK 25, Rust (version in `rust-toolchain.toml`; on Windows also the Visual Studio C++ Build Tools), Go 1.27.

```bash
cd client && ./gradlew build
```

```bash
cargo test
```

```bash
cd tools/release && go test ./...
```

Launcher (also needs Node.js LTS and pnpm):

```bash
cd apps/launcher && pnpm install && pnpm tauri dev
```

The UI needs the Rust side, so it does not run in a plain browser.

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md). Report security issues privately as described in [SECURITY.md](SECURITY.md).

## Licence

- Launcher, tools, client core and modules: **GPL-3.0-only**
- `client/api` and `crates/manifest`: **Apache-2.0**
- Documentation: **CC-BY-4.0**
- The VEYRA name and logo are not licensed. Forks are welcome, but must use their own name, logo, signing keys and Microsoft Entra application.

See [LICENSE](LICENSE) and [REUSE.toml](REUSE.toml) for the mapping from paths to licences.
