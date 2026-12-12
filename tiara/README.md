# TIARA

**TIARA** is an open-source Telegram runway/show management bot by INFOREST.

🌐 Website: https://tiara.inforest.site  
📖 Installation guide: https://tiara.inforest.site/install  
💻 Source code: https://github.com/mADEByQueenka/main-script/tree/main/tiara

## Features in the current source

- Show creation and scheduling.
- Model lists and reservations.
- Hoster roles and owner tools.
- Group/channel notifications and scheduled reminders.
- AI provider integration (optional).
- Optional Roblox account linking.

## Technology

- Cloudflare Workers (JavaScript ES modules)
- Cloudflare D1 (SQLite)
- Telegram Bot API webhooks
- Cloudflare Cron Triggers

## Repository contents

- `worker.js` — bot Worker source.
- `schema.sql` — database schema without production records.
- `INSTALL.md` — step-by-step installation.
- `wrangler.toml.example` — safe configuration template.
- `LICENSE` — MIT License.

## Quick start

Read [INSTALL.md](./INSTALL.md) before deploying. In short: create a Telegram bot with @BotFather, create a Cloudflare Worker and D1 database, apply `schema.sql`, configure the `DB` binding and secrets, then deploy with Wrangler.

## Security

Never commit bot tokens, webhook secrets, API keys, numeric owner IDs, private user data, reservation lists or production database exports. Use your own D1 database and secrets. Keep test and production environments separate.

## Multi-agency status

The currently published bot source is designed around the existing TIARA/Atelier Siphions workflow. Full multi-agency data isolation and administrator-approved agency provisioning are not yet implemented. Do not assume agencies are isolated until that feature is released and documented.

## License

MIT — see [LICENSE](./LICENSE).
