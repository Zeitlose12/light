# 🛡️ Security

## Supported versions

| Version | Channel | Security fixes |
|---|---|---|
| 1.5.x | 🟣 Alpha | ✅ |
| 1.4.x | 🟡 Stable | ✅ |
| ≤ 1.3 | – | ❌ please update |

## Reporting a problem

Found a way to change someone else's look, read data you shouldn't, crash other players or anything else that could hurt Light users?

- Please **don't** open a public issue.
- Use **[Report a vulnerability](https://github.com/Zeitlose12/light/security/advisories/new)** on GitHub (private, only Grundsteuer sees it).
- Say what you did, what happened and what you expected. A short video or log helps.

You'll get an answer within a few days. Fixes go into a new release with a note in the [changelog](CHANGELOG.md); if you like, you're credited there.

## How Light stays safe

- **No secrets in the mod or this repository.** The Hypixel API key exists only as a Cloudflare secret, the crew admin token only on Grundsteuer's PC.
- **CodeQL** – GitHub's security scan checks the mod and the server on every change and once a week.
- **Every release is built by GitHub Actions** from this source code, with a SHA-256 checksum in the release notes – a changed jar won't match.
- **Signed look changes.** A look can only be changed with the player's Minecraft profile key or their private Light token; requests older than 5 minutes or sent twice are rejected.
- **Limits on the server.** Rate limits per player and per IP, values are clamped, unknown fields are dropped.
- **Little data.** See [TRANSPARENCY.md](TRANSPARENCY.md) for everything Light sends and stores.
