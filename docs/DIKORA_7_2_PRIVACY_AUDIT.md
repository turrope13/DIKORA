# DIKORA 7.2 — Privacy & Consent Audit (Stage 37)

## 1. Базовые принципы приватности DIKORA
1. **Zero External AI Calls:** Все операции анализа, поиска и сопоставления правил выполняются исключительно на центральном процессоре мобильного устройства пользователя (`AiLocalEngine`).
2. **Explicit User Consent:** По умолчанию анализ личных данных отключён (`usePersonalData = false`). Пользователь обязан явно включить его в диалоге приватности.
3. **Granular Per-Module Controls:** Каждый из 8 модулей приложения (`JOURNAL`, `MAP`, `GEAR`, `PLANNER`, `KNOWLEDGE`, `WEATHER`, `SAFETY`, `COMMUNITY`) настраивается индивидуально.
4. **Sensitive Data Protection:** Чувствительные данные (контакты доверия SAFETY, точные персональные координаты MAP, закрытые заметки) никогда не подмешиваются в общий контекст.
5. **Separation of Bundled Knowledge and Personal Data:** Публичные материалы энциклопедии KNOWLEDGE (статьи о рыбах, безопасности, законах) отделены от личных заметок и истории пользователя.

---

## 2. Анализ архитектуры шлюза контекста (`AiContextGateway`)

### 2.1. До оптимизации (Stage 36)
- При `preferences.usePersonalData == false` метод `AiContextGateway.read()` возвращал пустой контекст:
  ```kotlin
  if (!preferences.usePersonalData) return AiContextRead(emptyList(), emptyList(), emptySet())
  ```
- В результате блокировался доступ даже к предустановленному справочнику KNOWLEDGE, что лишало пользователя оффлайн-справок по безопасности и экипировке при выключенном доступе к личным выездам.

### 2.2. После оптимизации (Stage 37)
- В `AiContextRead` введено поле `val isPersonalDataEnabled: Boolean`.
- При выключенном `usePersonalData`:
  - Шлюз читает только предустановленные статьи `knowledge.load()`.
  - Личные выезды, координаты, списки снаряжения и планы не запрашиваются из хранилищ.
  - Поле `isPersonalDataEnabled` устанавливается в `false`.
- При включённом `usePersonalData`:
  - Доступ к каждому персональному модулю строго фильтруется через `preferences.enabledModules`.
  - Модули, не отмеченные пользователем, игнорируются (`guarded(module)` завершает работу до вызова хранилища).
  - Поле `isPersonalDataEnabled` устанавливается в `true`.

---

## 3. Хранение согласий и локальных предпочтений
- Настройки приватности представлены структурой `AiPreferences`:
  ```kotlin
  data class AiPreferences(
      val usePersonalData: Boolean = false,
      val enabledModules: Set<AiModule> = emptySet(),
      val mode: AiMode = AiMode.LOCAL,
      val maxConversations: Int = 30,
      val hiddenInsightKeys: Set<String> = emptySet()
  )
  ```
- Хранение осуществляется в защищённом локальном хранилище `SharedPreferencesAiStorage` в приватной директории приложения (`Context.MODE_PRIVATE`).
- Никакие токены, телеметрия или логи диалогов не передаются на внешние серверы.

---

## 4. Проверка защищённости диалога приватности в UI
В интерфейсе `AiPrivacyDialog`:
- Главный переключатель управляет флагом `usePersonalData`. При его выключении все чекбоксы модулей становятся неактивными (`enabled = local.usePersonalData`).
- Сохранение настроек происходит только по нажатию кнопки «Сохранить локально» через `repository.updatePreferences { changed }`.
- Нажатие «Отмена» или закрытие диалога смахиванием отменяет любые несохранённые изменения (`local` сбрасывается к исходному `preferences`).
- Все модули снабжены понятными описаниями характера обрабатываемых данных.

---

## 5. Вывод аудита
Архитектура приватности DIKORA 7.2 полностью соответствует принципам минимизации данных (Privacy by Design and by Default), исключает утечку персональных сведений и обеспечивает прозрачный контроль для пользователя.
