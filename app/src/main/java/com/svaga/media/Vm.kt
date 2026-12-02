package com.svaga.media

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class Tab { HOME, SEARCH, LIBRARY, PEOPLE, PROFILE }

/** Screens opened on top of a tab. */
sealed class Route {
    data class ItemR(val id: String) : Route()
    data class UserR(val id: String) : Route()
    data class ShelfR(val id: String) : Route()
    data object Stats : Route()
    data object Achievements : Route()
    data object Settings : Route()
    data object Calendar : Route()
    data object Friends : Route()
    data object AddCustom : Route()
}

class Vm(app: Application) : AndroidViewModel(app) {
    val api = Api(app)

    var signedIn by mutableStateOf(api.signedIn)
        private set
    var me by mutableStateOf<Me?>(null)
        private set
    var tab by mutableStateOf(Tab.HOME)
    val stack = mutableStateListOf<Route>()
    var toast by mutableStateOf<String?>(null)

    var library by mutableStateOf<List<Entry>>(emptyList())
        private set
    var libraryLoaded by mutableStateOf(false)
        private set
    var sections by mutableStateOf<List<Section>>(emptyList())
        private set
    var catalogReady by mutableStateOf(true)
        private set
    var homeError by mutableStateOf(false)
        private set
    var homeLoaded by mutableStateOf(false)
        private set
    var shelves by mutableStateOf<List<Shelf>>(emptyList())
        private set
    var goal by mutableStateOf<Goal?>(null)
        private set
    var premieres by mutableStateOf<List<Premiere>>(emptyList())
        private set
    var upcoming by mutableStateOf<List<Card>>(emptyList())
        private set
    var myReviews by mutableStateOf(0)
        private set
    var friendsCount by mutableStateOf(0)
        private set

    fun open(r: Route) { stack.add(r) }
    fun back(): Boolean = if (stack.isNotEmpty()) { stack.removeAt(stack.lastIndex); true } else false
    fun select(t: Tab) { stack.clear(); tab = t }

    fun errorText(e: Throwable): String = when {
        e is ApiError && e.code == "invalid_credentials" -> tr("Неверная почта или пароль", "Wrong e-mail or password")
        e is ApiError && e.code == "email_taken" -> tr("Эта почта уже зарегистрирована", "This e-mail is already registered")
        e is ApiError && e.code == "invalid_password" -> tr("Пароль — от 8 символов", "The password needs 8+ characters")
        e is ApiError && e.code == "invalid_email" -> tr("Проверь адрес почты", "Check the e-mail address")
        e is ApiError && e.code == "banned" -> tr("Аккаунт заблокирован", "The account is blocked")
        e is ApiError && e.code == "movies_not_configured" -> Config.catalogMissing
        e is ApiError && e.status == 429 -> tr("Слишком часто, подожди минуту", "Too many requests, wait a minute")
        e is java.io.IOException -> tr("Нет связи с сервером", "No connection to the server")
        else -> tr("Что-то пошло не так", "Something went wrong")
    }

    /** Runs [block] off the main thread; errors become a toast. */
    fun io(block: suspend () -> Unit) {
        viewModelScope.launch {
            try { block() } catch (e: Exception) { toast = errorText(e) }
        }
    }

    suspend fun <T> bg(f: () -> T): T = withContext(Dispatchers.IO) { f() }

    init {
        if (signedIn) loadAll()
    }

    fun loadAll() {
        refreshLibrary()
        loadHome()
        refreshShelves()
        refreshGoal()
        io {
            val m = bg { api.me() }
            me = m
            val (f, _, _) = bg { api.friends() }
            friendsCount = f.size
            myReviews = bg { api.user(m.id) }.reviews.size
        }
    }

    fun loadHome() {
        viewModelScope.launch {
            try {
                val (s, ok) = bg { api.discover() }
                sections = s
                catalogReady = ok
                homeError = false
            } catch (e: Exception) {
                homeError = true
            }
            homeLoaded = true
            if (!Config.BOOKS) runCatching {
                val (p, u) = bg { api.calendar() }
                premieres = p
                upcoming = u
            }
        }
    }

    fun refreshLibrary() {
        io {
            library = bg { api.library() }
            libraryLoaded = true
        }
    }

    fun refreshShelves() = io { shelves = bg { api.shelves() } }
    fun refreshGoal() = io { goal = bg { api.goal() } }

    fun entryOf(id: String): Entry? = library.firstOrNull { it.itemId == id }

    /** Saves fields of one library entry and keeps the local list in step. */
    fun save(id: String, fields: JSONObject, done: (Entry?) -> Unit = {}) {
        io {
            val e = bg { api.save(id, fields) }
            library = if (e == null) library.filter { it.itemId != id } else listOf(e) + library.filter { it.itemId != id }
            if (fields.has("status")) refreshGoal()
            done(e)
        }
    }

    /** Marks episodes of a series; keeps the library entry in step. */
    fun episodes(id: String, body: JSONObject, done: (EpisodeResult) -> Unit = {}) {
        io {
            val r = bg { api.markEpisodes(id, body) }
            r.entry?.let { e -> library = listOf(e) + library.filter { it.itemId != id } }
            refreshGoal()
            done(r)
        }
    }

    fun setStatus(id: String, status: String?, done: (Entry?) -> Unit = {}) =
        save(id, JSONObject().put("status", status ?: JSONObject.NULL), done)

    fun remove(id: String, done: () -> Unit = {}) = io {
        bg { api.remove(id) }
        library = library.filter { it.itemId != id }
        refreshGoal()
        done()
    }

    fun setGoal(t: Int?) = io { bg { api.setGoal(t) }; refreshGoal() }

    // ---------------- account ----------------

    suspend fun signIn(email: String, password: String): String? = try {
        bg { api.signIn(email, password) }
        afterSignIn(); null
    } catch (e: Exception) { errorText(e) }

    suspend fun register(email: String, password: String, name: String): String? = try {
        bg { api.register(email, password, name) }
        afterSignIn(); null
    } catch (e: Exception) { errorText(e) }

    fun adopt(access: String, refresh: String, uid: String?, email: String?, name: String?) {
        api.adopt(access, refresh, uid, email, name)
        afterSignIn()
    }

    private fun afterSignIn() {
        signedIn = true
        stack.clear()
        tab = Tab.HOME
        loadAll()
    }

    fun signOut() {
        viewModelScope.launch {
            bg { api.signOut() }
            signedIn = false
            me = null
            library = emptyList()
            libraryLoaded = false
            shelves = emptyList()
            goal = null
            stack.clear()
        }
    }
}
