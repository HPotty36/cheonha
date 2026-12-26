package dev.cheonha.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.cheonha.app.Screen
import dev.cheonha.app.Vm
import dev.cheonha.core.Officer
import dev.cheonha.core.Skill
import dev.cheonha.core.Status
import dev.cheonha.core.approxTroopText
import dev.cheonha.core.troopText

private val SORTS = listOf("통솔", "무력", "지력", "정치", "매력", "충성")

private fun sortKey(o: Officer, i: Int): Int = when (i) { 0 -> o.ldr; 1 -> o.war; 2 -> o.int; 3 -> o.pol; 4 -> o.cha; else -> o.loyalty }

@Composable
fun OfficersScreen(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    var tab by remember { mutableIntStateOf(0) }
    var sort by remember { mutableIntStateOf(0) }
    var detail by remember { mutableIntStateOf(-1) }
    val list = when (tab) {
        0 -> g.officersOf(g.player)
        1 -> g.officers.filter { it.status == Status.FREE && it.found && g.cities[it.city].owner == g.player }
        else -> g.officers.filter { it.status == Status.ACTIVE && it.faction != g.player }
    }.sortedByDescending { sortKey(it, sort) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("장수", onBack = { vm.screen = Screen.MAIN })
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((i, name) in listOf("내 장수", "내 땅의 재야", "다른 세력").withIndex()) Chip(name, tab == i) { tab = i; if (i != 0 && sort == 5) sort = 0 }
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tx("정렬", T.label, P.sub)
            for ((i, name) in SORTS.withIndex()) if (tab == 0 || i < 5) Chip(name, sort == i) { sort = i }
        }
        Tx("${list.size}명", T.label, P.sub, Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
        LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp)) {
            items(list, key = { it.id }) { o ->
                val where = g.cities[o.city].name
                val role = when {
                    o.status == Status.ACTIVE && g.fac(o.faction).ruler == o.id -> "  군주"
                    o.status == Status.ACTIVE && g.cities[o.city].governor == o.id -> "  태수"
                    else -> ""
                }
                val place = if (tab == 2) "${g.fac(o.faction).name} · $where" else where
                val right = when {
                    tab == 0 -> if (o.acted) "행동함" else "충성 ${o.loyalty}"
                    else -> ""
                }
                PickRow(o.name + role, "$place · " + statLine(o), right, dot = if (tab == 2) g.fac(o.faction).color else -1) { detail = o.id }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    Sheet(detail >= 0, onClose = { detail = -1 }, title = if (detail >= 0) g.off(detail).name else "") {
        vm.observe()
        if (detail < 0) return@Sheet
        val o = g.off(detail)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            val age = g.year - o.birth
            val state = when (o.status) {
                Status.ACTIVE -> "${g.fac(o.faction).name} 소속 · ${g.cities[o.city].name}"
                Status.FREE -> "재야 · ${g.cities[o.city].name}"
                else -> ""
            }
            Tx("${age}세 · $state", T.small, P.sub)
            Spacer(Modifier.height(12.dp))
            for ((name, v) in listOf("통솔" to o.ldr, "무력" to o.war, "지력" to o.int, "정치" to o.pol, "매력" to o.cha)) {
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tx(name, T.small, P.sub, Modifier.width(44.dp))
                    Tx("$v", T.bodyB, P.ink, Modifier.width(36.dp))
                    Meter(v / 100f, if (v >= 90) P.ink else P.sub, Modifier.weight(1f))
                }
            }
            if (o.skill != Skill.NONE) {
                Spacer(Modifier.height(10.dp))
                Tx("특기 ${o.skill.label}", T.bodyB)
                Tx(o.skill.desc, T.small, P.sub)
            }
            if (o.status == Status.ACTIVE && o.faction == g.player) {
                Spacer(Modifier.height(14.dp))
                Btn("${g.cities[o.city].name} 보기", Modifier.fillMaxWidth()) { vm.selected = o.city; detail = -1; vm.screen = Screen.MAIN }
            }
        }
    }
}

@Composable
fun FactionsScreen(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    val list = g.factions.filter { it.alive }.sortedByDescending { g.citiesOf(it.id).size * 1000000 + g.troopsOf(it.id) / 100 }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("세력", onBack = { vm.screen = Screen.MAIN })
        LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp)) {
            items(list, key = { it.id }) { f ->
                val me = f.id == g.player
                val troops = if (me) troopText(g.troopsOf(f.id)) else approxTroopText(g.troopsOf(f.id))
                val relation = when {
                    me -> "우리 세력"
                    g.allied(g.player, f.id) -> "동맹 · ${g.fac(g.player).ally[f.id]!! - g.turn}개월 남음"
                    g.truced(g.player, f.id) -> "정전 · ${g.fac(g.player).truce[f.id]!! - g.turn}개월 남음"
                    else -> "우호 ${g.favor(g.player, f.id)}"
                }
                PickRow(
                    f.name + if (me) "" else "  ${f.persona.label}",
                    "도시 ${g.citiesOf(f.id).size} · 장수 ${g.officersOf(f.id).size} · 병력 $troops",
                    relation, dot = f.color,
                ) {
                    vm.selected = g.off(f.ruler).city
                    vm.screen = Screen.MAIN
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/** 전투에서 잡은 장수를 어떻게 할지 고른다. */
@Composable
fun CaptiveSheet(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    val id = g.pendingCaptives.firstOrNull() ?: -1
    Sheet(id >= 0, onClose = {}, title = "사로잡은 장수", closable = false) {
        vm.observe()
        val cur = vm.g.pendingCaptives.firstOrNull() ?: return@Sheet
        val o = vm.g.off(cur)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Tx(o.name, T.title)
            Tx(statLine(o), T.small, P.sub)
            val from = if (o.faction >= 0 && vm.g.fac(o.faction).alive) vm.g.fac(o.faction).name + " 소속" else "돌아갈 세력 없음"
            Tx(from + if (vm.g.pendingCaptives.size > 1) " · 남은 포로 ${vm.g.pendingCaptives.size}명" else "", T.small, P.sub)
            Spacer(Modifier.height(14.dp))
            Btn("등용 권유", Modifier.fillMaxWidth(), primary = true) { vm.captive(cur, 0) }
            Tx("등용을 거절하면 풀어 줍니다.", T.label, P.sub, Modifier.padding(top = 4.dp, bottom = 10.dp, start = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("석방", Modifier.weight(1f)) { vm.captive(cur, 1) }
                Btn("처단", Modifier.weight(1f)) { vm.captive(cur, 2) }
            }
        }
    }
}
