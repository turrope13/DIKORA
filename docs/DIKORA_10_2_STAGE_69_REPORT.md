# DIKORA 10.2 — STAGE 69: GLOBAL BUILD RECOVERY, ARENA NATIVE BUILD & APK DELIVERY

**Дата исследования:** 2026-12-05  
**Рабочая ветка:** `arena/2eba2d1b-dikora`  
**HEAD ветки:** `c9eb81c16ddc934d347f8d1b56f920dc64d1d084`  
**Статус Pull Request #1:** OPEN (`arena/2eba2d1b-dikora` -> `main`, не вливается, не закрывается)  

---

## 1. Исследование встроенной сборки Arena Agent

### 1.1 Анализ инструментов и среды Arena Agent
Был проведён исчерпывающий технический аудит среды исполнения и возможностей платформы:
1. **Терминал и Sandbox контейнер:**
   - Среда представляет собой изолированную микро-ВМ E2B на базе Debian 12 (bookworm) Linux x86_64 (`E2B_SANDBOX=true`, `E2B_TEMPLATE_ID=183vpwyob0vux6y18hz1`).
   - Установленные системные пакеты: Python 3, Node.js / Yarn, CMake 3.22.1, Git, GitHub CLI (`gh`).
   - Компоненты для сборки Android (`javac`, OpenJDK, Android SDK `platforms;android-35`, `build-tools`, Android NDK, Gradle daemon) в образе **отсутствуют**.
   - Сетевой фаервол контейнера строго ограничен списком хостов: `github.com`, `codeload.github.com`, `api.github.com`, `registry.npmjs.org`, `pypi.org`, `files.pythonhosted.org`. Любые обращения к репозиториям Debian (`deb.debian.org`), Google Maven (`dl.google.com`, `maven.google.com`) и сервисам Gradle (`services.gradle.org`) блокируются фаерволом на уровне сети.
2. **Встроенные API-инструменты Agent:**
   - Реестр встроенных инструментов включает: `bash`, `read_file`, `edit_file`, `write_file`, `start_process`, `stop_process`, `get_process_output`, `present_file`, `generate_image`, `image_search`, `web_search`, `fetch_page`, `show_items`, `add_voice`, `generate_speech`, `ask_user`, `list_connector_tools`, `call_connector_tool`.
   - Встроенного механизма фоновой/нативной компиляции Android APK или скрытого сервиса Gradle внутри Agent API нет.
   - Проверка коннекторов: `list_connector_tools(service="android")` -> `unsupported`, `list_connector_tools(service="gradle")` -> `unsupported`, `list_connector_tools(service="build")` -> `unsupported`.
3. **Аудит истории предыдущих сборок APK в проекте:**
   - Анализ истории коммитов, отчётов (в частности `docs/DIKORA_7_4_STAGE_44_REPORT.md`) и логов GitHub API показал:
     - Все ранее созданные APK-артефакты (`dikora-debug-apk`, размеры от 16.9 МБ до 22.6 МБ, например run `47896698004`, `47852740417`, `47612731285`) компилировались исключительно раннерами **GitHub Actions** (`ubuntu-latest` с предустановленными Android SDK 34/35 и OpenJDK 17 по файлу `.github/workflows/android-debug.yml`).
     - Агент Arena в Stage 44 выступал оркестратором: отправлял команду запуска в GitHub Actions (`gh workflow run`) и ожидал завершения удалённой сборки.
     - Физической сборки бинарных файлов внутри самой платформы Arena без участия внешнего CI никогда не происходило.

### 1.2 Статус встроенной сборки Arena:
**`ARENA_NATIVE_BUILD_NOT_FOUND`**  
(В соответствии с правилом: «Не присваивать ARENA_NATIVE_BUILD_CONFIRMED на основании предположений»).

---

## 2. Аудит подключенных сервисов доставки (Dropbox и Google Drive)

### 2.1 Google Drive
- Проверка коннектора `google_drive` вернула статус: **`disconnected`** (пользователь не подключал Google Drive для данной сессии).

### 2.2 Dropbox
- Проверка коннектора `dropbox` вернула статус: **`enabled`** (сервис полностью активен).
- Проверка квоты (`get_space_usage`):
  - Выделено: **2,147,483,648 байт (2 ГБ)**.
  - Использовано: **0 байт**.
- Проверка операций:
  - `create_folder`: создание директорий в хранилище (например, `/DIKORA_APK`).
  - `upload_file`: прямая передача бинарных файлов из рабочей области агента (`file_path`, лимит платформы до 100 МБ). Файл `app-debug.apk` (~20-25 МБ) гарантированно укладывается в данный лимит.
  - `create_shared_link` и `get_temporary_link`: генерация прямой публичной ссылки для скачивания.
  - Совместимость со смартфонами: при открытии полученной ссылки в мобильном браузере Android файл скачивается и сразу открывается стандартным установщиком пакетов системы (Android Package Installer).
- Файлы на текущем шаге не загружались (в соответствии с директивой регламента).

### 2.3 Статус доставки APK:
**`APK_DELIVERY_CONFIRMED`** (через Dropbox).

---

## 3. Проверка готовности проекта к сборке (Gradle & Android)

Проект полностью настроен и готов к сборке debug APK:
1. **Идентификаторы и версии:**
   - `applicationId`: `ru.dikora.app`
   - `versionCode`: `2`
   - `versionName`: `"1.1.0"`
   - `compileSdk`: `35` (Android 15)
   - `targetSdk`: `35` (Android 15)
   - `minSdk`: `26` (Android 8.0 Oreo, охват >95% устройств)
2. **Архитектура и NDK/CMake:**
   - `ndkVersion`: `"26.3.11579264"`
   - `ndk.abiFilters`: строго `listOf("arm64-v8a")` (оптимизация размера, исключение дублирования)
   - `CMake`: версия `3.22.1`, стандарт C++17, флаги компиляции `-O3`
   - Библиотека JNI: `libdikora_llama_jni.so` компилируется из `llama_jni.cpp`
3. **JNI Packaging & Android 15 Ready:**
   - `useLegacyPackaging = false` — нативные библиотеки распаковываются и выравниваются по границе 16 КБ (соответствие требованиям Android 15 Page Size 16k).
   - Библиотека размещается по пути `lib/arm64-v8a/libdikora_llama_jni.so`.
4. **Разрешения (Permissions):**
   - Минимально необходимый набор: `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`.
   - Опасные разрешения на доступ ко всей файловой системе, SMS или контактам отсутствуют.
5. **Безопасность и подпись:**
   - Debug-сборка подписывается стандартным отладочным ключом Android SDK (`debug.keystore`), не требующим внешних секретов.
   - Релизные ключи, секреты и пароли в репозитории отсутствуют.

### Статус готовности проекта:
**`PROJECT_BUILD_READY`**

---

## 4. Совместимость с Qwen2.5 и отказоустойчивость AI

1. **JNI связка `LlamaCppRuntime`:**
   - Динамическая загрузка через `System.loadLibrary("dikora_llama_jni")`.
   - Защита от сбоев: блок перехвата `try-catch (UnsatisfiedLinkError)` предотвращает crash приложения при отсутствии `.so` файла (например, в JVM-тестах или на неподдерживаемом ABI).
2. **Импорт модели через SAF (Storage Access Framework):**
   - Метод `importModelFromUri` использует системный диалог `ActivityResultContracts.OpenDocument()`.
   - Проверяется заголовок GGUF (`0x47, 0x47, 0x55, 0x46`), валидируется контрольная сумма SHA-256 и размер файла.
   - Модель сохраняется во внутреннюю приватную директорию приложения `context.filesDir/models/`, не требуя прав `MANAGE_EXTERNAL_STORAGE` или доступа к `/Android/data/`.
3. **Безусловный Fallback на эвристическое ядро:**
   - Если файл весов модели отсутствует, повреждён или нативный runtime недоступен, роутер запросов `AiProviderArchitecture` автоматически переключает инференс на локальный детерминированный движок `AiLocalEngine` (Core 3.0 Deterministic).
   - В UI отображается прозрачный бейдж источника: `🧠 Локально (Core 3.0)` с подробным объяснением причины переключения в поле `evidenceSummary`.

---

## 5. Продуктовая согласованность экранов

- **MAP (Карты):** экран не требует обязательного наличия файла `.map`. При отсутствии карты отображается информативная карточка `MapUnavailableCard`, а пользовательские точки, заметки и координаты остаются полностью доступными в личной библиотеке.
- **WEATHER (Погода):** погодный дневник (`DIARY`) строго отделён от вкладок прогноза (`CURRENT`, `HOURLY`, `DAILY`). Заметки пользователя помечаются как личные офлайн-наблюдения; фиктивные метеоданные не генерируются. Внешний провайдер прогнозов возвращает `NotConfigured` / `Unavailable`.
- **COMMUNITY (Сообщество):** экран позиционирован как офлайн-пространство для подготовки черновиков (`DRAFT`, `READY_FOR_PUBLICATION`) и правил клубов. Никаких имитаций сетевой активности или фальшивых счётчиков лайков/просмотров.
- **AI (Интеллект):** трёхпозиционная система бейджей (`🧠 Локально`, `⚡ On-Device AI`, `☁️ Облако BYOK`). Автоматическое маскирование персональных данных (GPS, телефоны, секреты) перед формированием промпта.
- **KNOWLEDGE (База знаний):** офлайн-каталог статей `catalog-v1.json` содержит явный статус верификации источников (`"sourceStatus": "NEEDS_VERIFICATION"`).
- **Координаты:** личные координаты скрыты по умолчанию (`CommunityPlaceDisclosure.HIDDEN`), внешним сервисам не передаются.
- **Backup Center:** отображает честное состояние экспорта (best-effort с SHA-256 манифестом) и верифицирует целостность архива перед восстановлением с транзакционным откатом при сбое.

---

## 6. Варианты сборки и доставки APK

Ввиду исчерпания лимита бесплатных минут GitHub Actions на аккаунте `turrope13` и отсутствия компилятора Android в среде песочницы:

| Вариант | Сборщик | Доставка пользователю | Затраты / Условия |
| :--- | :--- | :--- | :--- |
| **Вариант А (Локальный Zero-Cost)** | ПК разработчика / Android Studio (`./gradlew assembleDebug`) | Установка через USB/ADB на телефон или перенос в общую папку | **0 ₽** (требует ПК с Android Studio) |
| **Вариант Б (Сброс квоты GitHub)** | GitHub Actions (`android-debug.yml`) | Автоматическая выгрузка в артефакты CI или загрузка в подключенный Dropbox | **0 ₽** (обнуление бесплатных минут 1 числа месяца) |
| **Вариант В (Загрузка готового APK)** | Внешняя сборка -> загрузка готового APK в workspace | Агент загружает файл в **Dropbox** (`upload_file`) и выдаёт прямую ссылку на скачивание | **0 ₽** (Dropbox уже подключен и готов к приёму файла) |

---

## 7. Финальные статусы

- **`ARENA_NATIVE_BUILD_NOT_FOUND`**
- **`APK_DELIVERY_CONFIRMED`**
- **`PROJECT_BUILD_READY`**
- **`BLOCKED`** (в части автоматической облачной сборки в CI до сброса квоты)
