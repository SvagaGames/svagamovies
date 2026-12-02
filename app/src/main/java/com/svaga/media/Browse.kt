package com.svaga.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject

// ======================= Home =======================

@Composable
fun HomeScreen(vm: Vm) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo(Modifier.weight(1f), size = 15.sp)
            if (!Config.BOOKS) IconBtn(Icons.Filled.CalendarMonth, { vm.open(Route.Calendar) })
            Spacer(Modifier.width(8.dp))
            IconBtn(Icons.Filled.Refresh, { vm.loadHome(); vm.refreshLibrary() })
        }
        val now = vm.library.filter { it.status == "playing" }
        if (now.isNotEmpty()) {
            SectionHeader(Config.statusName("playing"), Modifier.padding(horizontal = 16.dp), count = now.size)
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(now, key = { it.itemId }) { e -> ContinueTile(e, vm) }
            }
            Spacer(Modifier.height(18.dp))
        }
        vm.goal?.let { g -> if (g.target != null) GoalCard(vm, g, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
        if (!Config.BOOKS && vm.premieres.isNotEmpty()) {
            SectionHeader(tr("Скоро в твоём списке", "Coming up in your list"), Modifier.padding(horizontal = 16.dp), onMore = { vm.open(Route.Calendar) })
            vm.premieres.take(3).forEach { p -> PremiereRow(p, vm) }
            Spacer(Modifier.height(14.dp))
        }
        if (!vm.catalogReady) {
            SvCard(Modifier.fillMaxWidth().padding(16.dp)) {
                Body(Config.catalogMissing, color = Muted, size = 14.sp)
                Spacer(Modifier.height(10.dp))
                SvButton(tr("Добавить вручную", "Add by hand"), { vm.open(Route.AddCustom) }, icon = Icons.Filled.Add)
            }
        }
        if (vm.homeError && vm.sections.isEmpty()) ErrorState(tr("Не удалось загрузить подборки", "Couldn't load the picks"), { vm.loadHome() })
        if (vm.sections.isEmpty() && !vm.homeError && vm.catalogReady) {
            if (!vm.homeLoaded) LoadingBox(Modifier.fillMaxWidth().height(200.dp))
            else EmptyState(tr("Подборки сейчас недоступны", "Picks are unavailable right now"),
                hint = tr("Каталог не ответил. Поиск и твой список работают — попробуй обновить позже.", "The catalogue didn't answer. Search and your list still work: try refreshing later."),
                action = tr("К поиску", "Go to search"), onAction = { vm.select(Tab.SEARCH) })
        }
        vm.sections.forEach { s -> PosterRow(s.title, s.items, vm) }
        val backlog = vm.library.filter { it.status == "backlog" }.shuffled(java.util.Random(java.time.LocalDate.now().toEpochDay())).take(1)
        backlog.firstOrNull()?.let { e ->
            SectionHeader(if (Config.BOOKS) tr("Что почитать сегодня?", "What to read today?") else tr("Что посмотреть сегодня?", "What to watch today?"), Modifier.padding(horizontal = 16.dp))
            EntryRow(e, vm)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ContinueTile(e: Entry, vm: Vm) {
    val total = e.total ?: e.size
    Column(Modifier.width(150.dp).clip(RoundedCornerShape(14.dp)).clickable { vm.open(Route.ItemR(e.itemId)) }) {
        Cover(e.cover, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
        Spacer(Modifier.height(6.dp))
        Text(e.title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (total != null && total > 0 && (Config.BOOKS || e.type == "series")) {
            Spacer(Modifier.height(4.dp))
            ProgressLine(e.progress.toFloat() / total, statusColor("playing"))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption("${e.progress}/$total", Modifier.weight(1f), maxLines = 1)
                Text("+1", color = Cyan, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                    if (e.itemId.startsWith("tv:")) { vm.watchNext(e.itemId); return@clickable }
                    val n = (e.progress + (if (Config.BOOKS) 10 else 1)).coerceAtMost(total)
                    val f = JSONObject().put("progress", n)
                    if (n >= total) f.put("status", "completed")
                    vm.save(e.itemId, f) { vm.toast = if (n >= total) tr("Готово! 🎉", "Done! 🎉") else "${n} / $total" }
                }.padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
fun GoalCard(vm: Vm, g: Goal, modifier: Modifier = Modifier) {
    val t = g.target ?: return
    SvCard(modifier.fillMaxWidth(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎯", fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Body(Config.goalTitle + " ${g.year}", weight = FontWeight.SemiBold, size = 14.sp)
                Caption("${g.done} / $t" + if (g.done >= t) tr(" — цель выполнена!", " — goal reached!") else "")
            }
            Text("${(g.done * 100 / t.coerceAtLeast(1)).coerceAtMost(100)}%", color = Cyan, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        ProgressLine((g.done.toFloat() / t).coerceAtMost(1f), if (g.done >= t) Green else Cyan)
    }
}

@Composable
fun PremiereRow(p: Premiere, vm: Vm) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.open(Route.ItemR(p.id)) }.padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Cover(p.cover, Modifier.width(40.dp).height(60.dp), RoundedCornerShape(8.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Body(p.title, weight = FontWeight.SemiBold, size = 14.sp, maxLines = 1)
            Caption(if (p.kind == "episode") tr("${p.season} сезон, ${p.episode} серия", "Season ${p.season}, episode ${p.episode}") else tr("Премьера", "Premiere"), maxLines = 1)
        }
        Pill(dateRu(p.date), Cyan)
    }
}

// ======================= Search =======================

@Composable
fun SearchScreen(vm: Vm) {
    var q by rememberSaveable { mutableStateOf("") }
    var items by remember { mutableStateOf<List<Card>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(q) {
        if (q.trim().length < 2) { items = emptyList(); err = null; return@LaunchedEffect }
        delay(450)
        busy = true
        try { items = vm.bg { vm.api.search(q.trim()) }; err = null } catch (e: Exception) { err = vm.errorText(e) }
        busy = false
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            H1(tr("Поиск", "Search"))
            Spacer(Modifier.height(12.dp))
            SearchBar(q, { q = it }, Config.searchHint)
        }
        when {
            busy && items.isEmpty() -> LoadingBox(Modifier.fillMaxWidth().height(160.dp))
            err != null -> EmptyState(err!!, hint = tr("Можно добавить вручную", "You can add it by hand"), action = tr("Добавить", "Add"), onAction = { vm.open(Route.AddCustom) })
            q.trim().length >= 2 && items.isEmpty() -> EmptyState(tr("Ничего не нашлось", "Nothing found"),
                hint = tr("Проверь название или добавь вручную", "Check the title or add it by hand"), action = tr("Добавить вручную", "Add by hand"), onAction = { vm.open(Route.AddCustom) })
            items.isEmpty() -> EmptyState(
                if (Config.BOOKS) tr("Найди книгу по названию или автору", "Find a book by title or author") else tr("Найди фильм или сериал", "Find a film or a series"),
                hint = tr("Нет в каталоге — добавь вручную", "Not in the catalogue? Add it by hand"), action = tr("Добавить вручную", "Add by hand"), onAction = { vm.open(Route.AddCustom) })
            else -> LazyVerticalGrid(GridCells.Adaptive(108.dp), contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(items, key = { it.id }) { PosterTile(it, vm, Modifier.fillMaxWidth()) }
            }
        }
    }
}

// ======================= Calendar (films and series) =======================

@Composable
fun CalendarScreen(vm: Vm) {
    LaunchedEffect(Unit) { vm.loadHome() }
    LazyColumn(Modifier.fillMaxSize()) {
        item { TopBar(tr("Календарь премьер", "Premiere calendar"), { vm.back() }) }
        item { SectionHeader(tr("Из твоего списка", "From your list"), Modifier.padding(horizontal = 16.dp), count = vm.premieres.size) }
        if (vm.premieres.isEmpty()) item {
            Caption(tr("Добавь сериалы в «Смотрю» или фильмы в «Буду смотреть» — здесь появятся даты новых серий и премьер.",
                "Add series to Watching or films to the Watchlist: new episodes and premieres show up here."), Modifier.padding(horizontal = 16.dp))
        }
        items(vm.premieres, key = { "p" + it.id + it.date }) { PremiereRow(it, vm) }
        item { Spacer(Modifier.height(16.dp)); SectionHeader(tr("Скоро в кино", "Coming to cinemas"), Modifier.padding(horizontal = 16.dp)) }
        items(vm.upcoming, key = { "u" + it.id }) { c ->
            PremiereRow(Premiere(c.id, c.title, c.cover, c.date ?: "", "premiere", 0, 0), vm)
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ======================= Add by hand =======================

@Composable
fun AddCustomScreen(vm: Vm) {
    var title by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var size by remember { mutableStateOf("") }
    var people by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var series by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(tr("Добавить вручную", "Add by hand"), { vm.back() })
        Column(Modifier.padding(16.dp)) {
            if (!Config.BOOKS) {
                Segmented(listOf(tr("Фильм", "Film"), tr("Сериал", "Series")), if (series) 1 else 0, { series = it == 1 })
                Spacer(Modifier.height(12.dp))
            }
            SvField(title, { title = it.take(200) }, tr("Название", "Title"), Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            SvField(people, { people = it.take(200) }, Config.peopleLabel, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row {
                SvField(year, { year = it.filter(Char::isDigit).take(4) }, tr("Год", "Year"), Modifier.weight(1f), keyboard = KeyboardType.Number)
                Spacer(Modifier.width(10.dp))
                SvField(size, { size = it.filter(Char::isDigit).take(5) },
                    if (Config.BOOKS) tr("Страниц", "Pages") else if (series) tr("Серий", "Episodes") else tr("Минут", "Minutes"),
                    Modifier.weight(1f), keyboard = KeyboardType.Number)
            }
            Spacer(Modifier.height(10.dp))
            SvField(about, { about = it.take(4000) }, tr("Описание (необязательно)", "Description (optional)"), Modifier.fillMaxWidth(), singleLine = false, minLines = 3)
            Spacer(Modifier.height(16.dp))
            SvButton(tr("Добавить", "Add"), {
                busy = true
                vm.io {
                    val c = vm.bg {
                        vm.api.addCustom(title.trim(), year.toIntOrNull(), size.toIntOrNull(),
                            people.split(',').map { it.trim() }.filter { it.isNotBlank() }, if (series) "series" else "movie", about.trim().ifBlank { null })
                    }
                    vm.back()
                    vm.open(Route.ItemR(c.id))
                }
                busy = false
            }, Modifier.fillMaxWidth(), busy = busy, enabled = title.isNotBlank())
            Spacer(Modifier.height(10.dp))
            Caption(tr("Добавленное вручную видно в поиске всем — как в каталоге.", "Items added by hand show up in everyone's search, like the catalogue."))
        }
    }
}
