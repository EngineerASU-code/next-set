import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";
import test from "node:test";
import { gzipSync } from "node:zlib";
import {
  forwardDirectDelivery,
  handleAppRequest,
  handleAppTelegram,
  parseDirectDelivery,
} from "../src/app-coach.mjs";
import worker from "../src/index.mjs";

function setup(t) {
  const sql = new DatabaseSync(":memory:");
  t.after(() => sql.close());
  sql.exec(
    readFileSync(
      new URL("../migrations/0002_app_coach.sql", import.meta.url),
      "utf8",
    ),
  );
  const db = {
    prepare(query) {
      const prepared = sql.prepare(query);
      return {
        bind(...values) {
          return {
            run: () => ({ meta: prepared.run(...values) }),
            first: () => prepared.get(...values),
            all: () => ({ results: prepared.all(...values) }),
          };
        },
      };
    },
    async batch(statements) {
      sql.exec("BEGIN");
      try {
        const results = statements.map((statement) => statement.all());
        sql.exec("COMMIT");
        return results;
      } catch (error) {
        sql.exec("ROLLBACK");
        throw error;
      }
    },
  };
  const requests = [];
  const env = { DB: db };
  const send = async (_env, method, body) => requests.push({ method, body });
  const request = (path, key, data) =>
    handleAppRequest(
      new Request("https://test.invalid/app/telegram/" + path, {
        method: data ? "POST" : "GET",
        body: data ? JSON.stringify(data) : undefined,
        headers: key ? { Authorization: "Bearer " + key } : {},
      }),
      db,
    );
  const message = (id, name, text, username) =>
    handleAppTelegram(
      {
        message: {
          chat: { id, type: "private" },
          from: { id, first_name: name, username },
          text,
        },
      },
      env,
      send,
    );
  const press = (id, name, data) =>
    handleAppTelegram(
      {
        callback_query: {
          id: "test-click",
          message: { chat: { id, type: "private" } },
          from: { id, first_name: name },
          data,
        },
      },
      env,
      send,
    );
  return { sql, db, requests, env, request, message, press };
}

test("account binding requires the separate device key and confirms both sides before delivering", async (t) => {
  const { request, message, press, requests, env } = setup(t);
  const key = "A".repeat(32);
  const code = "B".repeat(32);
  assert.equal((await request("link", null, { key, code })).status, 201);
  assert.equal((await request("profile", code)).status, 401);
  assert.equal((await (await request("profile", key)).json()).connected, false);
  await message(11, "Анна", "/start bind_" + code, "anna_test");
  await message(22, "Чужой", "/start bind_" + code, "other_test");
  assert.deepEqual(await (await request("profile", key)).json(), {
    connected: true,
    name: "Анна",
    username: "anna_test",
    trainerName: null,
    routeId: null,
  });

  const invite = (await (await request("invite", key, {})).json()).code;
  await message(33, "Тренер", "/start coach_" + invite);
  assert.equal(
    requests.at(-1).body.reply_markup.inline_keyboard[0][0].text,
    "Принять",
  );
  await press(33, "Тренер", "coach_yes_" + invite);
  await press(22, "Чужой", "coach_confirm_" + invite);
  assert.equal(
    (await (await request("profile", key)).json()).trainerName,
    null,
  );
  await press(11, "Анна", "coach_confirm_" + invite);
  assert.equal(
    (await (await request("profile", key)).json()).trainerName,
    "Тренер",
  );

  const documents = [];
  const notices = [];
  const sendDocument = async (_env, id, _bytes, file) =>
    documents.push({ id, file });
  const sendMessage = async (_env, id, text) => notices.push({ id, text });
  const report = await parseDirectDelivery(fixture({ routeId: invite }));
  await forwardDirectDelivery(env, "22", report, sendDocument, sendMessage);
  assert.equal(documents.length, 0);
  await forwardDirectDelivery(env, "11", report, sendDocument, sendMessage);
  await forwardDirectDelivery(env, "11", report, sendDocument, sendMessage);
  assert.deepEqual(
    documents.map(({ id }) => id),
    ["33", "33"],
  );
  assert.ok(documents[0].file.endsWith(".pdf"));
  assert.ok(documents[1].file.endsWith(".rptworkouts"));
  await press(22, "Чужой", "coach_off_" + invite);
  assert.equal(
    (await (await request("profile", key)).json()).trainerName,
    "Тренер",
  );
  await press(33, "Тренер", "coach_off_" + invite);
  assert.equal(
    (await (await request("profile", key)).json()).trainerName,
    null,
  );
});

test("second attachment failure retries only the archive", async (t) => {
  const { env, sql } = setup(t);
  const invite = "Q".repeat(32);
  sql
    .prepare(
      "INSERT INTO app_coach_routes VALUES ('11','33','Анна','Тренер',?)",
    )
    .run(invite);
  const report = await parseDirectDelivery(fixture({ routeId: invite }));
  const attempts = [];
  const document = async (_env, _id, _bytes, filename) => {
    attempts.push(filename.split(".").at(-1));
    if (attempts.length === 2) throw new Error("unavailable");
  };
  await assert.rejects(
    forwardDirectDelivery(env, "11", report, document, async () => {}),
  );
  await forwardDirectDelivery(env, "11", report, document, async () => {});
  assert.deepEqual(attempts, ["pdf", "rptworkouts", "rptworkouts"]);
});

test(
  "authenticated report endpoint forwards the .rptcoach body once to the confirmed coach",
  async (t) => {
    const { sql, db, request, message } = setup(t);
    const key = "A".repeat(32);
    const code = "B".repeat(32);
    const routeId = "Q".repeat(32);
    assert.equal((await request("link", null, { code, key })).status, 201);
    await message(11, "Анна", "/start bind_" + code);
    sql
      .prepare("INSERT INTO app_coach_routes VALUES ('11','33','Анна','Тренер',?)")
      .run(routeId);

    const documents = [];
    const originalFetch = globalThis.fetch;
    globalThis.fetch = async (url, options) => {
      if (String(url).endsWith("/sendDocument")) {
        const file = options.body.get("document");
        documents.push({
          chatId: options.body.get("chat_id"),
          name: file.name,
          bytes: Buffer.from(await file.arrayBuffer()),
        });
      }
      return Response.json({
        ok: true,
        result: { message_id: documents.length },
      });
    };
    t.after(() => {
      globalThis.fetch = originalFetch;
    });

    const submit = (
      body,
      authorization = "Bearer " + key,
      contentType = "application/vnd.reptrack.coach",
      contentLength,
    ) =>
      worker.fetch(
        new Request("https://worker.test/app/telegram/report", {
          method: "POST",
          headers: {
            Authorization: authorization,
            "Content-Type": contentType,
            ...(contentLength ? { "Content-Length": String(contentLength) } : {}),
          },
          body,
        }),
        { DB: db, BOT_TOKEN: "test" },
      );
    const file = fixture({ routeId });
    const delivered = await submit(file);
    assert.equal(delivered.status, 200);
    assert.deepEqual(await delivered.json(), { ok: true });
    assert.deepEqual(
      documents.map(({ chatId, name }) => ({ chatId, name })),
      [
        {
          chatId: "33",
          name: "Next-Set-7f46cd55-99a3-4a4e-95e1-bff88030c790.pdf",
        },
        {
          chatId: "33",
          name: "Next-Set-7f46cd55-99a3-4a4e-95e1-bff88030c790.rptworkouts",
        },
      ],
    );

    const duplicate = await submit(file);
    assert.equal(duplicate.status, 200);
    assert.equal(documents.length, 2);

    const unauthorized = await submit(file, "Bearer " + "C".repeat(32));
    assert.equal(unauthorized.status, 401);
    assert.deepEqual(await unauthorized.json(), { error: "unauthorized" });

    const invalidType = await submit(file, "Bearer " + key, "application/json");
    assert.equal(invalidType.status, 400);
    assert.deepEqual(await invalidType.json(), { error: "invalid_request" });

    const oversized = await submit(
      file,
      "Bearer " + key,
      "application/vnd.reptrack.coach",
      16 * 1024 * 1024 + 1,
    );
    assert.equal(oversized.status, 400);
    assert.deepEqual(await oversized.json(), { error: "invalid_request" });

    const wrongRoute = await submit(fixture({ routeId: "R".repeat(32) }));
    assert.equal(wrongRoute.status, 409);
    assert.deepEqual(await wrongRoute.json(), { error: "route_changed" });
    assert.equal(documents.length, 2);
  },
);

test("delivery parser rejects invalid PDF, a mismatched archive and expired app link", async (t) => {
  await assert.rejects(parseDirectDelivery(fixture({ pdf: "not PDF" })));
  await assert.rejects(
    parseDirectDelivery(fixture({ sessionId: "other-session" })),
  );
  const { request, message, sql } = setup(t);
  const key = "A".repeat(32);
  const code = "B".repeat(32);
  await request("link", null, { key, code });
  sql.exec("UPDATE app_telegram_links SET expires_at=0");
  await message(11, "Анна", "/start bind_" + code);
  assert.equal((await request("profile", key)).status, 401);
});

function fixture({
  routeId = "Q".repeat(32),
  pdf = "%PDF-1.5",
  sessionId = "7f46cd55-99a3-4a4e-95e1-bff88030c790",
} = {}) {
  const archive = {
    format: "reptrack-results",
    version: 1,
    sessions: [{ id: sessionId, status: "COMPLETED", endedAt: Date.now() }],
  };
  return gzipSync(
    JSON.stringify({
      format: "reptrack-direct-delivery",
      version: 1,
      id: "7f46cd55-99a3-4a4e-95e1-bff88030c790",
      routeId,
      pdf: Buffer.from(pdf).toString("base64"),
      archive: Buffer.from(JSON.stringify(archive)).toString("base64"),
    }),
  );
}
