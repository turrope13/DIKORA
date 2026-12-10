# DIKORA — Android

Нативное Android-приложение на Kotlin и Jetpack Compose для выездов на природу: журнал, места и карты, планирование, снаряжение, безопасность, погода, база знаний, AI и резервное копирование.

## Сборка

Требуются JDK 17, Android SDK Platform 35, Build Tools 35.0.0, NDK 26.3.11579264, CMake 3.22.1 и Gradle Wrapper 8.9. Android: minSdk 26, targetSdk 35; нативная сборка arm64-v8a. CMake получает закреплённую ревизию llama.cpp, если локальная копия отсутствует.

```bash
./gradlew -Pkotlin.incremental=false -I gradle/verify-no-packaging.init.gradle --dry-run :app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug :app:externalNativeBuildDebug
./gradlew -Pkotlin.incremental=false -I gradle/verify-no-packaging.init.gradle :app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug :app:externalNativeBuildDebug
```

Для явной отладочной сборки APK: `./gradlew :app:assembleDebug`. Release-подпись и публикация требуют отдельных настроек владельца.

## Структура

- `app/src/main/` — Kotlin, Compose, JNI, манифест, ресурсы и данные базы знаний.
- `app/src/test/`, `app/src/androidTest/` — тесты.
- `app/schemas/` — схемы Room. При изменении базы нужны явная миграция, экспорт схемы и тесты; не использовать destructive fallback.
- `gradle/`, `*.gradle.kts`, `gradlew*` — сборка и каталог зависимостей.
- `scripts/` — контроль нативной сборки и обслуживание каталога знаний/фотографий.
- `.github/workflows/` — автоматическая проверка main (тесты и lint), ручные проверки JNI, Room, Qwen и сборка APK для устройства.
- `docs/` — выбранные материалы о лицензиях, данных и актуальных критериях проверки. Исторические отчёты доступны в Git history.

## Проверки и права

Базовая ревизия: `ad9bf55a445d44011e87842800f60c1daf199c49`. [Последняя успешная проверка исходной ревизии](https://github.com/turrope13/DIKORA/actions/runs/48581872109); [проверенный APK предыдущего цикла](https://github.com/turrope13/DIKORA/actions/runs/48578140269). Это не означает завершённую приёмку на физическом устройстве. После изменений необходимо повторить CI и [ручные проверки](docs/CYCLE_007_DEVICE_ACCEPTANCE.md).

Сведения об источниках изображений хранятся в `app/src/main/assets/knowledge/photo-credits.json`. См. [лицензирование карт](docs/DIKORA_MAP_DATA_LICENSING.md) и [контракт каталога знаний](docs/KNOWLEDGE_V2_CONTRACT.md). Перед выпуском отдельно проверить условия источников данных и лицензии точных версий зависимостей.
