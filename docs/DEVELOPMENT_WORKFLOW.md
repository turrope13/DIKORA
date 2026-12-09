# Рабочий процесс разработки DIKORA

## Перед началом

1. Прочитать branch note Arena и убедиться, что работа ведётся в указанной активной ветке.
2. Выполнить `git status --short --branch`, `git diff`, осмотреть новые файлы и существующие workflow.
3. Не сбрасывать, не перезаписывать и не удалять пользовательские изменения.
4. Определить область задачи: приложение, CI/документация или инфраструктура. Не менять продуктовую функциональность в инфраструктурной задаче.

## Реализация и локальные проверки

Для локальной проверки в `dikora/improvements` нужны JDK 17, Android SDK Platform 35, Build-Tools 34.0.0, NDK 26.3.11579264 и CMake 3.22.1. Gradle 8.9 и Kotlin 2.0.21 настроены в репозитории. Запустите сначала проверку графа, затем те же задачи:

```bash
./gradlew -Pkotlin.incremental=false -I gradle/verify-no-packaging.init.gradle --dry-run \
  :app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug :app:externalNativeBuildDebug
./gradlew -Pkotlin.incremental=false -I gradle/verify-no-packaging.init.gradle \
  :app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug :app:externalNativeBuildDebug
find app/build -type f \( -name '*.apk' -o -name '*.aab' \) -print
```

Полная компиляция обходит внутреннюю ошибку Compose 2.0.21, обнаруженную при инкрементальном изменении Kotlin-файлов. Команда `find` должна вернуть пустой результат. Robolectric использует промежуточный архив ресурсов `apk-for-local-test.ap_`. Нативная проверка компилирует JNI для `arm64-v8a`.

Для изменения Room:

- повысить schema version;
- добавить явную migration без destructive fallback;
- сохранить KSP JSON schema в `app/schemas/`;
- добавить тест создания/upgrade базы и проверить сохранность фото/связей.

Для документации, issue forms и Actions:

- проверить `git diff --check`;
- проверить YAML/actionlint и XML;
- проверить, что `permissions` минимальны, нет секретов и новых платных сервисов;
- не менять application code без необходимости.

## GitHub Actions

Workflow `.github/workflows/android-debug.yml` запускается вручную и поддерживает проверки Kotlin, JVM-тестов и lint. Workflow `.github/workflows/android-release-candidate.yml` автоматически проверяет исходную Arena-ветку. Для текущей модернизации достаточно локального прогона и публикации проверенного коммита в `dikora/improvements`.

## Сохранение изменений

1. Осмотреть `git diff` и staged diff.
2. Убедиться, что не добавлены build outputs, приватные данные, ключи или local configuration.
3. Создать понятный коммит только в текущей ветке.
4. Публиковать коммит только в указанную рабочую ветку.
5. Не делать merge в `main`, не менять ветку и не публиковать релиз.

## Проверка результата

- Указывать SHA коммита, выполненные задачи, фактические результаты и ограничения тестирования.
- Различать unit/Robolectric-проверки и ручную проверку на реальном Android-устройстве.
- При ошибке сначала читать точную ошибку; исправить причину, затем запустить CI повторно.

## Подпись и выпуск

Для коммерческого release APK/AAB необходимы отдельные owner-managed signing credentials и решение о распространении. Не создавать keystore, не просить секреты в чате, не добавлять secrets в исходники и не запускать публикацию в Google Play без прямого разрешения владельца.