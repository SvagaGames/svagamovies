package com.svaga.media

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ThemeMode.load(this)
        setContent { SvagaTheme { App() } }
    }
}

@Composable
fun App(vm: Vm = viewModel()) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Updater.check(ctx) }
    Box(Modifier.fillMaxSize().background(Bg)) {
        if (!vm.signedIn) AuthScreen(vm)
        else Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                val top = vm.stack.lastOrNull()
                when (top) {
                    is Route.ItemR -> ItemScreen(vm, top.id)
                    is Route.UserR -> UserScreen(vm, top.id)
                    is Route.ShelfR -> ShelfScreen(vm, top.id)
                    Route.Stats -> StatsScreen(vm)
                    Route.Achievements -> AchievementsScreen(vm)
                    Route.Settings -> SettingsScreen(vm)
                    Route.Calendar -> CalendarScreen(vm)
                    Route.Friends -> FriendsScreen(vm)
                    Route.AddCustom -> AddCustomScreen(vm)
                    null -> when (vm.tab) {
                        Tab.HOME -> HomeScreen(vm)
                        Tab.SEARCH -> SearchScreen(vm)
                        Tab.LIBRARY -> LibraryScreen(vm)
                        Tab.PEOPLE -> PeopleScreen(vm)
                        Tab.PROFILE -> ProfileScreen(vm)
                    }
                }
            }
            UpdateBanner()
            BottomBar(vm)
        }
        BackHandler(enabled = vm.signedIn && (vm.stack.isNotEmpty() || vm.tab != Tab.HOME)) {
            if (!vm.back()) vm.select(Tab.HOME)
        }
        vm.toast?.let { t ->
            LaunchedEffect(t) { delay(2600); vm.toast = null }
            Box(Modifier.fillMaxSize().padding(bottom = 110.dp, start = 20.dp, end = 20.dp), contentAlignment = Alignment.BottomCenter) {
                Text(t, color = Ink, fontSize = 14.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Panel2).padding(horizontal = 16.dp, vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun BottomBar(vm: Vm) {
    val items = listOf(
        Tab.HOME to (Icons.Filled.Home to tr("Главная", "Home")),
        Tab.SEARCH to (Icons.Filled.Search to tr("Поиск", "Search")),
        Tab.LIBRARY to (Icons.AutoMirrored.Filled.LibraryBooks to tr("Моё", "Mine")),
        Tab.PEOPLE to (Icons.Filled.People to tr("Люди", "People")),
        Tab.PROFILE to (Icons.Filled.Person to tr("Профиль", "Profile")),
    )
    Row(Modifier.fillMaxWidth().background(Panel).padding(vertical = 6.dp)) {
        items.forEach { (t, p) ->
            val on = vm.tab == t && vm.stack.isEmpty()
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { vm.select(t) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(p.first, null, tint = if (on) Cyan else Muted, modifier = Modifier.size(24.dp))
                Text(p.second, color = if (on) Cyan else Muted, fontSize = 11.sp)
            }
        }
    }
}

// ======================= sign in =======================

@Composable
fun AuthScreen(vm: Vm) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val viaArchive = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val d = r.data
        val a = d?.getStringExtra("accessToken")
        val f = d?.getStringExtra("refreshToken")
        if (r.resultCode == android.app.Activity.RESULT_OK && !a.isNullOrBlank() && !f.isNullOrBlank()) {
            vm.adopt(a, f, d.getStringExtra("userId"), d.getStringExtra("email"), d.getStringExtra("displayName"))
        } else if (r.resultCode != android.app.Activity.RESULT_CANCELED) {
            error = tr("Svaga Archive не смог передать вход", "Svaga Archive couldn't hand over the sign-in")
        }
    }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(30.dp))
        Logo(size = 18.sp)
        Spacer(Modifier.height(10.dp))
        Text(Config.ITEM_EMOJI, fontSize = 44.sp)
        Spacer(Modifier.height(10.dp))
        Body(
            if (Config.BOOKS) tr("Твоя библиотека и книжный дневник: полки, статусы чтения, оценки, заметки, цель на год и друзья.",
                "Your library and reading diary: shelves, reading statuses, ratings, notes, a yearly goal and friends.")
            else tr("Трекер фильмов и сериалов: что смотришь, что посмотрел, оценки, премьеры, серии и друзья.",
                "A film and series tracker: what you watch and watched, ratings, premieres, episodes and friends."),
            color = Muted,
        )
        Spacer(Modifier.height(22.dp))
        SvButton(tr("Войти через Svaga Archive", "Sign in with Svaga Archive"), {
            error = null
            try {
                viaArchive.launch(Intent("com.svaga.archive.AUTHORIZE_EMULATOR").setPackage("com.svaga.archive"))
            } catch (e: ActivityNotFoundException) {
                error = tr("Svaga Archive не установлен — войди почтой и паролем Svaga ID.", "Svaga Archive isn't installed: sign in with your Svaga ID e-mail and password.")
            }
        }, Modifier.fillMaxWidth(), icon = Icons.Filled.Login)
        Spacer(Modifier.height(18.dp))
        Segmented(listOf(tr("Вход", "Sign in"), tr("Регистрация", "Sign up")), mode, { mode = it; error = null })
        Spacer(Modifier.height(14.dp))
        if (mode == 1) {
            SvField(name, { name = it.take(40) }, tr("Имя", "Name"), Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
        }
        SvField(email, { email = it.take(254) }, tr("Почта", "E-mail"), Modifier.fillMaxWidth(), keyboard = KeyboardType.Email)
        Spacer(Modifier.height(10.dp))
        SvField(password, { password = it.take(128) }, tr("Пароль", "Password"), Modifier.fillMaxWidth(), password = true)
        error?.let { Spacer(Modifier.height(10.dp)); Body(it, color = Red, size = 14.sp) }
        Spacer(Modifier.height(16.dp))
        SvButton(if (mode == 0) tr("Войти", "Sign in") else tr("Создать аккаунт", "Create account"), {
            busy = true; error = null
            scope.launch {
                error = if (mode == 0) vm.signIn(email, password) else vm.register(email, password, name)
                busy = false
            }
        }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, busy = busy, enabled = email.contains('@') && password.length >= 8)
        if (mode == 0) {
            Spacer(Modifier.height(10.dp))
            Caption(tr("Забыл пароль? Нажми — пришлём письмо.", "Forgot the password? Tap and we'll e-mail you."),
                Modifier.clickable(enabled = email.contains('@')) {
                    vm.io { vm.bg { vm.api.forgot(email) }; vm.toast = tr("Письмо отправлено, если такой аккаунт есть", "E-mail sent if the account exists") }
                })
        }
        Spacer(Modifier.height(18.dp))
        Caption(tr("Svaga ID — один аккаунт для Archive, Life, Movies и Books. Друзья общие.", "Svaga ID is one account for Archive, Life, Movies and Books. Friends are shared."))
    }
}
