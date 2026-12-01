package com.svaga.media

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

// ======================= achievements (worked out on the phone from the library) =======================

data class Ach(val code: String, val emoji: String, val name: String, val about: String, val have: Int, val need: Int) {
    val done get() = have >= need
}

fun achievements(vm: Vm): List<Ach> {
    val lib = vm.library
    val done = lib.filter { it.status == "completed" }
    val genres = done.flatMap { it.genres }.toSet().size
    val people = done.flatMap { it.people.take(1) }.toSet().size
    val year = LocalDate.now().year
    val g = vm.goal
    val common = listOf(
        Ach("first", "🌱", tr("Первый шаг", "First step"), tr("Добавь первое в список", "Add your first item"), lib.size, 1),
        Ach("done1", "✅", tr("Начало положено", "Off we go"), tr("Заверши 1", "Finish 1"), done.size, 1),
        Ach("done10", "🔟", tr("Десятка", "Ten"), tr("Заверши 10", "Finish 10"), done.size, 10),
        Ach("done50", "🏅", tr("Полсотни", "Fifty"), tr("Заверши 50", "Finish 50"), done.size, 50),
        Ach("done100", "💯", tr("Сотня", "Hundred"), tr("Заверши 100", "Finish 100"), done.size, 100),
        Ach("done250", "👑", tr("Легенда", "Legend"), tr("Заверши 250", "Finish 250"), done.size, 250),
        Ach("critic10", "⭐", tr("Критик", "Critic"), tr("Поставь 10 оценок", "Rate 10"), lib.count { it.rating != null }, 10),
        Ach("critic100", "🌟", tr("Главный критик", "Chief critic"), tr("Поставь 100 оценок", "Rate 100"), lib.count { it.rating != null }, 100),
        Ach("review1", "✍️", tr("Голос", "A voice"), tr("Напиши отзыв", "Write a review"), vm.myReviews, 1),
        Ach("review10", "📰", tr("Обозреватель", "Columnist"), tr("Напиши 10 отзывов", "Write 10 reviews"), vm.myReviews, 10),
        Ach("genres5", "🎨", tr("Разносторонний", "All-rounder"), tr("Заверши в 5 разных жанрах", "Finish 5 different genres"), genres, 5),
        Ach("genres15", "🧭", tr("Исследователь жанров", "Genre explorer"), tr("Заверши в 15 разных жанрах", "Finish 15 different genres"), genres, 15),
        Ach("fav10", "❤️", tr("Любимое", "Favourites"), tr("10 в избранном", "10 favourites"), lib.count { it.favorite }, 10),
        Ach("shelves3", "🗂️", tr("Хранитель полок", "Shelf keeper"), tr("Создай 3 подборки", "Make 3 collections"), vm.shelves.size, 3),
        Ach("friend", "🤝", tr("Вместе веселее", "Better together"), tr("Добавь друга", "Add a friend"), vm.friendsCount, 1),
        Ach("goal", "🎯", tr("Цель достигнута", "Goal reached"), tr("Выполни цель года", "Reach the yearly goal"), if (g?.target != null && g.done >= g.target) 1 else 0, 1),
        Ach("now", "🆕", tr("В курсе", "Up to date"), tr("Заверши новинку этого года", "Finish something from this year"), done.count { it.year == year }, 1),
        Ach("classic", "🏛️", tr("Классика", "Classic"), tr("Заверши то, что вышло до 1970", "Finish something from before 1970"), done.count { (it.year ?: 9999) < 1970 }, 1),
    )
    val special = if (Config.BOOKS) {
        val pages = done.sumOf { it.size ?: it.progress }
        listOf(
            Ach("pages10k", "📚", tr("10 000 страниц", "10,000 pages"), tr("Прочитай 10 000 страниц", "Read 10,000 pages"), pages, 10_000),
            Ach("pages50k", "🏔️", tr("Книжная гора", "Book mountain"), tr("Прочитай 50 000 страниц", "Read 50,000 pages"), pages, 50_000),
            Ach("thick", "🧱", tr("Кирпич", "Doorstopper"), tr("Прочитай книгу от 700 страниц", "Read a 700+ page book"), done.count { (it.size ?: 0) >= 700 }, 1),
            Ach("authors10", "🖋️", tr("Знаток авторов", "Author connoisseur"), tr("Книги 10 разных авторов", "Books by 10 authors"), people, 10),
        )
    } else {
        val hours = done.sumOf { Config.hours(it.type, it.size, it.progress) }.toInt()
        listOf(
            Ach("hours100", "⏱️", tr("100 часов", "100 hours"), tr("Посмотри 100 часов", "Watch 100 hours"), hours, 100),
            Ach("hours1000", "🛋️", tr("Тысяча часов", "Thousand hours"), tr("Посмотри 1000 часов", "Watch 1,000 hours"), hours, 1000),
            Ach("series5", "📺", tr("Сериаломан", "Bingewatcher"), tr("Досмотри 5 сериалов", "Finish 5 series"), done.count { it.type == "series" }, 5),
            Ach("marathon", "🏃", tr("Марафон", "Marathon"), tr("Досмотри сериал от 100 серий", "Finish a 100+ episode series"), done.count { it.type == "series" && (it.size ?: 0) >= 100 }, 1),
            Ach("directors10", "🎬", tr("Синефил", "Cinephile"), tr("Фильмы 10 разных режиссёров", "Films by 10 directors"), people, 10),
        )
    }
    return common + special
}

// ======================= profile =======================

@Composable
fun ProfileScreen(vm: Vm) {
    val me = vm.me
    var goalDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshGoal() }
    val lib = vm.library
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            H1(tr("Профиль", "Profile"), Modifier.weight(1f))
            IconBtn(Icons.Filled.Settings, { vm.open(Route.Settings) })
        }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(me?.id ?: "", me?.avatarVersion ?: 0, me?.name ?: "?", 68.dp, ring = true)
            Spacer(Modifier.width(14.dp))
            Column {
                H2(me?.name ?: vm.api.name ?: "")
                if (me?.creator == true) Pill(tr("Создатель", "Creator"), Amber, filled = true)
                Caption(tr("Аватар и имя меняются в Svaga Archive", "Change avatar and name in Svaga Archive"))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            STATUS_ORDER.take(3).forEach { st -> StatusTile(st, lib.count { it.status == st }, Modifier.weight(1f)) { vm.select(Tab.LIBRARY) } }
        }
        Spacer(Modifier.height(12.dp))
        val g = vm.goal
        if (g?.target != null) GoalCard(vm, g, Modifier.padding(horizontal = 16.dp).let { it })
        SvButton(if (g?.target == null) tr("Поставить цель на ${LocalDate.now().year}", "Set a goal for ${LocalDate.now().year}") else tr("Изменить цель", "Change the goal"),
            { goalDialog = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), kind = BtnKind.Secondary, icon = Icons.Filled.Flag)
        Spacer(Modifier.height(8.dp))
        val achs = achievements(vm)
        SettingRow(Icons.Filled.EmojiEvents, tr("Достижения", "Achievements"), value = "${achs.count { it.done }} / ${achs.size}", tint = Amber, onClick = { vm.open(Route.Achievements) })
        SettingRow(Icons.Filled.BarChart, tr("Статистика", "Statistics"), tint = Cyan, onClick = { vm.open(Route.Stats) })
        SettingRow(Icons.Filled.People, tr("Друзья", "Friends"), value = "${vm.friendsCount}", tint = Green, onClick = { vm.open(Route.Friends) })
        if (!Config.BOOKS) SettingRow(Icons.Filled.CalendarMonth, tr("Календарь премьер", "Premiere calendar"), tint = Purple, onClick = { vm.open(Route.Calendar) })
        SettingRow(Icons.Filled.Settings, tr("Настройки", "Settings"), onClick = { vm.open(Route.Settings) })
        Spacer(Modifier.height(24.dp))
    }
    if (goalDialog) {
        var t by remember { mutableStateOf(g?.target?.toString() ?: "") }
        AlertDialog(onDismissRequest = { goalDialog = false }, containerColor = Panel,
            title = { Text(Config.goalTitle, color = Ink) },
            text = {
                Column {
                    Body(if (Config.BOOKS) tr("Сколько книг прочитать в этом году?", "How many books this year?") else tr("Сколько фильмов и сериалов посмотреть в этом году?", "How many films and series this year?"), color = Muted, size = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    SvField(t, { t = it.filter(Char::isDigit).take(4) }, tr("Цель", "Goal"), Modifier.fillMaxWidth(), keyboard = KeyboardType.Number)
                }
            },
            confirmButton = { TextButton({ goalDialog = false; t.toIntOrNull()?.takeIf { it > 0 }?.let { vm.setGoal(it) } }) { Text(tr("Сохранить", "Save"), color = Cyan) } },
            dismissButton = {
                TextButton({ goalDialog = false; if (g?.target != null) vm.setGoal(null) }) { Text(if (g?.target != null) tr("Убрать цель", "Remove") else tr("Отмена", "Cancel"), color = Muted) }
            },
        )
    }
}

@Composable
fun AchievementsScreen(vm: Vm) {
    val list = achievements(vm).sortedByDescending { it.done }
    LazyColumn(Modifier.fillMaxSize()) {
        item { TopBar(tr("Достижения", "Achievements"), { vm.back() }, subtitle = "${list.count { it.done }} / ${list.size}") }
        items(list, key = { it.code }) { a ->
            SvCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), padding = 12.dp, border = if (a.done) Amber else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.emoji, fontSize = 30.sp, modifier = Modifier.width(44.dp).let { if (a.done) it else it })
                    Column(Modifier.weight(1f)) {
                        Body(a.name, weight = FontWeight.SemiBold, color = if (a.done) Ink else Muted)
                        Caption(a.about)
                        if (!a.done) {
                            Spacer(Modifier.height(6.dp))
                            ProgressLine((a.have.toFloat() / a.need).coerceIn(0f, 1f), Cyan)
                            Caption("${a.have.coerceAtMost(a.need)} / ${a.need}")
                        }
                    }
                    if (a.done) Text("✓", color = Green, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ======================= statistics =======================

@Composable
fun StatsScreen(vm: Vm) {
    val lib = vm.library
    val done = lib.filter { it.status == "completed" }
    val year = LocalDate.now().year
    var onlyYear by remember { mutableStateOf(false) }
    val set = if (onlyYear) done.filter { it.finishedAt?.startsWith("$year") == true } else done
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(tr("Статистика", "Statistics"), { vm.back() })
        Segmented(listOf(tr("За всё время", "All time"), "$year"), if (onlyYear) 1 else 0, { onlyYear = it == 1 }, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(12.dp))
        val amount = if (Config.BOOKS) set.sumOf { it.size ?: it.progress } else set.sumOf { Config.hours(it.type, it.size, it.progress) }.toInt()
        val avg = set.mapNotNull { it.rating }.takeIf { it.isNotEmpty() }?.average()
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("${set.size}", Config.statusName("completed"), Modifier.weight(1f), accent = Green)
            StatTile(compact(amount), Config.sizeTotalLabel, Modifier.weight(1f), accent = Cyan)
            StatTile(avg?.let { String.format(Locale.US, "%.1f", it) } ?: "—", tr("средняя оценка", "avg rating"), Modifier.weight(1f), accent = Amber)
        }
        if (!Config.BOOKS) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("${set.count { it.type != "series" }}", tr("фильмов", "films"), Modifier.weight(1f))
                StatTile("${set.count { it.type == "series" }}", tr("сериалов", "series"), Modifier.weight(1f))
                StatTile("${lib.filter { it.type == "series" }.sumOf { it.progress }}", tr("серий всего", "episodes"), Modifier.weight(1f))
            }
        }
        // months of this year
        if (onlyYear) {
            SectionHeader(tr("По месяцам", "By month"), Modifier.padding(horizontal = 16.dp))
            val months = (1..12).map { m -> set.count { it.finishedAt?.startsWith(String.format(Locale.US, "%d-%02d", year, m)) == true } }
            Bars(months, if (RU) listOf("Я", "Ф", "М", "А", "М", "И", "И", "А", "С", "О", "Н", "Д") else listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"))
        } else {
            val years = set.mapNotNull { it.finishedAt?.take(4)?.toIntOrNull() }.groupingBy { it }.eachCount().toSortedMap()
            if (years.size > 1) {
                SectionHeader(tr("По годам", "By year"), Modifier.padding(horizontal = 16.dp))
                Bars(years.values.toList(), years.keys.map { "'" + (it % 100).toString().padStart(2, '0') })
            }
        }
        // ratings
        val rated = set.mapNotNull { it.rating }
        if (rated.isNotEmpty()) {
            SectionHeader(tr("Мои оценки", "My ratings"), Modifier.padding(horizontal = 16.dp))
            Bars((1..10).map { r -> rated.count { it == r } }, (1..10).map { "$it" }, color = Amber)
        }
        TopList(tr("Любимые жанры", "Top genres"), set.flatMap { it.genres }.groupingBy { it }.eachCount())
        TopList(Config.peopleLabel, set.flatMap { it.people.take(1) }.groupingBy { it }.eachCount())
        val decades = set.mapNotNull { it.year }.groupingBy { "${it / 10 * 10}-е" }.eachCount()
        TopList(tr("Десятилетия", "Decades"), decades)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Bars(values: List<Int>, labels: List<String>, color: Color = Cyan) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(130.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { i, v ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (v > 0) Text("$v", color = Muted, fontSize = 10.sp)
                Box(Modifier.fillMaxWidth().height((90f * v / max).dp.coerceAtLeast(2.dp)).clip(RoundedCornerShape(4.dp)).background(if (v > 0) color else Panel2))
                Text(labels.getOrElse(i) { "" }, color = Muted, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun TopList(title: String, counts: Map<String, Int>) {
    val top = counts.entries.sortedByDescending { it.value }.take(6)
    if (top.isEmpty()) return
    SectionHeader(title, Modifier.padding(horizontal = 16.dp))
    val max = top.first().value.coerceAtLeast(1)
    top.forEach { (k, v) ->
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Body(k.replaceFirstChar { it.uppercase() }, Modifier.width(150.dp), size = 14.sp, maxLines = 1)
            ProgressLine(v.toFloat() / max, Purple, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Caption("$v")
        }
    }
    Spacer(Modifier.height(10.dp))
}

// ======================= settings =======================

@Composable
fun SettingsScreen(vm: Vm) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    fun openUrl(u: String) = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(tr("Настройки", "Settings"), { vm.back() })
        SectionHeader(tr("Оформление", "Look"), Modifier.padding(horizontal = 16.dp))
        Segmented(listOf(tr("Как в системе", "System"), tr("Тёмная", "Dark"), tr("Светлая", "Light")),
            listOf("system", "dark", "light").indexOf(ThemeMode.code).coerceAtLeast(0),
            { ThemeMode.save(ctx, listOf("system", "dark", "light")[it]) }, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(16.dp))
        SectionHeader(tr("Аккаунт Svaga ID", "Svaga ID account"), Modifier.padding(horizontal = 16.dp))
        SettingRow(Icons.Filled.AlternateEmail, vm.me?.email ?: vm.api.email ?: "", subtitle = tr("Один аккаунт для всех приложений Svaga", "One account for every Svaga app"))
        SettingRow(Icons.AutoMirrored.Filled.Logout, tr("Выйти", "Sign out"), tint = Red, onClick = { confirm = true })
        Spacer(Modifier.height(16.dp))
        SectionHeader(tr("О приложении", "About"), Modifier.padding(horizontal = 16.dp))
        SettingRow(Icons.Filled.Info, Config.APP, value = BuildConfig.VERSION_NAME)
        if (Updater.selfUpdating) SettingRow(Icons.Filled.SystemUpdate, tr("Проверить обновления", "Check for updates"),
            subtitle = when {
                Updater.checking -> tr("Проверяю…", "Checking…")
                Updater.offer != null -> tr("Есть версия ${Updater.offer!!.version}", "Version ${Updater.offer!!.version} is out")
                Updater.upToDate -> tr("Установлена последняя версия", "You have the latest version")
                Updater.failed -> tr("Не удалось проверить", "Couldn't check")
                else -> null
            }, onClick = { scope.launch { Updater.check(ctx, manual = true) } })
        SettingRow(Icons.Filled.Language, tr("Сайт", "Website"), onClick = { openUrl(Config.SITE) })
        SettingRow(Icons.Filled.PrivacyTip, tr("Политика конфиденциальности", "Privacy policy"), onClick = { openUrl(Config.PRIVACY) })
        SettingRow(Icons.Filled.Apps, tr("Другие приложения Svaga Games", "Other Svaga Games apps"), onClick = { openUrl("https://svagagames.github.io/svaga-archive/") })
        Spacer(Modifier.height(10.dp))
        Caption(if (Config.BOOKS) tr("Данные о книгах: Google Books и Open Library.", "Book data: Google Books and Open Library.")
            else tr("Данные о фильмах и сериалах: TMDB. Этот продукт использует TMDB API, но не одобрен и не сертифицирован TMDB.", "Film and series data: TMDB. This product uses the TMDB API but is not endorsed or certified by TMDB."),
            Modifier.padding(horizontal = 16.dp), maxLines = 4)
        Spacer(Modifier.height(24.dp))
    }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false }, containerColor = Panel,
            title = { Text(tr("Выйти из Svaga ID?", "Sign out of Svaga ID?"), color = Ink) },
            text = { Body(tr("Твой список хранится на сервере и вернётся после входа.", "Your list is kept on the server and comes back when you sign in."), color = Muted) },
            confirmButton = { TextButton({ confirm = false; vm.signOut() }) { Text(tr("Выйти", "Sign out"), color = Red) } },
            dismissButton = { TextButton({ confirm = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
        )
    }
}
