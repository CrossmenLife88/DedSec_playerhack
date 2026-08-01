# Changelog

All notable changes to **DEDSEC_PLAYER.BAT** are documented in this file.

---

## [1.1.1]

### English

#### Fixes
- **Fix that app 'Close' if enter in her via notification

### Русский

#### Исправления
- **Исправлено 'Закрытие' приложения когда заходишь в него через уведомление в шторке

---

## [1.1.0]

### English

#### Added
- **Settings window** — long-press the `>> DEDSEC_PLAYER.BAT` title to open a floating settings panel (same visual style as the existing star/delete popup), with paginated pages navigated via arrows. The 5-tap hack easter egg is untouched.
- **Up-next queue** — the full player shows a compact `[>>NEXT] song_name` line for the immediate next track. Tapping it opens a scrollable popup listing the upcoming tracks (with cover art), in true playback order — respecting shuffle and repeat mode. Tapping any track in the list jumps straight to it.
- **Equalizer visualizer** — cava-style reactive bars driven by real-time analysis of the track's own decoded audio (via a custom `AudioProcessor` inserted into ExoPlayer's pipeline and the Goertzel algorithm across ~20 log-spaced frequency bands). No `RECORD_AUDIO` permission required, since audio is analyzed as it's decoded, not captured from the device output. Shown by default below the `[prev]/[play-pause]/[next]` row in the full player, and optionally above the mini player via a new settings toggle.
- **Folder cover art** — long-press a folder to add or remove a custom cover image (via the existing star/delete action menu). Folders with a cover render as a taller row with the image; folders without one stay compact.
- **Track renaming** — long-press any track to rename it from within the app. This only changes what the player displays — the file on disk and its embedded tags are never touched. A "reset" option reverts to the original tag/filename-derived title.
- **Track count label** — `>>TOTAL = N` now shown directly above the `[SORT: ...]` button when viewing a folder's contents.

#### Changed
- Folder rows always show a music-note prefix (`♫♫`) before `[DIR]`.

#### Performance
- **Folder import** is now fully off the main thread and reads track metadata for multiple files in parallel (bounded concurrency), instead of one file at a time on the UI thread — large folders import noticeably faster.
- **Cover art caching** split into two tiers: a small cache for list rows/mini player/popups and a larger one for the full player. This stops list scrolling from evicting full-size art from memory (and vice versa), reducing re-decoding and making color extraction on track selection snappier.

#### Database
- Schema bumped to support folder covers and track renaming. The last bump (adding track renaming) uses a proper non-destructive migration — no data loss going forward.



### Русский

#### Добавлено
- **Окно настроек** — долгий тап по заголовку `>> DEDSEC_PLAYER.BAT` открывает плавающее окно настроек (в том же стиле, что и попап star/delete), с постраничной навигацией через стрелочки. Пасхалка с 5 тапами не тронута.
- **Очередь воспроизведения** — в полном плеере появилась компактная строка `[>>NEXT] song_name` с ближайшим следующим треком. Тап открывает прокручиваемый попап со списком предстоящих треков (с обложками) в реальном порядке воспроизведения — с учётом shuffle и repeat. Тап по треку в списке — мгновенный переход к нему.
- **Эквалайзер-визуализатор** — реактивные столбики в стиле cava, построенные на анализе настоящего декодированного аудио трека (через кастомный `AudioProcessor` внутри пайплайна ExoPlayer и алгоритм Гёрцеля на ~20 частотных полосах). Разрешение `RECORD_AUDIO` не требуется — звук анализируется на этапе декодирования, а не захватывается с устройства. По умолчанию отображается под рядом `[prev]/[play-pause]/[next]` в полном плеере, опционально — над мини-плеером через новый тумблер в настройках.
- **Обложки папок** — долгий тап по папке позволяет добавить или удалить обложку (через уже существующее меню star/delete). Папки с обложкой отображаются высокой строкой с картинкой, без обложки — как обычно, компактно.
- **Переименование треков** — долгий тап по треку открывает переименование прямо в приложении. Меняется только то, что показывает плеер — сам файл и его теги остаются нетронутыми. Есть кнопка "reset" для возврата к оригинальному названию из тегов/имени файла.
- **Счётчик треков** — `>>TOTAL = N` теперь отображается прямо над кнопкой `[SORT: ...]` при просмотре содержимого папки.

#### Изменено
- Строки папок теперь всегда показывают префикс с нотами (`♫♫`) перед `[DIR]`.

#### Производительность
- **Импорт папок** полностью ушёл с главного потока и теперь читает метаданные нескольких файлов параллельно (с ограничением на количество одновременных чтений), вместо строго последовательного чтения на UI-потоке — крупные папки импортируются заметно быстрее.
- **Кэш обложек** разделён на два уровня: маленький — для списков/мини-плеера/попапов, побольше — для полного плеера. Это не даёт скроллу списка вытеснять из памяти полноразмерные обложки (и наоборот), снижает количество повторных декодирований и ускоряет подбор цветов при выборе трека.

#### База данных
- Схема обновлена под обложки папок и переименование треков. Последнее обновление (переименование) сделано через нормальную миграцию `ALTER TABLE`, без потери данных.
