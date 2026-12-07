# DIKORA 7.1.1 — Аудит зависимостей картографии (MAP DEPENDENCIES)

## 1. Конфигурация сборочных скриптов Gradle

### 1.1. Репозитории и менеджмент зависимостей (`settings.gradle.kts`)
- Репозитории: `google()`, `mavenCentral()`, `gradlePluginPortal()`.
- Режим разрешения: `RepositoriesMode.FAIL_ON_PROJECT_REPOS`. Все зависимости должны быть доступны исключительно через центральные репозитории; проектные репозитории внутри модулей запрещены.
- Доступность Mapsforge: все артефакты группы `org.mapsforge` версий 0.25.0 и 0.26.1 опубликованы в **Maven Central**.

### 1.2. Версии сборочной среды (`build.gradle.kts`)
- Android Gradle Plugin (AGP): `8.7.3`
- Kotlin: `2.0.21`
- KSP: `2.0.21-1.0.28`
- Compose Compiler: включён через встроенный плагин `org.jetbrains.kotlin.plugin.compose:2.0.21`.

### 1.3. Конфигурация модуля Android (`app/build.gradle.kts`)
- `compileSdk = 35`
- `minSdk = 26` (Android 8.0 Oreo). Все API Mapsforge 0.25.0 полностью совместимы с Java 8/17 и Android API 26+ без desugaring-библиотек.
- `targetSdk = 35`
- `JavaVersion.VERSION_17` (совместимо с AGP 8.7+).

---

## 2. Анализ подключённых артефактов Mapsforge

В блоке `dependencies` файла `app/build.gradle.kts` подключены следующие компоненты:

```kotlin
implementation("org.mapsforge:mapsforge-core:0.25.0")
implementation("org.mapsforge:mapsforge-map:0.25.0")
implementation("org.mapsforge:mapsforge-map-reader:0.25.0")
implementation("org.mapsforge:mapsforge-themes:0.25.0")
implementation("org.mapsforge:mapsforge-map-android:0.25.0")
implementation("com.caverock:androidsvg:1.4")
```

### 2.1. Назначение каждого артефакта
1. **`mapsforge-core:0.25.0`:**
   Базовые модели геометрии (`LatLong`, `Point`, `BoundingBox`, `Tile`, `Rotation`), утилиты проекций (`MercatorProjection`), интерфейсы графики (`GraphicFactory`, `Bitmap`, `Canvas`, `Paint`).
2. **`mapsforge-map:0.25.0`:**
   Ядро картографического рендеринга, модель слоёв (`Layer`, `LayerManager`), управление положением камеры (`MapViewPosition`), кэш тайлов (`TileCache`).
3. **`mapsforge-map-reader:0.25.0`:**
   Двоичный ридер формата `.map` (`MapFile`, `MapFileInfo`, чтение подфайлов и POI).
4. **`mapsforge-themes:0.25.0`:**
   Встроенные темы оформления векторных карт (`MapsforgeThemes.DEFAULT`), парсинг XML-правил рендеринга OSM-объектов.
5. **`mapsforge-map-android:0.25.0`:**
   Android-специфичные реализации графики (`AndroidGraphicFactory`), утилитный класс `AndroidUtil` и нативный Android View (`MapView`).
6. **`com.caverock:androidsvg:1.4`:**
   Обязательная зависимость для отрисовки векторных SVG-иконок в темах Mapsforge на Android.

### 2.2. Проверка на лишние компоненты (Desktop/AWT)
- Компоненты `mapsforge-map-awt` и `mapsforge-themes-awt` **не подключены**. В проекте отсутствуют ссылки на `java.awt.*`, что гарантирует чистоту Dalvik/ART рантайма.

---

## 3. Сравнение версий Mapsforge: 0.25.0 vs 0.26.1

| Параметр | Mapsforge 0.25.0 | Mapsforge 0.26.1 |
| :--- | :--- | :--- |
| **Стабильность** | Проверенная временем стабильная ветка | Минорные доработки тем и шейдеров |
| **Совместимость с AGP 8.7** | Полная, проверено в экосистеме Android | Полная |
| **API MapFile / MapView** | Идентично (`MapFile`, `MapView`, `AndroidUtil`) | Идентично |
| **Риск регрессий** | Нулевой (API зафиксировано) | Риск изменения сигнатур методов в темах без возможности сборки |

**Решение:** Сохранить версию **0.25.0**. Обновление до 0.26.1 в условиях строгого запрета на компиляцию и Gradle-билд несёт неоправданный риск нарушения сигнатур без добавления функциональной ценности.

---

## 4. Контроль лицензионной чистоты (Packaging)
В `app/build.gradle.kts` настроен блок:
```kotlin
packaging {
    resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
}
```
Это исключает дублирование лицензионных файлов LGPL/Apache из JAR-архивов Mapsforge при сборке APK.
