# TIARA — установка и самостоятельное развёртывание

TIARA is a Telegram bot running on Cloudflare Workers + D1. The production bot is hosted at https://tiara.inforest.site and its webhook endpoint is `/telegram/webhook`.

## 1. Что понадобится

- Telegram account and a bot created with [@BotFather](https://t.me/BotFather).
- Cloudflare account with Workers and D1.
- Node.js LTS and npm if deploying with Wrangler.
- The files in this folder: `worker.js`, `schema.sql`, `wrangler.toml.example`.

## 2. Создать Telegram-бота

1. Open @BotFather.
2. Send `/newbot`, choose a display name and a unique username.
3. Copy the bot token. Keep it private; do not put it into source files or GitHub.

## 3. Создать D1

In Cloudflare Dashboard open **Workers & Pages → D1 SQL database**, create a database, then execute `schema.sql` in its SQL console.

For CLI:
```bash
npx wrangler d1 create tiara-db
npx wrangler d1 execute tiara-db --remote --file=./schema.sql
```

Record the database ID from Cloudflare and put it into your own `wrangler.toml` (do not copy a production database ID from another installation).

## 4. Настроить Worker

Copy `wrangler.toml.example` to `wrangler.toml`, replace the D1 database ID and Worker name. Then install Wrangler and authenticate:

```bash
npm install
npx wrangler login
npx wrangler deploy
```

Required binding:
- D1 binding named `DB`.

Optional binding:
- Workers AI named `AI` if you want to use Cloudflare AI models.

## 5. Добавить Secrets

Set secrets with Wrangler (the CLI prompts for values):

```bash
npx wrangler secret put BOT_TOKEN
npx wrangler secret put TIARA_WEBHOOK_SECRET
```

Optional integrations:
```bash
npx wrangler secret put GROQ_API_KEY
npx wrangler secret put OPENROUTER_API_KEY
npx wrangler secret put ROBLOX_CLIENT_SECRET
```

Never commit these values. If an optional provider is not used, its secret can be omitted.

## 6. Добавить владельца

Obtain your numeric Telegram user ID privately. Add it to the `owners` table in D1:

```sql
INSERT INTO owners (telegram_id) VALUES ('YOUR_TELEGRAM_NUMERIC_ID');
```

Do not publish real owner IDs or user records. If you use the private-chat-specific command, configure `TIARA_SPECIAL_CHAT_ID` in Worker variables; keep the real group ID out of the public repository.

## 7. Подключить webhook

Set the bot webhook to:

```
https://YOUR_DOMAIN/telegram/webhook
```

Use the same value configured as `TIARA_WEBHOOK_SECRET` as Telegram's `secret_token`. The current production instance uses `https://tiara.inforest.site/telegram/webhook`; a fresh installation must use its own domain and secret.

## 8. Включить Cron

Add a Cloudflare Cron Trigger:

```
* * * * *
```

The scheduled handler processes show reminders and periodic cleanup. Confirm the trigger is enabled after deployment.

## 9. Проверить

1. Open the bot in Telegram and send `/start`.
2. Confirm the bot responds in the private chat.
3. Add it to a test group only if you intend to use group notifications.
4. Create a test show and verify the schedule before inviting real users.

## Безопасность и production

- Never upload `BOT_TOKEN`, webhook secrets, API keys, owner IDs, user lists, reservation records or production D1 backups to GitHub.
- Use a separate D1 database for development. Do not point a test Worker at production D1.
- Export/backup the database before schema changes.
- The production bot may have account-specific bindings and configuration not represented in this example.
- The current bot's existing features and exact database schema are documented in the source. Review the code before deploying a fork.
- Multi-agency isolation is not yet enabled in this published build. Do not use one shared instance as if agency records were separated.
