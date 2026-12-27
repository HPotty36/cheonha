package dev.cheonha.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.cheonha.app.Sfx
import dev.cheonha.app.Vm
import dev.cheonha.core.Dev
import dev.cheonha.core.RANKS
import dev.cheonha.core.RANK_MERIT
import dev.cheonha.core.aidChance
import dev.cheonha.core.borders
import dev.cheonha.core.breakAlliance
import dev.cheonha.core.captiveChance
import dev.cheonha.core.demandSurrender
import dev.cheonha.core.jailed
import dev.cheonha.core.leadCap
import dev.cheonha.core.persuadeCaptive
import dev.cheonha.core.promote
import dev.cheonha.core.rankCost
import dev.cheonha.core.rankSlots
import dev.cheonha.core.rankedCount
import dev.cheonha.core.requestAid
import dev.cheonha.core.surrenderChance
import dev.cheonha.core.Officer
import dev.cheonha.core.Skill
import dev.cheonha.core.Status
import dev.cheonha.core.World
import dev.cheonha.core.allyChance
import dev.cheonha.core.appoint
import dev.cheonha.core.approxTroopText
import dev.cheonha.core.devGain
import dev.cheonha.core.develop
import dev.cheonha.core.discord
import dev.cheonha.core.draft
import dev.cheonha.core.draftAmount
import dev.cheonha.core.j
import dev.cheonha.core.launchAttack
import dev.cheonha.core.move
import dev.cheonha.core.ployChance
import dev.cheonha.core.proposeAlliance
import dev.cheonha.core.proposeTruce
import dev.cheonha.core.recruit
import dev.cheonha.core.recruitChance
import dev.cheonha.core.reward
import dev.cheonha.core.rumor
import dev.cheonha.core.scout
import dev.cheonha.core.search
import dev.cheonha.core.train
import dev.cheonha.core.trainGain
import dev.cheonha.core.tribute
import dev.cheonha.core.troopText
import dev.cheonha.core.truceChance

private enum class Act(val cat: Int, val label: String, val desc: String, val needsOfficer: Boolean = true) {
    AGRI(0, "개간", "농업을 올립니다 · 금 80"),
    COMM(0, "상업", "상업을 올립니다 · 금 80"),
    ORDER(0, "치안", "치안을 올립니다 · 금 30"),
    WALL(0, "축성", "성벽을 올립니다 · 금 120"),
    RELIEF(0, "구휼", "군량을 풀어 민심을 올립니다 · 군량 1,000"),
    DRAFT(1, "징병", "병사를 모읍니다 · 병사 8명에 금 1 · 민심이 낮으면 덜 모입니다"),
    TRAIN(1, "훈련", "훈련도와 사기를 올립니다"),
    MOVE(1, "이동·수송", "장수, 병력, 물자를 이웃한 내 도시로 보냅니다"),
    ATTACK(1, "출진", "이웃한 도시를 공격합니다 · 병사 20명에 군량 1 · 장수마다 이끄는 병력에 한도가 있습니다"),
    SEARCH(2, "탐색", "숨은 인재나 재물을 찾습니다"),
    RECRUIT(2, "등용", "재야 장수를 데려옵니다 · 이웃 세력의 장수는 예물 금 200"),
    REWARD(2, "포상", "금 100으로 충성도를 올립니다 · 장수의 행동을 쓰지 않습니다", false),
    APPOINT(2, "태수 임명", "도시를 맡을 장수를 정합니다", false),
    PROMOTE(2, "관직 임명", "공적을 쌓은 장수에게 관직을 줍니다 · 이끄는 병력과 충성도가 오릅니다", false),
    PERSUADE(2, "포로 설득", "이 도시에 가둔 포로에게 다시 등용을 권합니다 · 포로 한 명에 한 달 한 번"),
    ALLY(3, "동맹", "2년 동안 서로 공격하지 않습니다 · 예물 금 300, 거절당해도 듭니다"),
    TRUCE(3, "정전", "1년 동안 싸움을 멈춥니다 · 성사되면 금 500"),
    TRIBUTE(3, "공물", "금 300을 보내 우호도를 올립니다 · 우호도가 높으면 덜 공격해 옵니다"),
    AID(3, "원군 요청", "동맹에게 함께 칠 세력을 정해 달라고 청합니다 · 예물 금 300"),
    SURRENDER(3, "항복 권고", "훨씬 약한 이웃 세력에 항복을 권합니다 · 받아들이면 도시와 장수가 모두 넘어옵니다"),
    BREAK(3, "동맹 파기", "동맹을 깹니다 · 모든 세력의 우호도와 장수들의 충성도가 떨어집니다", false),
    RUMOR(4, "유언비어", "이웃한 도시의 민심과 치안을 떨어뜨립니다"),
    DISCORD(4, "이간", "이웃한 도시에 있는 장수의 충성도를 떨어뜨립니다"),
    SCOUT(4, "정찰", "이웃한 도시의 정보를 여섯 달 동안 봅니다"),
}

private val CATEGORY = listOf("내정", "군사", "인사", "외교", "계략")

fun rankTag(o: Officer): String = if (o.rank > 0) "  ${RANKS[o.rank]}" else ""

fun statLine(o: Officer): String =
    "통 ${o.ldr}  무 ${o.war}  지 ${o.int}  정 ${o.pol}  매 ${o.cha}" + if (o.skill != Skill.NONE) "  · ${o.skill.label}" else ""

@Composable
fun PickRow(title: String, sub: String, right: String = "", enabled: Boolean = true, selected: Boolean = false, dot: Int = -1, onClick: () -> Unit) {
    val p = P
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) p.raised else p.surface)
            .border(1.dp, if (selected) p.ink else p.line, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot >= 0) { Dot(factionColor(dot), 10); Spacer(Modifier.width(10.dp)) }
        Column(Modifier.weight(1f)) {
            Tx(title, T.bodyB, if (enabled) p.ink else p.sub, maxLines = 1)
            if (sub.isNotEmpty()) Tx(sub, T.label, p.sub)
        }
        if (right.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Tx(right, T.bodyB, if (enabled) p.ink else p.sub, maxLines = 1)
        }
    }
}

@Composable
private fun ScrollBody(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp), content = content)
}

@Composable
private fun Amount(label: String, value: Float, max: Int, onChange: (Float) -> Unit) {
    if (max <= 0) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Tx(label, T.small, P.sub, Modifier.width(44.dp))
        Slider(value, onChange, Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = P.ink, activeTrackColor = P.ink, inactiveTrackColor = P.raised))
        Tx("%,d".format((value * max).toInt()), T.small, P.ink, Modifier.width(72.dp).padding(start = 8.dp))
    }
}

@Composable
fun CommandSheet(vm: Vm, tick: Int, cityId: Int, category: Int, onClose: () -> Unit) {
    vm.observe()
    var act by remember { mutableStateOf<Act?>(null) }
    var tCity by remember { mutableIntStateOf(-1) }
    var tOff by remember { mutableIntStateOf(-1) }
    var tFac by remember { mutableIntStateOf(-1) }
    var tFac2 by remember { mutableIntStateOf(-1) }
    var picks by remember { mutableStateOf(setOf<Int>()) }
    var troops by remember { mutableFloatStateOf(0.8f) }
    var gold by remember { mutableFloatStateOf(0f) }
    var food by remember { mutableFloatStateOf(0f) }
    fun reset() { act = null; tCity = -1; tOff = -1; tFac = -1; tFac2 = -1; picks = setOf(); troops = 0.8f; gold = 0f; food = 0f }
    LaunchedEffect(category, cityId) { reset() }
    val close = { reset(); onClose() }
    val title = act?.label ?: CATEGORY.getOrElse(category) { "" }
    val back: (() -> Unit)? = if (act == null) null else {
        {
            when {
                tOff >= 0 -> tOff = -1
                tFac2 >= 0 -> tFac2 = -1
                tFac >= 0 -> tFac = -1
                tCity >= 0 -> { tCity = -1; picks = setOf() }
                else -> act = null
            }
        }
    }
    Sheet(category >= 0, onClose = close, title = title, onBack = back) {
        vm.observe()
        val g = vm.g
        val c = g.cities[cityId]
        if (c.owner != g.player) return@Sheet
        val idle = g.idleIn(cityId)
        val a = act
        Column {
        // 단계가 바뀌면 스크롤 위치를 처음으로 돌린다.
        key(a, tCity, tOff, tFac, tFac2) {
        ScrollBody(Modifier.weight(1f, fill = false)) {
            vm.observe()
            if (a == null) {
                if (idle.isEmpty()) Tx("이 도시의 장수는 이번 달에 모두 움직였습니다.", T.small, P.sub, Modifier.padding(bottom = 8.dp))
                for (x in Act.entries.filter { it.cat == category }) {
                    PickRow(x.label, x.desc, enabled = !x.needsOfficer || idle.isNotEmpty()) { vm.sound.play(Sfx.TAP); act = x; picks = setOf(); troops = if (x == Act.ATTACK) 0.8f else 0f; gold = 0f; food = 0f }
                }
                return@ScrollBody
            }

            // 장수 한 명을 고르면 바로 실행되는 명령
            @Composable
            fun officers(key: (Officer) -> Int, right: (Officer) -> String, run: (Officer) -> Unit) {
                if (idle.isEmpty()) { Tx("움직일 장수가 없습니다.", T.small, P.sub); return }
                for (o in idle.sortedByDescending(key)) PickRow(o.name, statLine(o), right(o)) { run(o) }
            }

            when (a) {
                Act.AGRI, Act.COMM, Act.ORDER, Act.WALL, Act.RELIEF -> {
                    val kind = Dev.valueOf(a.name)
                    val now = when (kind) { Dev.AGRI -> "${c.agri} / ${c.agriCap}"; Dev.COMM -> "${c.comm} / ${c.commCap}"; Dev.ORDER -> "${c.order} / 100"; Dev.WALL -> "${c.wall} / 100"; Dev.RELIEF -> "${c.morale} / 100" }
                    Tx("지금 $now · 금 %,d · 군량 %,d".format(c.gold, c.food), T.small, P.sub, Modifier.padding(bottom = 6.dp))
                    officers({ devGain(it, kind) }, { "+${devGain(it, kind)}~${devGain(it, kind) + 3}" }) { o -> vm.act { develop(cityId, o.id, kind) } }
                }
                Act.DRAFT -> {
                    Tx("병력 ${troopText(c.troops)} · 금 %,d · 인구 ${troopText(c.pop)} · 민심 ${c.morale}".format(c.gold), T.small, P.sub, Modifier.padding(bottom = 6.dp))
                    officers({ draftAmount(it, c) }, { "+" + troopText(draftAmount(it, c)) }) { o -> vm.act { draft(cityId, o.id) } }
                }
                Act.TRAIN -> {
                    Tx("훈련도 ${c.training} / 100", T.small, P.sub, Modifier.padding(bottom = 6.dp))
                    officers({ trainGain(it) }, { "+${trainGain(it)}" }) { o -> vm.act { train(cityId, o.id) } }
                }
                Act.SEARCH -> officers({ it.cha * 2 + it.int }, { "" }) { o -> vm.act { search(cityId, o.id) } }

                Act.MOVE -> {
                    val dests = World.adj[cityId].map { g.cities[it] }.filter { it.owner == g.player }
                    if (tCity < 0) {
                        if (dests.isEmpty()) Tx("이웃한 내 도시가 없습니다.", T.small, P.sub)
                        for (d in dests) PickRow(d.name, "병력 ${troopText(d.troops)} · 장수 ${g.inCity(d.id).size}명") { tCity = d.id; picks = setOf(); troops = 0f; gold = 0f; food = 0f }
                    } else {
                        Tx("${ro(g.cities[tCity].name)} 보낼 장수를 고르십시오. 한 명은 있어야 합니다.", T.small, P.sub, Modifier.padding(bottom = 6.dp))
                        for (o in idle.sortedByDescending { it.total }) {
                            PickRow(o.name, statLine(o), selected = o.id in picks) { picks = if (o.id in picks) picks - o.id else picks + o.id }
                        }
                        Spacer(Modifier.height(8.dp))
                        Amount("병력", troops, c.troops) { troops = it }
                        Amount("금", gold, c.gold) { gold = it }
                        Amount("군량", food, c.food) { food = it }
                    }
                }
                Act.ATTACK -> {
                    val targets = World.adj[cityId].map { g.cities[it] }.filter { it.owner != g.player }
                    if (tCity < 0) {
                        if (targets.isEmpty()) Tx("이웃한 다른 세력의 도시가 없습니다.", T.small, P.sub)
                        for (t in targets) {
                            val can = g.canAttack(g.player, t.owner)
                            val owner = if (t.owner >= 0) g.fac(t.owner).name else "주인 없음"
                            val troopsText = if (g.visible(t)) troopText(t.troops) else approxTroopText(t.troops)
                            val why = when { can -> ""; g.allied(g.player, t.owner) -> " · 동맹"; else -> " · 정전" }
                            PickRow(t.name, "$owner · 병력 $troopsText · 성벽 ${t.wall}$why", enabled = can, dot = if (t.owner >= 0) g.fac(t.owner).color else -1) { tCity = t.id; picks = setOf(); troops = 0.8f }
                        }
                    } else {
                        val t = g.cities[tCity]
                        val cap = picks.sumOf { leadCap(g.off(it)) }
                        val maxSend = if (picks.isEmpty()) c.troops else minOf(c.troops, cap)
                        val send = (troops * maxSend).toInt()
                        val enemy = if (g.visible(t)) troopText(t.troops) else approxTroopText(t.troops)
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            Stat("보내는 병력", troopText(send), Modifier.weight(1f))
                            Stat("${t.name} 병력", enemy, Modifier.weight(1f))
                            Stat("성벽", "${t.wall}", Modifier.weight(1f))
                        }
                        Amount("병력", troops, maxSend) { troops = it }
                        Tx("훈련 ${c.training} · 사기 ${c.spirit} · 군량 %,d 소모 (보유 %,d)".format(send / 20, c.food), T.label, P.sub, Modifier.padding(bottom = 8.dp))
                        val terrain = dev.cheonha.core.Lore.terrain[t.id]
                        if (terrain != dev.cheonha.core.Terrain.PLAIN) Tx("${terrain.label} · ${terrain.desc}", T.label, P.warn, Modifier.padding(bottom = 8.dp))
                        Tx("장수를 다섯 명까지 고르십시오. 통솔이 가장 높은 장수가 총대장입니다.", T.small, P.sub, Modifier.padding(bottom = 2.dp))
                        Tx(if (picks.isEmpty()) "장수마다 이끌 수 있는 병력이 정해져 있습니다. 통솔과 관직이 높을수록 많습니다." else "고른 장수들이 이끌 수 있는 병력 ${troopText(cap)} · 도시 병력 ${troopText(c.troops)}", T.label, if (picks.isNotEmpty() && cap < c.troops) P.warn else P.sub, Modifier.padding(bottom = 6.dp))
                        for (o in idle.sortedByDescending { it.ldr + it.war }) {
                            val on = o.id in picks
                            PickRow(o.name + rankTag(o), statLine(o), troopText(leadCap(o)), selected = on, enabled = on || picks.size < 5) { picks = if (on) picks - o.id else picks + o.id }
                        }
                    }
                }
                Act.RECRUIT -> {
                    if (tOff < 0) {
                        val free = g.freeIn(cityId)
                        val enemies = World.adj[cityId].flatMap { g.inCity(it) }.filter { it.faction != g.player && g.fac(it.faction).ruler != it.id && g.canAttack(g.player, it.faction) }
                        if (free.isEmpty() && enemies.isEmpty()) Tx("등용할 사람이 없습니다. 탐색으로 재야 장수를 찾아보십시오.", T.small, P.sub)
                        if (free.isNotEmpty()) Tx("이 도시의 재야", T.label, P.sub, Modifier.padding(vertical = 4.dp))
                        for (o in free.sortedByDescending { it.total }) PickRow(o.name, statLine(o)) { tOff = o.id }
                        if (enemies.isNotEmpty()) Tx("이웃 도시의 장수 · 충성도가 낮을수록 잘 넘어옵니다", T.label, P.sub, Modifier.padding(vertical = 4.dp))
                        for (o in enemies.sortedBy { it.loyalty }) {
                            val seen = g.visible(g.cities[o.city])
                            PickRow(o.name, "${g.cities[o.city].name} · ${g.fac(o.faction).name} · " + statLine(o), if (seen) "충성 ${o.loyalty}" else "충성 ?", dot = g.fac(o.faction).color) { tOff = o.id }
                        }
                    } else {
                        val t = g.off(tOff)
                        val seen = t.status == Status.FREE || g.visible(g.cities[t.city])
                        Tx("${t.name}에게 보낼 장수", T.small, P.sub, Modifier.padding(bottom = 6.dp))
                        officers({ g.recruitChance(it, t) }, { if (seen) "${g.recruitChance(it, t)}%" else "?" }) { o -> vm.act { recruit(cityId, o.id, t.id) }; tOff = -1 }
                    }
                }
                Act.REWARD -> {
                    Tx("금 %,d".format(c.gold), T.small, P.sub, Modifier.padding(bottom = 6.dp))
                    for (o in g.inCity(cityId).filter { it.id != g.fac(g.player).ruler }.sortedBy { it.loyalty }) {
                        PickRow(o.name, statLine(o), "충성 ${o.loyalty}", enabled = o.loyalty < 100 && c.gold >= 100) { vm.act { reward(cityId, o.id) } }
                    }
                }
                Act.APPOINT -> {
                    for (o in g.inCity(cityId).sortedByDescending { it.ldr + it.pol }) {
                        PickRow(o.name, statLine(o), if (o.id == c.governor) "태수" else "") { if (vm.act { appoint(cityId, o.id) }) close() }
                    }
                }
                Act.PROMOTE -> {
                    Tx("관직 자리 ${g.rankedCount(g.player)} / ${g.rankSlots(g.player)} · 금 %,d · 도시가 늘어 작위가 오르면 자리도 늘어납니다".format(c.gold), T.small, P.sub, Modifier.padding(bottom = 6.dp))
                    for (o in g.inCity(cityId).filter { it.id != g.fac(g.player).ruler }.sortedByDescending { it.merit }) {
                        val next = o.rank + 1
                        val top = next >= RANKS.size
                        val ready = !top && o.merit >= RANK_MERIT[next] && c.gold >= rankCost(next)
                        val right = when { top -> "최고 관직"; o.merit < RANK_MERIT[next] -> "공적 ${RANK_MERIT[next]} 필요"; else -> "${RANKS[next]} · 금 ${rankCost(next)}" }
                        PickRow(o.name + rankTag(o), "공적 ${o.merit} · 충성 ${o.loyalty} · 이끄는 병력 ${troopText(leadCap(o))}", right, enabled = ready) { vm.act { promote(cityId, o.id) } }
                    }
                }
                Act.PERSUADE -> {
                    val held = g.jailed(g.player).filter { it.city == cityId }
                    if (tOff < 0) {
                        if (held.isEmpty()) Tx("이 도시에 가둔 포로가 없습니다.", T.small, P.sub)
                        for (t in held.sortedByDescending { it.total }) {
                            val home = if (t.faction >= 0 && g.fac(t.faction).alive) g.fac(t.faction).name else "돌아갈 세력 없음"
                            PickRow(t.name, "$home · " + statLine(t), if (t.askedTurn == g.turn) "이번 달 권함" else "", enabled = t.askedTurn != g.turn) { tOff = t.id }
                        }
                        if (held.isNotEmpty()) Tx("오래 갇혀 있을수록, 돌아갈 세력이 없을수록 잘 넘어옵니다. 몸값, 맞교환, 석방, 처단은 장수 화면의 포로 탭에서 합니다.", T.label, P.sub, Modifier.padding(top = 6.dp))
                    } else {
                        val t = g.off(tOff)
                        Tx("${t.name}에게 보낼 장수", T.small, P.sub, Modifier.padding(bottom = 6.dp))
                        officers({ g.captiveChance(t, g.player, it.cha) }, { "${g.captiveChance(t, g.player, it.cha)}%" }) { o -> vm.act { persuadeCaptive(cityId, o.id, t.id) }; tOff = -1 }
                    }
                }
                Act.SURRENDER -> {
                    if (tFac < 0) {
                        val best = idle.maxByOrNull { it.pol }
                        val near = g.factions.filter { it.alive && it.id != g.player && g.borders(g.player, it.id) && g.canAttack(g.player, it.id) }
                        if (near.isEmpty()) Tx("국경을 맞댄 세력이 없습니다.", T.small, P.sub)
                        Tx("우리 힘이 네 배를 넘고 상대 도시가 셋 이하일 때만 귀를 기울입니다.", T.label, P.sub, Modifier.padding(bottom = 6.dp))
                        for (f in near.sortedByDescending { if (best != null) g.surrenderChance(best, it.id) else 0 }) {
                            val ch = if (best != null) g.surrenderChance(best, f.id) else 0
                            PickRow(f.name, "도시 ${g.citiesOf(f.id).size} · ${f.persona.label}", if (ch > 0) "최대 $ch%" else "듣지 않음", enabled = ch > 0, dot = f.color) { tFac = f.id }
                        }
                    } else {
                        Tx("${g.fac(tFac).name}에게 보낼 사신", T.small, P.sub, Modifier.padding(bottom = 6.dp))
                        officers({ g.surrenderChance(it, tFac) }, { "${g.surrenderChance(it, tFac)}%" }) { o -> if (vm.act { demandSurrender(cityId, o.id, tFac) }) tFac = -1 }
                    }
                }
                Act.AID -> {
                    val allies = g.factions.filter { it.alive && it.id != g.player && g.allied(g.player, it.id) }
                    when {
                        tFac < 0 -> {
                            if (allies.isEmpty()) Tx("동맹을 맺은 세력이 없습니다.", T.small, P.sub)
                            for (f in allies) {
                                val busy = if (f.aidUntil > g.turn && f.aidTarget >= 0) " · ${g.fac(f.aidTarget).name} 공격 약속 ${f.aidUntil - g.turn}개월 남음" else ""
                                PickRow(f.name, "도시 ${g.citiesOf(f.id).size} · 우호 ${g.favor(g.player, f.id)}$busy", dot = f.color) { tFac = f.id }
                            }
                        }
                        tFac2 < 0 -> {
                            val targets = g.factions.filter { it.alive && it.id != g.player && it.id != tFac && g.canAttack(tFac, it.id) && g.borders(tFac, it.id) }
                            Tx("${g.fac(tFac).name.j("이", "가")} 칠 세력을 고르십시오.", T.small, P.sub, Modifier.padding(bottom = 6.dp))
                            if (targets.isEmpty()) Tx("${g.fac(tFac).name.j("이", "가")} 칠 수 있는 이웃 세력이 없습니다.", T.small, P.sub)
                            for (f in targets) PickRow(f.name, "도시 ${g.citiesOf(f.id).size} · ${f.persona.label}", dot = f.color) { tFac2 = f.id }
                        }
                        else -> {
                            Tx("${g.fac(tFac).name}에게 보낼 사신 · 금 %,d".format(c.gold), T.small, P.sub, Modifier.padding(bottom = 6.dp))
                            officers({ g.aidChance(it, tFac) }, { "${g.aidChance(it, tFac)}%" }) { o -> if (vm.act { requestAid(cityId, o.id, tFac, tFac2) }) { tFac2 = -1; tFac = -1 } }
                        }
                    }
                }
                Act.BREAK -> {
                    val allies = g.factions.filter { it.alive && it.id != g.player && g.allied(g.player, it.id) }
                    if (tFac < 0) {
                        if (allies.isEmpty()) Tx("동맹을 맺은 세력이 없습니다.", T.small, P.sub)
                        for (f in allies) PickRow(f.name, "도시 ${g.citiesOf(f.id).size} · 동맹 ${f.ally[g.player]?.minus(g.turn) ?: 0}개월 남음", dot = f.color) { tFac = f.id }
                    } else {
                        Tx("${g.fac(tFac).name.j("과", "와")} 맺은 동맹을 깹니다. 그 세력의 우호도가 크게 떨어지고, 다른 세력들도 우리를 덜 믿게 됩니다. 장수들의 충성도도 조금 떨어집니다.", T.body)
                    }
                }
                Act.ALLY, Act.TRUCE, Act.TRIBUTE -> {
                    if (tFac < 0) {
                        for (f in g.factions.filter { it.alive && it.id != g.player }.sortedByDescending { g.favor(g.player, it.id) }) {
                            val state = when { g.allied(g.player, f.id) -> " · 동맹 중"; g.truced(g.player, f.id) -> " · 정전 중"; else -> "" }
                            PickRow(f.name, "도시 ${g.citiesOf(f.id).size} · ${f.persona.label}$state", "우호 ${g.favor(g.player, f.id)}", dot = f.color) { tFac = f.id }
                        }
                    } else {
                        Tx("${g.fac(tFac).name}에게 보낼 사신", T.small, P.sub, Modifier.padding(bottom = 6.dp))
                        when (a) {
                            Act.ALLY -> officers({ g.allyChance(it, tFac) }, { "${g.allyChance(it, tFac)}%" }) { o -> vm.act { proposeAlliance(cityId, o.id, tFac) }; tFac = -1 }
                            Act.TRUCE -> officers({ g.truceChance(it, tFac) }, { "${g.truceChance(it, tFac)}%" }) { o -> vm.act { proposeTruce(cityId, o.id, tFac) }; tFac = -1 }
                            else -> officers({ it.pol }, { "+${12 + it.pol / 20}" }) { o -> vm.act { tribute(cityId, o.id, tFac) } }
                        }
                    }
                }
                Act.RUMOR, Act.SCOUT -> {
                    if (tCity < 0) {
                        val targets = World.adj[cityId].map { g.cities[it] }.filter { it.owner != g.player && (a == Act.SCOUT || (it.owner >= 0 && g.canAttack(g.player, it.owner))) }
                        if (targets.isEmpty()) Tx("이웃한 다른 세력의 도시가 없습니다.", T.small, P.sub)
                        for (t in targets) {
                            val owner = if (t.owner >= 0) g.fac(t.owner).name else "주인 없음"
                            PickRow(t.name, owner + if (g.visible(t)) " · 정찰 중" else "", dot = if (t.owner >= 0) g.fac(t.owner).color else -1) { tCity = t.id }
                        }
                    } else if (a == Act.SCOUT) {
                        officers({ it.int }, { "" }) { o -> vm.act { scout(cityId, o.id, tCity) }; tCity = -1 }
                    } else {
                        officers({ g.ployChance(it, tCity) }, { "${g.ployChance(it, tCity)}%" }) { o -> vm.act { rumor(cityId, o.id, tCity) }; tCity = -1 }
                    }
                }
                Act.DISCORD -> {
                    if (tOff < 0) {
                        val enemies = World.adj[cityId].flatMap { g.inCity(it) }.filter { it.faction != g.player && g.fac(it.faction).ruler != it.id && g.canAttack(g.player, it.faction) }
                        if (enemies.isEmpty()) Tx("이웃 도시에 흔들 만한 장수가 없습니다.", T.small, P.sub)
                        for (o in enemies.sortedBy { it.loyalty }) {
                            val seen = g.visible(g.cities[o.city])
                            PickRow(o.name, "${g.cities[o.city].name} · ${g.fac(o.faction).name}", if (seen) "충성 ${o.loyalty}" else "충성 ?", dot = g.fac(o.faction).color) { tOff = o.id }
                        }
                    } else {
                        val t = g.off(tOff)
                        Tx("${t.name}에게 손을 쓸 장수", T.small, P.sub, Modifier.padding(bottom = 6.dp))
                        officers({ g.ployChance(it, t.city) }, { "${g.ployChance(it, t.city)}%" }) { o -> vm.act { discord(cityId, o.id, t.id) }; tOff = -1 }
                    }
                }
            }
        }
        }
        // 목록이 길어도 실행 버튼은 늘 보이게 아래에 둔다.
        if (a == Act.MOVE && tCity >= 0) {
            Btn("보내기", Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), primary = true, enabled = picks.isNotEmpty()) {
                val ok = vm.act { move(cityId, tCity, picks.toList(), (troops * c.troops).toInt(), (gold * c.gold).toInt(), (food * c.food).toInt()) }
                if (ok) close()
            }
        }
        if (a == Act.BREAK && tFac >= 0) {
            Btn("동맹 파기", Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), primary = true) {
                val target = tFac
                vm.act { breakAlliance(target) }
                close()
            }
        }
        if (a == Act.ATTACK && tCity >= 0) {
            val send = (troops * (if (picks.isEmpty()) c.troops else minOf(c.troops, picks.sumOf { leadCap(g.off(it)) }))).toInt()
            if (send < 1000) Tx("병력이 1,000명은 있어야 출진할 수 있습니다.", T.label, P.bad, Modifier.padding(horizontal = 24.dp).padding(bottom = 6.dp))
            Btn("출진", Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), primary = true, enabled = picks.isNotEmpty() && send >= 1000) {
                val target = tCity
                val ok = vm.act { launchAttack(cityId, target, picks.toList(), send) }
                if (ok) { vm.selected = if (vm.g.cities[target].owner == vm.g.player) target else cityId; close() }
            }
        }
        }
    }
}

/** "허창" -> "허창으로", "여남" -> "여남으로", "시상" -> "시상으로", "소패" -> "소패로", "원술" -> "원술로" */
fun ro(word: String): String {
    val ch = word.lastOrNull() ?: return word
    if (ch !in '가'..'힣') return word + "로"
    val final = (ch - '가') % 28
    return word + if (final == 0 || final == 8) "로" else "으로"
}
