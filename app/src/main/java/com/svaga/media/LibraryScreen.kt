package com.svaga.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LibraryScreen(vm: Vm) {
    var filter by rememberSaveable { mutableStateOf("playing") }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var newShelf by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshLibrary(); vm.refreshShelves() }
    val all = vm.library
    val list = remember(all, filter, sort, query) {
        val base = when (filter) {
            "all" -> all.filter { it.status != null || it.favorite }
            "fav" -> all.filter { it.favorite }
            "shelves" -> emptyList()
            else -> all.filter { it.status == filter }
        }.filter { query.isBlank() || it.title.contains(query, true) || it.people.any { p -> p.contains(query, true) } }
        when (sort) {
            1 -> base.sortedBy { it.title.lowercase() }
            2 -> base.sortedWith(compareByDescending<Entry> { it.rating ?: 0 }.thenByDescending { it.updatedAt ?: "" })
            3 -> base.sortedByDescending { it.year ?: 0 }
            else -> base.sortedByDescending { it.updatedAt ?: "" }
        }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                H1(tr("Моё", "Mine"), Modifier.weight(1f))
                IconBtn(Icons.Filled.Sort, { sort = (sort + 1) % 4; vm.toast = listOf(tr("По дате изменения", "By last change"), tr("По названию", "By title"), tr("По оценке", "By rating"), tr("По году", "By year"))[sort] })
                Spacer(Modifier.width(8.dp))
                IconBtn(Icons.Filled.Add, { vm.open(Route.AddCustom) })
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (STATUS_ORDER + listOf("fav", "all")).forEach { st ->
                    val n = when (st) { "all" -> all.count { it.status != null || it.favorite }; "fav" -> all.count { it.favorite }; else -> all.count { it.status == st } }
                    SvChip(Config.statusName(st), filter == st, { filter = st }, accent = statusColor(st), count = n, icon = statusIcon(st))
                }
                SvChip(if (Config.BOOKS) tr("Полки", "Shelves") else tr("Подборки", "Collections"), filter == "shelves", { filter = "shelves" }, count = vm.shelves.size)
            }
            Spacer(Modifier.height(10.dp))
        }
        if (filter == "shelves") {
            item {
                Caption(if (Config.BOOKS) tr("Свои полки: «Летом», «Подарить», «Перечитать»…", "Your own shelves: Summer, To gift, Re-read…")
                    else tr("Свои подборки: «На вечер с семьёй», «Новогоднее», «Пересмотреть»…", "Your own collections: Family night, New Year, Re-watch…"), Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(8.dp))
                SvButton(tr("Создать", "Create"), { newShelf = true }, Modifier.padding(horizontal = 16.dp), icon = Icons.Filled.Add, kind = BtnKind.Secondary)
                Spacer(Modifier.height(8.dp))
            }
            items(vm.shelves, key = { it.id }) { s ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.open(Route.ShelfR(s.id)) }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(s.emoji, fontSize = 24.sp)
                    Spacer(Modifier.width(12.dp))
                    Body(s.name, Modifier.weight(1f), weight = FontWeight.SemiBold)
                    Caption("${s.count}")
                }
            }
        } else {
            item {
                if (all.size > 8) {
                    SearchBar(query, { query = it }, tr("Найти в своём списке", "Find in my list"), Modifier.padding(horizontal = 16.dp))
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (list.isEmpty()) item {
                if (!vm.libraryLoaded) LoadingBox(Modifier.fillMaxWidth().height(160.dp))
                else EmptyState(tr("Здесь пока пусто", "Nothing here yet"), hint = tr("Найди что-нибудь в поиске и добавь в список", "Find something in search and add it"),
                    action = tr("К поиску", "Go to search"), onAction = { vm.select(Tab.SEARCH) })
            }
            items(list, key = { it.itemId }) { e -> EntryRow(e, vm) }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    if (newShelf) {
        var name by remember { mutableStateOf("") }
        var emoji by remember { mutableStateOf(Config.ITEM_EMOJI) }
        AlertDialog(onDismissRequest = { newShelf = false }, containerColor = Panel,
            title = { Text(if (Config.BOOKS) tr("Новая полка", "New shelf") else tr("Новая подборка", "New collection"), color = Ink) },
            text = {
                Column {
                    SvField(name, { name = it.take(60) }, tr("Название", "Name"), Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(Config.ITEM_EMOJI, "❤️", "⭐", "🎄", "🏖️", "🎁", "🔁", "👨‍👩‍👧").forEach { e ->
                            Text(e, fontSize = 22.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { emoji = e }
                                .then(if (emoji == e) Modifier.padding(2.dp) else Modifier).padding(4.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton({ newShelf = false; vm.io { vm.bg { vm.api.addShelf(name.trim(), emoji) }; vm.refreshShelves() } }, enabled = name.isNotBlank()) {
                    Text(tr("Создать", "Create"), color = Cyan)
                }
            },
            dismissButton = { TextButton({ newShelf = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
        )
    }
}

@Composable
fun ShelfScreen(vm: Vm, id: String) {
    val s = vm.shelves.firstOrNull { it.id == id }
    var confirm by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            TopBar((s?.emoji ?: "") + " " + (s?.name ?: ""), { vm.back() }, actions = { IconBtn(Icons.Filled.Delete, { confirm = true }, tint = Red) })
        }
        val entries = s?.items.orEmpty().mapNotNull { iid -> vm.entryOf(iid) }
        val missing = s?.items.orEmpty().filter { iid -> vm.entryOf(iid) == null }
        if (entries.isEmpty() && missing.isEmpty()) item {
            EmptyState(tr("Пока пусто", "Empty so far"), hint = tr("Добавляй сюда со страницы фильма или книги кнопкой «Подборки».", "Add things here from an item page with the Collections button."))
        }
        items(entries, key = { it.itemId }) { e -> EntryRow(e, vm) }
        items(missing, key = { it }) { iid ->
            Row(Modifier.fillMaxWidth().clickable { vm.open(Route.ItemR(iid)) }.padding(16.dp)) { Body(tr("Открыть ", "Open ") + iid, color = Muted, size = 14.sp) }
        }
    }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false }, containerColor = Panel,
            title = { Text(tr("Удалить подборку?", "Delete the collection?"), color = Ink) },
            text = { Body(tr("Сами фильмы и книги останутся в твоём списке.", "The items stay in your list."), color = Muted) },
            confirmButton = { TextButton({ confirm = false; vm.io { vm.bg { vm.api.deleteShelf(id) }; vm.refreshShelves(); vm.back() } }) { Text(tr("Удалить", "Delete"), color = Red) } },
            dismissButton = { TextButton({ confirm = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
        )
    }
}
