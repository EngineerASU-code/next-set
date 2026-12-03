# Next Set — рабочие инструкции

## Проект

- `android/` — основное Android-приложение на Kotlin, Jetpack Compose и Material 3. Stage 1 — офлайн-дневник тренировок, Stage 2 — локальный тренерский журнал и ручной защищённый обмен. Сверяй устройство приложения и команды с `android/README.md`, требования к сборке — с `docs/project/BUILD_RESOURCES.md`.
- `telegram-bot/` — необязательный Telegram relay Stage 3 на Cloudflare Worker + D1. Настройка описана в `telegram-bot/README.md` и `telegram-bot/NEXT_SET_SETUP.md`. Развёртывание и внешние интеграции запускай только по отдельному запросу.
- Для изменений Android UI учитывай существующие темы и состояния экранов. Визуальные требования и критерии приёмки описаны в `design/VISUAL_SPEC.md`, варианты и требования к иконке — в `design/LAUNCHER_ICON.md`.
- Для поиска связей используй `docs/project/ARCHITECTURE_INDEX.md` и Graphify, если граф доступен. Сверяй `commitSha` с `HEAD`; выводы из устаревшего или неполного графа подтверждай исходниками.
- ТЗ задач сохраняй в `docs/tasks/` по `docs/tasks/TEMPLATE.md`. Используй фактические требования задачи.

## Проверки

- Для Android нужны JDK 17 или 21, Android SDK API 36 и Build Tools 36.0.0. Из `android/` запускай `.\gradlew.bat :app:lintDebug :app:testDebugUnitTest :app:assembleDebug`. Инструментальные тесты запускай с подключённым эмулятором или устройством через `.\gradlew.bat :app:connectedDebugAndroidTest`.
- Для Telegram нужен Node.js 24+. Из корня проверь синтаксис Worker командой `node --check telegram-bot/src/index.mjs`, затем запусти оба текущих набора тестов командой `node --test telegram-bot/test/index.test.mjs telegram-bot/test/app-coach.test.mjs`. Форматирование Telegram JavaScript проверяй через `npm run format:check`.
- `.github/workflows/ci.yml` запускает эти проверки на push и pull request в `main`, включая KtLint для затронутых Kotlin-файлов. Перед сдачей проверь diff командой `git diff --check`.
- Не запускай служебные скрипты из `tools/` или `tasks/` как тесты: они могут менять настройки, запускать процессы или обращаться к внешним API.

## Данные и рабочее дерево

- Не добавляй в Git личные отчёты тренировок, их транскрипции или скриншоты. Debug-fixture `android/app/src/debug/assets/workout-reports.json` содержит только синтетические записи; используй её и отдельные тестовые профили для проверки импорта.
- Не читай резервные копии БД, хранилища провайдеров или профили с ключами. Не показывай секреты и не добавляй их в Git.
- Перед изменениями проверь `git status`; в рабочем дереве могут быть пользовательские локальные материалы. Добавляй в Git только явно относящиеся к задаче файлы.
