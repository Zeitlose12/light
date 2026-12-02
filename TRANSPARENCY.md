# 🔒 What Light sends

This page lists **every** request Light can make – nothing is left out. You can check it yourself: search the source for `https://` and you will find exactly these addresses.

Light is **client-side only**. It never sends packets to Hypixel, never reads or sends your chat, your inventory, your coins or your Minecraft login, and it has **no analytics, no tracking and no ads**.

---

## 🌐 Every request

| What | Address | What Light sends | What comes back | How often | Off switch |
|---|---|---|---|---|---|
| **Drop prices** | `sky.coflnet.com/api/auctions/tag/…`, `/api/bazaar/…` | the **item id** of your drop (e.g. `TIKI_MASK`) | its price | once per rare drop | Settings |
| **Sack value** | `api.hypixel.net/v2/skyblock/bazaar` and `/v2/resources/skyblock/items` (public, no key) | nothing | bazaar prices, item names | prices every 5–15 min while the HUD is on, item names once a week | Bazaar |
| **Marina badge** | `api.hypixel.net/v2/resources/skyblock/election` (public, no key) | nothing | current mayor | every 30 min | HUDs |
| **Light Crew list** | `raw.githubusercontent.com/Zeitlose12/light/main/crew.json` | nothing | the [public crew list](crew.json) | every 5 min | Cosmetics |
| **Looks of other players** | `light-crew.grundsteuer.workers.dev/looks` | nothing | the cosmetics Light users picked | every 5 min, every 30 s while someone with a look is in your lobby | Cosmetics → *Others' cosmetics* |
| **Sharing your look** | `light-crew.grundsteuer.workers.dev/look` | your **UUID**, **name**, the **cosmetics you picked**, a time stamp – signed with your Minecraft profile key *or* your private Light token | ok / error | only when you change your look | don't pick cosmetics |
| **Your fishing data** *(being prepared)* | `light-crew.grundsteuer.workers.dev/profile?uuid=…` | your **UUID** | sea creature kills, fishing xp, sacks and pet of **your own** profile | every 10 min while you play | Trackers |

**Everything off → Light never goes online.**

Your History, Journal, achievements and **Light Wrapped** are saved only in your `config/light` folder and never sent anywhere.

---

## 🗄️ What Light's server stores

Light's server is a small Cloudflare Worker (free plan). Its code is public: [`server/worker.js`](server/worker.js).

It stores **only** for players who use cosmetics:

- the Minecraft **UUID** (the name is only used to check the request, never saved)
- the **cosmetics** picked and when they were last changed
- a one-way **SHA-256 fingerprint** of the private Light token – never the token itself

It does **not** store: IP addresses, chat, stats, coins, login data or anything about players who don't use cosmetics.

- Looks without a change for **90 days** are deleted automatically.
- **Cosmetics → "Delete my look from the server"** deletes yours at once.
- Your fishing data (`/profile`) is only kept **5 minutes in memory** and never written anywhere.

### 🔑 Keys

- The **Hypixel API key** lives only as a secret on Cloudflare. It is **not in the mod** and not in this repository.
- Your **private Light token** is created on your PC and stays there (Windows `%APPDATA%\.light`, macOS `~/Library/Application Support/Light`, Linux `~/.light`). It only proves that a look change comes from the same PC as before.
- Your **Minecraft login never leaves your PC.** Light only uses the public part of the profile key Minecraft already uses to sign chat.

---

## ✅ How you can check this

1. **Read the source** – everything is here, under GPL-3.0.
2. **Check your jar** – every release is built by [GitHub Actions](.github/workflows/build.yml) from this source code and comes with a SHA-256 checksum in the release notes:
   ```
   Windows (PowerShell):  Get-FileHash .\Light-1.4.0.jar
   Linux / macOS:         sha256sum Light-1.4.0.jar
   ```
3. **Watch the traffic** – with a tool like Wireshark or Fiddler you will only see the addresses above.

Found something that doesn't match this page? Please open an [issue](https://github.com/Zeitlose12/light/issues) – or see [SECURITY.md](SECURITY.md) if it's a security problem.
