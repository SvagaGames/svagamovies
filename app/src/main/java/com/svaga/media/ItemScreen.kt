package com.svaga.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.json.JSONObject
import java.util.Locale

@Composable
fun ItemScreen(vm: Vm, id: String) {
    var page by remember(id) { mutableStateOf<ItemPage?>(null) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var reload by remember(id) { mutableIntStateOf(0) }
    LaunchedEffect(id, reload) {
        try { page = vm.bg { vm.api.item(id) }; error = null } catch (e: Exception) { error = vm.errorText(e) }
    }
    val p = page
    when {
        p == null && error != null -> Column { TopBar("", { vm.back() }); ErrorState(error!!, { reload++ }) }
        p == null -> Column { TopBar("", { vm.back() }); LoadingBox(Modifier.fillMaxSize()) }
        else -> ItemBody(vm, p) { reload++ }
    }
}

@Composable
private fun ItemBody(vm: Vm, p: ItemPage, refresh: () -> Unit) {
    val it = p.item
    // the local library is the freshest copy of my entry
    val mine = vm.entryOf(it.id) ?: p.mine
    var showStatus by remember { mutableStateOf(false) }
    var editNotes by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var shelving by remember { mutableStateOf(false) }
    var editProgress by remember { mutableStateOf(false) }
    val total = mine?.total ?: it.size
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box {
            if (it.backdrop != null) {
                AsyncImage(it.backdrop, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(200.dp))
                Box(Modifier.fillMaxWidth().height(200.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Bg))))
            }
            Column {
                TopBar("", { vm.back() }, actions = {
                    IconBtn(if (mine?.favorite == true) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, {
                        vm.save(it.id, JSONObject().put("favorite", !(mine?.favorite ?: false))) { e ->
                            vm.toast = if (e?.favorite == true) tr("В избранном", "In favourites") else tr("Убрано из избранного", "Removed from favourites")
                        }
                    }, tint = if (mine?.favorite == true) Pink else Ink)
                })
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.Bottom) {
                    Cover(it.cover, Modifier.width(120.dp).aspectRatio(2f / 3f))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Caption(Config.typeName(it.type).uppercase(), color = Cyan)
                        Text(it.title, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp)
                        it.original?.takeIf { o -> o != it.title }?.let { o -> Caption(o) }
                        Spacer(Modifier.height(4.dp))
                        val facts = listOfNotNull(it.year?.toString(), it.size?.let { s -> Config.sizeLabel(it.type, s) },
                            it.seasons?.let { s -> tr("$s сез.", "$s seasons") }).joinToString(" · ")
                        if (facts.isNotBlank()) Caption(facts)
                        if (it.people.isNotEmpty()) Caption(it.people.take(3).joinToString(", "), maxLines = 2)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        // scores
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            it.score?.let { s -> StatTile(String.format(Locale.US, "%.1f", s), if (Config.BOOKS) "Google Books" else "TMDB", Modifier.weight(1f), accent = Amber) }
            StatTile(p.community.avg?.let { a -> String.format(Locale.US, "%.1f", a) } ?: "—", tr("Svaga · ${p.community.rated}", "Svaga · ${p.community.rated}"), Modifier.weight(1f), accent = Cyan)
            StatTile("${p.community.users}", tr("в списках", "in lists"), Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        // my status
        Column(Modifier.padding(horizontal = 16.dp)) {
            if (mine?.status == null) {
                SvButton(tr("Добавить в список", "Add to my list"), { showStatus = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
            } else {
                SvCard(Modifier.fillMaxWidth(), onClick = { showStatus = true }, padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(mine.status)
                        Spacer(Modifier.weight(1f))
                        Caption(tr("изменить", "change"))
                    }
                    if (mine.startedAt != null || mine.finishedAt != null) {
                        Spacer(Modifier.height(6.dp))
                        Caption(listOfNotNull(mine.startedAt?.let { d -> tr("начато ", "started ") + dateRu(d) }, mine.finishedAt?.let { d -> tr("завершено ", "finished ") + dateRu(d) }).joinToString(" · "))
                    }
                }
            }
            // progress for series and books
            if (mine?.status == "playing" && total != null && total > 0 && (Config.BOOKS || (it.type == "series" && it.custom))) {
                Spacer(Modifier.height(10.dp))
                SvCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { editProgress = true }) {
                            Body(tr("Прогресс", "Progress"), weight = FontWeight.SemiBold, size = 14.sp)
                            Caption("${mine.progress} / $total ${Config.progressUnit(it.type)}")
                        }
                        val step = if (Config.BOOKS) 10 else 1
                        IconBtn(Icons.Filled.Remove, { vm.save(it.id, JSONObject().put("progress", (mine.progress - step).coerceAtLeast(0))) })
                        Spacer(Modifier.width(8.dp))
                        IconBtn(Icons.Filled.Add, {
                            val n = (mine.progress + step).coerceAtMost(total)
                            val f = JSONObject().put("progress", n)
                            if (n >= total) f.put("status", "completed")
                            vm.save(it.id, f) { e -> if (e?.status == "completed") vm.toast = tr("Готово! 🎉", "Done! 🎉") }
                        }, tint = Cyan)
                    }
                    Spacer(Modifier.height(8.dp))
                    ProgressLine(mine.progress.toFloat() / total, statusColor("playing"))
                }
            }
            Spacer(Modifier.height(12.dp))
            Body(tr("Моя оценка", "My rating"), weight = FontWeight.SemiBold, size = 14.sp)
            Spacer(Modifier.height(6.dp))
            RatingPicker(mine?.rating) { r -> vm.save(it.id, JSONObject().put("rating", r ?: JSONObject.NULL)) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SvButton(if (mine?.notes.isNullOrBlank()) tr("Заметка", "Note") else tr("Моя заметка", "My note"), { editNotes = true }, Modifier.weight(1f), kind = BtnKind.Secondary)
                SvButton(tr("Подборки", "Collections") + if (p.shelves.isNotEmpty()) " · ${p.shelves.size}" else "", { shelving = true }, Modifier.weight(1f), kind = BtnKind.Secondary)
            }
            mine?.notes?.takeIf { n -> n.isNotBlank() }?.let { n ->
                Spacer(Modifier.height(8.dp))
                SvCard(Modifier.fillMaxWidth(), padding = 12.dp) { Body("📝 $n", size = 14.sp) }
            }
        }
        // episodes of a series: tick each one
        if (!Config.BOOKS && it.type == "series" && it.id.startsWith("tv:")) {
            Spacer(Modifier.height(14.dp))
            EpisodesSection(vm, it.id) { }
        }
        // next episode
        it.nextEpisode?.let { ne ->
            Spacer(Modifier.height(14.dp))
            SvCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 12.dp, border = Cyan) {
                Body(tr("Следующая серия: ${ne.season}×${ne.episode}", "Next episode: ${ne.season}×${ne.episode}"), weight = FontWeight.SemiBold, size = 14.sp)
                Caption(dateRu(ne.date) + (ne.name?.let { n -> " · $n" } ?: ""))
            }
        }
        if (it.genres.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(it.genres) { g -> Pill(g, Purple) }
            }
        }
        it.description?.let { d ->
            Spacer(Modifier.height(14.dp))
            var more by remember { mutableStateOf(false) }
            Body(d, Modifier.padding(horizontal = 16.dp).clickable { more = !more }, size = 14.sp, color = Ink, maxLines = if (more) Int.MAX_VALUE else 6)
        }
        val facts = listOfNotNull(
            it.publisher?.let { v -> tr("Издательство", "Publisher") to v },
            it.isbn?.let { v -> "ISBN" to v },
            it.episodes?.let { v -> tr("Серий", "Episodes") to "$v" },
            it.date?.let { v -> tr("Дата выхода", "Release") to (if (v.length >= 10) dateRu(v) else v) },
        )
        if (facts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(Modifier.padding(horizontal = 16.dp)) {
                facts.forEach { (k, v) -> Row(Modifier.padding(vertical = 2.dp)) { Caption(k, Modifier.width(130.dp)); Body(v, size = 14.sp) } }
            }
        }
        if (it.cast.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionHeader(tr("В ролях", "Cast"), Modifier.padding(horizontal = 16.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(it.cast) { c ->
                    Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Cover(c.photo, Modifier.size(64.dp), RoundedCornerShape(32.dp))
                        Text(c.name, color = Ink, fontSize = 12.sp, maxLines = 2, lineHeight = 14.sp)
                        c.role?.let { r -> Text(r, color = Muted, fontSize = 11.sp, maxLines = 1) }
                    }
                }
            }
        }
        if (p.friends.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionHeader(tr("Друзья", "Friends"), Modifier.padding(horizontal = 16.dp), count = p.friends.size)
            p.friends.forEach { f -> PersonRow(f.id, f.name, f.avatarVersion, listOfNotNull(f.status?.let(Config::statusName), f.rating?.let { r -> "★ $r" }).joinToString(" · "), vm) }
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(tr("Отзывы", "Reviews"), Modifier.padding(horizontal = 16.dp), count = p.community.reviews.size)
        val myReview = p.community.reviews.firstOrNull { r -> r.userId == vm.me?.id }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SvButton(if (myReview == null) tr("Написать отзыв", "Write a review") else tr("Изменить отзыв", "Edit my review"), { writing = true }, kind = BtnKind.Secondary)
            if (myReview != null) SvButton(tr("Удалить", "Delete"), {
                vm.io { vm.bg { vm.api.deleteReview(it.id) }; vm.toast = tr("Отзыв удалён", "Review deleted"); refresh() }
            }, kind = BtnKind.Ghost, icon = Icons.Filled.Delete)
        }
        Spacer(Modifier.height(6.dp))
        if (p.community.reviews.isEmpty()) Caption(tr("Пока никто не написал. Будь первым!", "Nobody has written one yet. Be the first!"), Modifier.padding(horizontal = 16.dp))
        p.community.reviews.forEach { r -> ReviewCard(r, vm) }
        if (it.similar.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            PosterRow(tr("Похожее", "Similar"), it.similar, vm)
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showStatus) {
        AlertDialog(onDismissRequest = { showStatus = false }, containerColor = Panel,
            title = { Text(tr("Мой список", "My list"), color = Ink) },
            text = {
                Column {
                    STATUS_ORDER.forEach { st ->
                        val on = mine?.status == st
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) statusColor(st).copy(alpha = 0.18f) else Color.Transparent)
                            .clickable {
                                showStatus = false
                                vm.setStatus(it.id, st) { _ -> vm.toast = Config.statusName(st); refresh() }
                            }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(statusIcon(st), null, tint = statusColor(st))
                            Spacer(Modifier.width(12.dp))
                            Body(Config.statusName(st), weight = if (on) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            },
            confirmButton = {
                if (mine != null) TextButton({
                    showStatus = false
                    vm.remove(it.id) { vm.toast = tr("Убрано из списка", "Removed from the list"); refresh() }
                }) { Text(tr("Убрать из списка", "Remove"), color = Red) }
            },
            dismissButton = { TextButton({ showStatus = false }) { Text(tr("Закрыть", "Close"), color = Muted) } },
        )
    }
    if (editNotes) {
        var text by remember { mutableStateOf(mine?.notes ?: "") }
        AlertDialog(onDismissRequest = { editNotes = false }, containerColor = Panel,
            title = { Text(tr("Заметка (видна только тебе)", "Note (only you see it)"), color = Ink) },
            text = { SvField(text, { v -> text = v.take(4000) }, tr("Мысли, цитаты, где остановился", "Thoughts, quotes, where you stopped"), Modifier.fillMaxWidth(), singleLine = false, minLines = 4) },
            confirmButton = { TextButton({ editNotes = false; vm.save(it.id, JSONObject().put("notes", text.trim().ifBlank { null } ?: JSONObject.NULL)) }) { Text(tr("Сохранить", "Save"), color = Cyan) } },
            dismissButton = { TextButton({ editNotes = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
        )
    }
    if (editProgress && total != null) {
        var text by remember { mutableStateOf((mine?.progress ?: 0).toString()) }
        AlertDialog(onDismissRequest = { editProgress = false }, containerColor = Panel,
            title = { Text(tr("Сколько уже", "How far"), color = Ink) },
            text = { SvField(text, { v -> text = v.filter(Char::isDigit).take(6) }, "${Config.progressUnit(it.type)} / $total", Modifier.fillMaxWidth(), keyboard = KeyboardType.Number) },
            confirmButton = {
                TextButton({
                    editProgress = false
                    val n = (text.toIntOrNull() ?: 0).coerceIn(0, total)
                    val f = JSONObject().put("progress", n)
                    if (n >= total) f.put("status", "completed")
                    vm.save(it.id, f)
                }) { Text(tr("Сохранить", "Save"), color = Cyan) }
            },
            dismissButton = { TextButton({ editProgress = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
        )
    }
    if (writing) {
        val old = p.community.reviews.firstOrNull { r -> r.userId == vm.me?.id }?.text ?: ""
        var text by remember { mutableStateOf(old) }
        AlertDialog(onDismissRequest = { writing = false }, containerColor = Panel,
            title = { Text(tr("Отзыв", "Review"), color = Ink) },
            text = {
                Column {
                    SvField(text, { v -> text = v.take(5000) }, tr("Что понравилось, что нет — без спойлеров", "What you liked and didn't, no spoilers"), Modifier.fillMaxWidth(), singleLine = false, minLines = 5)
                    if (mine?.rating == null) { Spacer(Modifier.height(6.dp)); Caption(tr("Совет: поставь оценку — она появится рядом с отзывом.", "Tip: rate it and the score shows next to your review.")) }
                }
            },
            confirmButton = {
                TextButton({
                    writing = false
                    vm.io { vm.bg { vm.api.writeReview(it.id, text.trim()) }; vm.toast = tr("Отзыв опубликован", "Review posted"); refresh() }
                }, enabled = text.trim().length >= 3) { Text(tr("Опубликовать", "Post"), color = Cyan) }
            },
            dismissButton = { TextButton({ writing = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
        )
    }
    if (shelving) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { shelving = false }, containerColor = Panel,
            title = { Text(tr("Подборки", "Collections"), color = Ink) },
            text = {
                Column {
                    if (vm.shelves.isEmpty()) Caption(tr("Подборок пока нет — создай первую.", "No collections yet: make the first one."))
                    vm.shelves.forEach { s ->
                        val on = s.id in p.shelves
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            vm.io { vm.bg { vm.api.shelve(s.id, it.id, !on) }; vm.refreshShelves(); refresh() }
                        }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (on) "✅" else "⬜", fontSize = 16.sp)
                            Spacer(Modifier.width(10.dp))
                            Body("${s.emoji} ${s.name}")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SvField(newName, { v -> newName = v.take(60) }, tr("Новая подборка", "New collection"), Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton({
                    val n = newName.trim()
                    if (n.isNotEmpty()) vm.io {
                        vm.bg { vm.api.addShelf(n, Config.ITEM_EMOJI) }
                        val s = vm.bg { vm.api.shelves() }.firstOrNull { s -> s.name == n }
                        if (s != null) vm.bg { vm.api.shelve(s.id, it.id, true) }
                        vm.refreshShelves(); refresh()
                    }
                    newName = ""
                }, enabled = newName.isNotBlank()) { Text(tr("Создать и добавить", "Create and add"), color = Cyan) }
            },
            dismissButton = { TextButton({ shelving = false }) { Text(tr("Готово", "Done"), color = Muted) } },
        )
    }
}
