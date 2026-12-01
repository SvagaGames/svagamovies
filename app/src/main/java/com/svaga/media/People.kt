package com.svaga.media

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private fun feedLine(e: FeedEvent): String = when {
    e.status == "completed" && e.rating != null -> tr("${Config.doneVerb} и оценил на ${e.rating}", "${Config.doneVerb} and rated ${e.rating}")
    e.status != null -> Config.statusName(e.status)
    e.rating != null -> tr("оценил на ${e.rating}", "rated ${e.rating}")
    e.favorite -> tr("добавил в избранное", "added to favourites")
    else -> ""
}

@Composable
fun PeopleScreen(vm: Vm) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var feed by remember { mutableStateOf<List<FeedEvent>?>(null) }
    var reviews by remember { mutableStateOf<List<Review>?>(null) }
    var leaders by remember { mutableStateOf<List<Leader>?>(null) }
    LaunchedEffect(tab) {
        runCatching {
            when (tab) {
                0 -> feed = vm.bg { vm.api.feed() }
                1 -> reviews = vm.bg { vm.api.reviews() }
                else -> leaders = vm.bg { vm.api.leaders() }
            }
        }.onFailure { vm.toast = vm.errorText(it) }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                H1(tr("Люди", "People"), Modifier.weight(1f))
                IconBtn(Icons.Filled.PersonAdd, { vm.open(Route.Friends) }, badge = 0)
            }
            UnderlineTabs(listOf(tr("Друзья", "Friends"), tr("Отзывы", "Reviews"), tr("Лидеры года", "Year's leaders")), tab, { tab = it })
            Spacer(Modifier.height(8.dp))
        }
        when (tab) {
            0 -> {
                val f = feed
                if (f == null) item { LoadingBox(Modifier.fillMaxWidth().height(160.dp)) }
                else if (f.isEmpty()) item {
                    EmptyState(tr("Лента друзей пуста", "The friends' feed is empty"),
                        hint = tr("Добавь друзей — их отметки и оценки появятся здесь. Друзья общие со Svaga Archive.", "Add friends: their updates show up here. Friends are shared with Svaga Archive."),
                        action = tr("Найти друзей", "Find friends"), onAction = { vm.open(Route.Friends) })
                }
                else items(f, key = { it.userId + it.itemId + it.at }) { e ->
                    SvCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), onClick = { vm.open(Route.ItemR(e.itemId)) }, padding = 10.dp) {
                        Row {
                            Cover(e.cover, Modifier.width(44.dp).height(66.dp), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Body(e.name, weight = FontWeight.SemiBold, size = 14.sp, maxLines = 1)
                                Caption(feedLine(e), color = e.status?.let { statusColor(it) } ?: Muted)
                                Body(e.title ?: "", size = 14.sp, maxLines = 2)
                                Caption(ago(e.at))
                            }
                        }
                    }
                }
            }
            1 -> {
                val r = reviews
                if (r == null) item { LoadingBox(Modifier.fillMaxWidth().height(160.dp)) }
                else if (r.isEmpty()) item { EmptyState(tr("Отзывов пока нет", "No reviews yet"), hint = tr("Напиши первый — на странице фильма или книги.", "Write the first one on an item page.")) }
                else items(r, key = { it.id }) { ReviewCard(it, vm, showItem = true) }
            }
            else -> {
                val l = leaders
                if (l == null) item { LoadingBox(Modifier.fillMaxWidth().height(160.dp)) }
                else {
                    item { Caption(tr("Ты и друзья: кто больше всех ${Config.doneVerb} в этом году.", "You and your friends: who ${Config.doneVerb} the most this year."), Modifier.padding(horizontal = 16.dp)) }
                    if (l.isEmpty()) item { EmptyState(tr("В этом году пока никто ничего не завершил", "Nobody finished anything this year yet")) }
                    items(l, key = { it.id }) { x ->
                        val place = l.indexOf(x) + 1
                        PersonRow(x.id, (if (place <= 3) listOf("🥇", "🥈", "🥉")[place - 1] + " " else "$place. ") + x.name, x.avatarVersion,
                            "${x.count} · ${if (Config.BOOKS) "${x.size} " + tr("стр.", "pages") else "${x.size / 60} " + tr("ч", "h")}", vm)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun FriendsScreen(vm: Vm) {
    var data by remember { mutableStateOf<Triple<List<Person>, List<Person>, List<Person>>?>(null) }
    var q by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Person>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { runCatching { data = vm.bg { vm.api.friends() } } }
    LaunchedEffect(q) {
        if (q.trim().length < 2) { found = emptyList(); return@LaunchedEffect }
        delay(400)
        runCatching { found = vm.bg { vm.api.findPeople(q.trim()) } }
    }
    fun act(f: suspend () -> Unit) = vm.io { f(); tick++ }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            TopBar(tr("Друзья", "Friends"), { vm.back() })
            SearchBar(q, { q = it }, tr("Найти по имени в Svaga ID", "Find by Svaga ID name"), Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))
        }
        items(found, key = { "f" + it.id }) { p ->
            PersonRow(p.id, p.name, p.avatarVersion, null, vm) {
                when (p.relation) {
                    "friends" -> Caption(tr("друг", "friend"))
                    "outgoing" -> Caption(tr("заявка отправлена", "request sent"))
                    "incoming" -> SvButton(tr("Принять", "Accept"), { act { vm.bg { vm.api.accept(p.id) } } })
                    else -> SvButton(tr("Добавить", "Add"), { act { vm.bg { vm.api.befriend(p.id) }; vm.toast = tr("Заявка отправлена", "Request sent") } }, kind = BtnKind.Secondary)
                }
            }
        }
        val d = data
        if (d != null) {
            if (d.second.isNotEmpty()) {
                item { SectionHeader(tr("Заявки", "Requests"), Modifier.padding(horizontal = 16.dp), count = d.second.size) }
                items(d.second, key = { "i" + it.id }) { p ->
                    PersonRow(p.id, p.name, p.avatarVersion, null, vm) {
                        SvButton(tr("Принять", "Accept"), { act { vm.bg { vm.api.accept(p.id) } } })
                    }
                }
            }
            item { SectionHeader(tr("Друзья", "Friends"), Modifier.padding(horizontal = 16.dp), count = d.first.size) }
            if (d.first.isEmpty()) item { Caption(tr("Пока никого. Найди друзей по имени выше.", "Nobody yet. Find friends by name above."), Modifier.padding(horizontal = 16.dp)) }
            items(d.first, key = { "d" + it.id }) { p -> PersonRow(p.id, p.name, p.avatarVersion, if (p.creator) tr("Создатель Svaga", "Svaga creator") else null, vm) }
            if (d.third.isNotEmpty()) {
                item { SectionHeader(tr("Ждут ответа", "Waiting"), Modifier.padding(horizontal = 16.dp), count = d.third.size) }
                items(d.third, key = { "o" + it.id }) { p ->
                    PersonRow(p.id, p.name, p.avatarVersion, null, vm) {
                        SvButton(tr("Отменить", "Cancel"), { act { vm.bg { vm.api.unfriend(p.id) } } }, kind = BtnKind.Ghost)
                    }
                }
            }
        } else item { LoadingBox(Modifier.fillMaxWidth().height(160.dp)) }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun UserScreen(vm: Vm, id: String) {
    var page by remember(id) { mutableStateOf<UserPage?>(null) }
    var err by remember(id) { mutableStateOf<String?>(null) }
    var filter by remember(id) { mutableStateOf("completed") }
    LaunchedEffect(id) { try { page = vm.bg { vm.api.user(id) } } catch (e: Exception) { err = vm.errorText(e) } }
    val p = page
    LazyColumn(Modifier.fillMaxSize()) {
        item { TopBar(p?.name ?: "", { vm.back() }) }
        if (p == null) item { if (err != null) ErrorState(err!!, {}) else LoadingBox(Modifier.fillMaxWidth().height(200.dp)) }
        else {
            item {
                Row(Modifier.padding(16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Avatar(p.id, p.avatarVersion, p.name, 64.dp, ring = true)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        H2(p.name)
                        Caption(tr("${p.items.count { it.status == "completed" }} — ${Config.statusName("completed").lowercase()}", "${p.items.count { it.status == "completed" }} ${Config.statusName("completed").lowercase()}"))
                    }
                }
                if (p.hidden) Caption(tr("Список закрыт настройками приватности.", "The list is private."), Modifier.padding(horizontal = 16.dp))
                else Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    STATUS_ORDER.take(3).forEach { st -> StatusTile(st, p.items.count { it.status == st }, Modifier.weight(1f)) { filter = st } }
                }
                Spacer(Modifier.height(8.dp))
            }
            items(p.items.filter { it.status == filter }, key = { it.itemId }) { e -> EntryRow(e, vm) }
            if (p.reviews.isNotEmpty()) {
                item { SectionHeader(tr("Отзывы", "Reviews"), Modifier.padding(horizontal = 16.dp), count = p.reviews.size) }
                items(p.reviews, key = { "r" + it.id }) { ReviewCard(it, vm, showItem = true) }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
