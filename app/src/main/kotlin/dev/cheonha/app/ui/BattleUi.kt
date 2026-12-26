package dev.cheonha.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.cheonha.app.Vm
import dev.cheonha.core.BCmd
import dev.cheonha.core.Battle
import dev.cheonha.core.availableCmds
import dev.cheonha.core.battleChampion
import dev.cheonha.core.battleCommander
import dev.cheonha.core.commanderStyle
import dev.cheonha.core.j
import dev.cheonha.core.troopText

@Composable
private fun ArmyCard(title: String, faction: String, color: Color, troops: Int, start: Int, morale: Int, names: String, extra: String, mine: Boolean, modifier: Modifier) {
    val p = P
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(p.surface)
            .border(1.dp, if (mine) p.ink else p.line, RoundedCornerShape(14.dp)).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(color, 10)
            Spacer(Modifier.width(6.dp))
            Tx(title, T.label, p.sub)
            if (mine) { Spacer(Modifier.width(6.dp)); Tx("아군", T.label, p.ink) }
        }
        Tx(faction, T.bodyB, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        Tx(troopText(troops), T.title)
        Meter(if (start > 0) troops / start.toFloat() else 0f, color, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tx("사기 $morale", T.small, if (morale < 30) p.bad else p.ink, Modifier.width(64.dp))
            Meter(morale / 100f, if (morale < 30) p.bad else p.sub, Modifier.weight(1f))
        }
        if (extra.isNotEmpty()) Tx(extra, T.small, p.ink, Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(6.dp))
        Tx(names.ifEmpty { "장수 없음" }, T.label, p.sub, maxLines = 2)
    }
}

@Composable
fun BattleScreen(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    val b: Battle = g.battle ?: return
    val playerAtk = b.atkFaction == g.player
    var picking by remember { mutableStateOf(false) }
    val atkColor = factionColor(g.fac(b.atkFaction).color)
    val defColor = if (b.defFaction >= 0) factionColor(g.fac(b.defFaction).color) else P.sub
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Tx("${g.cities[b.target].name} 전투", T.title, modifier = Modifier.weight(1f))
            Tx(if (b.result == 0) "${b.round} / ${Battle.MAX_ROUNDS} 라운드" else "종료", T.small, P.sub)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ArmyCard(
                "공격", g.fac(b.atkFaction).name, atkColor, b.atkTroops, b.startAtk, b.atkMorale,
                b.atkOfficers.joinToString(" ") { g.off(it).name }, if (b.water) "수로로 공격" else "", playerAtk, Modifier.weight(1f),
            )
            ArmyCard(
                "수비", if (b.defFaction >= 0) g.fac(b.defFaction).name else "", defColor, b.defTroops, b.startDef, b.defMorale,
                b.defOfficers.joinToString(" ") { g.off(it).name }, "성벽 ${b.wall}", !playerAtk, Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        val foe = g.battleCommander(b, !playerAtk)
        if (foe != null) Tx("적 총대장 ${foe.name} · ${g.commanderStyle(b, !playerAtk)}", T.small, P.sub)
        Spacer(Modifier.height(8.dp))
        // 최근 기록이 위로 오게 보여 준다.
        Column(Modifier.weight(1f).heightIn(min = 44.dp).fillMaxWidth().verticalScroll(rememberScrollState())) {
            val lines = b.lines.reversed()
            if (lines.isEmpty()) Tx("명령을 고르십시오. 돌격은 사격에, 사격은 수비에, 수비는 돌격에 강합니다. 계략이 통하면 화공·혼란·매복 중 하나가 일어나고, 공성으로 성벽을 깎으면 수비군이 받는 피해가 커집니다.", T.small, P.sub)
            for ((i, line) in lines.withIndex()) Tx(line, if (i == 0) T.body else T.small, if (i == 0) P.ink else P.sub, Modifier.padding(vertical = 3.dp))
        }
        Divider()
        Spacer(Modifier.height(10.dp))
        if (b.result != 0) {
            val won = (b.result == 1) == playerAtk
            val cityName = g.cities[b.target].name.j("을", "를")
            Tx(
                when {
                    b.result == 1 && playerAtk -> "$cityName 차지했습니다."
                    b.result == 1 -> "$cityName 빼앗겼습니다."
                    playerAtk -> "성을 빼앗지 못했습니다. 남은 병력은 돌아갑니다."
                    else -> "$cityName 지켜냈습니다."
                },
                T.head, if (won) P.good else P.bad,
            )
            Spacer(Modifier.height(10.dp))
            Btn("확인", Modifier.fillMaxWidth(), primary = true) { vm.closeBattle() }
        } else if (picking) {
            val rival = g.battleChampion(b, !playerAtk)
            Tx("일기토에 내보낼 장수 · 한 전투에 한 번만 청할 수 있습니다", T.small, P.ink)
            Tx(
                (if (rival != null) "상대는 ${rival.name}(무력 ${rival.war}). " else "") + "무력이 8 넘게 앞서면 상대가 응하지 않고, 그 라운드는 공격하지 못합니다. 지면 사기가 크게 떨어지고 장수가 잡힐 수 있습니다.",
                T.label, P.sub, Modifier.padding(bottom = 4.dp),
            )
            val mine = (if (playerAtk) b.atkOfficers else b.defOfficers).map { g.off(it) }.sortedByDescending { it.war }
            Column(Modifier.heightIn(max = 230.dp).verticalScroll(rememberScrollState())) {
                for (o in mine.take(5)) PickRow(o.name, "무력 ${o.war}" + if (o.skill.label == "맹장") " · 맹장" else "") { picking = false; vm.battleCmd(BCmd.DUEL, o.id) }
            }
            Btn("돌아가기", Modifier.fillMaxWidth().padding(top = 6.dp)) { picking = false }
        } else {
            val stunned = if (playerAtk) b.atkStun else b.defStun
            if (stunned) {
                Tx("아군이 혼란에 빠져 이번 라운드는 움직이지 못합니다.", T.small, P.bad, Modifier.padding(bottom = 8.dp))
                Btn("다음", Modifier.fillMaxWidth(), primary = true) { vm.battleCmd(BCmd.NONE) }
            } else {
                val cmds = g.availableCmds(b, playerAtk)
                for (row in cmds.chunked(2)) {
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (cmd in row) {
                            val p = P
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(p.surface).border(1.dp, p.line, RoundedCornerShape(12.dp))
                                    .clickable { if (cmd == BCmd.DUEL) picking = true else vm.battleCmd(cmd) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Tx(cmd.label, T.bodyB, if (cmd == BCmd.RETREAT) p.sub else p.ink)
                                Tx(cmd.hint, T.label, p.sub, maxLines = 1)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

