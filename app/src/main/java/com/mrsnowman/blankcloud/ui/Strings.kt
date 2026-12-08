package com.mrsnowman.blankcloud.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Interface language, switchable inside the app: ru · uk · en. */
object Lang {
    val codes = listOf("ru", "uk", "en")
    val names = listOf("Русский", "Українська", "English")
    var index by mutableStateOf(2)

    fun set(code: String) { index = codes.indexOf(code).takeIf { it >= 0 } ?: 2 }
    fun system(): String = java.util.Locale.getDefault().language.let { if (it in codes) it else if (it == "be" || it == "kk") "ru" else "en" }
}

fun S(key: String): String = strings[key]?.get(Lang.index) ?: key
fun S(key: String, vararg a: Any?): String {
    val n = a.firstOrNull() as? Int
    if (key == "tracks" && n != null) { // 1 трек, 2 трека, 5 треков
        val few = n % 10 in 2..4 && n % 100 !in 12..14
        val one = n % 10 == 1 && n % 100 != 11
        return when (Lang.index) {
            0 -> "$n " + if (one) "трек" else if (few) "трека" else "треков"
            1 -> "$n " + if (one) "трек" else if (few) "треки" else "треків"
            else -> "$n " + if (n == 1) "track" else "tracks"
        }
    }
    return S(key).format(*a)
}

private fun t(ru: String, uk: String, en: String) = listOf(ru, uk, en)

private val strings: Map<String, List<String>> = mapOf(
    // tabs
    "tab.home" to t("Музыка", "Музика", "Music"),
    "tab.search" to t("Поиск", "Пошук", "Search"),
    "tab.pc" to t("ПК", "ПК", "PC"),
    "tab.settings" to t("Настройки", "Налаштування", "Settings"),
    // onboarding
    "ob.lang" to t("Выбери язык", "Обери мову", "Choose a language"),
    "ob.hello" to t("Твоя музыка. Твой телефон.", "Твоя музика. Твій телефон.", "Your music. Your phone."),
    "ob.pcTitle" to t("Подключить компьютер?", "Підключити комп'ютер?", "Connect a computer?"),
    "ob.pcText" to t(
        "Если на компьютере стоит BlankCloud, телефон заберёт оттуда ключи и плейлисты — ничего не придётся вводить руками. А ещё станет пультом и караоке-экраном.\n\nНа ПК: Настройки (Z) → «Привязать телефон».",
        "Якщо на комп'ютері стоїть BlankCloud, телефон забере звідти ключі та плейлисти — нічого не доведеться вводити руками. А ще стане пультом і караоке-екраном.\n\nНа ПК: Налаштування (Z) → «Прив'язати телефон».",
        "If BlankCloud runs on your computer, the phone takes its keys and playlists from there — nothing to type by hand. It also becomes a remote and a karaoke screen.\n\nOn the PC: Settings (Z) → \"Link phone\"."),
    "ob.scan" to t("Сканировать QR-код", "Сканувати QR-код", "Scan the QR code"),
    "ob.skip" to t("Позже", "Пізніше", "Later"),
    "ob.next" to t("Дальше", "Далі", "Next"),
    // common
    "ok" to t("Готово", "Готово", "Done"),
    "cancel" to t("Отмена", "Скасувати", "Cancel"),
    "delete" to t("Удалить", "Видалити", "Delete"),
    "rename" to t("Переименовать", "Перейменувати", "Rename"),
    "create" to t("Создать", "Створити", "Create"),
    "name" to t("Название", "Назва", "Name"),
    "tracks" to t("%d треков", "%d треків", "%d tracks"),
    "empty" to t("Пусто", "Порожньо", "Empty"),
    "loading" to t("Загрузка…", "Завантаження…", "Loading…"),
    "error" to t("Ошибка", "Помилка", "Error"),
    "noNet" to t("Нет соединения", "Немає з'єднання", "No connection"),
    // modes
    "mode.online" to t("Онлайн", "Онлайн", "Online"),
    "mode.local" to t("Свои файлы", "Свої файли", "My files"),
    // library
    "lib.playlists" to t("Плейлисты", "Плейлисти", "Playlists"),
    "lib.new" to t("Новый плейлист", "Новий плейлист", "New playlist"),
    "lib.import" to t("Импорт по ссылке", "Імпорт за посиланням", "Import by link"),
    "lib.importHint" to t("Ссылка на плейлист, альбом или канал YouTube / SoundCloud", "Посилання на плейлист, альбом чи канал YouTube / SoundCloud", "Link to a YouTube / SoundCloud playlist, album or channel"),
    "lib.fromPc" to t("Забрать плейлисты с ПК", "Забрати плейлисти з ПК", "Take playlists from the PC"),
    "lib.fromPcDone" to t("С ПК перенесено треков: %d", "З ПК перенесено треків: %d", "Tracks brought from the PC: %d"),
    "lib.emptyList" to t("Здесь пока пусто. Найди трек в поиске и добавь его сюда.", "Тут поки порожньо. Знайди трек у пошуку й додай його сюди.", "Nothing here yet. Find a track in the search and add it."),
    "lib.imported" to t("Импортировано: %s (%d)", "Імпортовано: %s (%d)", "Imported: %s (%d)"),
    "lib.importing" to t("Импорт… %d", "Імпорт… %d", "Importing… %d"),
    // track menu
    "m.play" to t("Играть", "Грати", "Play"),
    "m.like" to t("В Liked", "У Liked", "Like"),
    "m.unlike" to t("Убрать из Liked", "Прибрати з Liked", "Unlike"),
    "m.add" to t("Добавить в плейлист", "Додати до плейлиста", "Add to playlist"),
    "m.remove" to t("Убрать из плейлиста", "Прибрати з плейлиста", "Remove from playlist"),
    "m.wave" to t("Волна от этого трека", "Хвиля від цього треку", "Wave from this track"),
    "m.download" to t("Скачать на телефон", "Завантажити на телефон", "Download to the phone"),
    "m.downloading" to t("Скачивается… %d%%", "Завантажується… %d%%", "Downloading… %d%%"),
    "m.downloaded" to t("Скачано в «Downloads»: %s", "Завантажено в «Downloads»: %s", "Saved to \"Downloads\": %s"),
    "m.downloadFail" to t("Не удалось скачать: %s", "Не вдалося завантажити: %s", "Download failed: %s"),
    "m.move" to t("Переместить в папку", "Перемістити до папки", "Move to folder"),
    "m.deleteFile" to t("Удалить файл", "Видалити файл", "Delete the file"),
    "m.toPc" to t("Включить на ПК", "Увімкнути на ПК", "Play on the PC"),
    "m.added" to t("Добавлено в «%s»", "Додано до «%s»", "Added to \"%s\""),
    // search
    "s.hint" to t("Трек, артист, альбом…", "Трек, артист, альбом…", "Track, artist, album…"),
    "s.none" to t("Ничего не найдено", "Нічого не знайдено", "Nothing found"),
    "s.start" to t("Ищи музыку на YouTube Music, YouTube и SoundCloud", "Шукай музику на YouTube Music, YouTube та SoundCloud", "Search music on YouTube Music, YouTube and SoundCloud"),
    "s.localHint" to t("Поиск по своим файлам", "Пошук у своїх файлах", "Search your files"),
    // player
    "p.nothing" to t("Ничего не играет", "Нічого не грає", "Nothing is playing"),
    "p.queue" to t("Очередь", "Черга", "Queue"),
    "p.next" to t("Дальше", "Далі", "Up next"),
    "p.before" to t("Было", "Було", "Played"),
    "p.wave" to t("Волна", "Хвиля", "Wave"),
    "p.shuffle" to t("Перемешать", "Перемішати", "Shuffle"),
    "p.rep0" to t("Повтор выкл", "Повтор вимк", "Repeat off"),
    "p.rep1" to t("Повтор списка", "Повтор списку", "Repeat all"),
    "p.rep2" to t("Повтор трека", "Повтор треку", "Repeat one"),
    "p.rep3" to t("Потом похожие", "Потім схожі", "Then similar"),
    "p.karaoke" to t("Караоке", "Караоке", "Karaoke"),
    "p.eq" to t("Эквалайзер", "Еквалайзер", "Equalizer"),
    "p.fail" to t("Не удалось включить: %s", "Не вдалося увімкнути: %s", "Could not play: %s"),
    // karaoke
    "k.search" to t("ищу текст песни…", "шукаю текст пісні…", "looking for the lyrics…"),
    "k.none" to t("текста нет", "тексту немає", "no lyrics"),
    "k.plain" to t("текст без таймкодов", "текст без таймкодів", "lyrics without timing"),
    // equalizer
    "eq.on" to t("Эквалайзер включён", "Еквалайзер увімкнено", "Equalizer on"),
    "eq.bass" to t("Усиление баса", "Підсилення басу", "Bass boost"),
    "eq.na" to t("Эквалайзер недоступен на этом устройстве", "Еквалайзер недоступний на цьому пристрої", "The equalizer is not available on this device"),
    "eq.flat" to t("Ровно", "Рівно", "Flat"),
    "eq.bassP" to t("Бас", "Бас", "Bass"),
    "eq.vocal" to t("Вокал", "Вокал", "Vocal"),
    "eq.treble" to t("Верха", "Верхи", "Treble"),
    "eq.rock" to t("Рок", "Рок", "Rock"),
    "eq.custom" to t("Свой", "Свій", "Custom"),
    // local
    "l.myFolders" to t("Мои папки", "Мої папки", "My folders"),
    "l.onDevice" to t("На телефоне", "На телефоні", "On the phone"),
    "l.newFolder" to t("Новая папка", "Нова папка", "New folder"),
    "l.addFiles" to t("Загрузить музыку", "Завантажити музику", "Add music"),
    "l.added" to t("Добавлено файлов: %d", "Додано файлів: %d", "Files added: %d"),
    "l.perm" to t("Показать музыку с телефона", "Показати музику з телефону", "Show music from the phone"),
    "l.permText" to t("Разреши доступ к аудио — и здесь появятся папки с музыкой, которая уже есть на телефоне.", "Дозволь доступ до аудіо — і тут з'являться папки з музикою, яка вже є на телефоні.", "Allow access to audio and the folders with music already on the phone show up here."),
    "l.emptyFolder" to t("Папка пуста. Нажми «Загрузить музыку» или скачай трек из онлайна.", "Папка порожня. Натисни «Завантажити музику» або завантаж трек з онлайну.", "The folder is empty. Tap \"Add music\" or download a track from online."),
    "l.formats" to t("FLAC · WAV · OGG · Opus · MP3 · AAC — играет как есть, без пережатия", "FLAC · WAV · OGG · Opus · MP3 · AAC — грає як є, без перетискання", "FLAC · WAV · OGG · Opus · MP3 · AAC — played as is, never re-encoded"),
    "l.delFolder" to t("Удалить папку «%s» со всеми файлами?", "Видалити папку «%s» з усіма файлами?", "Delete the folder \"%s\" with all its files?"),
    "l.moved" to t("Перемещено в «%s»", "Переміщено до «%s»", "Moved to \"%s\""),
    // pc link
    "pc.title" to t("Компьютеры", "Комп'ютери", "Computers"),
    "pc.none" to t("Компьютер не подключён", "Комп'ютер не підключено", "No computer connected"),
    "pc.noneText" to t("Открой BlankCloud на ПК → Настройки (Z) → «Привязать телефон» и отсканируй код.", "Відкрий BlankCloud на ПК → Налаштування (Z) → «Прив'язати телефон» і відскануй код.", "Open BlankCloud on the PC → Settings (Z) → \"Link phone\" and scan the code."),
    "pc.how" to t(
        "Как подключить\n1. На ПК открой BlankCloud → Настройки (Z) → «Привязать телефон».\n2. Здесь нажми «Подключить ПК» и наведи камеру на QR-код (или введи код, который написан под ним).\n3. Телефон и ПК должны быть в одной сети Wi-Fi.",
        "Як підключити\n1. На ПК відкрий BlankCloud → Налаштування (Z) → «Прив'язати телефон».\n2. Тут натисни «Підключити ПК» і наведи камеру на QR-код (або введи код, який написано під ним).\n3. Телефон і ПК мають бути в одній мережі Wi-Fi.",
        "How to connect\n1. On the PC open BlankCloud → Settings (Z) → \"Link phone\".\n2. Here tap \"Connect PC\" and point the camera at the QR code (or type the code written under it).\n3. The phone and the PC must be on the same Wi-Fi."),
    "pc.fw" to t(
        "Не подключается? Файрвол на ПК закрывает порт 47823.\nLinux (ufw): sudo ufw allow 47823\nLinux (firewalld): sudo firewall-cmd --add-port=47823/tcp --add-port=47823/udp --permanent && sudo firewall-cmd --reload\nWindows: в окне брандмауэра разреши BlankCloud доступ к частным сетям.",
        "Не підключається? Файрвол на ПК закриває порт 47823.\nLinux (ufw): sudo ufw allow 47823\nLinux (firewalld): sudo firewall-cmd --add-port=47823/tcp --add-port=47823/udp --permanent && sudo firewall-cmd --reload\nWindows: у вікні брандмауера дозволь BlankCloud доступ до приватних мереж.",
        "Does not connect? The PC's firewall is closing port 47823.\nLinux (ufw): sudo ufw allow 47823\nLinux (firewalld): sudo firewall-cmd --add-port=47823/tcp --add-port=47823/udp --permanent && sudo firewall-cmd --reload\nWindows: in the firewall prompt allow BlankCloud on private networks."),
    "pc.add" to t("Подключить ПК", "Підключити ПК", "Connect PC"),
    "pc.code" to t("Ввести код вручную", "Ввести код вручну", "Enter the code by hand"),
    "pc.codeHint" to t("BC:47823:…", "BC:47823:…", "BC:47823:…"),
    "pc.online" to t("на связи", "на зв'язку", "online"),
    "pc.offline" to t("не на связи", "не на зв'язку", "offline"),
    "pc.forget" to t("Забыть", "Забути", "Forget"),
    "pc.linked" to t("Подключено: %s", "Підключено: %s", "Connected: %s"),
    "pc.keys" to t("Ключи API перенесены с ПК", "Ключі API перенесено з ПК", "API keys brought from the PC"),
    "pc.err.code" to t("Это не код BlankCloud", "Це не код BlankCloud", "This is not a BlankCloud code"),
    "pc.err.net" to t("ПК не отвечает. Телефон и компьютер должны быть в одной сети Wi-Fi, а файрвол на ПК — пропускать порт 47823", "ПК не відповідає. Телефон і комп'ютер мають бути в одній мережі Wi-Fi, а файрвол на ПК — пропускати порт 47823", "The PC does not answer. The phone and the computer must be on the same Wi-Fi, and the PC's firewall must allow port 47823"),
    "pc.err.closed" to t("На ПК закрыт экран привязки — открой QR-код заново", "На ПК закрито екран прив'язки — відкрий QR-код знову", "The link screen is closed on the PC — open the QR code again"),
    "pc.err.token" to t("Код устарел — открой QR-код на ПК заново", "Код застарів — відкрий QR-код на ПК знову", "The code is out of date — open the QR code on the PC again"),
    "pc.remote" to t("Пульт", "Пульт", "Remote"),
    "pc.karaoke" to t("Караоке-станция", "Караоке-станція", "Karaoke station"),
    "pc.browse" to t("Плейлисты и поиск", "Плейлисти й пошук", "Playlists and search"),
    "pc.searchPc" to t("Искать на ПК…", "Шукати на ПК…", "Search on the PC…"),
    "pc.idle" to t("На ПК ничего не играет", "На ПК нічого не грає", "Nothing is playing on the PC"),
    "pc.took" to t("Продолжаю с компьютера: %s", "Продовжую з комп'ютера: %s", "Continuing from the computer: %s"),
    "pc.waiting" to t("Ищу компьютер в сети…", "Шукаю комп'ютер у мережі…", "Looking for the computer…"),
    "pc.volume" to t("Громкость", "Гучність", "Volume"),
    // settings
    "set.look" to t("ВНЕШНИЙ ВИД", "ЗОВНІШНІЙ ВИГЛЯД", "LOOK"),
    "set.style" to t("Стиль интерфейса", "Стиль інтерфейсу", "Interface style"),
    "set.theme" to t("Тема", "Тема", "Theme"),
    "set.accent" to t("Акцентный цвет (custom)", "Акцентний колір (custom)", "Accent color (custom)"),
    "set.lang" to t("Язык", "Мова", "Language"),
    "set.sound" to t("ЗВУК", "ЗВУК", "SOUND"),
    "set.pcNote" to t("В режиме пульта тема и стиль берутся с компьютера", "У режимі пульта тема й стиль беруться з комп'ютера", "In remote mode the theme and the style come from the computer"),
    "set.keys" to t("КЛЮЧИ", "КЛЮЧІ", "KEYS"),
    "set.yt" to t("YouTube API key", "YouTube API key", "YouTube API key"),
    "set.sc" to t("SoundCloud client id", "SoundCloud client id", "SoundCloud client id"),
    "set.keysNote" to t("Не обязательны: поиск и воспроизведение работают и без них. Подтягиваются с ПК при подключении.", "Не обов'язкові: пошук і відтворення працюють і без них. Підтягуються з ПК під час підключення.", "Optional: search and playback work without them. They come from the PC when you connect."),
    "set.about" to t("О ПРИЛОЖЕНИИ", "ПРО ЗАСТОСУНОК", "ABOUT"),
    "set.version" to t("Версия", "Версія", "Version"),
    "set.set" to t("задан", "задано", "set"),
    "set.unset" to t("не задан", "не задано", "not set"),
)
