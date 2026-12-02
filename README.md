<div align="center">

# ⚡ Light

**Fishing, but it feels like opening a case.**
Gambling animations, a dye tracker, cosmetics and clean fishing HUDs for Hypixel SkyBlock.

[![Build](https://github.com/Zeitlose12/light/actions/workflows/build.yml/badge.svg?branch=main&event=push)](https://github.com/Zeitlose12/light/actions/workflows/build.yml)
[![CodeQL](https://github.com/Zeitlose12/light/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/Zeitlose12/light/actions/workflows/codeql.yml)
[![Release](https://img.shields.io/github/v/release/Zeitlose12/light?label=stable&color=f5c542)](https://github.com/Zeitlose12/light/releases/latest)
[![Alpha](https://img.shields.io/github/v/release/Zeitlose12/light?include_prereleases&label=alpha&color=a855f7)](https://github.com/Zeitlose12/light/releases)
![Minecraft](https://img.shields.io/badge/Minecraft-26.2-3c8527)
![Fabric](https://img.shields.io/badge/loader-Fabric-dbd0b4)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)

**[⬇ Download](#-download)** · **[🔒 What Light sends](TRANSPARENCY.md)** · **[🛡️ Security](SECURITY.md)** · **[📜 Changelog](CHANGELOG.md)**

*Client-side Fabric mod by **Grundsteuer** · Wiki Tiki & Titanoboa animations from **SkyMaxx** by **Rachie** (MIT)*

</div>

---

## ⬇ Download

| Channel | Version | For |
|---|---|---|
| 🟡 **Stable** | [latest release](https://github.com/Zeitlose12/light/releases/latest) – **1.4.0** | everyone |
| 🟣 **Alpha** | [pre-releases](https://github.com/Zeitlose12/light/releases) – **1.5.0-alpha** | testers – the cosmetics are being built right now, expect changes and bugs |

Every jar on GitHub is **built by GitHub Actions straight from this source code** and comes with a **SHA-256 checksum**, so you can check that your file is exactly that build:

```
Windows (PowerShell):  Get-FileHash .\Light-1.4.0.jar
Linux / macOS:         sha256sum Light-1.4.0.jar
```

The hash must match the one in the release notes.

---

## ✨ At a glance

- 🎰 **Gambling animations** for 9 sea creatures – always your *real* drop
- 🎨 **Dye tracker** for all four fishing dyes
- 🎣 **Small HUDs** – fishing stats, Bestiary ranking, sack value
- 🔒 **Bazaar lock** – no more accidental "Sell Sacks Now"
- 🏆 **35 achievements** + 8 secret ones
- 🧮 **Drop calculator** – your chance per kill with your Magic Find per mob (Looting, Bestiary, Bobbin' Time, shards, sets)
- 🪽 **Cosmetics** *(alpha)* – wings, aura and glint skin, seen by every Light user – free, never sold
- 🖌️ **14 themes** for the menu and the HUDs

Everything in one menu: **`/light`**

---

## 🎰 Gambling animations

Every kill plays a little game of chance that lands on the drop you **really** got.

| Sea creature | Game |
|---|---|
| 🗿 **Wiki Tiki** | Four-mask slot machine |
| 🐍 **Titanoboa** | Shoot the snake down with a rifle |
| 🌋 **Lord Jawbus** | Iron slot machine |
| ⚡ **Thunder** | Storm roulette |
| 🔥 **Ragnarok** | Bounty shooting gallery |
| 🫧 **Plhlegblast** | Jelly bubbles |
| 🎃 **Grim Reaper** | The scythe opens a grave |
| ❄️ **Yeti** *(test, Debug only)* | Ice claw machine |

- 💰 **Drop prices** from SkyCofl right in the result
- 🎮 **Gameplay corner** – your game stays visible, small in a corner
- ⏱️ **Bobber timer** + **bite ping** while an animation runs
- ⎋ Skip any animation with **ESC**

> Lava, Spooky and Winter fishing are still in testing.

---

## 🎣 HUDs

All small, all movable, all on/off.

- **Fishing stats** – one line: ☂ Speed · α Sea Creature Chance · ⚓ Double Hook, plus a **[Marina]** badge while Marina is mayor
- **Bestiary ranking** – your place for the mob you killed last, e.g. *Wiki Tiki #3,012 ↑37*
- **Sack value** – what everything in your sacks is worth
- **Dye HUD** – your dye chances while you fish

---

## 🎨 Dye tracker

- **Aquamarine, Iceberg, Carmine** and **Midnight Dye**
- Chance per creature × **Magic Find** × **Vincent's bonus**
- Kills from **[SkyBlock Profile Viewer](https://modrinth.com/mod/skyblock-profile-viewer)** (`/pv`), then counted **live**
- **Loot share** kills count with 1/5 of the chance

---

## 🔒 Bazaar protection

- Blocks **your own click** on *Sell Sacks Now*
- Hover the red ✖ to still see what your sacks are worth
- Works even while the server lags

---

## 🏆 Progress

- **35 achievements** + **8 secret ones** to discover
- **📜 History** – every drop with price, best hit and coins per hour
- **📖 Journal** – your fishing story as an old book: rankings, total drops, one page per drop
- **🍀 Luck meter** and a shareable **stat card**
- **🎁 Light Wrapped** *(alpha)* – your fishing month and year as five cards, saved as an image with one click

---

## 🖌️ Cosmetics

- **Cosmetics window** – wings, aura, glint skin with a **live preview of you** (drag to turn) *(purely visual, only seen by Light users, never for money)*
- **14 themes** – 8 free, 6 unlocked by achievements – for the menu and the HUDs
- **Light Crew** – the team behind Light has its own fishing line and bobber look

---

## 🔒 Privacy

Only if you **use cosmetics** (or are in the Light Crew), Light's own server (`light-crew.grundsteuer.workers.dev`, Cloudflare) stores:

- your Minecraft **UUID**
- the **cosmetics you picked** and when you last changed them
- a one-way **fingerprint** of your private Light token (the token itself stays on your PC: Windows `%APPDATA%\.light`, Mac `~/Library/Application Support/Light`, Linux `~/.light`)

Nothing else – no IP log, no chat, no stats. Every request Light can make is listed in **[TRANSPARENCY.md](TRANSPARENCY.md)**. Entries without a change for **90 days** are deleted automatically, and **"Delete my look"** in the Cosmetics window deletes yours at once. Switch "Others' cosmetics" off to stop loading other players' looks. Your Minecraft login never leaves your PC.

---

## ⌨️ Commands

| Command | What it does |
|---|---|
| `/light` | Opens the menu |
| `/light edit` | Move all HUDs at once |
| `/light wrapped` | Your fishing month and year |
| `/light cosmetics` | Wings, aura, glint skin, line and bobber – with a live preview of you |
| `/light pvcheck` | Shows which sea creatures Light found in `/pv` |
| `/tikipreview` | Test Wiki Tiki animation |
| `/boapreview` | Test Titanoboa animation |

---

## 📥 Installation

1. Install **[Fabric Loader](https://fabricmc.net/use/installer/)** for Minecraft **26.2**
2. Put **Light** and **[Fabric API](https://modrinth.com/mod/fabric-api)** into your `mods` folder
3. *Optional:* **[Mod Menu](https://modrinth.com/mod/modmenu)** and **[SkyBlock Profile Viewer](https://modrinth.com/mod/skyblock-profile-viewer)** (for the dye tracker)

> ⚠️ **Don't use Light together with SkyMaxx** – Light replaces it and takes over your SkyMaxx settings.

---

## 🛠️ Building from source

Requires **Java 25** and **Gradle 9.8**:

```
gradle build
```

The jar ends up in `build/libs/`. That is the exact same command GitHub Actions runs for every release ([workflow](.github/workflows/build.yml)).

---

## ⚠️ Known limitations

- **Double hook:** when two Lava, Spooky or Winter gambling mobs die close together, only one animation plays. Both kills are still saved.

---

<details>
<summary><b>🛡️ Is it allowed on Hypixel?</b></summary>

<br>

Light is **client-side only**. It does **not** send packets, automate anything, give a combat advantage or show hidden entities. It only shows information you already get and blocks **your own** click on the Bazaar sell button.

**What goes online** – all optional, nothing about you is ever sent:

| Feature | Asks | How often | Switch off |
|---|---|---|---|
| Drop prices | SkyCofl (item id only) | once per drop | Settings |
| Sack value | Hypixel bazaar API (no key) | every 5–15 min | Bazaar |
| Light Crew looks | [crew.json](https://github.com/Zeitlose12/light/blob/main/crew.json) on GitHub | every 5 min | Cosmetics |
| Live looks & cosmetics | Light's own server `light-crew.grundsteuer.workers.dev` (Cloudflare, free) – reads the looks and cosmetics of Light users; you send only your own pick (when you change it), checked with your Minecraft profile key (the one Minecraft uses for chat) or, if chat keys are off, with a private token stored once per PC (Windows: %APPDATA%\.light) – your login never leaves your PC | every 5 min, every 30 s with someone with a look in your lobby | Cosmetics |
| Your SkyBlock fishing data | Light's own server `light-crew.grundsteuer.workers.dev`, which asks the Hypixel API with Light's key (the key is never in the mod) – sea creature kills, fishing xp, sacks, active pet of **your own** profile | every 10 min while you play | Trackers (being prepared) |
| Marina badge | Hypixel election API (no key) | every 30 min | HUDs |

Everything off → Light never goes online.

*No mod is officially approved by Hypixel – use any mod at your own risk.*
</details>

<details>
<summary><b>🍀 How is the luck meter calculated?</b></summary>

<br>

It uses the **base drop chances** after the Magic Find Rework of November 2026 (without Magic Find):

| Wiki Tiki | Chance | Titanoboa | Chance |
|---|---|---|---|
| Bobbin' Scriptures | 2.5% | Condensed Lily Pad | 5% |
| Troubled Bubble | 2% | Bobbin' Scriptures | 2.5% |
| Tiki Mask | 0.66% | Titanoboa Shed | 0.5% |
| Aquamarine Dye | 1/25,000 | Snake Eyes | 1.1% |
| | | Aquamarine Dye | 1/25,000 |

With a lot of Magic Find you will look a bit luckier than you really are.
</details>

<details>
<summary><b>🤖 AI disclosure</b></summary>

<br>

Light started as a fork of SkyMaxx by Rachie, which brought the Wiki Tiki and Titanoboa animations. Everything else – the bug fixes and all new features – was built by Grundsteuer with the help of AI.
</details>

---

## 🗺️ Roadmap

- **1.5 – Cosmetics** *(alpha)* – wings, aura, glint skin, live looks for every Light user
- **Hypixel API** – dye kills, sack value and pet straight from your profile (waiting for Hypixel's approval of Light's API key)
- Lava, Spooky and Winter animations out of testing

Ideas or bugs? Open an **[issue](https://github.com/Zeitlose12/light/issues)**.

---

## ❤️ Credits

- **SkyMaxx** by **Rachie** – Wiki Tiki & Titanoboa animations (MIT)
- **DyeAddons** by **anlg** – dye drop chances (Apache-2.0)
- **SkyHanni-REPO** & **NEU-REPO** – catch messages, bestiary and item ids, head skins
- **SkyCofl** – drop prices · **Hypixel** – bazaar and election data
- **Light Crew:** Grundsteuer (Creator) · Gesundheitskarte (Beta & ideas) ❤

## 📄 License

- **Light** (from 1.4.0) – **GPL-3.0**: use it, change it, share it – but changed versions must stay open source under GPL-3.0 and credit Grundsteuer
- **Wiki Tiki & Titanoboa** parts from SkyMaxx – MIT (see `LICENSE-SKYMAXX`)
- Versions up to 1.2.0 – MIT

*Not affiliated with Hypixel or Mojang.*
