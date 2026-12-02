package com.svaga.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/**
 * Episodes of a series: the next one to watch, seasons, and a tick for every episode.
 * Ticking updates the progress and the status (Watching, then Watched when everything aired is seen).
 */
@Composable
fun EpisodesSection(vm: Vm, id: String, onChanged: () -> Unit) {
    var data by remember(id) { mutableStateOf<Seasons?>(null) }
    var season by remember(id) { mutableStateOf<Int?>(null) }
    var episodes by remember(id) { mutableStateOf<List<Episode>?>(null) }
    var tick by remember(id) { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id, tick) {
        try {
            val s = vm.bg { vm.api.seasons(id) }
            data = s
            failed = false
            if (season == null) season = s.next?.season ?: s.seasons.firstOrNull { it.season > 0 }?.season ?: s.seasons.firstOrNull()?.season
        } catch (e: Exception) { failed = true }
    }
    LaunchedEffect(id, season, tick) {
        val n = season ?: return@LaunchedEffect
        runCatching { episodes = vm.bg { vm.api.season(id, n) } }
    }
    fun mark(body: JSONObject, toast: (EpisodeResult) -> String?) {
        busy = true
        vm.episodes(id, body) { r -> busy = false; tick++; onChanged(); toast(r)?.let { vm.toast = it } }
    }
    val d = data
    if (failed && d == null) return
    Column(Modifier.padding(horizontal = 16.dp)) {
        SectionHeader(tr("Серии", "Episodes"))
        if (d == null) { LoadingBox(Modifier.fillMaxWidth().height(80.dp)); return@Column }
        // next episode to watch
        val next = d.next
        if (next != null) {
            SvCard(Modifier.fillMaxWidth(), padding = 12.dp, border = Cyan) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Caption(tr("Следующая", "Up next"))
                        Body("${next.season}×${next.episode}" + (next.name?.let { " · $it" } ?: ""), weight = FontWeight.SemiBold, size = 15.sp, maxLines = 2)
                        next.airDate?.let { Caption(dateRu(it)) }
                    }
                    SvButton(tr("Просмотрено", "Watched"), {
                        mark(JSONObject().put("next", true)) { r ->
                            if (r.entry?.status == "completed") tr("Сериал просмотрен! 🎉", "Series watched! 🎉") else r.next?.let { n -> tr("Дальше: ${n.season}×${n.episode}", "Next: ${n.season}×${n.episode}") }
                        }
                    }, busy = busy)
                }
            }
        } else if (d.seasons.any { it.season > 0 && it.watched > 0 }) {
            Caption(tr("Все вышедшие серии просмотрены ✅", "Every aired episode is watched ✅"))
        }
        Spacer(Modifier.height(10.dp))
        // seasons
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(d.seasons.sortedBy { if (it.season == 0) 1000 else it.season }, key = { it.season }) { s ->
                val on = season == s.season
                val full = s.episodes > 0 && s.watched >= s.episodes
                Column(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Cyan.copy(alpha = 0.18f) else Panel2)
                        .border(1.dp, if (on) Cyan else Stroke, RoundedCornerShape(12.dp)).clickable { season = s.season; episodes = null }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(if (s.season == 0) tr("Спецвыпуски", "Specials") else tr("Сезон ${s.season}", "Season ${s.season}"), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text((if (full) "✅ " else "") + "${s.watched}/${s.episodes}", color = if (full) Green else Muted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val n = season
        val list = episodes
        if (n != null) {
            val sInfo = d.seasons.firstOrNull { it.season == n }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption(sInfo?.name ?: "", Modifier.weight(1f), maxLines = 1)
                val allSeen = list != null && list.isNotEmpty() && list.all { it.watched }
                Text(
                    if (allSeen) tr("снять сезон", "unmark season") else tr("весь сезон", "whole season"),
                    color = if (allSeen) Muted else Cyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !busy) {
                        mark(JSONObject().put("season", n).put("all", true).put("watched", !allSeen)) { null }
                    }.padding(6.dp),
                )
            }
        }
        if (list == null) LoadingBox(Modifier.fillMaxWidth().height(60.dp))
        else list.forEach { e ->
            val aired = e.airDate == null || e.airDate <= java.time.LocalDate.now().toString()
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = !busy) {
                    mark(JSONObject().put("season", e.season).put("episodes", org.json.JSONArray().put(e.episode)).put("watched", !e.watched)) { null }
                }.padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (e.watched) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null,
                    tint = if (e.watched) Green else if (aired) Muted else Faint, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("${e.episode}. " + (e.name ?: tr("Серия ${e.episode}", "Episode ${e.episode}")), color = if (aired) Ink else Muted, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Caption(listOfNotNull(e.airDate?.let { dateRu(it) } ?: tr("дата неизвестна", "date unknown"), e.runtime?.let { tr("$it мин", "$it min") },
                        if (!aired) tr("ещё не вышла", "not out yet") else null).joinToString(" · "), maxLines = 1)
                }
                if (!e.watched && aired && e.season > 0) {
                    Icon(Icons.Filled.VerticalAlignBottom, tr("Просмотрено до этой серии", "Watched up to here"), tint = Muted,
                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).clickable(enabled = !busy) {
                            mark(JSONObject().put("upTo", JSONObject().put("season", e.season).put("episode", e.episode))) { r ->
                                tr("Отмечено серий: ${r.count}", "Episodes marked: ${r.count}")
                            }
                        }.padding(6.dp))
                }
            }
        }
        if (list != null && list.isNotEmpty()) Caption(tr("Нажми на серию, чтобы отметить. ⤓ — отметить все серии до этой.", "Tap an episode to tick it. ⤓ ticks everything up to it."))
    }
}

/** The "+1" on the home screen for a series: ticks the next episode. */
fun Vm.watchNext(id: String) = episodes(id, JSONObject().put("next", true)) { r ->
    toast = when {
        r.count == 0 -> tr("Все вышедшие серии просмотрены", "Every aired episode is watched")
        r.entry?.status == "completed" -> tr("Сериал просмотрен! 🎉", "Series watched! 🎉")
        else -> r.next?.let { n -> tr("Дальше: ${n.season}×${n.episode}", "Next: ${n.season}×${n.episode}") }
    }
}
