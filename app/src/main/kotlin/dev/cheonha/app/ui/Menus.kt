package dev.cheonha.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.cheonha.app.Screen
import dev.cheonha.app.Vm
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.unit.sp
import dev.cheonha.core.Setup
import dev.cheonha.core.Status
import dev.cheonha.core.TITLES
import dev.cheonha.core.titleOf
import dev.cheonha.core.World
import dev.cheonha.core.troopText
import kotlinx.coroutines.delay

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Tx("‹", T.display, P.ink, Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onBack).padding(horizontal = 14.dp))
        Tx(title, T.title, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun TitleScreen(vm: Vm, tick: Int) {
    vm.observe()
    val auto = vm.saveInfo(0)
    LaunchedEffect(Unit) { vm.updater.checkQuietly() }
    // 바탕에 적벽 무렵의 판도를 옅게 깐다.
    val colors = remember {
        val map = HashMap<Int, Int>()
        for (f in World.scenarios.first { it.name == "적벽" }.factions) for ((name, _) in f.cities) map[World.cityId(name)] = f.color
        map
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            MiniMap(Modifier.fillMaxSize().padding(top = 20.dp, start = 12.dp, end = 12.dp), faint = true) { id -> colors[id]?.let { factionColor(it) } }
            Watermark("天下一統", Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = 18.dp), size = 80)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Dot(factionColor(1), 12); Dot(factionColor(5), 12); Dot(factionColor(6), 12)
            }
            Spacer(Modifier.height(12.dp))
            Tx("천하일통", T.display.copy(fontSize = 40.sp, lineHeight = 48.sp))
            Tx("삼국지 턴제 전략", T.body, P.sub)
            Spacer(Modifier.height(6.dp))
            Tx("도시 ${World.cityDefs.size} · 시나리오 ${World.scenarios.size}", T.label, P.sub)
            Spacer(Modifier.height(28.dp))
            UpdateLine(
                vm.updater,
                Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(14.dp)).background(P.surface).border(1.dp, P.line, RoundedCornerShape(14.dp)).padding(14.dp),
            )
            if (auto != null) {
                Btn("이어 하기", Modifier.fillMaxWidth(), primary = true) { vm.sound.play(dev.cheonha.app.Sfx.TAP); if (!vm.load(0)) vm.say("저장 파일을 읽지 못했습니다.", false) }
                Tx(auto, T.label, P.sub, Modifier.padding(top = 6.dp, bottom = 14.dp, start = 4.dp))
            }
            Btn("새 게임", Modifier.fillMaxWidth(), primary = auto == null) { vm.go(Screen.NEW_GAME) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("불러오기", Modifier.weight(1f)) { vm.go(Screen.LOAD) }
                Btn("설정", Modifier.weight(1f)) { vm.go(Screen.SETTINGS) }
            }
            Spacer(Modifier.height(10.dp))
            Tx("v${vm.updater.current}", T.label, P.sub, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
fun NewGameScreen(vm: Vm) {
    var scn by remember { mutableIntStateOf(-1) }
    var ruler by remember { mutableStateOf("") }
    var difficulty by remember { mutableIntStateOf(1) }
    var ask by remember { mutableStateOf("") }
    BackHandler(enabled = scn >= 0) { scn = -1; ruler = "" }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(if (scn < 0) "시나리오" else World.scenarios[scn].name, onBack = {
            if (scn >= 0) { scn = -1; ruler = "" } else vm.screen = Screen.TITLE
        })
        if (scn < 0) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (s in World.scenarios.sortedBy { it.year }) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.surface)
                            .border(1.dp, P.line, RoundedCornerShape(16.dp))
                            .clickable { vm.sound.play(dev.cheonha.app.Sfx.TAP); scn = s.id }.padding(18.dp),
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Tx(s.name, T.title)
                            Spacer(Modifier.width(8.dp))
                            Tx("${s.year}년 ${s.month}월 · 세력 ${s.factions.size}", T.small, P.sub)
                        }
                        Spacer(Modifier.height(6.dp))
                        Tx(s.desc, T.small, P.sub)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (f in s.factions) Dot(factionColor(f.color), 8)
                        }
                    }
                }
            }
        } else {
            val infos = remember(scn) { Setup.rulers(scn) }
            Tx("군주를 고르십시오. 별이 많을수록 어렵습니다.", T.small, P.sub, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                for (info in infos) {
                    val on = ruler == info.name
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) P.raised else P.surface)
                            .border(1.dp, if (on) P.ink else P.line, RoundedCornerShape(12.dp))
                            .clickable { vm.sound.play(dev.cheonha.app.Sfx.TAP); ruler = info.name }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Dot(factionColor(info.color), 12)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Tx(info.name, T.bodyB)
                            Tx("도시 ${info.cities} · 장수 ${info.officers} · 병력 ${troopText(info.troops)}", T.label, P.sub)
                        }
                        Tx(stars(info.stars), T.small, P.sub)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Divider()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tx("난이도", T.small, P.sub)
                    for ((i, name) in listOf("쉬움", "보통", "어려움").withIndex()) Chip(name, difficulty == i) { difficulty = i }
                }
                Spacer(Modifier.height(10.dp))
                Btn(if (ruler.isEmpty()) "군주를 고르십시오" else "${ro(ruler)} 시작", Modifier.fillMaxWidth(), primary = true, enabled = ruler.isNotEmpty()) {
                    val auto = vm.saveInfo(0)
                    if (auto != null) ask = "이어 하던 게임($auto)의 자동 저장이 새 게임으로 바뀝니다. 저장 칸에 따로 둔 게임은 그대로 남습니다."
                    else vm.start(scn, ruler, difficulty)
                }
            }
        }
    }
    ConfirmSheet(ask, "새로 시작", onYes = { ask = ""; vm.start(scn, ruler, difficulty) }, onNo = { ask = "" })
}

@Composable
fun LoadScreen(vm: Vm, tick: Int) {
    vm.observe()
    val inGame = vm.game != null
    var ask by remember { mutableStateOf("") }
    var askYes by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf({}) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(if (inGame) "저장과 불러오기" else "불러오기", onBack = { vm.screen = if (inGame) Screen.MAIN else Screen.TITLE })
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (slot in 0..3) {
                val info = vm.saveInfo(slot)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.surface).border(1.dp, P.line, RoundedCornerShape(14.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Tx(if (slot == 0) "자동 저장" else "저장 $slot", T.bodyB)
                        Tx(info ?: "비어 있음", T.small, P.sub)
                    }
                    if (inGame && slot > 0) {
                        Btn("저장") {
                            val doSave = { if (vm.save(slot)) { vm.say("저장했습니다."); vm.bump() } else vm.say("저장하지 못했습니다.", false) }
                            if (info != null) { ask = "저장 ${slot}에 있는 게임($info)을 덮어씁니다."; askYes = "덮어쓰기"; pending = doSave } else doSave()
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Btn("불러오기", enabled = info != null) {
                        val doLoad = { if (!vm.load(slot)) vm.say("저장 파일을 읽지 못했습니다.", false) }
                        if (inGame) { ask = "지금 게임에서 저장하지 않은 진행은 사라집니다."; askYes = "불러오기"; pending = doLoad } else doLoad()
                    }
                }
            }
        }
    }
    ConfirmSheet(ask, askYes, onYes = { ask = ""; pending() }, onNo = { ask = "" })
}

@Composable
private fun SettingRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Tx(title, T.bodyB)
            if (desc.isNotEmpty()) Tx(desc, T.small, P.sub)
        }
        Toggle(checked, onChange)
    }
}

@Composable
fun SettingsScreen(vm: Vm, tick: Int) {
    vm.observe()
    val inGame = vm.game != null
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("설정", onBack = { vm.screen = if (inGame) Screen.MAIN else Screen.TITLE })
        Column(Modifier.padding(horizontal = 20.dp)) {
            SettingRow("효과음", "", vm.sound.sfxOn) { vm.setSfx(it) }
            Divider()
            SettingRow("배경 음악", "", vm.sound.musicOn) { vm.setMusic(it) }
            Divider()
            SettingRow("전투 건너뛰기", "전투를 자동으로 처리하고 결과만 봅니다.", vm.skipBattles) { vm.setSkipBattles(it) }
            Divider()
            UpdateLine(vm.updater, Modifier.fillMaxWidth().padding(vertical = 12.dp), always = true)
            Divider()
            if (inGame) {
                Spacer(Modifier.height(20.dp))
                Btn("저장과 불러오기", Modifier.fillMaxWidth()) { vm.go(Screen.LOAD) }
                Spacer(Modifier.height(10.dp))
                Btn("처음 화면으로", Modifier.fillMaxWidth()) { vm.quitToTitle() }
                Tx("지금 상태는 자동 저장됩니다.", T.label, P.sub, Modifier.padding(top = 6.dp, start = 4.dp))
            }
        }
    }
}

@Composable
fun GameOver(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    val won = g.over == 1
    val me = g.fac(g.player)
    val months = g.stats["turns"] ?: 0
    val heroes = g.officers.filter { it.faction == g.player && it.status == Status.ACTIVE && it.id != me.ruler && it.merit > 0 }.sortedByDescending { it.merit }.take(5)
    Box(Modifier.fillMaxSize()) {
        Watermark(if (won) "天下一統" else "一場春夢", Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 14.dp), size = 84)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            item {
                Spacer(Modifier.height(48.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(factionColor(me.color), 10)
                    Spacer(Modifier.width(8.dp))
                    Tx((if (g.startYear > 0) "${g.startYear}년 – " else "") + g.dateText, T.small, P.sub)
                }
                Spacer(Modifier.height(10.dp))
                Tx(if (won) "천하를\n통일했습니다" else "세력이\n멸망했습니다", T.display.copy(fontSize = 36.sp, lineHeight = 44.sp))
                Spacer(Modifier.height(10.dp))
                Tx(
                    if (won) "${TITLES[g.titleOf(g.player)]} ${me.name}의 깃발이 ${World.cityDefs.size}개 성에 모두 올랐습니다."
                    else "${me.name}에게는 더 지킬 성이 남지 않았습니다.",
                    T.body, P.sub,
                )
                Spacer(Modifier.height(20.dp))
                MiniMap(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(16.dp)).background(P.surface).border(1.dp, P.line, RoundedCornerShape(16.dp)).padding(10.dp)) { id ->
                    g.cities[id].owner.takeIf { it >= 0 }?.let { factionColor(g.fac(it).color) }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth()) {
                    Stat("걸린 시간", if (months > 0) "${months / 12}년 ${months % 12}개월" else "-", Modifier.weight(1.3f))
                    Stat("전투", "${g.stats["battlesWon"] ?: 0}승 ${g.stats["battlesLost"] ?: 0}패", Modifier.weight(1f))
                    Stat("빼앗은 성", "${g.stats["citiesTaken"] ?: 0}", Modifier.weight(0.8f))
                    Stat("등용", "${g.stats["recruited"] ?: 0}명", Modifier.weight(0.8f))
                }
                if (heroes.isNotEmpty()) {
                    Spacer(Modifier.height(22.dp))
                    Tx("공신", T.head)
                    Spacer(Modifier.height(6.dp))
                    for ((i, o) in heroes.withIndex()) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Tx("${i + 1}", T.bodyB, P.sub, Modifier.width(24.dp))
                            Column(Modifier.weight(1f)) {
                                Tx(o.name + rankTag(o), T.bodyB)
                                Tx(statLine(o), T.label, P.sub)
                            }
                            Tx("공적 ${o.merit}", T.small, P.sub)
                        }
                        if (i < heroes.size - 1) Divider()
                    }
                }
                if (g.chronicle.isNotEmpty()) {
                    Spacer(Modifier.height(22.dp))
                    Tx("연표", T.head)
                    Spacer(Modifier.height(2.dp))
                }
            }
            chronicleItems(g.chronicle.groupBy { it.year }.toSortedMap())
            item {
                Spacer(Modifier.height(20.dp))
                Btn("처음 화면으로", Modifier.fillMaxWidth(), primary = true) { vm.quitToTitle() }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

/** 명령 결과를 화면 위쪽에 잠깐 보여 준다. */
@Composable
fun ToastHost(vm: Vm) {
    val seq = vm.toastSeq
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(seq) {
        if (seq > vm.toastShown && vm.toast.isNotEmpty()) { vm.toastShown = seq; shown = true; delay(2600); shown = false }
    }
    Box(Modifier.fillMaxSize().padding(top = 56.dp, start = 16.dp, end = 16.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
            val p = P
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(p.ink).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dot(if (vm.toastOk) p.good else p.bad, 8)
                Spacer(Modifier.width(8.dp))
                Tx(vm.toast, T.small, p.bg)
            }
        }
    }
}
