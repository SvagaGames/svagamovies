package com.svaga.media

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.ui.graphics.vector.ImageVector

/** Everything that makes this build Svaga Movies rather than Svaga Books. */
object Config {
    const val KIND = "movies"
    const val APP = "Svaga Movies"
    const val LOGO = "MOVIES"
    const val REPO = "SvagaGames/svagamovies"
    const val APK = "SvagaMovies.apk"
    const val SITE = "https://svagagames.github.io/svaga-archive/movies/"
    const val PRIVACY = "https://svagagames.github.io/svaga-archive/movies/privacy.html"
    const val BOOKS = false
    val playingIcon: ImageVector get() = Icons.Filled.Movie
    const val ITEM_EMOJI = "🎬"

    fun statusName(key: String): String = when (key) {
        "backlog" -> tr("Буду смотреть", "Watchlist")
        "playing" -> tr("Смотрю", "Watching")
        "completed" -> tr("Просмотрено", "Watched")
        "dropped" -> tr("Брошено", "Dropped")
        "wont_play" -> tr("Не буду смотреть", "Won't watch")
        "fav" -> tr("Избранное", "Favourites")
        else -> tr("Все", "All")
    }

    /** What a unit of progress is: an episode of a series, or a minute of a film. */
    fun progressUnit(type: String?) = if (type == "series") tr("серий", "episodes") else tr("мин", "min")
    fun sizeLabel(type: String?, n: Int) = if (type == "series") tr("$n серий", "$n episodes") else tr("$n мин", "$n min")
    fun typeName(type: String?) = when (type) { "series" -> tr("Сериал", "Series"); else -> tr("Фильм", "Film") }
    val searchHint get() = tr("Фильм или сериал", "Film or series")
    val peopleLabel get() = tr("Режиссёр / создатели", "Director / creators")
    val catalogMissing get() = tr("Каталог фильмов ещё не подключён на сервере. Пока можно добавлять фильмы и сериалы вручную.",
        "The film catalogue isn't connected on the server yet. You can add films and series by hand meanwhile.")
    val doneVerb get() = tr("посмотрел", "watched")
    val goalTitle get() = tr("Цель на год: фильмы и сериалы", "Yearly goal: films and series")
    val sizeTotalLabel get() = tr("часов", "hours")
    /** Hours for films (minutes / 60) and series (episodes × ~45 min). */
    fun hours(type: String?, size: Int?, progress: Int): Double = when {
        type == "series" -> progress * 45 / 60.0
        else -> (size ?: 0) / 60.0
    }
}
