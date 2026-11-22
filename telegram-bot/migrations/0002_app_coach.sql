CREATE TABLE app_telegram_links (
    code_hash TEXT PRIMARY KEY,
    key_hash TEXT NOT NULL UNIQUE,
    expires_at INTEGER NOT NULL,
    chat_id TEXT,
    name TEXT,
    username TEXT
);

CREATE INDEX app_telegram_links_chat ON app_telegram_links(chat_id);

CREATE TABLE app_coach_invites (
    code TEXT PRIMARY KEY,
    athlete_chat TEXT NOT NULL,
    athlete_name TEXT NOT NULL,
    trainer_chat TEXT,
    trainer_name TEXT,
    expires_at INTEGER NOT NULL
);

CREATE TABLE app_coach_routes (
    athlete_chat TEXT PRIMARY KEY,
    trainer_chat TEXT NOT NULL,
    athlete_name TEXT NOT NULL,
    trainer_name TEXT NOT NULL,
    route_id TEXT NOT NULL UNIQUE,
    CHECK (athlete_chat <> trainer_chat)
);

CREATE INDEX app_coach_routes_trainer ON app_coach_routes(trainer_chat);

CREATE TABLE app_report_deliveries (
    athlete_chat TEXT NOT NULL,
    session_id TEXT NOT NULL,
    trainer_chat TEXT NOT NULL,
    stage INTEGER NOT NULL DEFAULT 0,
    lease_until INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (athlete_chat, session_id)
);
