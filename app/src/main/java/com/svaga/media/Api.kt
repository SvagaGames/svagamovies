package com.svaga.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** The same server and the same accounts as Svaga Archive (Svaga ID). */
const val BASE_URL = "https://45-151-106-142.sslip.io:8443"

fun avatarUrl(userId: String, version: Int) = "$BASE_URL/v1/users/$userId/avatar?v=$version"

/** Covers come back as server paths (/v1/media/img?...): they go through our server so they load anywhere. */
fun coverUrl(path: String?): String? = when {
    path.isNullOrBlank() -> null
    path.startsWith("http") -> path
    else -> BASE_URL + path
}

class ApiError(val status: Int, val code: String) : Exception(code)

data class Card(
    val id: String, val type: String, val title: String, val original: String?, val year: Int?, val date: String?,
    val cover: String?, val score: Double?, val authors: List<String>,
)

data class Entry(
    val itemId: String, val status: String?, val rating: Int?, val notes: String?, val favorite: Boolean,
    val progress: Int, val total: Int?, val startedAt: String?, val finishedAt: String?, val addedAt: String?, val updatedAt: String?,
    val title: String, val cover: String?, val year: Int?, val type: String?, val genres: List<String>, val people: List<String>, val size: Int?,
)

data class CastMember(val name: String, val role: String?, val photo: String?)
data class NextEpisode(val date: String, val season: Int, val episode: Int, val name: String?)

data class Item(
    val id: String, val type: String, val title: String, val original: String?, val year: Int?, val date: String?, val cover: String?,
    val backdrop: String?, val score: Double?, val description: String?, val genres: List<String>, val people: List<String>,
    val cast: List<CastMember>, val size: Int?, val seasons: Int?, val episodes: Int?, val nextEpisode: NextEpisode?,
    val publisher: String?, val isbn: String?, val similar: List<Card>, val custom: Boolean,
)

data class Review(
    val id: String, val userId: String, val name: String, val avatarVersion: Int, val rating: Int?, val text: String,
    val createdAt: String, val likes: Int, val liked: Boolean, val itemId: String?, val title: String?, val cover: String?,
)

data class FriendMark(val id: String, val name: String, val avatarVersion: Int, val status: String?, val rating: Int?)
data class Community(val users: Int, val done: Int, val now: Int, val rated: Int, val avg: Double?, val reviews: List<Review>)
data class ItemPage(val item: Item, val mine: Entry?, val community: Community, val friends: List<FriendMark>, val shelves: List<String>)
data class Section(val key: String, val title: String, val items: List<Card>)
data class Shelf(val id: String, val name: String, val emoji: String, val count: Int, val items: List<String>)
data class Goal(val year: Int, val target: Int?, val done: Int)
data class FeedEvent(
    val userId: String, val name: String, val avatarVersion: Int, val itemId: String, val title: String?, val cover: String?,
    val status: String?, val rating: Int?, val favorite: Boolean, val at: String,
)
data class Person(val id: String, val name: String, val avatarVersion: Int, val relation: String, val creator: Boolean)
data class Leader(val id: String, val name: String, val avatarVersion: Int, val count: Int, val size: Int)
data class Premiere(val id: String, val title: String, val cover: String?, val date: String, val kind: String, val season: Int, val episode: Int)
data class UserPage(val id: String, val name: String, val avatarVersion: Int, val hidden: Boolean, val items: List<Entry>, val reviews: List<Review>)
data class SeasonInfo(val season: Int, val name: String, val episodes: Int, val watched: Int, val airDate: String?)
data class Episode(val season: Int, val episode: Int, val name: String?, val airDate: String?, val runtime: Int?, val overview: String?, val watched: Boolean)
data class Seasons(val seasons: List<SeasonInfo>, val next: Episode?)
data class EpisodeResult(val entry: Entry?, val next: Episode?, val count: Int)
data class Me(val id: String, val email: String, val name: String, val avatarVersion: Int, val creator: Boolean)

private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).takeIf { it.isNotBlank() && it != "null" }
private fun JSONObject.intOrNull(k: String): Int? = if (!has(k) || isNull(k)) null else optInt(k)
private fun JSONObject.dblOrNull(k: String): Double? = if (!has(k) || isNull(k)) null else optDouble(k).takeIf { !it.isNaN() }
private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
private fun <T> JSONArray?.objs(f: (JSONObject) -> T): List<T> = if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

private fun episode(o: JSONObject) = Episode(o.optInt("season"), o.optInt("episode"), o.str("name"), o.str("airDate"), o.intOrNull("runtime"), o.str("overview"), o.optBoolean("watched"))

private fun card(o: JSONObject) = Card(
    o.getString("id"), o.optString("type", "movie"), o.optString("title"), o.str("original"), o.intOrNull("year"), o.str("date"),
    coverUrl(o.str("cover")), o.dblOrNull("score"), o.optJSONArray("authors").strings(),
)

private fun entry(o: JSONObject) = Entry(
    o.getString("itemId"), o.str("status"), o.intOrNull("rating"), o.str("notes"), o.optBoolean("favorite"),
    o.optInt("progress"), o.intOrNull("total"), o.str("startedAt"), o.str("finishedAt"), o.str("addedAt"), o.str("updatedAt"),
    o.optString("title"), coverUrl(o.str("cover")), o.intOrNull("year"), o.str("type"), o.optJSONArray("genres").strings(),
    o.optJSONArray("people").strings(), o.intOrNull("size"),
)

private fun review(o: JSONObject) = Review(
    o.getString("id"), o.getString("userId"), o.optString("name"), o.optInt("avatarVersion"), o.intOrNull("rating"), o.optString("text"),
    o.optString("createdAt"), o.optInt("likes"), o.optBoolean("liked"), o.str("itemId"), o.str("title"), coverUrl(o.str("cover")),
)

private fun item(o: JSONObject) = Item(
    o.getString("id"), o.optString("type", "movie"), o.optString("title"), o.str("original"), o.intOrNull("year"), o.str("date"),
    coverUrl(o.str("cover")), coverUrl(o.str("backdrop")), o.dblOrNull("score"), o.str("description"), o.optJSONArray("genres").strings(),
    o.optJSONArray("people").strings().ifEmpty { o.optJSONArray("authors").strings() },
    o.optJSONArray("cast").objs { CastMember(it.optString("name"), it.str("role"), coverUrl(it.str("photo"))) },
    o.intOrNull("size"), o.intOrNull("seasons"), o.intOrNull("episodes"),
    o.optJSONObject("nextEpisode")?.let { NextEpisode(it.optString("date"), it.optInt("season"), it.optInt("episode"), it.str("name")) },
    o.str("publisher"), o.str("isbn"), o.optJSONArray("similar").objs(::card), o.optBoolean("custom"),
)

/** Svaga ID tokens and every call to the server. Blocking: call from Dispatchers.IO. */
class Api(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("svaga_id", Context.MODE_PRIVATE)
    private val k = Config.KIND

    val signedIn: Boolean get() = prefs.getString("refresh", null) != null
    val email: String? get() = prefs.getString("email", null)
    val name: String? get() = prefs.getString("name", null)
    val userId: String? get() = prefs.getString("uid", null)

    private fun call(method: String, path: String, body: JSONObject? = null, auth: Boolean = true, retried: Boolean = false): JSONObject {
        val c = URL(BASE_URL + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 12_000
        c.readTimeout = 25_000
        c.setRequestProperty("accept", "application/json")
        if (auth) prefs.getString("access", null)?.let { c.setRequestProperty("authorization", "Bearer $it") }
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("content-type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val status = c.responseCode
        val text = (if (status < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        val json = runCatching { JSONObject(text) }.getOrNull()
        if (status == 401 && auth && !retried && refresh()) return call(method, path, body, true, true)
        if (status >= 400) throw ApiError(status, json?.optString("error")?.takeIf { it.isNotBlank() } ?: "http_$status")
        return json ?: JSONObject()
    }

    private fun refresh(): Boolean {
        val r = prefs.getString("refresh", null) ?: return false
        return try {
            keep(call("POST", "/v1/auth/refresh", JSONObject().put("refreshToken", r), auth = false))
            true
        } catch (e: ApiError) {
            if (e.status == 400 || e.status == 401 || e.status == 403) signOut()
            false
        } catch (e: Exception) {
            false
        }
    }

    private fun keep(o: JSONObject) {
        val e = prefs.edit().putString("access", o.getString("accessToken")).putString("refresh", o.getString("refreshToken"))
        o.optJSONObject("user")?.let { u ->
            e.putString("uid", u.optString("id")).putString("email", u.optString("email"))
                .putString("name", u.optString("displayName").takeIf { it.isNotBlank() && it != "null" })
        }
        e.apply()
    }

    fun signIn(email: String, password: String) =
        keep(call("POST", "/v1/auth/login", JSONObject().put("email", email.trim()).put("password", password), auth = false))

    fun register(email: String, password: String, name: String) =
        keep(call("POST", "/v1/auth/register", JSONObject().put("email", email.trim()).put("password", password).put("displayName", name.trim()), auth = false))

    /** Tokens handed over by Svaga Archive ("Sign in with Svaga Archive"). */
    fun adopt(access: String, refresh: String, uid: String?, email: String?, name: String?) {
        prefs.edit().putString("access", access).putString("refresh", refresh).putString("uid", uid).putString("email", email)
            .putString("name", name?.takeIf { it.isNotBlank() && it != "null" }).apply()
    }

    fun signOut() {
        val r = prefs.getString("refresh", null)
        prefs.edit().clear().apply()
        if (r != null) runCatching { call("POST", "/v1/auth/logout", JSONObject().put("refreshToken", r), auth = false) }
    }

    fun forgot(email: String) { call("POST", "/v1/auth/forgot", JSONObject().put("email", email.trim()), auth = false) }

    fun me(): Me {
        val o = call("GET", "/v1/me")
        prefs.edit().putString("uid", o.optString("id")).putString("email", o.optString("email"))
            .putString("name", o.str("displayName")).apply()
        return Me(o.getString("id"), o.optString("email"), o.str("displayName") ?: o.optString("email").substringBefore('@'),
            o.optInt("avatarVersion"), o.optString("role") == "creator")
    }

    // ------------------------------------------------------------ catalogue

    fun catalogReady(): Boolean = call("GET", "/v1/$k/status").optBoolean("catalog", true)

    fun discover(): Pair<List<Section>, Boolean> {
        val o = call("GET", "/v1/$k/discover")
        return o.optJSONArray("sections").objs { s -> Section(s.optString("key"), s.optString("title"), s.optJSONArray("items").objs(::card)) } to
            o.optBoolean("configured", true)
    }

    fun search(q: String): List<Card> = call("GET", "/v1/$k/search?q=${enc(q)}").optJSONArray("items").objs(::card)

    fun item(id: String): ItemPage {
        val o = call("GET", "/v1/$k/items/${enc(id)}")
        val c = o.getJSONObject("community")
        return ItemPage(
            item(o.getJSONObject("item")),
            o.optJSONObject("mine")?.let(::entry),
            Community(c.optInt("users"), c.optInt("done"), c.optInt("now"), c.optInt("rated"), c.dblOrNull("avg"), c.optJSONArray("reviews").objs(::review)),
            o.optJSONArray("friends").objs { FriendMark(it.getString("id"), it.optString("name"), it.optInt("avatarVersion"), it.str("status"), it.intOrNull("rating")) },
            o.optJSONArray("shelves").strings(),
        )
    }

    fun addCustom(title: String, year: Int?, size: Int?, people: List<String>, type: String, description: String?): Card {
        val b = JSONObject().put("title", title).put("type", type).put("people", JSONArray(people))
        year?.let { b.put("year", it) }
        size?.let { b.put("size", it) }
        description?.let { b.put("description", it) }
        return card(call("POST", "/v1/$k/custom", b).getJSONObject("item"))
    }

    // ------------------------------------------------------------ episodes (series)

    fun seasons(id: String): Seasons {
        val o = call("GET", "/v1/movies/items/${enc(id)}/seasons")
        return Seasons(o.optJSONArray("seasons").objs { SeasonInfo(it.optInt("season"), it.optString("name"), it.optInt("episodes"), it.optInt("watched"), it.str("airDate")) },
            o.optJSONObject("next")?.let(::episode))
    }
    fun season(id: String, n: Int): List<Episode> = call("GET", "/v1/movies/items/${enc(id)}/season/$n").optJSONArray("episodes").objs(::episode)
    /** [body]: {season, episodes, watched} | {season, all, watched} | {upTo:{season,episode}} | {next:true} */
    fun markEpisodes(id: String, body: JSONObject): EpisodeResult {
        val o = call("PUT", "/v1/movies/items/${enc(id)}/episodes", body)
        return EpisodeResult(o.optJSONObject("entry")?.let(::entry), o.optJSONObject("next")?.let(::episode), o.optInt("count"))
    }

    // ------------------------------------------------------------ library

    fun library(): List<Entry> = call("GET", "/v1/$k/library").optJSONArray("items").objs(::entry)

    /** Only the given fields change; JSONObject.NULL clears one. */
    fun save(id: String, fields: JSONObject): Entry? = call("PUT", "/v1/$k/library/${enc(id)}", fields).optJSONObject("entry")?.let(::entry)

    fun remove(id: String) { call("DELETE", "/v1/$k/library/${enc(id)}") }

    fun writeReview(id: String, text: String) { call("PUT", "/v1/$k/items/${enc(id)}/review", JSONObject().put("text", text)) }
    fun deleteReview(id: String) { call("DELETE", "/v1/$k/items/${enc(id)}/review") }
    fun likeReview(reviewId: String, on: Boolean) { call(if (on) "POST" else "DELETE", "/v1/media-reviews/$reviewId/like") }
    fun removeReview(reviewId: String) { call("DELETE", "/v1/media-reviews/$reviewId") }

    fun shelves(): List<Shelf> = call("GET", "/v1/$k/shelves").optJSONArray("shelves").objs {
        Shelf(it.getString("id"), it.optString("name"), it.optString("emoji", "📚"), it.optInt("count"), it.optJSONArray("items").strings())
    }
    fun addShelf(name: String, emoji: String) { call("POST", "/v1/$k/shelves", JSONObject().put("name", name).put("emoji", emoji)) }
    fun deleteShelf(id: String) { call("DELETE", "/v1/$k/shelves/$id") }
    fun shelve(shelf: String, item: String, on: Boolean) { call(if (on) "PUT" else "DELETE", "/v1/$k/shelves/$shelf/items/${enc(item)}") }

    fun goal(): Goal = call("GET", "/v1/$k/goal").let { Goal(it.optInt("year"), it.intOrNull("target"), it.optInt("done")) }
    fun setGoal(target: Int?) { call("PUT", "/v1/$k/goal", JSONObject().put("target", target ?: JSONObject.NULL)) }

    // ------------------------------------------------------------ people

    fun feed(): List<FeedEvent> = call("GET", "/v1/$k/feed").optJSONArray("items").objs {
        FeedEvent(it.getString("userId"), it.optString("name"), it.optInt("avatarVersion"), it.getString("itemId"), it.str("title"),
            coverUrl(it.str("cover")), it.str("status"), it.intOrNull("rating"), it.optBoolean("favorite"), it.optString("at"))
    }
    fun reviews(): List<Review> = call("GET", "/v1/$k/reviews").optJSONArray("items").objs(::review)
    fun leaders(): List<Leader> = call("GET", "/v1/$k/leaders").optJSONArray("items").objs {
        Leader(it.getString("id"), it.optString("name"), it.optInt("avatarVersion"), it.optInt("count"), it.optInt("size"))
    }
    fun calendar(): Pair<List<Premiere>, List<Card>> {
        if (Config.BOOKS) return emptyList<Premiere>() to emptyList()
        val o = call("GET", "/v1/movies/calendar")
        return o.optJSONArray("mine").objs {
            Premiere(it.getString("id"), it.optString("title"), coverUrl(it.str("cover")), it.optString("date"), it.optString("kind"), it.optInt("season"), it.optInt("episode"))
        } to o.optJSONArray("upcoming").objs(::card)
    }

    private fun person(o: JSONObject) = Person(o.getString("id"), o.optString("name"), o.optInt("avatarVersion"), o.optString("relation", "none"), o.optBoolean("creator"))

    /** Friends, incoming and outgoing requests: the same list as in Svaga Archive. */
    fun friends(): Triple<List<Person>, List<Person>, List<Person>> {
        val o = call("GET", "/v1/friends")
        return Triple(o.optJSONArray("friends").objs(::person), o.optJSONArray("incoming").objs(::person), o.optJSONArray("outgoing").objs(::person))
    }
    fun findPeople(q: String): List<Person> = call("GET", "/v1/users?q=${enc(q)}").optJSONArray("items").objs(::person)
    fun befriend(id: String) { call("POST", "/v1/friends/$id") }
    fun accept(id: String) { call("POST", "/v1/friends/$id/accept") }
    fun unfriend(id: String) { call("DELETE", "/v1/friends/$id") }

    fun user(id: String): UserPage {
        val o = call("GET", "/v1/$k/users/$id")
        val u = o.getJSONObject("user")
        return UserPage(u.getString("id"), u.optString("name"), u.optInt("avatarVersion"), o.optBoolean("hidden"),
            o.optJSONArray("items").objs(::entry), o.optJSONArray("reviews").objs(::review))
    }
}
