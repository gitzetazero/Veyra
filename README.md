<img src=".github/assets/banner.png" alt="Veyra, the small launcher for Minecraft: Java Edition. Its window shows VEYRA, Horizon and two Minecraft versions, with a Play button.">

<p align="center">
  <br>
  One small window with all your Minecraft instances. Open source, no ads, no telemetry.
  <br><br>
  <a href="https://github.com/gitzetazero/Veyra/releases/latest"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/download-dark.png"><img src=".github/assets/download-light.png" width="236" alt="Download for Windows"></picture></a>
  <br>
  <sub>Windows 10 or 11, 64-bit. Also for <a href="https://github.com/gitzetazero/Veyra/releases/latest">Mac and Linux</a>. In English and Spanish.</sub>
</p>

| System | File | Needs |
|---|---|---|
| Windows | `Veyra-setup.exe` | Windows 10 or 11, 64-bit |
| Mac with Apple Silicon | `Veyra-apple-silicon.dmg` | macOS 13. Minecraft before 1.19 also needs [Rosetta](https://support.apple.com/102527) |
| Mac with Intel | `Veyra-intel.dmg` | macOS 13 |
| CachyOS, Arch, EndeavourOS, Manjaro | `Veyra.pkg.tar.zst` | Install it with `sudo pacman -U Veyra.pkg.tar.zst` |
| Linux Mint, Ubuntu, Debian, Pop!_OS, Zorin, MX | `Veyra.deb` | Ubuntu 22.04, Debian 12 or newer |
| Fedora, Nobara, openSUSE Tumbleweed | `Veyra.rpm` | A version that is still supported |
| SteamOS, Bazzite and any other Linux | `Veyra.AppImage` | Make it executable and open it. On SteamOS, in desktop mode |

On Linux, Veyra needs a 64-bit Intel or AMD processor, and a password store such as GNOME Keyring or KWallet to keep your sign-in.

Veyra does not have a certificate from Apple yet. The first time, macOS only opens it from System Settings → Privacy & Security → Open Anyway.

## What you can play

- **VEYRA**, the official version: Minecraft 26.4.1 with Fabric and mods that make it run faster (Sodium, Lithium, Iris, FerriteCore, EntityCulling and ImmediatelyFast). It joins servers of older versions too, and plays there as they did: on a 1.8 server you hit without waiting (thanks to ViaFabricPlus). It is installed by itself the first time you open Veyra.
- **Minecraft** on its own, from 1.7.10 to the newest version.
- **Modpacks from Modrinth**: search, paste a link or open a `.mrpack` file. Fabric, Quilt, Forge and NeoForge.
- **[Horizon](https://playhorizon.dev)**, Minecraft rewritten in Rust by the Horizon Team. It is not installed unless you want it.

<p align="center">
  <img src=".github/assets/mods.png" width="49%" alt="The page of an instance: a large Play button and its mods, each with a switch.">
  <img src=".github/assets/options.png" width="49%" alt="The options of an instance: Minecraft version, memory, folder, duplicate and remove.">
</p>

## The VEYRA client

<img src=".github/assets/client-menu.jpg" alt="The main menu of the VEYRA client: an aurora over a lake at night, the buttons in the middle, the player on the right and their account in the corner.">

VEYRA has its own client, with 77 modules that you turn on and off in a panel (right Shift):

- **Visuals**: skies, water and weather, wings, auras, capes, hats, pets, trails, hits, swords, totems and looks for the whole picture, each with its colours and options.
- **Combat**: how far you hit from, combos, the health of whoever you fight, potions left. They only show what the game already knows.
- **Hypixel**: its own category, which is only there while you play on Hypixel.
- **Presets**: twelve sets of visuals that go well together, with photos, to start from.
- **While playing**: FPS, keys, clicks, armour, ping, coordinates, waypoints, crosshair and zoom.

Without leaving the game you can also change your account, your skin and your cape, see the skin of any player by their name and wear it. The launcher and the client follow each other: the account and the language are always the same in both.

Each server in your list can have its own version, from 1.8 to the newest one. If you do not choose, VEYRA finds out which one it needs.

None of it is a cheat. Each server has its own rules about mods, so read them before you join.

<p align="center">
  <img src="client/core/src/main/resources/assets/veyra/photos/embers/0.jpg" width="49%" alt="Wings of fire under a burning sky.">
  <img src="client/core/src/main/resources/assets/veyra/photos/neon/0.jpg" width="49%" alt="A ground of pink neon lines between dark towers at night.">
  <img src="client/core/src/main/resources/assets/veyra/photos/void/0.jpg" width="49%" alt="A player made of a violet galaxy, under a sky of the same colour.">
  <img src="client/core/src/main/resources/assets/veyra/photos/ice/0.jpg" width="49%" alt="A world of ice and snow in blue light.">
</p>

<img src=".github/assets/client-presets.jpg" alt="The panel of the client, with the list of presets and their photos.">

## What it takes care of

- **Mods**: turn them on and off, add them and update them.
- **Accounts**: switch between Premium and No Premium ones, and change the skin and the cape of the Premium ones. Adding a No Premium account needs a Premium one first.
- **Updates**: it asks GitHub for a new version when it opens, and installs it when you say so.
- **Your files**: it never touches `.minecraft`. Everything is in `%LOCALAPPDATA%\dev.veyra.launcher` on Windows, `~/Library/Application Support/dev.veyra.launcher` on a Mac and `~/.local/share/dev.veyra.launcher` on Linux.
- **Your safety**: every download is checked against the hash its author publishes, new versions of Veyra must be signed with its key, and sign-ins are encrypted. Your Microsoft password is only typed on Microsoft's page.

## How it is made

Everything is done in Rust; the window is [Tauri](https://tauri.app) with a small React UI that only draws what Rust tells it.

| Path | What | Licence |
|---|---|---|
| `crates/launcher-core/` | What the launcher does: downloads, Java, loaders, mods, accounts, starting games | GPL-3.0-only |
| `apps/launcher/` | The desktop app: Tauri in `src-tauri/`, UI in `src/` | GPL-3.0-only |
| `client/` | The VEYRA client (Java): the modules, what they show while playing and the look and sound of the game's menus | GPL-3.0-only; `client/api` Apache-2.0 |

## Building

You need Rust (the version in `rust-toolchain.toml`), Node.js LTS and pnpm. The VEYRA client also needs JDK 25, and the launcher on Linux [what Tauri asks for](https://tauri.app/start/prerequisites/#linux).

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

## Security

Report security issues privately, as [SECURITY.md](SECURITY.md) says.

## Licence

[GPL-3.0-only](LICENSE), except for what the table above says. Documentation is CC-BY-4.0. [REUSE.toml](REUSE.toml) has the details. The VEYRA name and logo are not licensed: forks are welcome, with their own.

Veyra is not affiliated with or endorsed by Mojang Studios, Microsoft, Modrinth or the Horizon Team. "Minecraft" is a trademark of Mojang Synergies AB.
