const token = /^[A-Za-z0-9_-]{32}$/;
const inviteLifetime = 24 * 60 * 60 * 1000;
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const pdfLimit = 4 * 1024 * 1024;
const archiveLimit = 8 * 1024 * 1024;
const cardLimit = 512 * 1024;
const cyrillic = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";
const latin = [
  "a",
  "b",
  "v",
  "g",
  "d",
  "e",
  "yo",
  "zh",
  "z",
  "i",
  "y",
  "k",
  "l",
  "m",
  "n",
  "o",
  "p",
  "r",
  "s",
  "t",
  "u",
  "f",
  "kh",
  "ts",
  "ch",
  "sh",
  "shch",
  "",
  "y",
  "",
  "e",
  "yu",
  "ya",
];
export const maxReportUploadBytes = 16 * 1024 * 1024;

const json = (body, status = 200) =>
  Response.json(body, { status, headers: { "Cache-Control": "no-store" } });

function newCode() {
  return btoa(
    String.fromCharCode(...crypto.getRandomValues(new Uint8Array(24))),
  )
    .replaceAll("+", "-")
    .replaceAll("/", "_");
}

async function hash(value) {
  const digest = await crypto.subtle.digest(
    "SHA-256",
    new TextEncoder().encode(value),
  );
  return [...new Uint8Array(digest)]
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
}

export async function handleAppRequest(request, db, { deliverReport } = {}) {
  const path = new URL(request.url).pathname;
  const now = Date.now();
  if (path === "/app/telegram/link" && request.method === "POST") {
    const reader = request.body?.getReader();
    if (!reader) return json({ error: "invalid_request" }, 400);
    let body = "";
    const decoder = new TextDecoder();
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      if (body.length + value.byteLength > 512) {
        await reader.cancel();
        return json({ error: "invalid_request" }, 400);
      }
      body += decoder.decode(value, { stream: true });
    }
    let input;
    try {
      input = JSON.parse(body);
    } catch {
      return json({ error: "invalid_request" }, 400);
    }
    const { code, key } = input ?? {};
    if (
      typeof code !== "string" ||
      typeof key !== "string" ||
      !token.test(code) ||
      !token.test(key) ||
      code === key
    )
      return json({ error: "invalid_request" }, 400);
    await db
      .prepare(
        "DELETE FROM app_telegram_links WHERE chat_id IS NULL AND expires_at < ?",
      )
      .bind(now)
      .run();
    const result = await db
      .prepare(
        "INSERT OR IGNORE INTO app_telegram_links(code_hash,key_hash,expires_at) VALUES(?,?,?)",
      )
      .bind(await hash(code), await hash(key), now + 10 * 60_000)
      .run();
    return json(
      { ok: result.meta.changes === 1 },
      result.meta.changes === 1 ? 201 : 409,
    );
  }

  const isSupportedRequest =
    (path === "/app/telegram/profile" && request.method === "GET") ||
    (path === "/app/telegram/invite" && request.method === "POST") ||
    (path === "/app/telegram/report" && request.method === "POST");
  if (!isSupportedRequest) return json({ error: "not_found" }, 404);

  const key = request.headers
    .get("Authorization")
    ?.match(/^Bearer ([A-Za-z0-9_-]{32})$/)?.[1];
  if (!key) return json({ error: "unauthorized" }, 401);
  const profile = await db
    .prepare(
      "SELECT l.chat_id,l.name,l.username,l.expires_at,r.trainer_name,r.route_id FROM app_telegram_links l LEFT JOIN app_coach_routes r ON r.athlete_chat=l.chat_id WHERE l.key_hash=?",
    )
    .bind(await hash(key))
    .first();
  if (!profile || (!profile.chat_id && profile.expires_at < now)) {
    const error = path.endsWith("/report") ? "unauthorized" : "link_expired";
    return json({ error }, 401);
  }
  if (path.endsWith("/profile"))
    return json({
      connected: Boolean(profile.chat_id),
      name: profile.name,
      username: profile.username,
      trainerName: profile.trainer_name,
      routeId: profile.route_id,
    });
  if (path.endsWith("/report")) {
    if (!profile.chat_id || !profile.route_id)
      return json({ error: "not_connected" }, 409);
    const contentType = request.headers
      .get("Content-Type")
      ?.split(";", 1)[0]
      .trim()
      .toLowerCase();
    if (
      ![
        "application/vnd.next-set.coach",
        "application/vnd.reptrack.coach",
      ].includes(contentType)
    )
      return json({ error: "invalid_request" }, 400);
    if (!deliverReport) return json({ error: "service_unavailable" }, 503);
    let report;
    try {
      const bytes = await readRequestBody(request, maxReportUploadBytes);
      report = await parseDirectDelivery(bytes);
    } catch {
      return json({ error: "invalid_request" }, 400);
    }
    if (report.routeId !== profile.route_id)
      return json({ error: "route_changed" }, 409);
    const result = await deliverReport(profile.chat_id, report);
    if (result?.status === "not_connected")
      return json({ error: "not_connected" }, 409);
    if (result?.status === "route_changed")
      return json({ error: "route_changed" }, 409);
    if (result?.status === "in_progress")
      return json({ error: "delivery_in_progress" }, 409);
    return json({ ok: true });
  }
  if (!profile.chat_id) return json({ error: "not_connected" }, 403);
  const code = newCode();
  await db.batch([
    db
      .prepare(
        "DELETE FROM app_coach_invites WHERE athlete_chat=? OR expires_at < ?",
      )
      .bind(profile.chat_id, now),
    db
      .prepare(
        "INSERT INTO app_coach_invites(code,athlete_chat,athlete_name,expires_at) VALUES(?,?,?,?)",
      )
      .bind(code, profile.chat_id, profile.name, now + inviteLifetime),
  ]);
  return json({ code });
}

async function readRequestBody(request, limit) {
  const declaredLength = Number(request.headers.get("Content-Length"));
  if (Number.isFinite(declaredLength) && declaredLength > limit)
    throw new Error("Request body is too large");
  const reader = request.body?.getReader();
  if (!reader) throw new Error("Request body is required");
  const chunks = [];
  let length = 0;
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      length += value.byteLength;
      if (length > limit) throw new Error("Request body is too large");
      chunks.push(value);
    }
  } catch (error) {
    await reader.cancel().catch(() => {});
    throw error;
  } finally {
    reader.releaseLock();
  }
  const bytes = new Uint8Array(length);
  let offset = 0;
  for (const chunk of chunks) {
    bytes.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return bytes;
}

function displayName(user) {
  return (
    [user?.first_name, user?.last_name]
      .filter((part) => typeof part === "string")
      .join(" ")
      .replace(/[\x00-\x1f\x7f]/g, "")
      .trim()
      .slice(0, 64) || "Пользователь Telegram"
  );
}

export async function handleAppTelegram(update, env, call) {
  const message = update.message;
  const callback = update.callback_query;
  const chat = (message ?? callback?.message)?.chat;
  const user = (message ?? callback)?.from;
  if (
    chat?.type !== "private" ||
    !Number.isSafeInteger(user?.id) ||
    chat.id !== user.id
  )
    return false;
  const chatId = String(chat.id);
  const say = (text, buttons, target = chatId, otherRows = []) =>
    call(env, "sendMessage", {
      chat_id: target,
      text,
      ...(buttons
        ? { reply_markup: { inline_keyboard: [buttons, ...otherRows] } }
        : {}),
    });
  const name = displayName(user);
  const now = Date.now();
  const db = env.DB;
  const link = message?.text?.match(
    /^\/start(?:@\w+)? bind_([A-Za-z0-9_-]{32})$/,
  )?.[1];
  if (link) {
    const username =
      typeof user.username === "string" ? user.username.slice(0, 32) : null;
    const result = await db
      .prepare(
        "UPDATE app_telegram_links SET chat_id=?,name=?,username=? WHERE code_hash=? AND expires_at>=? AND (chat_id IS NULL OR chat_id=?)",
      )
      .bind(chatId, name, username, await hash(link), now, chatId)
      .run();
    await say(
      result.meta.changes
        ? "Telegram подключён. Вернись в Next Set и обнови статус."
        : "Ссылка истекла. Создай новую в Next Set.",
    );
    return true;
  }
  const invite = message?.text?.match(
    /^\/start(?:@\w+)? coach_([A-Za-z0-9_-]{32})$/,
  )?.[1];
  if (invite) {
    const row = await db
      .prepare(
        "SELECT athlete_chat,athlete_name,trainer_chat FROM app_coach_invites WHERE code=? AND expires_at>=?",
      )
      .bind(invite, now)
      .first();
    if (
      !row ||
      row.athlete_chat === chatId ||
      (row.trainer_chat && row.trainer_chat !== chatId)
    )
      await say("Приглашение недоступно. Попроси новую ссылку у спортсмена.");
    else
      await say(
        name === row.athlete_name
          ? "Принять приглашение на получение отчётов?"
          : row.athlete_name + " предлагает получать отчёты о тренировках.",
        [{ text: "Принять", callback_data: "coach_yes_" + invite }],
      );
    return true;
  }

  const callbackData = typeof callback?.data === "string" ? callback.data : "";
  const acceptance = callbackData.match(
    /^coach_(yes|confirm)_([A-Za-z0-9_-]{32})$/,
  );
  if (acceptance) {
    await call(env, "answerCallbackQuery", { callback_query_id: callback.id });
    const [, action, code] = acceptance;
    if (action === "yes") {
      const row = await db
        .prepare(
          "UPDATE app_coach_invites SET trainer_chat=?,trainer_name=? WHERE code=? AND athlete_chat<>? AND expires_at>=? AND (trainer_chat IS NULL OR trainer_chat=?) RETURNING athlete_chat",
        )
        .bind(chatId, name, code, chatId, now, chatId)
        .first();
      if (!row) await say("Приглашение больше недоступно.");
      else {
        await say(
          name + " принял приглашение. Подтверди, что это твой тренер.",
          [
            {
              text: "Подтвердить связь",
              callback_data: "coach_confirm_" + code,
            },
          ],
          row.athlete_chat,
        );
        await say("Приглашение принято. Ждём подтверждения от спортсмена.");
      }
    } else {
      const results = await db.batch([
        db
          .prepare(
            "INSERT INTO app_coach_routes(athlete_chat,trainer_chat,athlete_name,trainer_name,route_id) SELECT athlete_chat,trainer_chat,athlete_name,trainer_name,code FROM app_coach_invites WHERE code=? AND athlete_chat=? AND trainer_chat IS NOT NULL AND expires_at>=? ON CONFLICT(athlete_chat) DO UPDATE SET trainer_chat=excluded.trainer_chat,athlete_name=excluded.athlete_name,trainer_name=excluded.trainer_name,route_id=excluded.route_id RETURNING trainer_chat,trainer_name,athlete_name",
          )
          .bind(code, chatId, now),
        db
          .prepare(
            "DELETE FROM app_coach_invites WHERE code=? AND athlete_chat=? AND trainer_chat IS NOT NULL",
          )
          .bind(code, chatId),
      ]);
      const row = results[0].results[0];
      if (!row) await say("Приглашение больше недоступно.");
      else {
        await say(
          "Тренер подключён. Теперь можно отправлять тренировки из Next Set.",
        );
        await say(
          row.athlete_name +
            " подтвердил связь. Здесь будут появляться отчёты.",
          null,
          row.trainer_chat,
        );
      }
    }
    return true;
  }

  const unlink = callbackData.match(/^coach_off_([A-Za-z0-9_-]{32})$/);
  if (unlink) {
    await call(env, "answerCallbackQuery", { callback_query_id: callback.id });
    const deleted = await db
      .prepare(
        "DELETE FROM app_coach_routes WHERE route_id=? AND (athlete_chat=? OR trainer_chat=?) RETURNING athlete_chat,trainer_chat",
      )
      .bind(unlink[1], chatId, chatId)
      .first();
    await say(deleted ? "Связь отключена." : "Связь уже отключена.");
    if (deleted)
      await say(
        "Связь Next Set отключена.",
        null,
        deleted.athlete_chat === chatId
          ? deleted.trainer_chat
          : deleted.athlete_chat,
      );
    return true;
  }
  if (/^\/start(?:@\w+)?$/.test(message?.text ?? "")) {
    await say(
      "Привет! Я Страхующий из Next Set. Здесь спортсмен отправляет отчёты о тренировках, а тренер получает их в личном чате.",
      [
        { text: "Подключить тренера", callback_data: "coach_connect" },
      ],
      chatId,
      [
        [{ text: "Отправить тренировку", callback_data: "coach_workout" }],
        [
          { text: "Мои связи", callback_data: "coach_list" },
          { text: "Как подключиться", callback_data: "coach_help" },
        ],
      ],
    );
    return true;
  }
  const guide =
    callbackData === "coach_connect" ||
    /^\/connect(?:@\w+)?$/.test(message?.text ?? "")
      ? "В Next Set открой «Обмен» → «Подключить Telegram». Когда Telegram подключён, нажми «Передать ID тренеру» и поделись ссылкой. После того как тренер примет приглашение, подтверди связь в этом чате."
      : callbackData === "coach_workout" ||
          /^\/workout(?:@\w+)?$/.test(message?.text ?? "")
        ? "В Next Set открой «Обмен» → «Отправить тренировку», выбери завершённую тренировку и нажми «Отправить тренеру». Бот доставит тренеру PDF и архив тренировки."
        : null;
  if (guide) {
    if (callback)
      await call(env, "answerCallbackQuery", { callback_query_id: callback.id });
    await say(guide);
    return true;
  }
  if (callbackData === "coach_help") {
    await call(env, "answerCallbackQuery", { callback_query_id: callback.id });
    await say(
      "В Next Set открой «Обмен», подключи Telegram и нажми «Передать ID тренеру». Когда оба подтвердят связь, выбери тренировку и отправь файл в этот чат. /status — ранее настроенные маршруты.",
    );
    return true;
  }
  if (
    callbackData === "coach_list" ||
    /^\/connections(?:@\w+)?$/.test(message?.text ?? "")
  ) {
    if (callback)
      await call(env, "answerCallbackQuery", {
        callback_query_id: callback.id,
      });
    const { results } = await db
      .prepare(
        "SELECT * FROM app_coach_routes WHERE athlete_chat=? OR trainer_chat=? LIMIT 50",
      )
      .bind(chatId, chatId)
      .all();
    if (!results.length) await say("Подключённых связей пока нет.");
    for (const row of results) {
      await say(
        row.athlete_chat === chatId
          ? "Тренер: " + row.trainer_name
          : "Спортсмен: " + row.athlete_name,
        [{ text: "Отключить", callback_data: "coach_off_" + row.route_id }],
      );
    }
    return true;
  }
  return false;
}

function decodeFile(encoded, limit) {
  if (typeof encoded !== "string" || encoded.length > Math.ceil(limit / 3) * 4)
    throw new Error("Invalid attachment");
  const bytes = Uint8Array.from(atob(encoded), (char) => char.charCodeAt(0));
  if (!bytes.length || bytes.length > limit)
    throw new Error("Invalid attachment size");
  return bytes;
}

export async function parseDirectDelivery(bytes) {
  const reader = new Blob([bytes])
    .stream()
    .pipeThrough(new DecompressionStream("gzip"))
    .getReader();
  const chunks = [];
  let length = 0;
  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      length += value.byteLength;
      if (length > 17 * 1024 * 1024) throw new Error("Oversized report");
      chunks.push(value);
    }
  } finally {
    await reader.cancel().catch(() => {});
  }
  const payload = JSON.parse(await new Blob(chunks).text());
  if (
    !["next-set-direct-delivery", "reptrack-direct-delivery"].includes(
      payload.format,
    ) ||
    payload.version !== 1 ||
    typeof payload.id !== "string" ||
    !uuid.test(payload.id) ||
    typeof payload.routeId !== "string" ||
    !token.test(payload.routeId)
  )
    throw new Error("Unknown delivery format");
  const pdf = decodeFile(payload.pdf, pdfLimit);
  const archive = decodeFile(payload.archive, archiveLimit);
  const card =
    payload.card == null ? null : decodeFile(payload.card, cardLimit);
  if (card && (card[0] !== 255 || card[1] !== 216 || card[2] !== 255))
    throw new Error("Invalid workout card");
  const decoder = new TextDecoder("utf-8", { fatal: true });
  if (decoder.decode(pdf.slice(0, 5)) !== "%PDF-")
    throw new Error("Invalid PDF");
  const report = JSON.parse(decoder.decode(archive));
  const session = report.sessions?.[0];
  if (
    !session ||
    !["next-set-results", "reptrack-results"].includes(report.format) ||
    report.version !== 1 ||
    report.sessions?.length !== 1 ||
    session.id !== payload.id ||
    session.status !== "COMPLETED" ||
    !Number.isSafeInteger(session.endedAt) ||
    session.endedAt < 0 ||
    session.endedAt > 8.64e15
  )
    throw new Error("Invalid workout archive");
  return {
    id: payload.id,
    routeId: payload.routeId,
    endedAt: session.endedAt,
    title: session.planName,
    utcOffsetMinutes: payload.utcOffsetMinutes,
    pdf,
    archive,
    card,
  };
}

export async function forwardDirectDelivery(
  env,
  chatId,
  report,
  sendDocument,
  sendMessage,
  sendAlbum,
) {
  const db = env.DB;
  const route = await db
    .prepare("SELECT * FROM app_coach_routes WHERE athlete_chat=?")
    .bind(chatId)
    .first();
  if (!route) {
    await sendMessage(env, chatId, "Сначала подключи тренера из Next Set.");
    return { status: "not_connected" };
  }
  if (route.route_id !== report.routeId) {
    await sendMessage(
      env,
      chatId,
      "Связь изменилась. Обнови статус и подготовь отчёт заново.",
    );
    return { status: "route_changed" };
  }
  const now = Date.now();
  await db
    .prepare(
      "INSERT OR IGNORE INTO app_report_deliveries(athlete_chat,session_id,trainer_chat) VALUES(?,?,?)",
    )
    .bind(chatId, report.id, route.trainer_chat)
    .run();
  const delivery = await db
    .prepare(
      "UPDATE app_report_deliveries SET lease_until=? WHERE athlete_chat=? AND session_id=? AND trainer_chat=? AND stage<2 AND lease_until<=? RETURNING stage",
    )
    .bind(now + 120_000, chatId, report.id, route.trainer_chat, now)
    .first();
  if (!delivery) {
    const saved = await db
      .prepare(
        "SELECT stage,trainer_chat FROM app_report_deliveries WHERE athlete_chat=? AND session_id=?",
      )
      .bind(chatId, report.id)
      .first();
    await sendMessage(
      env,
      chatId,
      saved?.trainer_chat !== route.trainer_chat
        ? "По этой тренировке уже была начата доставка другому тренеру."
        : saved.stage === 2
          ? "Тренировка уже отправлена."
          : "Тренировка уже отправляется.",
    );
    if (saved?.trainer_chat !== route.trainer_chat)
      return { status: "route_changed" };
    return {
      status: saved?.stage === 2 ? "already_delivered" : "in_progress",
    };
  }
  const saveStage = (stage) =>
    db
      .prepare(
        "UPDATE app_report_deliveries SET stage=? WHERE athlete_chat=? AND session_id=? AND lease_until=?",
      )
      .bind(stage, chatId, report.id, now + 120_000)
      .run();
  const ensureRoute = async () => {
    const live = await db
      .prepare("SELECT route_id FROM app_coach_routes WHERE athlete_chat=?")
      .bind(chatId)
      .first();
    if (live?.route_id !== report.routeId)
      throw new Error("Coach disconnected");
  };
  const cleanFilenamePart = (value, limit, fallback) =>
    Array.from(
      (typeof value === "string" ? value : "")
        .replace(/[<>:"/\\|?*\p{Cc}\p{Cf}]/gu, " ")
        .replace(/\s+/gu, " ")
        .trim(),
    )
      .slice(0, limit)
      .join("")
      .trim() || fallback;
  const title = cleanFilenamePart(report.title, 34, "Тренировка");
  const athlete = cleanFilenamePart(route.athlete_name, 20, "Спортсмен");
  const offset =
    Number.isInteger(report.utcOffsetMinutes) &&
    Math.abs(report.utcOffsetMinutes) <= 840
      ? report.utcOffsetMinutes
      : 0;
  const localDate = new Date(report.endedAt + offset * 60_000);
  const date = (
    Number.isNaN(localDate.getTime()) ? new Date(report.endedAt) : localDate
  )
    .toISOString()
    .split("T")[0];
  const label = [title, athlete, date].join(" — ");
  const filename = [title, athlete]
    .map(
      (part, index) =>
        part
          .replace(/[^\p{L}\p{M}\p{N} -]/gu, " ")
          .replace(/\s+/gu, " ")
          .trim() || (index === 0 ? "Тренировка" : "Спортсмен"),
    )
    .concat(date)
    .filter(Boolean)
    .join(" - ");
  const archiveName =
    [title, athlete]
      .map(
        (part, index) =>
          Array.from(part.normalize("NFC"), (character) => {
            const position = cyrillic.indexOf(character.toLowerCase());
            if (position === -1) return character;
            const value = latin[position];
            return character === character.toLowerCase()
              ? value
              : value.charAt(0).toUpperCase() + value.slice(1);
          })
            .join("")
            .normalize("NFKD")
            .replace(/\p{M}/gu, "")
            .replace(/[^a-zA-Z0-9]+/g, "-")
            .replace(/^-|-$/g, "")
            .slice(0, 68) || (index === 0 ? "Workout" : "Athlete"),
      )
      .concat(date)
      .join("-") + ".rptworkouts";
  try {
    if (delivery.stage < 1) {
      await ensureRoute();
      if (report.card && sendAlbum) {
        await sendAlbum(env, route.trainer_chat, [
          {
            bytes: report.card,
            name: filename + ".jpg",
            mime: "image/jpeg",
            caption: label,
          },
          {
            bytes: report.pdf,
            name: filename + ".pdf",
            mime: "application/pdf",
          },
        ]);
      } else {
        await sendDocument(
          env,
          route.trainer_chat,
          report.pdf,
          filename + ".pdf",
          "application/pdf",
          label,
        );
      }
      await saveStage(1);
    }
    // Telegram can rewrite unknown extensions on documents sent in a media group.
    await ensureRoute();
    await sendDocument(
      env,
      route.trainer_chat,
      report.archive,
      archiveName,
      "application/octet-stream",
      "Файл тренировки для загрузки в Next Set.",
    );
    await saveStage(2);
  } finally {
    await db
      .prepare(
        "UPDATE app_report_deliveries SET lease_until=0 WHERE athlete_chat=? AND session_id=? AND lease_until=?",
      )
      .bind(chatId, report.id, now + 120_000)
      .run();
  }
  await sendMessage(env, chatId, "Отчёт тренировки отправлен тренеру.");
  return { status: "sent" };
}
