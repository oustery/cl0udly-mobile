# Память и навигация по `cl0udly-mobile` (документация для агента)

> Репозиторий: `oustery/cl0udly-mobile` (форк/зеркало `mistqkw/cl0udly-mobile`).
> Ветка сессии: `arena/8384bf22-cl0udly-mobile` от `296e460` (`Sponsor button`).
> Документ создан для быстрой навигации, контекста и памяти между сессиями. Обновлять при существенных изменениях.

---

## 0. КРИТИЧЕСКИЕ ПРАВИЛА (запомнить раз и навсегда)

1. **НЕ КОМПИЛИРОВАТЬ ЗДЕСЬ.** В этой среде запрещено запускать `./gradlew`, `gradle`, `assemble*`, `test*`, `lint`, `kapt` и любые другие команды сборки/компиляции приложения — даже «просто проверить». Анализ только чтением файлов, `git`, `gh`, проверок YAML/Python без сборки.
2. **Основная компиляция — только на GitHub Actions.** Сборка APK, R8/minify и тесты выполняются workflow-ами в `.github/workflows/`.
3. **Сборка и выпуск нового тега релиза автоматизированы.** `auto-release.yml` сам вычисляет следующий тег, увеличивает `versionCode`/`versionName`, коммитит bump в `main`, ставит тег и вызывает `release.yml` (через `workflow_call`), который собирает APK и публикует GitHub Release. Ручной push тега `v*` и `workflow_dispatch` тоже работают.
4. **Компиляция под ДВЕ архитектуры:**
   - `arm64-v8a` (по умолчанию) — полное приложение: proot + Ubuntu 24.04 + `opencode serve` на телефоне;
   - `armeabi-v7a` (`-Pabi=armeabi-v7a`) — для 32-битных телефонов: **без proot и без локального сервера**, только подключение к OpenCode на компьютере.
5. **Не ломать контракт релиза для `Updater`:** имя основного APK `cl0udly-mobile-<tag>.apk` (без `-armv7`), дополнительный файл `cl0udly-mobile-<tag>-armv7.apk.zip` (zipped намеренно: старые беты берут первый `*.apk` релиза как обновление). Формат `versionName`: `0.0.5 beta-3` (пробел перед `beta`), тег: `v0.0.5-beta-3`.
6. **Не трогать `targetSdk = 28` без веской причины:** с 29 Android запрещает `exec` из `app_data_file`, а proot запускает бинарники из каталога приложения (как Termux). Поэтому APK распространяется файлом, не через Play.
7. Подпись release-сборки использует `signingConfigs.getByName("debug")`. Секрет `SIGNING_KEYSTORE_B64` (если задан) подкладывается в `~/.android/debug.keystore`, чтобы обновления ставились поверх старой версии тем же ключом; без секрета Gradle сгенерирует debug-ключ сам.

---

## 1. Что за приложение

`cl0udly` — Android-клиент для [OpenCode](https://opencode.ai): распаковывает Ubuntu 24.04 в proot (без root), запускает `opencode serve` на телефоне и даёт интерфейс на Compose под сенсорный экран. Можно также подключиться к OpenCode на компьютере по QR-коду (`cl0udly://connect?...`). Агент пишет/запускает код, строит сайты с live preview, рисует графики и картинки, работает с памятью, навыками, GitHub, инструментами телефона (MCP через Shizuku/ADB), виджетами и мини-играми.

- `applicationId` / namespace: `app.ocmobile`; `rootProject.name = "opencode-mobile"`.
- Язык: Kotlin + Jetpack Compose, coroutines, kotlinx.serialization, OkHttp, Coil3, GMS code-scanner, Shizuku API.
- Интерфейс: English, Russian, Brazilian Portuguese, Indonesian, Simplified Chinese (+ генерация нового языка агентом через `LangMaker`).
- Лицензия: GPL-3.0-or-later (`LICENSE`, `NOTICE.md`); названия `cl0udly`/`almost`, логотип и маскот исключены из лицензии. До `v0.0.4 beta-3` код был MIT.

---

## 2. Корневая структура и точки входа

| Путь | Роль |
|---|---|
| `app/build.gradle.kts` | Единственный модуль `:app`, версии, `abiFilters`, buildTypes (`debug`, `release`, `demo`), packaging/proguard |
| `gradle/libs.versions.toml` | Каталог версий (AGP, Kotlin, Compose BOM, OkHttp, Coil, JUnit, Shizuku, GMS) |
| `gradle.properties` | JVM-память (2 ГБ daemon), `org.gradle.caching`, configuration cache, `--no-daemon` в CI |
| `app/src/main/AndroidManifest.xml` | Разрешения, `<queries>` для Autostart вендоров, `MainActivity`, `PhotoActivity`, Shizuku provider, алиасы старых иконок |
| `app/src/main/java/app/ocmobile/MainActivity.kt` | Точка входа UI: `OcTheme { OcRoot() }`, `ScreenGuard`, обработка `cl0udly://connect`, `ACTION_SEND`, `ask`/`session` от виджетов, dev-флаги |
| `app/src/main/java/app/ocmobile/OcApp.kt` | `OcApp` (Application) и **`object Graph`** — единый DI-граф без фреймворка (prefs, paths, runtime, devices, api, events, chats, usage, catalog, ocUpdater) |
| `app/src/main/java/app/ocmobile/api/` | ~933 строк: REST + SSE клиент OpenCode 1.x, модели, `EventHub`, `SlimJson` |
| `app/src/main/java/app/ocmobile/runtime/` | ~2230 строк: proot, rootfs, `ServerService`, `RuntimeController`, `Downloader`, `Medic`, `Storage`, `Toolbox`, `Vendor`, `TarExtractor` |
| `app/src/main/java/app/ocmobile/data/` | ~10 366 строк: состояние чатов, настроек, памяти, скиллов, виджетов, MCP-моста, обновлений, i18n и т.д. (~85 файлов) |
| `app/src/main/java/app/ocmobile/ui/` | ~32 159 строк: Compose-экран, навигация, темы/виды, компоненты, мега-поиск (~120 файлов) |
| `app/src/main/assets/` | `brain/cl0udly-brain.js` (плагин правил агента), `cacert.pem`, `chess/*.png`, `i18n/*.tsv`, `kits/*.sh`, `skills/*/SKILL.md` |
| `app/src/main/jniLibs/arm64-v8a/` | `libproot.so`, `libproot-loader.so`, `libandroid-shmem.so`, `libtalloc.so` (только arm64! отсюда и ограничение 32-битной сборки) |
| `app/src/main/res/` | `drawable*`, `font/` (typ0, Source Serif 4, JetBrains Mono), `layout/widget_*.xml`, `xml/widget_*.xml`, `values*/strings.xml`, `anim/`, `mipmap-anydpi/` |
| `app/src/test/` | 40 тестов (JUnit4 + Robolectric, скриншоты экранов в `app/build/shots`) |
| `tools/` | `i18n_check.py`, `regex_check.py`, `badges.py`, `connect-qr.sh`, `phone_check.sh`, `lite-build.sh` (только для локальной машины автора), `promo/`, `ink-cover/` |
| `docs/` | `releases/*.md` (тексты релизов), `readme/`, `screenshots/`, `shots-2026-12-09/`, дизайн-решения (`nastroyki-reshenia-2026-12-09.md`, `release-chto-ubrali.md`, `redesign/README.md`) |

Самые большие файлы (осторожно, правки требуют чтения контекста): `ui/components/CloudUi.kt` (1235), `ui/components/Composer.kt` (1172), `ui/screens/Messages.kt` (1130), `data/ChatHub.kt` (1110), `ui/screens/ChatScreen.kt` (1102), `ui/screens/ChessScreen.kt` (890), `ui/Root.kt` (820), `ui/components/Components.kt` (810), `ui/components/KimiUi.kt` (733), `ui/screens/SettingsScreen.kt` (658), `runtime/RuntimeController.kt` (645).

---

## 3. Архитектура и поток данных

**Старт:** `OcApp.onCreate` → `Graph.init(this)` → `BugReport.recordCrashes`, `Prefs`, `LangMaker.load`, `I18n.lang`, `RuntimePaths`, `Devices`, `OpenCodeApi`, `RuntimeController`, проверка онбординга, `EventHub`, `ChatHub`, `Catalog`, `UsageTracker`, `events.start` / `chats.start` / `catalog.start` / `usage.start`, `OcUpdater`, `Sync`, `Scheduler`, `PhoneBridge`, `PhoneControl`, `Widgets`, `LiveNotify`, `Brain.install`, `Vault.restore`, фоновые циклы (`Vault.save` каждые 30 с, `LangMaker.pull` каждые 4 с, `Integrations.watch`). `MainActivity` вызывает `NavMemory.startFresh()` при `savedInstanceState == null`.

**Сервер:** `RuntimeController` качает Ubuntu Base 24.04 arm64 (`ROOTFS_URL`, SHA зафиксирован, есть зеркала) и `opencode-linux-arm64` версии `OC_VERSION = "1.19.6"` (SHA и npm-зеркало тоже зафиксированы), распаковывает rootfs в `filesDir/rootfs`, запускает `opencode serve` через `ProotCommand`, держит процесс через `ServerService` (foreground service). `Medic` чинит битые настройки/helper'ы/БД/нехватку места. `RuntimePaths.localSupported` = наличие `libproot.so` + 64-битные ABI → **на armv7 локального сервера нет**.

**API и события:** `OpenCodeApi` — OkHttp REST + SSE; `baseUrl` = URL активного удалённого устройства (`Devices`) либо `http://127.0.0.1:${prefs.serverPort}`. `EventHub` держит **одно глобальное SSE-соединение** `/global/event` (с `generation` для перезагрузки состояния после реконнекта). `ChatHub` превращает события в `StateFlow` сессий, статусов, разрешений, вопросов, ретраев.

**Навигация (без Navigation Compose):** `ui/Nav.kt` — `sealed interface Route` + стек `Nav` + `NavMemory` (сохраняет стек в `Prefs.navStack`, TTL 1 час; инкогнито-чаты не запоминаются). `ui/Root.kt` рисует `ModalNavigationDrawer` / постоянный сайдбар на планшете, `AnimatedContent` экранов, верхнюю панель, таббар.

**Важные подсистемы `data/`:** `Prefs` (SharedPreferences `"oc"`, поля = Compose state), `Brain` (`assets/brain/cl0udly-brain.js` в `/root/.config/opencode/plugin`), `Memory` (`/root/memory`, `MEMORY.md` + полки, инлайнится в AGENTS.md), `Skills` (`/root/.config/opencode/skills`, формат `SKILL.md`), `Kits` (`/root/.cl0udly/kits`, скрипты `assets/kits`), `Instructions` (глобальный `AGENTS.md`), `PhoneBridge` (MCP-сервер инструментов телефона), `PhoneControl` (Shizuku/ADB), `Widgets` (виджеты как HTML-страницы), `Updater` (обновления из GitHub Releases), `Vault` (ключи), `Sync`, `Backup`, `I18n`/`LangMaker`, `ChatExport`, `Chess`/`ChessGame`, `MegaSearch`, `Scheduler`, `LiveNotify`.

---

## 4. CI/CD: сборка и релиз (ГЛАВНОЕ)

### Factual конфигурация на текущей ветке

| Файл | Триггеры | Что делает |
|---|---|---|
| `.github/workflows/auto-release.yml` | `push` в `main`, `workflow_dispatch` (необязательный `tag`) | Считает следующий тег из тегов Git, инкрементирует `versionCode` и `versionName` в `app/build.gradle.kts`, коммитит bump в `main`, создаёт и пушит аннотированный тег `v...`, вызываёт `release.yml` через `workflow_call` |
| `.github/workflows/release.yml` | `push` тегов `v*`, `workflow_dispatch` (`tag`), `workflow_call` (`tag`) | JDK 21 + `gradle/actions/setup-gradle@v4`, опциональный ключ подписи, **две сборки `assembleRelease`**, переименование артефактов, `gh release create/upload` |
| `.github/workflows/test.yml` | `push` в `test/**`, `workflow_dispatch` | `python3 tools/i18n_check.py`, `:app:testDebugUnitTest` (с повтором при 429 от Maven), upload артефактов `app/build/shots`, `reports`, `test-results`; отдельно `:app:minifyReleaseWithR8` |
| `.github/workflows/badges.yml` | cron `17 */3 * * *`, `workflow_dispatch`, `push` в `main` по путям бейджей | `tools/badges.py` → ветка `badges` (force push) |

### Как выходит релиз

- **Автоматически:** пуш в `main` → `Auto release` → тег `v0.0.5-beta-<N+1>` (или `v0.0.5-beta-<N>.<fix+1>` для fix-тегов; если тегов ещё нет — тег из текущего `versionName`) → bump `versionCode` на +1 → коммит `[skip ci]` в `main` → тег → `Release` (callable) → обе архитектуры → GitHub Release.
- **Вручную:** `workflow_dispatch` на `Auto release` с полем `tag` (точный тег) или `workflow_dispatch` на `Release`, или `git push origin v0.0.5-beta-X` (существующий механизм).
- **Почему `workflow_call`:** коммит и тег, запушенные с `GITHUB_TOKEN`, **не запускают** новые workflow-ы в GitHub Actions; поэтому `Auto release` не «нажимает» на `release.yml` пушем тега, а вызывает его напрямую.
- Запуск `Release` для уже существующего тега делает `gh release upload --clobber` (без ошибки).
- Заметки к релизу берутся из `docs/releases/<tag>.md`; если файла нет, подставляется `cl0udly <tag>`. Название release: `v0.0.5-beta-3` → `0.0.5 beta-3`, `v0.0.5-beta-3.1` → `0.0.5 beta-3 fix-1`. Беты публикуются как **полные** релизы (не pre-release), чтобы были `latest`.

### Две архитектуры в `release.yml`

```bash
./gradlew --no-daemon :app:assembleRelease          # -Pabi по умолчанию = arm64-v8a
cp app/build/outputs/apk/release/app-release.apk main.apk
./gradlew --no-daemon :app:assembleRelease -Pabi=armeabi-v7a
cp app/build/outputs/apk/release/app-release.apk armv7.apk
```
`app/build.gradle.kts`: `ndk { abiFilters += (findProperty("abi") as String? ?: "arm64-v8a") }`.
Публикуемые файлы: `cl0udly-mobile-$TAG.apk` и `cl0udly-mobile-$TAG-armv7.apk.zip` (внутри `cl0udly-mobile-$TAG-armv7.apk`).

`Updater.REPO = "mistqkw/cl0udly-mobile"` — встроенное обновление в приложении проверяет **апстрим**, а не этот форк; при тестировании форка это надо помнить.

### Константы сборки

`compileSdk = 37`, `minSdk = 26`, `targetSdk = 28`, `Java 21`, Gradle `9.8.0`, AGP `9.4.1`, Kotlin `2.4.20`, Compose BOM `2026.09.00`. На старте ветки: `versionCode = 31`, `versionName = "0.0.5 beta-3"`. Build types: `debug` (suffix `.debug`), `release` (minify + shrinkResources + R8, debug signing), `demo` (наследует release, suffix `.demo`, `isDebuggable = true`, `BuildConfig.DEMO = true`, сидится из внешнего `DemoSeed`, которого нет в git). `jniLibs.useLegacyPackaging = true` — `libproot.so` должен распаковываться на диск для `exec`.

---

## 5. Проверки и инструменты (не запускать сборку в этой среде!)

- `tools/i18n_check.py` — проверяет непереведённые строки и «сырой» текст в UI по `assets/i18n/<lang>.tsv` и `*.patterns.tsv`; исключения в `tools/i18n_ignore.txt` и `// i18n-ignore`. Выполняется в `test.yml`.
- `tools/regex_check.py` — компилирует все regex под ICU (движок Android).
- `tools/phone_check.sh [apk]` — предрелизная проверка на реальном телефоне через USB (авторская).
- `tools/connect-qr.sh` — поднимает `opencode serve` на ПК и печатает QR для подключения.
- `tools/lite-build.sh` — локальная сборка автора с ограничением памяти/CPU (`systemd-run`, `JAVA_HOME=/home/mista/toolchain/jdk`); **в агентской среде не использовать**.
- Тесты: `app/src/test/java/app/ocmobile/*Test.kt` (логика, API, downloader, medic, telephone control, queue, storage, i18n) и `app/src/test/java/app/ocmobile/ui/*ShotsTest.kt` / `*Test.kt` (Robolectric, скриншоты в `app/build/shots`). Fixtures в `app/src/test/resources/fx/`.

---

## 6. Быстрая навигация «признак → файлы»

| Что искать | Где |
|---|---|
| Экран чата, сообщения, инструменты сообщения | `ui/screens/ChatScreen.kt`, `Messages.kt`, `MessageActions.kt`, `ui/components/Composer.kt`, `RichBlocks.kt`, `Markdown.kt`, `Code.kt`, `Thinking.kt` |
| Состояние сессий, SSE, отправка, очереди | `data/ChatHub.kt`, `api/EventHub.kt`, `api/OpenCodeApi.kt`, `api/Models.kt`, `data/QueueBar.kt`/`BusySend.kt`, `data/Rewind.kt` |
| Настройки, поиск по настройкам, виды | `ui/screens/SettingsScreen.kt`, `SettingsSearch.kt`, `AppearanceScreen.kt`, `EditionScreen.kt`, `ui/theme/Looks.kt`, `Theme.kt`, `Motion.kt`, `AppIcons.kt`, `data/Prefs.kt` |
| Меню, роутинг, главная | `ui/Root.kt`, `ui/Nav.kt`, `ui/screens/DrawerContent.kt`, `AlmostDrawer.kt`, `SideMenu.kt`, `HomeScreen.kt`, `LookHome.kt` |
| Установка/запуск сервера, починка, обновление OpenCode | `runtime/RuntimeController.kt`, `RuntimePaths.kt`, `ProotCommand.kt`, `ServerService.kt`, `Downloader.kt`, `Medic.kt`, `OcUpdater.kt`, `Storage.kt`, `RuntimeState.kt`, `data/Updater.kt` |
| Подключение к ПК, устройства, QR | `data/Devices.kt`, `ConnectLink.kt`, `ui/screens/ConnectScreen.kt`, `tools/connect-qr.sh` |
| Память, инструкции, плагин агента, навыки, kits | `data/Memory.kt`, `MemoryIO.kt`, `Instructions.kt`, `Brain.kt`, `Skills.kt`, `Kits.kt`, `ui/screens/MemoryScreen.kt`, `SkillsScreen.kt`, `assets/brain/`, `assets/skills/`, `assets/kits/` |
| Инструменты телефона, Shizuku, MCP | `data/PhoneBridge.kt`, `PhoneControl.kt`, `PhoneFiles.kt`(runtime), `ui/screens/PhoneToolsScreen.kt`, `ui/screens/PermissionsScreen.kt` |
| Провайдеры, модели, каталог, лимиты, usage | `data/Catalog.kt`, `FreeModels.kt`, `CustomProviders.kt`, `UsageTracker.kt`, `ContextUsage.kt`, `Limits.kt`, `ui/screens/ProvidersScreen.kt`, `ModelsAndAgents.kt`, `UsageScreen.kt` |
| Оркестр агентов, команды, GitHub, планировщик | `data/Team.kt`, `AgentSettings.kt`, `GitHub.kt`, `Git.kt`, `Scheduler.kt`, `Integrations.kt`, `ui/screens/TeamScreen.kt`, `GitHubScreen.kt`, `ScheduledScreen.kt` |
| Облачко/маскот, зима, мини-игры, шахматы | `ui/components/CloudUi.kt`, `HelperClouds.kt`, `MascotLife.kt`, `Intro.kt`, `Winter.kt`, `ui/screens/MascotRoom.kt`, `MiniGames.kt`, `ChessScreen.kt`, `data/Chess.kt`, `ChessGame.kt` |
| Виджеты, уведомления, экран блокировки | `data/Widgets.kt`, `WidgetPage.kt`, `LiveNotify.kt`, `ui/WidgetSetup.kt`, `ui/components/WidgetCard.kt`, `res/layout/widget_*.xml`, `res/xml/widget_*.xml` |
| Локализация | `data/I18n.kt`, `LangMaker.kt`, `assets/i18n/*.tsv`, `res/values-*/strings.xml`, `tools/i18n_check.py`, `tools/i18n_ignore.txt` |
| Бэкап, ключи, шифрование, экспорт | `data/Backup.kt`, `Vault.kt`, `Sync.kt`, `ChatExport.kt`, `res/xml/backup_rules.xml`, `data_extraction_rules.xml` |
| Мега-поиск, рефлект, граф памяти | `data/MegaSearch.kt`, `MegaGeo.kt`, `Reflect.kt`, `ui/mega/MegaUi.kt`, `Planet.kt`, `ui/components/MemoryGraph.kt`, `ui/screens/ReflectScreen.kt` |

---

## 7. Контекст предыдущих решений (не переоткрывать заново)

- `docs/nastroyki-reshenia-2026-12-09.md` и `docs/release-chto-ubrali.md`: главный экран настроек укорочен до трёх групп (Аккаунт / Приложение / Вид), глубокие настройки вынесены на подстраницу «Вид»; удалены чужие виды и иконки, фон чата, обмен темой, быстрые ответы, часть инструментов телефона, мини-игры кроме шахмат и пинг-понга; чаты/память/ключи не трогаются. Алиасы старых иконок оставлены в Manifest с иконкой cl0udly, чтобы у обновившихся пользователей не сломался лаунчер.
- `docs/redesign/README.md`: дизайн-ориентиры Claude/ChatGPT; правки ChatGPT удалены 2026-12-16 по решению владельца — не возвращать.
- `docs/releases/*.md`: тексты релизов и календарь версий (последний `v0.0.5-beta-3.md`).
- `README.md`: публичное описание, таблица загрузок по ABI, инструкция сборки (там указан `./gradlew :app:assembleDebug` для машины автора — **не для этой среды**).
- `tools/promo/`, `tools/ink-cover/`: генерация баннеров, обложек и промо-видео для релизов; `docs/readme/buttons/*.svg` и `docs/readme/*.webp` — артефакты README.

### Аудит безопасности (ветка arena/8384bf22-cl0udly-mobile)
- **Исправлено:** обновление APK (`Updater`) теперь проверяет sha256 из поля `digest` ассета GitHub REST API (`Release.sha256`); раньше установщик получал APK без проверки суммы (только размер). Лента `releases.atom` суммы не содержит — тогда проверка отсутствует (задокументировано в коде). Разбор ответов вынесен в `parseReleases` / `parseFeed` (тесты: `SecurityFixesTest`).
- **Исправлено:** `Devices.normalize` не добавлял порт 4096 для IPv6 (`[::1]`, `::1`) и `Devices.host` неверно разбирал IPv6 — теперь корректно.
- **Осознанно не менялось (проверить при следующем аудите):** `usesCleartextTraffic=true` нужен для LAN-устройств по http; пароль сервера уходит по http на удалённое устройство (Basic auth) — это дизайн, не баг; `auth.json` входит в Auto Backup (`Vault`); `file_paths.xml` отдаёт весь rootfs через FileProvider (доступ только по грантам, выдаваемым нами); `REPO` обновлений = `mistqkw/cl0udly-mobile` — намеренно (основной репозиторий проекта, не `oustery`).

### Сетевой аудит: исправления (второй проход)
- **Распаковка памяти** (`MemoryIO.unzip`): проверка пути с разделителем; записи вне каталога пропускаются (`NetworkFixesTest`).
- **Синхронизация с компьютером** (`computerUrl` в `Sync.kt`): схема берётся из адреса устройства, https не понижается до http. Порт по-прежнему `порт+1`.
- **Очистка логов отчёта об ошибке** (`BugReport.scrub`): маскируются `phone_token` и ключ предпросмотра в путях `/llm/` и `/preview/`.
- **Пути REST** (`seg` в `OpenCodeApi.kt`): идентификаторы и имена кодируются, `/`, `?`, `#` не меняют маршрут.
- **Ответы прокси провайдеров** (`ToolCallFix.forward`): не-потоковые ответы копируются без буферизации целиком.
- **SSE** (`SseData` в `EventHub.kt`): строки `data:` одного события соединяются через `\n` по правилу SSE.
- **Не сделано, ждёт решения:** адрес провайдеров без схемы (`CustomProviders.normalize`) по умолчанию `http://`; публичный DNS-fallback; секреты в Auto Backup (`oc.xml`); доступ виджетов в сеть; лимиты размеров ответов.

### Сбой сборки релиза: что делать
- Сборка `release / apk` может упасть без внятной причины в `:app:packageRelease` (`IncrementalSplitterRunnable`). Так случилось с `v0.0.5-beta-5`; повтор той же сборки прошёл, код не менялся. Значит, сбой окружения, а не код.
- **Не перезапускать `Auto release`:** он снова вычислит следующий тег и сделает ещё один bump версии.
- Перезапускать только `release.yml` вручную с уже созданным тегом: `gh workflow run release.yml -f tag=v0.0.5-beta-5`.
- Логи джобов из песочницы недоступны (blob-хранилище заблокировано), смотреть их в веб-интерфейсе GitHub.
- Предупреждения компилятора исправлены точечно (лишние `!!`, `?.`, `Unit`, `Locale(String)` → `forLanguageTag`). Не тронуты: устаревший `LocalClipboardManager` и `rememberTransformableState` (нужна смена API), `extractNativeLibs` в манифесте (влияет на запуск proot), `SettingsScreen` `t?.stop()` (нельзя проверить без компилятора).
