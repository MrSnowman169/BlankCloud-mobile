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
    "lib.newShort" to t("Новый плейлист", "Новий плейлист", "New playlist"),
    "lib.importShort" to t("Импорт по ссылке", "Імпорт за посиланням", "Import by link"),
    "lib.fromPcShort" to t("Плейлисты с ПК", "Плейлисти з ПК", "Playlists from PC"),
    "lib.noLists" to t("Своих плейлистов пока нет. Создай новый или импортируй по ссылке.", "Власних плейлистів поки немає. Створи новий або імпортуй за посиланням.", "No playlists of your own yet. Create one or import it by a link."),
    "pick.title" to t("Акцентный цвет", "Акцентний колір", "Accent color"),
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
    "m.saved" to t("Скачан — играет без сети", "Завантажено — грає без мережі", "Downloaded — plays offline"),
    "pl.download" to t("Скачать плейлист на телефон", "Завантажити плейлист на телефон", "Download the playlist to the phone"),
    "pl.downloadRest" to t("Докачать остальное: %d", "Докачати решту: %d", "Download the rest: %d"),
    "pl.downloading" to t("Скачивается: %d из %d", "Завантажується: %d з %d", "Downloading: %d of %d"),
    "pl.downloadDone" to t("Плейлист «%s» скачан, играет без сети", "Плейлист «%s» завантажено, грає без мережі", "Playlist \"%s\" downloaded, plays offline"),
    "pl.downloadPart" to t("Скачано %d из %d, остальные не удалось", "Завантажено %d з %d, решту не вдалося", "Downloaded %d of %d, the rest failed"),
    "pl.allSaved" to t("Весь плейлист скачан — играет без сети", "Весь плейлист завантажено — грає без мережі", "The whole playlist is downloaded — plays offline"),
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
    "pc.savedLists" to t("Плейлисты с ПК", "Плейлисти з ПК", "Playlists from PC"),
    "pc.receive" to t("Получить новые загрузки", "Отримати нові завантаження", "Receive new downloads"),
    "pc.receiving" to t("Проверяю загрузки на ПК…", "Перевіряю завантаження на ПК…", "Checking downloads on the PC…"),
    "pc.receiveProgress" to t("Перенос треков %d/%d", "Перенесення треків %d/%d", "Transferring tracks %d/%d"),
    "pc.receiveError" to t("Перенос прервался. Нажми «Получить новые загрузки», чтобы продолжить.", "Перенесення перервано. Натисни «Отримати нові завантаження», щоб продовжити.", "Transfer interrupted. Tap Receive new downloads to continue."),
    "pc.receiveNone" to t("Все загрузки уже на телефоне", "Усі завантаження вже на телефоні", "All downloads are already on this phone"),
    "pc.receiveDone" to t("Получено треков %d · плейлистов %d · ошибок %d", "Отримано треків %d · плейлистів %d · помилок %d", "Received %d tracks · %d playlists · %d failed"),
    "pc.none" to t("Компьютер не подключён", "Комп'ютер не підключено", "No computer connected"),
    "pc.noneText" to t("Открой BlankCloud на ПК → Настройки (Z) → «Привязать телефон» и отсканируй код.", "Відкрий BlankCloud на ПК → Налаштування (Z) → «Прив'язати телефон» і відскануй код.", "Open BlankCloud on the PC → Settings (Z) → \"Link phone\" and scan the code."),
    "pc.how" to t(
        "1. На ПК открой BlankCloud → Настройки (Z) → «Привязать телефон».\n2. Здесь нажми «Подключить ПК» и наведи камеру на QR-код (или введи код, который написан под ним).\n3. Телефон и ПК должны быть в одной сети Wi-Fi.",
        "1. На ПК відкрий BlankCloud → Налаштування (Z) → «Прив'язати телефон».\n2. Тут натисни «Підключити ПК» і наведи камеру на QR-код (або введи код, який написано під ним).\n3. Телефон і ПК мають бути в одній мережі Wi-Fi.",
        "1. On the PC open BlankCloud → Settings (Z) → \"Link phone\".\n2. Here tap \"Connect PC\" and point the camera at the QR code (or type the code written under it).\n3. The phone and the PC must be on the same Wi-Fi."),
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
    // kinds of rows and pages
    "kind.all" to t("Всё", "Усе", "All"),
    "kind.songs" to t("Треки", "Треки", "Tracks"),
    "kind.albums" to t("Альбомы", "Альбоми", "Albums"),
    "kind.playlists" to t("Плейлисты", "Плейлисти", "Playlists"),
    "kind.artists" to t("Артисты", "Артисти", "Artists"),
    "kind.artist" to t("Артист", "Артист", "Artist"),
    "kind.album" to t("Альбом", "Альбом", "Album"),
    "kind.playlist" to t("Плейлист", "Плейлист", "Playlist"),
    "sec.songs" to t("Популярное", "Популярне", "Top songs"),
    "sec.albums" to t("Альбомы", "Альбоми", "Albums"),
    "sec.singles" to t("Синглы и EP", "Сингли та EP", "Singles & EPs"),
    "sec.playlists" to t("Плейлисты", "Плейлисти", "Playlists"),
    "sec.featured" to t("Участвует в", "Бере участь у", "Featured on"),
    "sec.similar" to t("Похожие артисты", "Схожі артисти", "Similar artists"),
    "sec.allSongs" to t("Все треки", "Усі треки", "All songs"),
    "b.subs" to t("Слушателей: %s", "Слухачів: %s", "Listeners: %s"),
    "b.noArtist" to t("У этого трека не указан артист", "У цього треку не вказано артиста", "This track has no artist"),
    "b.save" to t("Сохранить в мои плейлисты", "Зберегти до моїх плейлистів", "Save to my playlists"),
    "b.saved" to t("Сохранено: %s", "Збережено: %s", "Saved: %s"),
    "m.artist" to t("Страница артиста", "Сторінка артиста", "Artist page"),
    // a whole playlist
    "pl.send" to t("Отправить на ПК", "Надіслати на ПК", "Send to the PC"),
    "pl.rename" to t("Переименовать", "Перейменувати", "Rename"),
    "pl.delete" to t("Удалить плейлист", "Видалити плейлист", "Delete the playlist"),
    "pl.sent" to t("«%s» отправлен на %s", "«%s» надіслано на %s", "\"%s\" sent to %s"),
    "pl.sendOff" to t("ПК не на связи: открой на нём BlankCloud", "ПК не на зв'язку: відкрий на ньому BlankCloud", "The PC is offline: open BlankCloud on it"),
    "pl.sendFail" to t("ПК не принял плейлист. Обнови BlankCloud на ПК до 2.13", "ПК не прийняв плейлист. Онови BlankCloud на ПК до 2.13", "The PC did not take the playlist. Update BlankCloud on the PC to 2.13"),
    // settings
    "set.sound" to t("Звук", "Звук", "Sound"),
    "set.look" to t("Интерфейс", "Інтерфейс", "Interface"),
    "set.link" to t("Подключение", "Підключення", "Connection"),
    "set.quality" to t("Качество со стриминговых сервисов", "Якість зі стримінгових сервісів", "Streaming quality"),
    "q.high" to t("Высокое", "Висока", "High"),
    "q.medium" to t("Среднее", "Середня", "Medium"),
    "q.low" to t("Экономное", "Економна", "Data saver"),
    "q.high.note" to t("лучшее, что отдаёт сервис (до 256 kbps)", "найкраще, що віддає сервіс (до 256 kbps)", "the best the service gives (up to 256 kbps)"),
    "q.medium.note" to t("около 128 kbps", "близько 128 kbps", "about 128 kbps"),
    "q.low.note" to t("около 50–70 kbps, для слабой сети", "близько 50–70 kbps, для слабкої мережі", "about 50–70 kbps, for a weak network"),
    "set.qualityNote" to t("Скачивание всегда идёт в лучшем качестве. Свои файлы играют как есть.", "Завантаження завжди йде в найкращій якості. Свої файли грають як є.", "Downloads are always in the best quality. Your own files play as they are."),
    "set.boost" to t("Усиление громкости", "Підсилення гучності", "Volume boost"),
    "set.boostNote" to t("Постоянная прибавка поверх громкости телефона, до 200 % — как на ПК. Выше 100 % звук может искажаться.", "Постійна надбавка поверх гучності телефону, до 200 % — як на ПК. Вище 100 % звук може спотворюватися.", "A permanent gain on top of the phone's volume, up to 200 % — like on the PC. Above 100 % the sound may distort."),
    "set.viz" to t("Визуализатор", "Візуалізатор", "Visualizer"),
    "viz.bars" to t("Полоски", "Смужки", "Bars"),
    "viz.mirror" to t("Зеркало", "Дзеркало", "Mirror"),
    "viz.wave" to t("Волна", "Хвиля", "Wave"),
    "viz.dots" to t("Точки", "Точки", "Dots"),
    "viz.orb" to t("Пульсар", "Пульсар", "Pulsar"),
    "viz.off" to t("Выкл", "Вимк", "Off"),
    "set.vizNote" to t("Включи музыку — визуализатор идёт от самого звука", "Увімкни музику — візуалізатор іде від самого звуку", "Play something — the visualizer follows the sound itself"),
    "set.live" to t("Живая обложка", "Жива обкладинка", "Live cover"),
    "set.liveNote" to t("Обложка прыгает под бит", "Обкладинка стрибає під біт", "The cover jumps to the beat"),
    "th.adapted" to t("адаптивная", "адаптивна", "adaptive"),
    "th.custom" to t("своя", "своя", "custom"),
    "th.adaptedNote" to t("Цвет берётся из случайного места обложки, для каждого трека свой — даже на одном альбоме — и плавно перетекает", "Колір береться з випадкового місця обкладинки, для кожного треку свій — навіть на одному альбомі — і плавно перетікає", "The color comes from a random spot of the cover, a new one for every track — even on one album — and flows smoothly"),
    "set.widgets" to t("Виджеты", "Віджети", "Widgets"),
    "wg.auto" to t("Авто", "Авто", "Auto"),
    "wg.style" to t("Стиль виджета", "Стиль віджета", "Widget style"),
    "wg.theme" to t("Цвета виджета", "Кольори віджета", "Widget colors"),
    "wg.note" to t("«Авто» — как в приложении: сменишь стиль или тему, и виджет сменится сам", "«Авто» — як у застосунку: зміниш стиль чи тему, і віджет зміниться сам", "\"Auto\" follows the app: change its style or theme and the widget changes too"),
    "wg.add" to t("Добавить на рабочий стол", "Додати на робочий стіл", "Add to the home screen"),
    "wg.addWide" to t("Широкий", "Широкий", "Wide"),
    "wg.addBig" to t("С большой обложкой", "З великою обкладинкою", "With a big cover"),
    "set.session" to t("Сессия", "Сесія", "Session"),
    "set.reconnect" to t("Переподключиться", "Перепідключитися", "Reconnect"),
    "set.help" to t("Как подключить", "Як підключити", "How to connect"),
    "pc.forgetAsk" to t("Забыть «%s»?", "Забути «%s»?", "Forget \"%s\"?"),
    "set.style" to t("Стиль интерфейса", "Стиль інтерфейсу", "Interface style"),
    "set.theme" to t("Тема", "Тема", "Theme"),
    "set.accent" to t("Свой акцентный цвет", "Свій акцентний колір", "Your accent color"),
    "set.lang" to t("Язык", "Мова", "Language"),
    "rec.title" to t("Рекомендации", "Рекомендації", "Recommendations"),
    "rec.forYou" to t("Для тебя", "Для тебе", "For you"),
    "rec.mayLike" to t("Может понравиться", "Може сподобатися", "You may like"),
    "rec.readOnly" to t("рекомендации не редактируются: треки можно добавить в свои плейлисты", "рекомендації не редагуються: треки можна додати до своїх плейлистів", "recommendations cannot be edited: add tracks to your own playlists"),
    "rec.empty" to t("Послушай несколько треков онлайн (от 30 секунд) — здесь появятся похожие и новые", "Послухай кілька треків онлайн (від 30 секунд) — тут з'являться схожі та нові", "Listen to a few tracks online (30 seconds or more): similar and new ones will appear here"),
    "rec.loading" to t("Подбираю рекомендации…", "Підбираю рекомендації…", "Finding recommendations…"),
    "set.headphones" to t("Наушники", "Навушники", "Headphones"),
    "set.pauseUnplug" to t("Пауза при отключении наушников", "Пауза при відключенні навушників", "Pause when headphones disconnect"),
    "set.pauseUnplugNote" to t("Проводные или Bluetooth. Выключено — музыка продолжит играть из динамика", "Дротові або Bluetooth. Вимкнено — музика гратиме далі з динаміка", "Wired or Bluetooth. Off: the music goes on from the speaker"),
    "set.recs" to t("Рекомендации на главной", "Рекомендації на головній", "Recommendations on the home screen"),
    "set.recsNote" to t("20 треков в стиле последних 20 прослушанных и 20 новых исполнителей. Выключено — история прослушиваний не ведётся", "20 треків у стилі останніх 20 прослуханих і 20 нових виконавців. Вимкнено — історія прослуховувань не ведеться", "20 tracks in the style of your last 20 and 20 by new artists. Off: no listening history is kept"),
    "set.asciiNote" to t("ASCII: интерфейс как в консоли — рамки из символов, моноширинный шрифт, обложка пиксель-артом, как по X на ПК", "ASCII: інтерфейс як у консолі — рамки із символів, моноширинний шрифт, обкладинка піксель-артом, як по X на ПК", "ASCII: the interface of the terminal — frames of characters, a monospace font, the cover as pixel art, like X on the PC"),
    "set.staticNote" to t("Static: как Legacy, но двигается только визуализатор — без анимаций, обложка не крутится, цвета меняются сразу", "Static: як Legacy, але рухається лише візуалізатор — без анімацій, обкладинка не крутиться, кольори змінюються одразу", "Static: like Legacy, but nothing moves but the visualizer — no animations, the cover stays still, colors change at once"),
    "set.pcNote" to t("В режиме пульта тема и стиль берутся с компьютера", "У режимі пульта тема й стиль беруться з комп'ютера", "In remote mode the theme and the style come from the computer"),
    "set.keys" to t("Ключи API", "Ключі API", "API keys"),
    "set.yt" to t("YouTube API key", "YouTube API key", "YouTube API key"),
    "set.sc" to t("SoundCloud client id", "SoundCloud client id", "SoundCloud client id"),
    "set.keysNote" to t("Не обязательны: поиск и воспроизведение работают и без них. Подтягиваются с ПК при подключении.", "Не обов'язкові: пошук і відтворення працюють і без них. Підтягуються з ПК під час підключення.", "Optional: search and playback work without them. They come from the PC when you connect."),
    "set.about" to t("О ПРИЛОЖЕНИИ", "ПРО ЗАСТОСУНОК", "ABOUT"),
    "upd.btn" to t("Обновить приложение", "Оновити застосунок", "Update the app"),
    "upd.new" to t("Вышла версия %s", "Вийшла версія %s", "Version %s is out"),
    "upd.toast" to t("Вышла версия %s — обнови в настройках", "Вийшла версія %s — онови в налаштуваннях", "Version %s is out — update in the settings"),
    "upd.loading" to t("Скачивается… %d%%", "Завантажується… %d%%", "Downloading… %d%%"),
    "upd.fail" to t("Не получилось скачать обновление", "Не вдалося завантажити оновлення", "Could not download the update"),
    "upd.hint" to t("Скачается с GitHub и откроется установщик", "Завантажиться з GitHub і відкриється інсталятор", "Downloads from GitHub and opens the installer"),
    "news.title" to t("Что нового", "Що нового", "What's new"),
    "news.ok" to t("Понятно", "Зрозуміло", "Got it"),
    "set.version" to t("Версия", "Версія", "Version"),
    "set.set" to t("задан", "задано", "set"),
    "set.unset" to t("не задан", "не задано", "not set"),
)


/** How long a list plays: "47 мин", "1 ч 14 мин" ("" when no track knows its length). */
fun durText(tracks: List<com.mrsnowman.blankcloud.data.Track>): String {
    val sec = tracks.filter { it.kind.isEmpty() }.sumOf { it.duration }
    if (sec <= 0) return ""
    val h = sec / 3600
    val m = (sec % 3600 + 30) / 60
    val (hh, mm) = when (Lang.index) { 0 -> "ч" to "мин"; 1 -> "год" to "хв"; else -> "h" to "min" }
    return if (h > 0) "$h $hh ${m.coerceAtMost(59)} $mm" else "${m.coerceAtLeast(1)} $mm"
}

/** "13 треков · 1 ч 14 мин": what stands under the name of every playlist and album. */
fun listInfo(tracks: List<com.mrsnowman.blankcloud.data.Track>): String {
    val n = tracks.count { it.kind.isEmpty() }
    return listOf(S("tracks", n), durText(tracks)).filter { it.isNotEmpty() }.joinToString(" · ")
}
