# TIARA Telegram Bot

Open-source source code for the TIARA Telegram bot.

## Runtime

- Cloudflare Workers (ES modules)
- Cloudflare D1 database, bound as `DB`
- Telegram Bot API webhook

## Required Worker bindings

| Binding | Type | Purpose |
| --- | --- | --- |
| `BOT_TOKEN` | Secret text | Telegram bot token |
| `TIARA_WEBHOOK_SECRET` | Secret text | Telegram webhook secret token |
| `DB` | D1 database | Persistent bot data |
| `AI` | Workers AI | Optional AI responses |
| `GROQ_API_KEY` | Secret text | Optional Groq provider |
| `OPENROUTER_API_KEY` | Secret text | Optional OpenRouter provider |
| `ROBLOX_CLIENT_SECRET` | Secret text | Optional Roblox OAuth |

Never commit real credentials, webhook secrets, or private user data.

## Deployment

1. Create a Cloudflare Worker using `worker.js` as the entry point.
2. Create a D1 database and bind it as `DB`.
3. Configure the bindings listed above as needed.
4. Configure the Telegram webhook to point to `/telegram/webhook`, with the configured `TIARA_WEBHOOK_SECRET`.
5. Apply the database schema/migrations for the bot version you deploy.

The production instance may use additional account-level configuration and existing D1 data not included in this repository.

## License

MIT. See `LICENSE`.
