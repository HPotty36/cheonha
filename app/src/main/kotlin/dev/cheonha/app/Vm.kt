package dev.cheonha.app

import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import dev.cheonha.core.BCmd
import dev.cheonha.core.Game
import dev.cheonha.core.migrate
import dev.cheonha.core.Outcome
import dev.cheonha.core.Save
import dev.cheonha.core.Setup
import dev.cheonha.core.advance
import dev.cheonha.core.battleRound
import dev.cheonha.core.endTurn
import dev.cheonha.core.finishBattle
import dev.cheonha.core.handleCaptive
import dev.cheonha.core.resolving
import java.io.File

enum class Screen { TITLE, NEW_GAME, LOAD, MAIN, OFFICERS, FACTIONS, SETTINGS, CHRONICLE }

enum class Sfx(val res: Int, val volume: Float) {
    TAP(R.raw.sfx_tap, 0.5f), OK(R.raw.sfx_ok, 0.7f), FAIL(R.raw.sfx_fail, 0.7f), TURN(R.raw.sfx_turn, 0.8f),
    HIT(R.raw.sfx_hit, 0.9f), WIN(R.raw.sfx_win, 0.9f), LOSE(R.raw.sfx_lose, 0.9f),
}

class Sound(private val ctx: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val ids = Sfx.entries.associateWith { pool.load(ctx, it.res, 1) }
    private var player: MediaPlayer? = null
    private var track = 0
    private var wanted = 0
    private var foreground = true
    var sfxOn = true
    var musicOn = true
        set(v) { field = v; apply() }

    fun play(s: Sfx) {
        if (sfxOn) pool.play(ids[s] ?: return, s.volume, s.volume, 1, 0, 1f)
    }

    /** 0 없음, 1 평시, 2 전투 */
    fun music(t: Int) { wanted = t; apply() }
    fun pause() { foreground = false; apply() }
    fun resume() { foreground = true; apply() }

    private fun apply() {
        val target = if (musicOn && foreground) wanted else 0
        if (target == track) return
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        track = target
        if (target == 0) return
        player = MediaPlayer.create(ctx, if (target == 2) R.raw.bgm_battle else R.raw.bgm_map)?.apply {
            isLooping = true
            setVolume(0.45f, 0.45f)
            start()
        }
    }

    fun release() { player?.release(); player = null; pool.release() }
}

class Vm(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val sound = Sound(app).also {
        it.sfxOn = prefs.getBoolean("sfx", true)
        it.musicOn = prefs.getBoolean("music", true)
    }

    var game: Game? = null
        private set
    var tick by mutableIntStateOf(0)
        private set
    var screen by mutableStateOf(Screen.TITLE)
    var selected by mutableIntStateOf(-1)
    var toast by mutableStateOf("")
    var toastOk by mutableStateOf(true)
    var toastSeq by mutableIntStateOf(0)
        private set
    var showReport by mutableStateOf(false)
    var toastShown = 0
    var mapZoom by mutableFloatStateOf(1f)
    var mapPanX by mutableFloatStateOf(0f)
    var mapPanY by mutableFloatStateOf(0f)

    /** 전투 건너뛰기 설정. 게임을 시작하거나 불러올 때 이 값을 쓴다. */
    val skipBattles: Boolean get() = prefs.getBoolean("skipBattles", false)

    val g: Game get() = game!!

    val updater get() = getApplication<CheonhaApp>().updater

    fun bump() { tick++ }

    /** 화면 함수 맨 위에서 부르면 게임 상태가 바뀔 때마다 그 화면이 다시 그려진다. */
    fun observe(): Int = tick

    fun say(msg: String, ok: Boolean = true) {
        toast = msg; toastOk = ok; toastSeq++
    }

    fun go(s: Screen) { sound.play(Sfx.TAP); screen = s }

    /** 명령을 실행하고 결과를 한 줄로 알린다. */
    fun act(block: Game.() -> Outcome): Boolean {
        val r = g.block()
        sound.play(if (r.ok) Sfx.OK else Sfx.FAIL)
        say(r.msg, r.ok)
        if (g.battle != null) sound.music(2)
        if (g.over == 1) sound.play(Sfx.WIN)
        if (g.battle == null) autosave()
        bump()
        return r.ok
    }

    fun start(scn: Int, ruler: String, difficulty: Int) {
        val seed = System.nanoTime() or 1L
        game = Setup.newGame(scn, ruler, difficulty, seed)
        game!!.skipBattles = skipBattles
        mapZoom = 1f; mapPanX = 0f; mapPanY = 0f
        selected = g.off(g.fac(g.player).ruler).city
        showReport = false
        screen = Screen.MAIN
        sound.music(1)
        autosave()
        bump()
    }

    fun endTurn() {
        if (g.resolving || g.battle != null) return
        sound.play(Sfx.TURN)
        g.endTurn()
        afterAdvance(turnEnded = true)
    }

    private fun afterAdvance(turnEnded: Boolean) {
        val game = g
        if (game.battle != null) {
            sound.music(2)
        } else {
            sound.music(1)
            if (!game.resolving) {
                autosave()
                if (turnEnded) showReport = game.report.any { it.level >= 1 }
            }
        }
        if (game.over == 1) sound.play(Sfx.WIN)
        if (game.over == 2) sound.play(Sfx.LOSE)
        bump()
    }

    fun battleCmd(cmd: BCmd, duelPick: Int = -1) {
        val b = g.battle ?: return
        g.battleRound(b, cmd, duelPick)
        sound.play(Sfx.HIT)
        bump()
    }

    fun closeBattle() {
        val b = g.battle ?: return
        val wasResolving = g.resolving
        val won = (b.result == 1) == (b.atkFaction == g.player)
        g.finishBattle(b)
        if (g.over == 0) sound.play(if (won) Sfx.WIN else Sfx.LOSE)
        if (wasResolving) g.advance()
        afterAdvance(turnEnded = wasResolving)
    }

    fun captive(id: Int, action: Int) {
        val r = g.handleCaptive(id, action)
        sound.play(if (r.ok) Sfx.OK else Sfx.FAIL)
        say(r.msg, r.ok)
        autosave()
        bump()
    }

    fun setSkipBattles(v: Boolean) {
        prefs.edit().putBoolean("skipBattles", v).apply()
        game?.skipBattles = v
        bump()
    }

    fun setSfx(v: Boolean) { sound.sfxOn = v; prefs.edit().putBoolean("sfx", v).apply(); bump() }
    fun setMusic(v: Boolean) { sound.musicOn = v; prefs.edit().putBoolean("music", v).apply(); bump() }

    // ---- 저장. slot 0 은 자동 저장이다.
    private fun file(slot: Int) = File(getApplication<Application>().filesDir, "save$slot.json")
    private fun infoFile(slot: Int) = File(getApplication<Application>().filesDir, "save$slot.txt")

    fun saveInfo(slot: Int): String? = infoFile(slot).takeIf { it.exists() && file(slot).exists() }?.readText()

    fun save(slot: Int): Boolean {
        val game = game ?: return false
        // 임시 파일에 다 쓴 뒤 이름을 바꿔서, 쓰는 도중에 앱이 꺼져도 앞선 저장이 깨지지 않게 한다.
        return runCatching {
            val tmp = File(file(slot).path + ".tmp")
            tmp.writeText(Save.encode(game))
            if (!tmp.renameTo(file(slot))) { file(slot).delete(); check(tmp.renameTo(file(slot))) }
            infoFile(slot).writeText("${game.fac(game.player).name} · ${game.dateText} · 도시 ${game.citiesOf(game.player).size}")
        }.isSuccess
    }

    fun autosave() { if (game?.over == 0) save(0) }

    fun load(slot: Int): Boolean {
        val loaded = runCatching { Save.decode(file(slot).readText()) }.getOrNull() ?: return false
        // 전투 도중에 저장된 판은 그 전투가 끝날 때까지 저장 당시 방식대로 둔다.
        if (loaded.battle == null) loaded.skipBattles = skipBattles
        loaded.migrate()
        game = loaded
        selected = loaded.citiesOf(loaded.player).firstOrNull()?.id ?: 0
        showReport = false
        mapZoom = 1f; mapPanX = 0f; mapPanY = 0f
        screen = Screen.MAIN
        sound.music(if (loaded.battle != null) 2 else 1)
        bump()
        return true
    }

    fun quitToTitle() {
        autosave()
        game = null
        screen = Screen.TITLE
        sound.music(0)
        bump()
    }

    override fun onCleared() { sound.release() }
}
