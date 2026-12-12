-- TIARA D1 schema snapshot. Generated from the production schema; no production records or credentials are included.
PRAGMA foreign_keys = ON;

CREATE TABLE admin_sessions (telegram_id TEXT PRIMARY KEY, action TEXT NOT NULL, payload TEXT NOT NULL DEFAULT '{}', updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE ai_cooldowns (chat_id TEXT PRIMARY KEY, until_ts INTEGER NOT NULL);

CREATE TABLE ai_history (id INTEGER PRIMARY KEY AUTOINCREMENT, chat_id TEXT NOT NULL, user_id TEXT NOT NULL, role TEXT NOT NULL CHECK(role IN ('user','assistant')), content TEXT NOT NULL, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE ai_settings (id INTEGER PRIMARY KEY CHECK(id=1), mode TEXT NOT NULL DEFAULT 'auto', model TEXT NOT NULL DEFAULT '@cf/google/gemma-4-26b-a4b-it', updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE bot_group_messages (chat_id TEXT NOT NULL, message_id INTEGER NOT NULL, sent_at INTEGER NOT NULL, PRIMARY KEY(chat_id,message_id));

CREATE TABLE chats (chat_id TEXT PRIMARY KEY, title TEXT, chat_type TEXT, enabled INTEGER NOT NULL DEFAULT 1);

CREATE TABLE digest_deliveries (bucket INTEGER NOT NULL, chat_id TEXT NOT NULL, delivered_at INTEGER NOT NULL, PRIMARY KEY(bucket,chat_id));

CREATE TABLE group_chats (chat_id TEXT PRIMARY KEY, chat_type TEXT NOT NULL, title TEXT, updated_at INTEGER NOT NULL);

CREATE TABLE group_keyboard_state (chat_id TEXT PRIMARY KEY, removed_at INTEGER NOT NULL);

CREATE TABLE group_message_cooldowns (chat_id TEXT NOT NULL, user_id TEXT NOT NULL, last_message_at INTEGER NOT NULL, PRIMARY KEY(chat_id,user_id));

CREATE TABLE hoster_role_preferences (telegram_id TEXT PRIMARY KEY, role_mode TEXT NOT NULL DEFAULT 'hoster', updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE hosters (telegram_id TEXT PRIMARY KEY, added_by TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE model_profile_sessions (telegram_id TEXT PRIMARY KEY, step TEXT NOT NULL, data_json TEXT NOT NULL DEFAULT '{}', updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE model_profiles (telegram_id TEXT PRIMARY KEY, display_name TEXT NOT NULL, rank TEXT NOT NULL, bio TEXT NOT NULL DEFAULT '', photo_file_id TEXT, status TEXT NOT NULL DEFAULT 'pending' CHECK(status IN ('pending','approved','rejected')), submitted_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, reviewed_at TEXT, reviewed_by TEXT, rejection_reason TEXT);

CREATE TABLE model_reservations (id INTEGER PRIMARY KEY AUTOINCREMENT, show_id INTEGER NOT NULL, model_name TEXT NOT NULL, user_id TEXT NOT NULL, username TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE(show_id,model_name));

CREATE TABLE model_reservations_archive (id INTEGER PRIMARY KEY, show_id INTEGER NOT NULL, model_name TEXT NOT NULL, user_id TEXT NOT NULL, username TEXT, created_at TEXT, archive_reason TEXT NOT NULL, archived_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE owners (telegram_id TEXT PRIMARY KEY);

CREATE TABLE processed_updates (update_id INTEGER PRIMARY KEY, processed_at INTEGER NOT NULL);

CREATE TABLE reservations (id INTEGER PRIMARY KEY AUTOINCREMENT, show_id INTEGER NOT NULL, user_id TEXT NOT NULL, username TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE(show_id,user_id));

CREATE TABLE roblox_link_tickets (ticket TEXT PRIMARY KEY, expires_at INTEGER NOT NULL, telegram_id TEXT, created_at INTEGER NOT NULL);

CREATE TABLE roblox_links (telegram_id TEXT PRIMARY KEY, roblox_id TEXT NOT NULL UNIQUE, username TEXT, display_name TEXT, profile_url TEXT, avatar_url TEXT, linked_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE roblox_oauth_states (state TEXT PRIMARY KEY, telegram_id TEXT NOT NULL, code_verifier TEXT NOT NULL, expires_at INTEGER NOT NULL);

CREATE TABLE show_attendees (show_id INTEGER NOT NULL, user_id TEXT NOT NULL, username TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY(show_id,user_id));

CREATE TABLE show_notification_deliveries (show_id INTEGER NOT NULL, chat_id TEXT NOT NULL, kind TEXT NOT NULL CHECK(kind IN ('reminder','start','roster')), delivered_at INTEGER NOT NULL, PRIMARY KEY(show_id,chat_id,kind));

CREATE TABLE show_start_checks (show_id INTEGER PRIMARY KEY, owner_id TEXT NOT NULL, prompted_at INTEGER NOT NULL, answer TEXT NOT NULL DEFAULT 'pending');

CREATE TABLE shows (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, starts_at TEXT NOT NULL, access_code TEXT, models_json TEXT NOT NULL DEFAULT '[]', status TEXT NOT NULL DEFAULT 'scheduled', reminder_sent INTEGER NOT NULL DEFAULT 0, code_sent INTEGER NOT NULL DEFAULT 0, created_by TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, hoster_ids_json TEXT NOT NULL DEFAULT '[]', photos_json TEXT NOT NULL DEFAULT '[]', visibility TEXT NOT NULL DEFAULT 'public');

CREATE TABLE source_channel_posts (channel_id TEXT NOT NULL, message_id INTEGER NOT NULL, post_text TEXT NOT NULL DEFAULT '', post_date INTEGER, edit_date INTEGER, show_id INTEGER, parse_status TEXT NOT NULL DEFAULT 'pending', updated_at INTEGER NOT NULL, PRIMARY KEY(channel_id,message_id));

CREATE TABLE tiara_broadcast_ticks (bucket INTEGER PRIMARY KEY, sent_at INTEGER NOT NULL);

CREATE TABLE tiara_chat_cooldowns (chat_id TEXT PRIMARY KEY, until_ts INTEGER NOT NULL, reason TEXT NOT NULL DEFAULT '', apology_sent INTEGER NOT NULL DEFAULT 0);

CREATE TABLE tiara_errors (id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, chat_id TEXT, detail TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE users (telegram_id TEXT PRIMARY KEY, username TEXT, first_name TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE webhook_settings (id INTEGER PRIMARY KEY CHECK(id=1), secure INTEGER NOT NULL DEFAULT 0, activated_at INTEGER);

CREATE INDEX idx_ai_history_chat_user ON ai_history(chat_id,user_id,id);

CREATE INDEX idx_bot_group_messages_sent_at ON bot_group_messages(sent_at);

CREATE INDEX idx_digest_deliveries_bucket ON digest_deliveries(bucket);

CREATE INDEX idx_processed_updates_time ON processed_updates(processed_at);

CREATE INDEX idx_roblox_oauth_expires ON roblox_oauth_states(expires_at);

CREATE UNIQUE INDEX ux_model_reservations_show_model_norm ON model_reservations(show_id,lower(trim(model_name)));

CREATE UNIQUE INDEX ux_model_reservations_show_user ON model_reservations(show_id,user_id);
