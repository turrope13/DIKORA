# DIKORA 7.0 — Media Validation & Security Architecture

## 1. Введение и принципы проверки медиа

В составе резервных архивов DIKORA медиафайлы (фотографии пользовательских журналов, точек карт, экипировки, погодных наблюдений и сообщений сообщества) представляют наибольшую часть объёма и несут специфические риски:
1. **Подмена расширения (File Extension Spoofing):** Исполняемый файл, скрипт или вредоносный бинарный блоб может быть переименован в `.jpg` или `.png`.
2. **Пиксельные бомбы (Pixel Flood / Decompression Bombs):** Изображения с микроскопическим сжатым размером, но декларирующие разрешение $20\,000 \times 20\,000$ или $100\,000 \times 100\,000$ пикселей, что при наивной загрузке в память через `BitmapFactory.decodeStream` требует гигабайты несжатой растровой памяти (RGBA_8888) и немедленно вызывает OOM-крэш.
3. **Повреждённые заголовки и усечённые данные:** Изображения с нарушенной структурой не должны обозначаться как `VALID`.
4. **Ограничения платформы:** В окружении без аппаратных кодеков некоторые современные форматы (HEIC, HEIF, AVIF) не могут быть безопасно декодированы стандартными легковесными средствами.

---

## 2. Архитектура валидации медиа в DIKORA 7.0

### 2.1. Определение формата по сигнатуре (Magic Bytes)

Расширение файла **никогда не используется** как доказательство формата. Формат определяется исключительно анализом первых байт содержимого:

```kotlin
fun detectImageMime(prefix: ByteArray): String? = when {
    prefix.size >= 3 && prefix[0] == 0xFF.toByte() && prefix[1] == 0xD8.toByte() && prefix[2] == 0xFF.toByte() -> "image/jpeg"
    prefix.size >= 8 && prefix.copyOfRange(0, 8).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) -> "image/png"
    prefix.size >= 12 && String(prefix, 0, 4, Charsets.US_ASCII) == "RIFF" && String(prefix, 8, 4, Charsets.US_ASCII) == "WEBP" -> "image/webp"
    prefix.size >= 6 && (String(prefix, 0, 6, Charsets.US_ASCII) == "GIF87a" || String(prefix, 0, 6, Charsets.US_ASCII) == "GIF89a") -> "image/gif"
    prefix.size >= 2 && String(prefix, 0, 2, Charsets.US_ASCII) == "BM" -> "image/bmp"
    prefix.size >= 4 && ((prefix[0] == 0x49.toByte() && prefix[1] == 0x49.toByte() && prefix[2] == 0x2A.toByte() && prefix[3] == 0x00.toByte()) ||
        (prefix[0] == 0x4D.toByte() && prefix[1] == 0x4D.toByte() && prefix[2] == 0x00.toByte() && prefix[3] == 0x2A.toByte())) -> "image/tiff"
    prefix.size >= 12 && String(prefix, 4, 4, Charsets.US_ASCII) == "ftyp" -> when (String(prefix, 8, 4, Charsets.US_ASCII)) {
        "avif", "avis" -> "image/avif"
        "heic", "heix", "hevc", "hevx", "heim", "heis" -> "image/heic"
        "mif1", "msf1" -> "image/heif"
        else -> null
    }
    else -> null
}
```

### 2.2. Извлечение габаритов без аллокации растра (`inspectImage`)

Для предотвращения расхода памяти реализованы легковесные парсеры заголовков, считывающие ширину и высоту непосредственно из бинарного префикса (первые 4096 байт) без создания объектов `Bitmap`:

1. **PNG:** Чтение чанка `IHDR` со смещения 16. Ширина: байты 16..19 (big-endian uint32), высота: байты 20..23 (big-endian uint32).
2. **GIF:** Смещение 6. Ширина: байты 6..7 (little-endian uint16), высота: байты 8..9 (little-endian uint16).
3. **BMP:** DIB Header (BITMAPINFOHEADER) со смещения 18. Ширина: байты 18..21 (little-endian int32, абсолютное значение), высота: байты 22..25 (little-endian int32, абсолютное значение).
4. **JPEG:** Сканирование маркеров SOI (`0xFFD8`), пропуск секций заголовка и поиск маркеров SOF0..SOF15 (`0xFFC0`..`0xFFCF`). Высота: 2 байта big-endian, ширина: 2 байта big-endian.
5. **WEBP:**
   - Чанк `VP8 `: смещение 26..29 (14-битные ширина и высота).
   - Чанк `VP8X`: смещение 24..29 (24-битные размеры холста).

### 2.3. Защита от Pixel Flood

Для любого изображения установлены жесткие ограничения:
- `MAX_IMAGE_WIDTH = 16 384` пикселей
- `MAX_IMAGE_HEIGHT = 16 384` пикселей
- `MAX_IMAGE_PIXELS = 67 108 864` пикселей (~67 Мегапикселей)

Если ширина $\le 0$, высота $\le 0$, либо превышен любой из максимальных порогов, изображение немедленно признаётся невалидным (`BackupVerificationStatus.INVALID`):
`Разрешение изображения превышает безопасные лимиты ($width x $height, pixel flood)`

### 2.4. Честный статус `NOT_VERIFIED` для сложных форматов

Для контейнерных форматов ISO Base Media File Format (ISOBMFF): `HEIC`, `HEIF`, `AVIF`:
- Сигнатура `ftyp` валидируется и подтверждает корректность типа контейнера.
- В отсутствие гарантированного аппаратного декодера без аллокации памяти парсер честно присваивает статус:
  `BackupVerificationStatus.NOT_VERIFIED`
- Это исключает ложноположительное объявление архива как полностью `VALID`, если важная часть содержимого не могла быть гарантированно проверена.

---

## 3. Матрица статусов валидации медиа

| Состояние медиафайла | Статус `mediaValidation` | Результирующий статус архива |
|---|:---:|:---:|
| Все фото валидны, MIME совпадает, размеры в норме | **VALID** | VALID / VALID_WITH_WARNINGS |
| Неизвестная сигнатура содержимого | **INVALID** | **INVALID** (Restore BLOCKED) |
| MIME в манифесте не совпадает с содержимым | **INVALID** | **INVALID** (Restore BLOCKED) |
| Разрешение превышает 16K или 67 МП (Pixel Flood) | **INVALID** | **INVALID** (Restore BLOCKED) |
| Усечённый или битый заголовок файла | **INVALID** | **INVALID** (Restore BLOCKED) |
| Формат HEIC/AVIF без аппаратного декодера | **NOT_VERIFIED** | **PARTIAL / NOT_VERIFIED** |
