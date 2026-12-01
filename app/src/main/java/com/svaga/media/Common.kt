package com.svaga.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val STATUS_ORDER = listOf("playing", "backlog", "completed", "dropped", "wont_play")

/** Poster with title and year, for horizontal rows and grids. */
@Composable
fun PosterTile(c: Card, vm: Vm, modifier: Modifier = Modifier.width(118.dp)) {
    val e = vm.entryOf(c.id)
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable { vm.open(Route.ItemR(c.id)) }) {
        Box {
            Cover(c.cover, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            e?.status?.let { st ->
                Box(Modifier.padding(6.dp).size(22.dp).clip(CircleShape).background(statusColor(st)), contentAlignment = Alignment.Center) {
                    Icon(statusIcon(st), null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            c.score?.let { s ->
                Text(String.format(java.util.Locale.US, "%.1f", s), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xCC000000)).padding(horizontal = 5.dp, vertical = 2.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(c.title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val sub = listOfNotNull(c.year?.toString(), c.authors.firstOrNull(), if (!Config.BOOKS && c.type == "series") tr("сериал", "series") else null).joinToString(" · ")
        if (sub.isNotBlank()) Text(sub, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun PosterRow(title: String, items: List<Card>, vm: Vm, onMore: (() -> Unit)? = null) {
    if (items.isEmpty()) return
    SectionHeader(title, Modifier.padding(horizontal = 16.dp), onMore = onMore)
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.id }) { PosterTile(it, vm) }
    }
    Spacer(Modifier.height(18.dp))
}

/** One line of the library: cover, title, status, progress, rating. */
@Composable
fun EntryRow(e: Entry, vm: Vm, onClick: () -> Unit = { vm.open(Route.ItemR(e.itemId)) }) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Cover(e.cover, Modifier.width(54.dp).height(80.dp), RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(e.year?.toString(), e.people.firstOrNull(), if (!Config.BOOKS && e.type == "series") tr("сериал", "series") else null).joinToString(" · ")
            if (sub.isNotBlank()) Caption(sub, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                e.status?.let { StatusPill(it) }
                if (e.favorite) { Spacer(Modifier.width(6.dp)); Icon(Icons.Filled.Favorite, null, tint = Pink, modifier = Modifier.size(16.dp)) }
                e.rating?.let { Spacer(Modifier.width(6.dp)); RatingMark(it) }
            }
            val total = e.total ?: e.size
            if (e.status == "playing" && total != null && total > 0 && (Config.BOOKS || e.type == "series")) {
                Spacer(Modifier.height(6.dp))
                ProgressLine(e.progress.toFloat() / total, statusColor("playing"))
                Spacer(Modifier.height(2.dp))
                Caption("${e.progress} / $total ${Config.progressUnit(e.type)}", maxLines = 1)
            }
        }
    }
}

@Composable
fun RatingMark(r: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Star, null, tint = Amber, modifier = Modifier.size(15.dp))
        Text("$r", color = Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** 1–10 rating chooser. */
@Composable
fun RatingPicker(value: Int?, onPick: (Int?) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..10).forEach { n ->
            val on = value == n
            Box(
                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) ratingTint(n) else Panel2)
                    .border(1.dp, if (value != null && n <= value) ratingTint(value) else Stroke, RoundedCornerShape(10.dp))
                    .clickable { onPick(if (on) null else n) },
                contentAlignment = Alignment.Center,
            ) { Text("$n", color = if (on) Color.White else Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

fun ratingTint(n: Int): Color = when {
    n >= 8 -> Green
    n >= 6 -> Amber
    else -> Red
}

@Composable
fun PersonRow(id: String, name: String, avatarVersion: Int, subtitle: String?, vm: Vm, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { vm.open(Route.UserR(id)) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Avatar(id, avatarVersion, name, 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Body(name, weight = FontWeight.SemiBold, maxLines = 1)
            subtitle?.let { Caption(it, maxLines = 2) }
        }
        trailing()
    }
}

@Composable
fun ReviewCard(r: Review, vm: Vm, showItem: Boolean = false) {
    SvCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { vm.open(Route.UserR(r.userId)) }) {
            Avatar(r.userId, r.avatarVersion, r.name, 30.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Body(r.name, weight = FontWeight.SemiBold, size = 14.sp, maxLines = 1)
                Caption(ago(r.createdAt), maxLines = 1)
            }
            r.rating?.let { RatingMark(it) }
        }
        if (showItem && r.itemId != null) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.clickable { vm.open(Route.ItemR(r.itemId)) }, verticalAlignment = Alignment.CenterVertically) {
                Cover(r.cover, Modifier.width(30.dp).height(44.dp), RoundedCornerShape(6.dp))
                Spacer(Modifier.width(8.dp))
                Body(r.title ?: "", weight = FontWeight.SemiBold, size = 14.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(8.dp))
        Body(r.text, size = 14.sp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            var liked = r.liked
            Text((if (liked) "❤️ " else "🤍 ") + r.likes, color = Muted, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                    vm.io { vm.bg { vm.api.likeReview(r.id, !liked) }; liked = !liked; vm.toast = if (liked) tr("Нравится", "Liked") else tr("Отметка снята", "Unliked") }
                }.padding(4.dp))
            Spacer(Modifier.weight(1f))
            if (vm.me?.creator == true && r.userId != vm.me?.id) {
                Text(tr("удалить", "delete"), color = Red, fontSize = 12.sp, modifier = Modifier.clickable {
                    vm.io { vm.bg { vm.api.removeReview(r.id) }; vm.toast = tr("Отзыв удалён", "Review deleted") }
                }.padding(4.dp))
            }
        }
    }
}
