# Лабораторная работа #2. Разрешения, компоненты и IPC

## Лабораторная работа #3. Ввод, поиск, удаление с отменой, секретные заметки

Ветка `inter-prot` продолжает ЛР2. Всё ниже добавлено поверх `starter`.

### 1. Поля ввода и проверка в репозитории

- `domain/NoteRules.kt` — единственный источник правил: заголовок ≤ 100 символов без переносов,
  текст ≤ 5000, теги — до 5 через пробел, каждый 1–20 символов из `a-z`, `0-9`, `-`.
- Экран заметки: поля на `TextFieldState`, `InputTransformation` отклоняет некорректное
  изменение целиком (`revertAllChanges`), причина появляется под полем; постоянных подсказок нет.
- `NotesRepository.save()` повторно проверяет правила и бросает `InvalidNoteException` до записи.
- Тесты: `notes/src/test/…/NoteRulesTest.kt` (14 тестов, JUnit 5, `@DisplayName` по-русски).

### 2. Миграция Room

- `version = 3`: `MIGRATION_1_2` (колонка `tags`), `MIGRATION_2_3` (колонка `is_secret`),
  `fallbackToDestructiveMigration` нет — старые заметки получают `tags = ''`, `is_secret = 0`.

### 3. Поиск и сортировка

- Экран поиска из списка: `ui/search/SearchScreen.kt`, поиск по заголовку и тексту.
- `%`, `_` и `\` ищутся буквально: `likePattern()` экранирует их, запросы — `LIKE :pattern ESCAPE '\'`.
- Сортировка из фиксированного списка, каждому варианту свой `@Query`
  (`searchByTitle`, `searchByUpdatedDesc`, `searchByUpdatedAsc`); `@RawQuery` и подстановки
  имени колонки нет.
- Тесты Room: `notes/src/androidTest/…/NoteSearchTest.kt`.

### 4. Удаление с отменой

- Удаление из списка и с экрана заметки отложено на 5 секунд; снекбар «Заметка удалена»
  с кольцом-таймером и кнопкой «Отменить» (`ui/components/DeleteSnackbar.kt`).
- «Отменить» отменяет таймер, база не меняется; закрытие приложения оставляет заметку целой.

### 5. Секретные заметки

- Переключатель «Секретная заметка»; `FLAG_SECURE` действует только пока открыта секретная
  заметка — скриншоты и превью в списке недавних закрыты, у обычных заметок всё работает.
- В списке и в поиске у секретной только заголовок и замок, без текста.
- «Копировать текст» помечает буфер как чувствительное содержимое (`EXTRA_IS_SENSITIVE`).
- Напоминание о секретной заметке не показывает заголовок.

### Команды проверки

| Что | Команда |
|---|---|
| Правила ввода | `./gradlew :notes:testDebugUnitTest` |
| Поиск (Room, нужен эмулятор) | `./gradlew :notes:connectedDebugAndroidTest` |
| Сборка | `./gradlew :notes:assembleDebug` |

## Лабораторная работа #4. Шифрование секретных заметок

Ветка `encryption` продолжает ЛР3. Секретные заметки хранятся в базе только в зашифрованном виде.

### 1. Шифрование полей

- `security/FieldCipher.kt`: AES/GCM/NoPadding, ключ `notes_secret_fields` из AndroidKeyStore
  (256 бит), **новый IV на каждое шифрование**, результат — Base64(ciphertext) + Base64(IV).
- В `notes` заголовок, текст и теги секретной заметки лежат в `title_enc/title_iv`,
  `body_enc/body_iv`, `tags_enc/tags_iv`; открытые колонки `title/body/tags` у неё пустые.

### 2. Миграция Room

- `version = 4`, `MIGRATION_3_4(cipher)`: добавляет шесть колонок и в транзакции шифрует все
  строки с `is_secret = 1`, очищая их открытые поля. `id`, `updated_at`, `is_secret` не меняются,
  обычные заметки не трогаются. `fallbackToDestructiveMigration` не используется.
- Тест: `notes/src/androidTest/…/NotesMigrationTest.kt` — база версии 3 с обычной и секретной
  заметками; после миграции обычная не изменилась, секретная расшифровывается обратно.
- Схемы Room лежат в `notes/schemas/` (нужны `MigrationTestHelper`).

### 3. Чтение и сохранение

- `NotesRepository.save()` шифрует поля секретной заметки при создании, редактировании и при
  включении признака у обычной заметки; `observeAll/get/search` расшифровывают её для UI.
- В списке и в поиске видны расшифрованный заголовок и замок, текст секретной не показывается.
- Поиск обычных заметок работает как в ЛР3; секретные из него исключены (`AND is_secret = 0`).
- Провайдер заголовков ЛР2 расшифровывает `title`, поэтому клиент видит заголовки как раньше.

### 4. Шаблон новой секретной заметки (DataStore)

- Настройки: иконка шестерёнки в списке → `SettingsScreen`.
- `data/settings/SecretTemplateStore.kt`: Preferences DataStore `secret_template`, в файле только
  `template_enc` + `template_iv` (AES/GCM, тот же ключ). Открытый текст в файл не попадает.
- Шаблон подставляется в поле текста, когда новую заметку отмечают секретной и текст пуст.

### 5. Резервное копирование

- `res/xml/backup_rules.xml` (API ≤ 30) и `res/xml/data_extraction_rules.xml` (API 31+):
  из `cloud-backup` и `device-transfer` исключены `database/notes.db` с `-wal`/`-shm` и
  `file/datastore/` с зашифрованным шаблоном.
- `android:allowBackup="false"` — бэкап выключен целиком, правила остаются страховкой.
- Проверено на устройстве: при `allowBackup="false"` `bmgr backupnow` отвечает
  `Backup is not allowed`; при `true` бэкап проходит, но после restore `databases/` пуст —
  база и шаблон в набор не попадают.

### Команды проверки

| Что | Команда |
|---|---|
| Правила ввода и JVM-тесты | `./gradlew :notes:testDebugUnitTest` |
| Миграция 3→4 и поиск (нужно устройство) | `./gradlew :notes:connectedDebugAndroidTest` |
| Сборка | `./gradlew :notes:assembleDebug` |
| Закомментированный `allowBackup` и бэкап | `adb shell bmgr backupnow edu.androidsec.notes` |

## Фиксированные идентификаторы

Их нельзя менять: по ним работают `scripts/check.sh` и клиент преподавателя.

| Что | Значение |
|---|---|
| applicationId «Заметок» | `edu.androidsec.notes` |
| applicationId клиента | `edu.androidsec.notes.client` |
| Deep link | `notes://note/<id>` |
| Authority FileProvider | `edu.androidsec.notes.files` |
| Authority провайдера заголовков | `edu.androidsec.notes.provider`, путь `/notes` |
| Signature-разрешение | `edu.androidsec.notes.permission.READ_NOTES` |
| Класс ресивера | `edu.androidsec.notes.reminder.ReminderActionReceiver` |
| Действие ресивера | `edu.androidsec.notes.action.DONE` |
| Id канала уведомлений | `reminders` |

## Что где доделывать

Каждый пункт задания помечен в коде комментарием `TODO(ipc-N)`. В комментарии написано, что
сделать, к какому блоку лекции это относится и каким шагом чек-листа проверяется.

| TODO | Файлы | Состояние в заготовке |
|---|---|---|
| ipc-1 | `notes/src/main/AndroidManifest.xml` | закомментированный блок разрешений: нужные и ненужные; `exported` только у лаунчера |
| ipc-2 | `reminder/ReminderPermission.kt`, `photo/PhotoPicker.kt` | функции с сигнатурами и заглушками, кнопки показывают Toast «TODO(ipc-2)» |
| ipc-3 | манифест, `deeplink/NoteDeepLink.kt`, `ui/note/NoteViewModel.kt` | нет intent-filter, `parse()` ничего не разбирает, несуществующий id не обрабатывается |
| ipc-4 | `reminder/ReminderScheduler.kt`, `reminder/ReminderActionReceiver.kt` | уведомление без `PendingIntent`, пустой `onReceive`, ресивера нет в манифесте |
| ipc-5 | `share/ShareNote.kt`, `res/xml/file_paths.xml` | функция пишет файл в `cacheDir/exports/` и возвращает его; `file_paths.xml` нет; провайдера нет в манифесте |
| ipc-6 | `provider/TitlesProvider.kt`, манифест | `query()` возвращает `null`; провайдера и `<permission>` нет в манифесте |

Что уже работает и трогать не нужно: список и экран заметки, Room (три стартовые заметки с
id 1, 2, 3), канал уведомлений, копирование выбранного фото во внутреннее хранилище
(`photo/PhotoStore.kt`), запись заметки в текстовый файл (`share/NoteExporter.kt`),
модуль `:client` целиком.

### Как устроен код

Один Gradle-проект, два application-модуля, только AndroidX и Kotlin. Каждый экран — это пара
файлов в `ui/<экран>/`:

- `…ViewModel.kt` держит состояние экрана в `StateFlow` и вызывает репозиторий
  (`data/NotesRepository.kt`, под ним Room). Одноразовые события — «показать сообщение»,
  «закрыть экран» — уходят через `Channel`.
- `…Screen.kt` (Compose) рисует состояние и вызывает методы ViewModel. Системные диалоги
  (запрос разрешения, выбор фото, «Поделиться») запускаются отсюда, потому что им нужна Activity.

Зависимости собираются вручную в `di/AppContainer.kt`.

## Окружение

- Android Studio актуальной версии. Gradle-демону нужна Java 25
  (`gradle/gradle-daemon-jvm.properties`); если её нет, Gradle скачает её сам при первой
  сборке — для этого один раз нужен интернет.
- **Эмулятор**: образ **Google Play**, API 34 или новее (заготовка проверена на API 36,
  Pixel 6). Обычный образ без Play тоже подойдёт, но в нём `adb root` доступен, и часть
  проверок теряет смысл.
- В SDK Manager включите **Android SDK Command-line Tools**: оттуда берётся `apkanalyzer`
  для `scripts/check.sh`.
- Сборка: `./gradlew :notes:assembleDebug :client:assembleDebug` (Windows: `gradlew.bat`).
  AGP 9.2.1, Kotlin 2.4, compileSdk 37, minSdk 26.
- Фото для проверки Photo Picker на эмуляторе: закинуть любую картинку и попросить систему
  её увидеть:

  ```bash
  adb push photo.jpg /sdcard/Pictures/photo.jpg
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/photo.jpg
  ```

## Скрипт проверки

`scripts/check.sh` запускает adb-часть чек-листа. Нужны запущенный эмулятор с установленными
«Заметками», переменная `ANDROID_HOME` (или SDK в стандартном месте) и **bash** (на Windows —
Git Bash; на macOS запускайте именно `bash scripts/check.sh`, не `zsh`).

```bash
bash scripts/check.sh all
```

Отдельно: `manifest` (шаг 1), `closed` (шаг 2), `deeplink` (шаг 4), `provider` (шаг 7).
Каждая проверка печатает `PASS`/`FAIL` и сырой вывод adb под ним; код возврата 0 — все
PASS. На заготовке скрипт обязан падать по всем шагам безопасности: заглушки настоящие.

Что делает скрипт:

- `manifest` — скачивает установленный APK, печатает merged manifest через `apkanalyzer`,
  проверяет `exported` у каждого компонента, список экспортированных (допустимы
  `MainActivity`, `TitlesProvider` и компоненты, закрытые разрешением уровня `signature`, —
  они отмечаются `NOTE`), объявление ресивера, `FileProvider`, провайдера с
  signature-разрешением и список `uses-permission` (допустимо только `POST_NOTIFICATIONS`).
- `closed` — два `am broadcast` с действием «Готово»: явный на ресивер и в пакет приложения.
  Ресивер не должен среагировать: в logcat не должно появиться ни одной строки с тегом
  `ReminderActionReceiver`. Затем `content read` на URI FileProvider (должен быть
  `Permission Denial`).
- `deeplink` — `am start -d notes://note/{1,999999,abc,}`; после каждого смотрит logcat на
  `FATAL EXCEPTION`. Если ваш intent-filter строже и ссылки с `abc` или пустым id вообще не
  открываются (`unable to resolve Intent`), это тоже PASS; для `1` и `999999` — FAIL.
- `provider` — `content query`, `content insert`, `content delete`; все должны быть отклонены.

Подсказка к шагу 1: merged manifest — это не ваш `AndroidManifest.xml`, а его слияние с
манифестами библиотек. Посмотрите его в Android Studio (вкладка *Merged Manifest*) или
выводом `check.sh manifest`: библиотеки добавляют свои компоненты, и среди них может быть
экспортированный. Для каждого такого компонента разберитесь, кто может его вызвать. Если он
закрыт разрешением уровня `signature`, это не дыра, и скрипт его пропустит с пометкой `NOTE`.
Если компонент приложению не нужен, его можно убрать из итогового манифеста через
`tools:node="remove"`; на защите будьте готовы объяснить, зачем.

## Проверка точек входа (adb)

Команды ниже выполнялись на физическом устройстве Samsung SM-A266B, Android 17 (API 37),
`R5CY54559KF`, с установленными «Заметками». Вывод приведён как есть (длинные стектрейсы
сокращены).

### Пункт 3. Deep link `notes://note/<id>`

Ссылка на существующую заметку открывает редактор:

```bash
$ adb shell am start -W -a android.intent.action.VIEW -d notes://note/1
Starting: Intent { act=android.intent.action.VIEW dat=notes://note/1 }
Status: ok
LaunchState: COLD
Activity: edu.androidsec.notes/.MainActivity
TotalTime: 929
WaitTime: 944
Complete
```

На экране — заметка 1 «Подготовиться к защите ЛР2» с её текстом, приложение не падает.

Несуществующий id не открывает пустой редактор, а показывает состояние «Заметка не найдена»:

```bash
$ adb shell am start -W -a android.intent.action.VIEW -d notes://note/999999
Starting: Intent { act=android.intent.action.VIEW dat=notes://note/999999 }
Status: ok
LaunchState: COLD
Activity: edu.androidsec.notes/.MainActivity
TotalTime: 949
WaitTime: 953
Complete
```

На экране: «Заметка не найдена» и подсказка «Заметки с таким номером нет: её удалили или
ссылка указывает на несуществующий id.»; кнопок «Сохранить», «Напомнить» и «Поделиться» нет —
создать запись с чужим id через редактор нельзя.

Нечисловой (`notes://note/abc`) и пустой (`notes://note/`) id отбрасываются как недоверенный
ввод: показывается Toast «Некорректная ссылка на заметку», редактор не открывается, падения нет.

Автоматическая проверка:

```bash
$ bash scripts/check.sh deeplink
PASS  notes://note/1: открыто приложением, падения нет
PASS  notes://note/999999: открыто приложением, падения нет
PASS  notes://note/abc: открыто приложением, падения нет
PASS  notes://note/: открыто приложением, падения нет
ИТОГО: PASS=4 FAIL=0
```

### Пункт 4. Напоминание, PendingIntent и ресивер

`POST_NOTIFICATIONS` запрашивается только по нажатию «Напомнить»: сначала объясняющий диалог,
затем системный запрос. Отказ не ломает приложение; после постоянного отказа предлагается
«Открыть настройки». После выдачи разрешения напоминание приходит в канал `reminders`:

```bash
$ adb shell dumpsys notification --noredact | grep 'pkg=edu.androidsec.notes'
NotificationRecord(... pkg=edu.androidsec.notes ... id=1 ...
  Notification(channel=reminders ... flags=AUTO_CANCEL ... actions=1 ...))
```

В шторке — уведомление «Напоминание» с текстом заметки и кнопкой «Готово». Нажатие на
уведомление открывает заметку: это явный `PendingIntent.getActivity` на `MainActivity` с
`notes://note/<id>`. Кнопка «Готово» отправляет явный broadcast на закрытый ресивер:

```bash
$ adb logcat -d | grep ReminderActionReceiver
... I ReminderActionReceiver: DONE received for note 1
```

Снаружи ресивер недоступен, потому что `android:exported="false"`:

```bash
$ adb shell am broadcast -n edu.androidsec.notes/.reminder.ReminderActionReceiver \
    -a edu.androidsec.notes.action.DONE --el edu.androidsec.notes.extra.NOTE_ID 1
Broadcasting: Intent { act=edu.androidsec.notes.action.DONE ... cmp=edu.androidsec.notes/.reminder.ReminderActionReceiver ... }
Broadcast completed: result=0
$ adb logcat -d | grep ReminderActionReceiver
<строк ReminderActionReceiver нет>
```

```bash
$ bash scripts/check.sh closed
PASS  am broadcast (явный и в пакет): ресивер не вызывался
```

Оба `PendingIntent` (`getActivity` и `getBroadcast`) созданы с явным компонентом и
`FLAG_IMMUTABLE`: чужое приложение не подменит ни компонент, ни extras.

### Пункт 5. FileProvider

«Поделиться файлом» пишет заметку в `cacheDir/exports/1.txt` и отдаёт её как `content://`
через FileProvider с временным правом чтения только на этот URI:

```bash
$ adb shell dumpsys window | grep mCurrentFocus
mCurrentFocus=Window{... u0 com.android.intentresolver/com.android.intentresolver.ChooserActivityLauncher}
```

В chooser виден один вложенный файл `1.txt` (MIME `text/plain`). Прямой доступ снаружи
запрещён, так как провайдер не экспортирован:

```bash
$ adb shell content read --uri content://edu.androidsec.notes.files/exports/1.txt
Error while accessing provider:edu.androidsec.notes.files
java.lang.SecurityException: Permission Denial: opening provider
androidx.core.content.FileProvider from (null) (pid=..., uid=2000)
that is not exported from UID ...
```

`res/xml/file_paths.xml` отдаёт ровно один каталог — `cache-path` `exports/`;
`android:grantUriPermissions="true"`. `file://`-ссылки другим приложениям не уходят.

### Пункт 6. TitlesProvider и signature-разрешение

Провайдер `content://edu.androidsec.notes.provider/notes` отдаёт только `_id` и `title` из Room
и не поддерживает запись. Для shell (uid 2000) он закрыт:

```bash
$ adb shell content query --uri content://edu.androidsec.notes.provider/notes
Error while accessing provider:edu.androidsec.notes.provider
java.lang.SecurityException: Permission Denial: opening provider
edu.androidsec.notes.provider.TitlesProvider from (null) (pid=..., uid=2000) requires
edu.androidsec.notes.permission.READ_NOTES or edu.androidsec.notes.permission.READ_NOTES
```

Клиент с той же debug-подписью получает signature-разрешение и видит заголовки:

```
Разрешение READ_NOTES: выдано
Подпись совпадает с «Заметками»
Заголовки заметок
1. Подготовиться к защите ЛР2
2. Прочитать лекцию 6
3. Список покупок
```

Клиент, подписанный другим ключом (`CN=Other, O=Test, C=RU`), разрешение не получает:

```
Разрешение READ_NOTES: не выдано
Подпись НЕ совпадает с «Заметками»
Ошибка
SecurityException: Permission Denial: opening provider
edu.androidsec.notes.provider.TitlesProvider from ProcessRecord{...}
(pid=..., uid=...) requires edu.androidsec.notes.permission.READ_NOTES ...
```

Как собрать такого клиента — в следующем разделе. Провайдер защищён `android:permission`
целиком (а не только `readPermission`), поэтому `insert`/`update`/`delete` тоже закрыты:

```bash
$ bash scripts/check.sh provider
PASS  content query от shell отклонён (SecurityException)
PASS  content insert отклонён
PASS  content delete отклонён
ИТОГО: PASS=3 FAIL=0
```

### Итоговый прогон

```bash
$ bash scripts/check.sh all
...
ИТОГО: PASS=18 FAIL=0
```

## Бонус: App Links

Ссылка `https://jeywoods.github.io/note/<id>` открывает ту же заметку, что и
`notes://note/<id>`. Домен проверяется системой: при установке Android скачивает
`https://jeywoods.github.io/.well-known/assetlinks.json` и сверяет имя пакета и подпись APK.

### Файл `assetlinks.json`

Он лежит в отдельном репозитории `Jeywoods.github.io`, потому что по спецификации файл
должен находиться в корне домена, а не в подкаталоге проекта. В корне этого репозитория
обязателен пустой `.nojekyll`: иначе GitHub Pages прогоняет сайт через Jekyll и выбрасывает
каталог `.well-known`, потому что его имя начинается с точки.

```json
[
  {
    "relation": ["delegate_permission/common.handle_all_urls"],
    "target": {
      "namespace": "android_app",
      "package_name": "edu.androidsec.notes",
      "sha256_cert_fingerprints": [
        "9A:3C:CF:53:4D:7F:7C:F3:FD:1F:C1:0D:4E:BE:12:C7:6D:93:0D:72:A3:A0:2C:C9:1D:B4:F9:CE:84:95:0E:50"
      ]
    }
  }
]
```

Это отпечаток debug-ключа (`~/.android/debug.keystore`). Если собрать приложение на другой
машине, отпечаток будет другим: его нужно заменить в `assetlinks.json` и повторить
`adb shell pm verify-app-links --re-verify edu.androidsec.notes`.

### Публикация

```bash
$ curl -s -D - -o NUL https://jeywoods.github.io/.well-known/assetlinks.json
HTTP/1.1 200 OK
Content-Length: 328
Content-Type: application/json; charset=utf-8
Last-Modified: Fri, 04 Dec 2026 14:07:06 GMT
```

### Верификация на устройстве

```bash
$ adb shell pm get-app-links edu.androidsec.notes
  edu.androidsec.notes:
    ID: 983fc8e5-2652-4dc6-8304-db16e094b4bc
    Signatures: [9A:3C:CF:53:4D:7F:7C:F3:FD:1F:C1:0D:4E:BE:12:C7:6D:93:0D:72:A3:A0:2C:C9:1D:B4:F9:CE:84:95:0E:50]
    Domain verification state:
      jeywoods.github.io: verified
```

### Проверка ссылки

```bash
$ adb shell am start -W -a android.intent.action.VIEW \
    -c android.intent.category.BROWSABLE -d https://jeywoods.github.io/note/1
Starting: Intent { act=android.intent.action.VIEW cat=[android.intent.category.BROWSABLE] dat=https://jeywoods.github.io/... }
Status: ok
LaunchState: COLD
Activity: edu.androidsec.notes/.MainActivity
```

В редакторе открывается заметка «Подготовиться к защите ЛР2». Ссылка
`https://jeywoods.github.io/note/999999` показывает «Заметка не найдена», а
`https://jeywoods.github.io/note/abc` — сообщение о некорректной ссылке. В logcat нет
`FATAL EXCEPTION`. Старая схема `notes://note/<id>` продолжает работать.

### Манифест

```xml
<intent-filter android:autoVerify="true">
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data
        android:scheme="https"
        android:host="jeywoods.github.io"
        android:pathPrefix="/note/" />
</intent-filter>
```

Разбор обоих видов ссылок — в `NoteDeepLink.parse()`: для https проверяется, что первый
сегмент пути равен `note`, а id — положительный `Long`.

## Клиент с другим ключом

По умолчанию оба модуля подписываются debug-ключом Android Studio
(`~/.android/debug.keystore`), поэтому у вас клиент видит заголовки. Преподаватель соберёт
тот же модуль своим ключом и должен увидеть `SecurityException`. Проверьте это сами:

```bash
keytool -genkeypair -keystore other.jks -storepass other123 -keypass other123 -alias other -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Other, O=Test, C=RU"
./gradlew :client:assembleDebug -Psigning.storeFile=/абсолютный/путь/other.jks -Psigning.storePassword=other123 -Psigning.keyAlias=other -Psigning.keyPassword=other123
adb uninstall edu.androidsec.notes.client
adb install client/build/outputs/apk/debug/client-debug.apk
```

Вместо `-P` можно положить те же четыре параметра в `client/signing.properties`
(файл в `.gitignore`). Удалять установленный клиент перед установкой обязательно: подпись
изменилась, а обновление поверх старой подписи система не разрешает. Чтобы вернуть
debug-подпись — собрать без параметров и снова `uninstall` + `install`.

## Флоу работы

- Создайте свой репозиторий из ветки `starter` (fork или `git clone` + `git push` в свой
  remote) и работайте в нём. **История ветки `starter` должна сохраниться**: не пересоздавайте
  репозиторий и не схлопывайте коммиты заготовки — по истории видно, что именно сделали вы.
- Ссылку на репозиторий загрузите в Moodle до дедлайна. В README своего репозитория добавьте
  раздел с командами adb и их выводом для пунктов 3–6.
- Не коммитьте `local.properties`, ключи (`*.jks`) и `client/signing.properties`.
