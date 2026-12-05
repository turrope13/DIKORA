# DIKORA — Android

Нативное Android-приложение на Kotlin и Jetpack Compose для личного дневника выездов и сохранения мест. Гостевой режим полностью локальный: для стартового экрана, навигации, дневника, мест и темы не нужен аккаунт или интернет.

## Технологии

- Kotlin 2.0.21, Android Gradle Plugin 8.7.3, JDK 17.
- Jetpack Compose, Material 3, Compose BOM 2024.12.01.
- `minSdk 26`, `compileSdk/targetSdk 35`.
- Локальные настройки и записи сохраняются через приватный `SharedPreferences` без сетевых разрешений. Это лёгкая реализация первого этапа; слой хранения изолирован в `LocalStore`, чтобы заменить его на Room без переписывания экранов.
- Внешние API, реклама, аналитика, GPS и платные сервисы не подключены.

## Сборка

Нужны JDK 17, Android SDK Platform 35 и Android SDK Build-Tools, а также Gradle 8.9 (или Gradle Wrapper той же версии). Из корня репозитория:

```bash
gradle assembleDebug
```

APK после успешной сборки: `app/build/outputs/apk/debug/app-debug.apk`.

Для установки на подключённое Android-устройство с включённой отладкой по USB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

В текущей среде на момент создания этапа отсутствовали Java, Gradle и Android SDK; доступ к Google Maven и Maven Central также не проходит. Поэтому APK здесь не собран и не приложен. Сборка должна считаться подтверждённой только после появления и проверки файла APK.

## Структура

```text
app/
  src/main/
    AndroidManifest.xml
    java/ru/dikora/app/
      MainActivity.kt
      DikoraApp.kt
      data/LocalStore.kt
      ui/screens/Screens.kt
      ui/theme/DikoraTheme.kt
    res/drawable/ic_dikora.xml
    res/values/styles.xml
```

## Статус функций

- Реализованы стартовый экран, приветствие, гостевой вход, нижняя навигация по четырём разделам, светлая/тёмная тема с сохранением настройки, локальное создание записей дневника и мест.
- Резервное копирование помечено «Скоро».
- Координаты и карты, редактирование/удаление записей, расписание и остальные отдельные продуктовые модули — не входят в этот базовый этап.

Планируемые независимые области развития описаны в [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).