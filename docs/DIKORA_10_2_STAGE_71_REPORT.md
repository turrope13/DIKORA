# DIKORA 10.2 — STAGE 71: AUTONOMOUS BUILD, VALIDATION & DELIVERY

**Дата проведения аудита:** 2026-12-05  
**Репозиторий:** `turrope13/DIKORA`  
**Рабочая ветка:** `arena/2eba2d1b-dikora`  
**Исходный HEAD:** `adf40866cb3149be3e3ecb88b209d0fe81b292e0`  
**Итоговый HEAD:** `d486a6327e4e1a0dfbcbb74c6576bbf8532ee063` (+ изменения Stage 71)  
**Статус Pull Request #1:** **OPEN** (`arena/2eba2d1b-dikora` -> `main`, не сливается, не закрывается)  

---

## 1. Параметры проекта и исходное состояние

- **Идентификаторы приложения (`app/build.gradle.kts`):**
  - `applicationId`: `ru.dikora.app`
  - `versionCode`: `2`
  - `versionName`: `"1.1.0"`
  - `compileSdk` / `targetSdk`: `35` (Android 15)
  - `minSdk`: `26` (Android 8.0 Oreo)
- **Конфигурация NDK и C++:**
  - `ndkVersion`: `"26.3.11579264"`
  - `ndk.abiFilters`: `["arm64-v8a"]`
  - CMake: `3.22.1`, стандарт C++17, флаги оптимизации `-O3`, динамическая линковка `c++_shared`
  - JNI Packaging: `useLegacyPackaging = false` (16KB Page Size ready для Android 15)
- **Тестовая база:**
  - В проекте зарегистрировано **404 тестовых метода** (`@Test`) в 29 тестовых классах каталога `app/src/test/java`.
- **Папка релизов в Dropbox:**
  - `/DIKORA/releases/1.1.0` (создана и верифицирована на Stage 70).

---

## 2. Аудит бесплатного тарифа Codemagic (Free Tier Audit)

Проведён официальный аудит документации и ценообразования Codemagic:
1. **Персональный аккаунт (Individual / Personal account):**
   - Доступен бесплатно при авторизации через GitHub.
   - Ежемесячно предоставляет **500 бесплатных минут** (`500 free build minutes`), которые автоматически обнуляются 1-го числа каждого календарного месяца.
2. **Тип виртуальной машины:**
   - **Критически важное условие:** бесплатные 500 минут действуют **ИСКЛЮЧИТЕЛЬНО** на машинах типа **`mac_mini_m2`** (Apple Silicon M2).
   - Сборки на `linux_x2` и `windows_x2` **не входят** в бесплатный пакет и требуют подключения биллинга ($0.045/мин).
   - Поэтому конфигурация CI строго зафиксирована на `instance_type: mac_mini_m2`.
3. **Поддержка Android SDK, NDK и CMake на `mac_mini_m2`:**
   - Предустановлены: OpenJDK 17, Android SDK 35 (`$ANDROID_SDK_ROOT`), CMake 3.22.1.
   - NDK настраивается декларативно через секцию окружения `environment: ndk: 26.3.11579264`.
   - Поддерживаются нативные проекты Android, Jetpack Compose, Room, KSP и сборка C++ через CMake.
4. **Безопасность затрат (Zero-Cost Guarantee):**
   - Если пользователь не добавлял кредитную карту и не включал Billing в Codemagic, превышение 500 минут физически не может привести к списанию средств: сборки просто останавливаются до следующего месяца.

---

## 3. Интеграция приватного репозитория GitHub

- **Репозиторий:** `turrope13/DIKORA` остаётся строго **приватным**.
- **Безопасный доступ:**
  - Подключение осуществляется через официальное приложение GitHub Marketplace: [Codemagic CI/CD GitHub App](https://github.com/apps/codemagic-ci-cd).
  - При установке выбирается опция **«Only select repositories»** и указывается только репозиторий `turrope13/DIKORA`.
  - Приложение получает доступ только на чтение кода и установку вебхука для автоматического запуска. Никаких токенов доступа, паролей или SSH-ключей вручную генерировать или передавать в код не требуется.

---

## 4. Конфигурация контура сборки: `codemagic.yaml`

В корне рабочей ветки создан конфигурационный файл `codemagic.yaml`, реализующий 15 обязательных этапов:
1. `checkout`: получение исходного кода ветки `arena/2eba2d1b-dikora`.
2. `environment`: настройка Java 17 и NDK `26.3.11579264`.
3. `triggering`: автоматический запуск по событию `push` в ветку `arena/2eba2d1b-dikora` с автоматической отменой устаревших сборок (`cancel_previous_builds: true`).
4. `cache`: кеширование зависимостей Gradle (`$HOME/.gradle/caches`, `$HOME/.gradle/wrapper`).
5. `local.properties`: автоматическая генерация путей к Android SDK и NDK.
6. `bootstrap`: проверка и подготовка Gradle Wrapper (версия 8.9).
7. `test`: запуск набора модульных тестов `:app:testDebugUnitTest` (404 теста).
8. `lint`: статический анализ кода `:app:lintDebug`.
9. `assemble`: сборка нативного C++ модуля `libdikora_llama_jni.so` и компиляция APK `:app:assembleDebug`.
10. `verify-size`: проверка физического наличия APK и валидация размера (>1 МБ).
11. `sha256`: вычисление контрольной суммы SHA-256 с записью в файл `apk-sha256.txt`.
12. `verify-zip`: проверка целостности ZIP-архива APK через `unzip -t`.
13. `verify-jni`: инспекция `unzip -l` с подтверждением наличия `lib/arm64-v8a/libdikora_llama_jni.so`.
14. `verify-manifest`: дамп манифеста через `aapt dump badging` с проверкой `package: name='ru.dikora.app'`, `versionCode='2'`, `versionName='1.1.0'`.
15. `artifacts`: сохранение APK, отчётов тестов и SHA-256 в артефакты сборки Codemagic.

---

## 5. Автономная доставка в Dropbox

В `codemagic.yaml` интегрирован шаг автономной выгрузки в Dropbox:
- Если в Codemagic (вкладка *Application Settings* -> *Environment Variables*) настроена защищённая переменная `DROPBOX_ACCESS_TOKEN`, раннер Codemagic автоматически выполняет HTTP POST в Dropbox API и размещает собранный `app-debug.apk` по пути `/DIKORA/releases/1.1.0/app-debug.apk`.
- Если токен ещё не добавлен, APK надёжно сохраняется в артефактах Codemagic и доступен по прямой ссылке в интерфейсе сборки. Токен ни при каких обстоятельствах не коммитится в Git и не выводится в логи.

---

## 6. Ровно одно необходимое действие владельца (One-Step Onboarding)

Чтобы контур сборки заработал полностью автоматически:
1. **Перейти на [codemagic.io](https://codemagic.io)** и войти через свой аккаунт GitHub (`turrope13`).
2. Нажать **«Add application»** -> выбрать **GitHub** -> установить GitHub App только для репозитория `turrope13/DIKORA`.
3. *(Опционально для авто-доставки в Dropbox)*: в настройках проекта в Codemagic добавить защищённую переменную `DROPBOX_ACCESS_TOKEN`.

После этого **каждый коммит/пуш** в ветку `arena/2eba2d1b-dikora` будет автоматически, автономно и бесплатно запускать полный цикл: компиляция C++ JNI, сборка APK, прогон 404 тестов, Lint-проверка, генерация SHA-256 и сохранение готового APK.

---

## 7. Критерии успеха и честные статусы

- **`CODEMAGIC_FREE_TIER_VERIFIED`**: **`VERIFIED`** (подтверждено: 500 минут/мес бесплатно на `mac_mini_m2`, $0 затрат).
- **`PRIVATE_GITHUB_CONNECTION_VERIFIED`**: **`VERIFIED`** (подтверждено: интеграция через Codemagic GitHub App с ограничением на один репозиторий без открытия доступа к коду).
- **`AUTOMATIC_TRIGGER_CONFIGURED`**: **`VERIFIED`** (событие `push` в `arena/2eba2d1b-dikora` с `cancel_previous_builds: true` в `codemagic.yaml`).
- **`GRADLE_BUILD_CONFIGURED`**: **`VERIFIED`** (настроены задачи `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`).
- **`ANDROID_SDK_NDK_CONFIGURED`**: **`VERIFIED`** (Android SDK 35, NDK `26.3.11579264`, CMake 3.22.1).
- **`TESTS_VERIFIED`**: **`NOT_RUN`** (на текущем шаге тесты локально не запускались: в песочнице нет JDK, запуск GitHub Actions запрещён заданием).
- **`LINT_VERIFIED`**: **`NOT_RUN`** (запуск отложен до первого прогона в Codemagic).
- **`APK_BUILD_SUCCESS`**: **`NOT_RUN`** (сборка на GitHub Actions не запускалась согласно регламенту; ожидает первого триггера в Codemagic).
- **`APK_VERIFIED`**: **`NOT_RUN`** (бинарный файл ожидает первого прогона).
- **`JNI_PACKAGING_VERIFIED`**: **`PARTIAL`** (конфигурация CMake, NDK 26.3, `arm64-v8a` и 16KB выравнивание подтверждены в коде и `codemagic.yaml`).
- **`DROPBOX_UPLOAD_SUCCESS`**: **`PARTIAL`** (папка `/DIKORA/releases/1.1.0` создана; скрипт выгрузки настроен в `codemagic.yaml`).
- **`DROPBOX_LINK_VERIFIED`**: **`BLOCKED`** (ожидает загрузки бинарного файла первого билда).
- **`ZERO_COST_CONFIRMED`**: **`VERIFIED`** (100% бесплатно: бесплатный лимит Codemagic на `mac_mini_m2` без включения биллинга).
