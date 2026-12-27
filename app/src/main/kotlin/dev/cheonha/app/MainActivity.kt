package dev.cheonha.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.cheonha.app.ui.BattleScreen
import dev.cheonha.app.ui.CaptiveSheet
import dev.cheonha.app.ui.CheonhaTheme
import dev.cheonha.app.ui.ChronicleScreen
import dev.cheonha.app.ui.LordSheet
import dev.cheonha.app.ui.OfferSheet
import dev.cheonha.app.ui.FactionsScreen
import dev.cheonha.app.ui.GameOver
import dev.cheonha.app.ui.LoadScreen
import dev.cheonha.app.ui.MainScreen
import dev.cheonha.app.ui.NewGameScreen
import dev.cheonha.app.ui.OfficersScreen
import dev.cheonha.app.ui.P
import dev.cheonha.app.ui.SettingsScreen
import dev.cheonha.app.ui.TitleScreen
import dev.cheonha.app.ui.ToastHost

class MainActivity : ComponentActivity() {
    private val vm: Vm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CheonhaTheme { App(vm) } }
    }

    override fun onStart() { super.onStart(); vm.sound.resume() }

    override fun onStop() {
        vm.sound.pause()
        vm.autosave()
        super.onStop()
    }
}

@Composable
fun App(vm: Vm) {
    val tick = vm.observe()
    val game = vm.game
    // 화면 안에서 따로 처리하는 뒤로 가기가 이보다 먼저 받도록 맨 위에 둔다.
    BackHandler(enabled = vm.screen != Screen.TITLE && !(game != null && vm.screen == Screen.MAIN)) {
        vm.screen = if (game == null) Screen.TITLE else if (vm.screen == Screen.CHRONICLE) Screen.FACTIONS else Screen.MAIN
    }
    Box(Modifier.fillMaxSize().background(P.bg).systemBarsPadding()) {
        when {
            game == null || vm.screen == Screen.TITLE -> when (vm.screen) {
                Screen.NEW_GAME -> NewGameScreen(vm)
                Screen.LOAD -> LoadScreen(vm, tick)
                Screen.SETTINGS -> SettingsScreen(vm, tick)
                else -> TitleScreen(vm, tick)
            }
            game.over != 0 -> GameOver(vm, tick)
            game.battle != null -> BattleScreen(vm, tick)
            else -> when (vm.screen) {
                Screen.OFFICERS -> OfficersScreen(vm, tick)
                Screen.FACTIONS -> FactionsScreen(vm, tick)
                Screen.SETTINGS -> SettingsScreen(vm, tick)
                Screen.LOAD -> LoadScreen(vm, tick)
                Screen.CHRONICLE -> ChronicleScreen(vm, tick)
                else -> {
                    MainScreen(vm, tick)
                    OfferSheet(vm, tick)
                    LordSheet(vm, tick)
                    CaptiveSheet(vm, tick)
                }
            }
        }
        ToastHost(vm)
    }
}
