# DIKORA — Android

Нативное Android-приложение на Kotlin и Jetpack Compose для личного дневника выездов и сохранения мест. Гостевой режим полностью локальный: для стартового экрана, навигации, дневника, мест и темы не нужен аккаунт или интернет.

## Технологии

- Kotlin 2.0.21, Android Gradle Plugin 8.7.3, JDK 17.
- Jetpack Compose, Material 3, Compose BOM 2024.12.01.
- `minSdk 26`, `compileSdk/targetSdk 35`.
- JOURNAL хранит выезды, события и метаданные фото в Room/SQLite (схема v1, миграции без destructive fallback). Старые записи дневника из `SharedPreferences` импортируются при первом открытии базы и остаются в исходном хранилище.
- Фотографии копируются в закрытый каталог приложения `files/journal_photos`; в Room сохраняется связь фото с выездом и событием. Настройки темы и раздел «Места» пока остаются в приватном `SharedPreferences`.
- Приложение не запрашивает интернет или GPS для дневника.
- Внешние API, реклама, телеметрия, облачные модели и платные сервисы не подключены. DIKORA AI 1.0 работает локальными правилами/поиском без LLM; GPS-функции отдельных сценариев запрашивают разрешение только после явного действия пользователя.


## Локальная проверка

Рабочая ветка модернизации использует JDK 17, Android SDK Platform 35, Gradle Wrapper 8.9 и Kotlin 2.0.21. Для нативного модуля нужны NDK 26.3.11579264 и CMake 3.22.1.

```bash
./gradlew -Pkotlin.incremental=false -I gradle/verify-no-packaging.init.gradle \
  :app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug :app:externalNativeBuildDebug
```

[Проверка графа Gradle и сохранение изменений](docs/DEVELOPMENT_WORKFLOW.md)

## Структура

```text
app/
  src/main/
    AndroidManifest.xml
    java/ru/dikora/app/
      MainActivity.kt
      DikoraApp.kt
      data/LocalStore.kt
      data/journal/JournalDatabase.kt
      data/journal/JournalRepository.kt
      ui/screens/JournalScreen.kt
      ui/screens/Screens.kt
      ui/theme/DikoraTheme.kt
    res/drawable/ic_dikora.xml
    res/values/styles.xml
  schemas/                          # Room schema exports from KSP builds
  src/test/.../JournalRepositoryTest.kt
.github/workflows/android-debug.yml
```

## Статус функций

- JOURNAL: тип и название выезда, дата/время начала, место и заметка; один активный выезд; пауза/продолжение/завершение; итоговый комментарий; просмотр, редактирование и подтверждаемое удаление.
- События заметки, фото, результата рыбалки (вид, количество, вес, длина, приманка, снасти), наблюдения/добычи и места. Фото копируются в app-private storage и не теряются при редактировании события.
- Состояние активного выезда и все записи Room переживают перезапуск приложения/устройства; старые SharedPreferences-записи импортируются.
- Room repository tests проверяют singleton open outing, pause/resume, DB reopen, legacy import, рыбалку/охоту, событие/фото, редактирование и cascade delete. UI на физическом устройстве требует отдельного ручного прогона.
- Резервное копирование по-прежнему помечено «Скоро».
- DIKORA AI 1.0: локальные тематические правила/поиск, read-only подключение к разрешённым данным, цитаты на локальные источники, отдельные настройки доступа и локальная история. Не является LLM; внешняя модель и распознавание фотографий отсутствуют. Подробная таблица реализованного/отложенного и ограничения: [`docs/DIKORA_AI_1_0.md`](docs/DIKORA_AI_1_0.md).

Планируемые независимые области развития описаны в [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md). Процесс и утверждённые решения: [`DEVELOPMENT_WORKFLOW.md`](docs/DEVELOPMENT_WORKFLOW.md), [`DECISIONS.md`](docs/DECISIONS.md), [`ROADMAP.md`](docs/ROADMAP.md), [`ARENA_AGENT_GUIDE.md`](docs/ARENA_AGENT_GUIDE.md).