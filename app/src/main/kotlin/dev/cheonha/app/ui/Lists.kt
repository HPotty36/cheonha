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
import androidx.compose.foundation.verticalScroll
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
import dev.cheonha.core.Lore
import dev.cheonha.core.MAX_GROWTH
import dev.cheonha.core.Officer
import dev.cheonha.core.RANKS
import dev.cheonha.core.RANK_MERIT
import dev.cheonha.core.TITLES
import dev.cheonha.core.answerOffer
import dev.cheonha.core.boundCaptive
import dev.cheonha.core.buyBack
import dev.cheonha.core.captiveChance
import dev.cheonha.core.demandRansom
import dev.cheonha.core.devoted
import dev.cheonha.core.exchangeCaptives
import dev.cheonha.core.handleCaptive
import dev.cheonha.core.heldAbroad
import dev.cheonha.core.holdsEmperor
import dev.cheonha.core.j
import dev.cheonha.core.jailed
import dev.cheonha.core.leadCap
import dev.cheonha.core.ransomPrice
import dev.cheonha.core.settleLord
import dev.cheonha.core.temperText
import dev.cheonha.core.titleOf
import dev.cheonha.core.Skill
import dev.cheonha.core.Status
import dev.cheonha.core.approxTroopText
import dev.cheonha.core.troopText

private val SORTS = listOf("통솔", "무력", "지력", "정치", "매력", "충성", "공적")

private fun sortKey(o: Officer, i: Int): Int = when (i) { 0 -> o.ldr; 1 -> o.war; 2 -> o.int; 3 -> o.pol; 4 -> o.cha; 5 -> o.loyalty; else -> o.merit }

@Composable
fun OfficersScreen(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    var tab by remember { mutableIntStateOf(0) }
    var sort by remember { mutableIntStateOf(0) }
    var detail by remember { mutableIntStateOf(-1) }
    val captives = g.jailed(g.player).size + g.heldAbroad(g.player).size
    val list = when (tab) {
        0 -> g.officersOf(g.player)
        1 -> g.officers.filter { it.status == Status.FREE && it.found && g.cities[it.city].owner == g.player }
        2 -> g.officers.filter { it.status == Status.ACTIVE && it.faction != g.player }
        else -> g.jailed(g.player) + g.heldAbroad(g.player)
    }.sortedByDescending { sortKey(it, sort) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("장수", onBack = { vm.screen = Screen.MAIN })
        Row(Modifier.padding(horizontal = 20.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((i, name) in listOf("내 장수", "내 땅의 재야", "다른 세력", if (captives > 0) "포로 $captives" else "포로").withIndex()) Chip(name, tab == i) { tab = i; if (i != 0 && sort >= 5) sort = 0 }
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tx("정렬", T.label, P.sub)
            for ((i, name) in SORTS.withIndex()) if (tab == 0 || i < 5) Chip(name, sort == i) { sort = i }
        }
        Tx(if (tab == 3 && list.isEmpty()) "가둔 포로도, 잡혀 간 장수도 없습니다." else "${list.size}명", T.label, P.sub, Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
        LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp)) {
            items(list, key = { it.id }) { o ->
                val where = g.cities[o.city].name
                val role = when {
                    o.status == Status.ACTIVE && g.fac(o.faction).ruler == o.id -> "  군주"
                    o.status == Status.ACTIVE && o.rank > 0 -> "  ${RANKS[o.rank]}"
                    o.status == Status.ACTIVE && g.cities[o.city].governor == o.id -> "  태수"
                    else -> ""
                }
                val place = when {
                    tab == 2 -> "${g.fac(o.faction).name} · $where"
                    tab == 3 && o.captor == g.player -> "$where 감옥 · " + if (o.faction >= 0 && g.fac(o.faction).alive) g.fac(o.faction).name else "돌아갈 세력 없음"
                    tab == 3 -> "${if (o.captor >= 0) g.fac(o.captor).name else "?"}에게 잡혀 있음 · $where"
                    else -> where
                }
                val right = when {
                    tab == 0 && sort == 6 -> "공적 ${o.merit}"
                    tab == 0 -> if (o.acted) "행동함" else "충성 ${o.loyalty}"
                    tab == 3 -> if (o.captor == g.player) "포로" else "내 장수"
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
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            val age = g.year - o.birth
            val state = when (o.status) {
                Status.ACTIVE -> "${g.fac(o.faction).name} 소속 · ${g.cities[o.city].name}"
                Status.FREE -> "재야 · ${g.cities[o.city].name}"
                Status.CAPTIVE -> "포로 · ${g.cities[o.city].name}"
                else -> ""
            }
            Tx("${age}세 · $state", T.small, P.sub)
            Spacer(Modifier.height(12.dp))
            for ((name, v) in listOf("통솔" to o.ldr, "무력" to o.war, "지력" to o.int, "정치" to o.pol, "매력" to o.cha)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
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
            Spacer(Modifier.height(12.dp))
            Divider()
            Spacer(Modifier.height(10.dp))
            val mine = o.status == Status.ACTIVE && o.faction == g.player
            if (mine) {
                val ruler = g.fac(g.player).ruler == o.id
                Row(Modifier.fillMaxWidth()) {
                    Stat("관직", if (ruler) TITLES[g.titleOf(g.player)] else RANKS[o.rank], Modifier.weight(1f))
                    Stat("공적", "${o.merit}", Modifier.weight(1f), note = if (!ruler && o.rank + 1 < RANKS.size) "다음 ${RANK_MERIT[o.rank + 1]}" else "")
                    Stat("이끄는 병력", troopText(leadCap(o)), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
            }
            val bonds = Lore.bondsOf(o.name).filter { n -> g.officers.any { it.name == n && it.status != Status.DEAD && it.status != Status.UNBORN } }
            val temper = temperText(o)
            if (bonds.isNotEmpty()) InfoLine("가까운 사이", bonds.take(6).joinToString(", "))
            if (temper.isNotEmpty()) InfoLine("기질", temper + if (Lore.isSteadfast(o.name)) " · 잘 넘어가지 않고 충성도가 천천히 떨어집니다" else " · 쉽게 넘어가고 충성도가 빨리 떨어집니다")
            if (o.status == Status.ACTIVE && g.fac(o.faction).ruler != o.id && g.devoted(o)) InfoLine("충의", "주군과 가까운 사이라 등용과 이간이 거의 통하지 않습니다")
            if (o.formerLord) InfoLine("옛 군주", "한때 이 세력의 군주였습니다")
            if (mine) InfoLine("성장", if (o.grown >= MAX_GROWTH) "더 오르지 않습니다" else "일을 맡을수록 그 능력이 오릅니다 · 지금까지 +${o.grown}")

            if (mine) {
                Spacer(Modifier.height(14.dp))
                Btn("${g.cities[o.city].name} 보기", Modifier.fillMaxWidth()) { vm.selected = o.city; detail = -1; vm.screen = Screen.MAIN }
            }
            if (o.status == Status.CAPTIVE && o.captor == g.player) {
                val homeAlive = o.faction >= 0 && g.fac(o.faction).alive
                val chanceNow = g.captiveChance(o, g.player, 70)
                Spacer(Modifier.height(6.dp))
                Tx(
                    (if (g.boundCaptive(o, g.player)) "주군과 뜻을 같이하는 사이라 좀처럼 마음을 돌리지 않습니다. 주군이 먼저 우리 편이 되면 달라집니다. " else "") + "${g.cities[o.city].name}의 인사 › 포로 설득에서 다시 권할 수 있습니다. 지금은 $chanceNow% 안팎입니다.",
                    T.small, P.sub,
                )
                Spacer(Modifier.height(12.dp))
                Btn(if (homeAlive) "몸값 요구 · 금 %,d".format(ransomPrice(o)) else "몸값을 낼 세력이 없습니다", Modifier.fillMaxWidth(), primary = homeAlive, enabled = homeAlive && o.askedTurn != g.turn) {
                    vm.act { demandRansom(o.id) }
                    if (g.off(o.id).status != Status.CAPTIVE) detail = -1
                }
                for (w in g.heldAbroad(g.player).filter { it.captor == o.faction }) {
                    Spacer(Modifier.height(8.dp))
                    Btn("${w.name.j("과", "와")} 맞바꾸기", Modifier.fillMaxWidth()) {
                        vm.act { exchangeCaptives(o.id, w.id) }
                        if (g.off(o.id).status != Status.CAPTIVE) detail = -1
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn("석방", Modifier.weight(1f)) { vm.act { handleCaptive(o.id, 1) }; detail = -1 }
                    Btn("처단", Modifier.weight(1f)) { vm.act { handleCaptive(o.id, 2) }; detail = -1 }
                }
            }
            if (o.status == Status.CAPTIVE && o.faction == g.player && o.captor != g.player) {
                val payer = g.citiesOf(g.player).maxByOrNull { it.gold }
                val price = ransomPrice(o) * 12 / 10
                Spacer(Modifier.height(6.dp))
                Tx("${if (o.captor >= 0) g.fac(o.captor).name else "?"}에게 잡혀 있습니다. 몸값을 내거나, 그 세력의 장수를 잡아 맞바꿀 수 있습니다.", T.small, P.sub)
                Spacer(Modifier.height(12.dp))
                Btn(
                    if (payer != null) "몸값 내고 되찾기 · 금 %,d (${payer.name})".format(price) else "되찾기",
                    Modifier.fillMaxWidth(), primary = true, enabled = payer != null && payer.gold >= price && o.askedTurn != g.turn,
                ) {
                    vm.act { buyBack(payer!!.id, o.id) }
                    if (g.off(o.id).status != Status.CAPTIVE) detail = -1
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Tx(label, T.small, P.sub, Modifier.width(76.dp))
        Tx(text, T.small, P.ink, Modifier.weight(1f))
    }
}

@Composable
fun FactionsScreen(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    val list = g.factions.filter { it.alive }.sortedByDescending { g.citiesOf(it.id).size * 1000000 + g.troopsOf(it.id) / 100 }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("세력", onBack = { vm.screen = Screen.MAIN }) {
            Tx("연표", T.small, P.ink, Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.go(Screen.CHRONICLE) }.padding(10.dp))
        }
        MiniMap(Modifier.fillMaxWidth().height(150.dp).padding(horizontal = 20.dp)) { id -> g.cities[id].owner.takeIf { it >= 0 }?.let { factionColor(g.fac(it).color) } }
        Spacer(Modifier.height(6.dp))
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
                    "${TITLES[g.titleOf(f.id)]} ${f.name}" + (if (me) "" else "  ${f.persona.label}") + if (g.holdsEmperor(f.id)) "  ◆" else "",
                    "도시 ${g.citiesOf(f.id).size} · 장수 ${g.officersOf(f.id).size} · 병력 $troops",
                    relation, dot = f.color,
                ) {
                    vm.selected = g.off(f.ruler).city
                    vm.screen = Screen.MAIN
                }
            }
            item {
                Tx("◆ 황제를 모신 세력 · 등용과 외교가 조금 더 잘 통하고 관직 자리가 둘 늘어납니다", T.label, P.sub, Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** 지금까지 있었던 큰일을 해마다 묶어 보여 준다. */
@Composable
fun ChronicleScreen(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("연표", onBack = { vm.screen = Screen.FACTIONS })
        if (g.chronicle.isEmpty()) Tx("아직 적을 만한 일이 없습니다. 도시를 얻거나 잃고, 동맹을 맺고, 세력이 사라지면 여기에 남습니다.", T.body, P.sub, Modifier.padding(horizontal = 20.dp))
        LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp)) {
            chronicleItems(g.chronicle.groupBy { it.year }.toSortedMap(compareByDescending { it }))
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

fun androidx.compose.foundation.lazy.LazyListScope.chronicleItems(years: Map<Int, List<dev.cheonha.core.Chron>>) {
    for ((year, entries) in years) {
        item(key = "y$year") {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Tx("${year}년", T.bodyB, P.ink, Modifier.width(64.dp))
                Column(Modifier.weight(1f)) {
                    for (e in entries) {
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Tx("${e.month}월", T.small, P.sub, Modifier.width(36.dp))
                            Tx(e.text, T.small, P.ink, Modifier.weight(1f))
                        }
                    }
                }
            }
            Divider()
        }
    }
}

/** 전투에서 잡은 장수를 어떻게 할지 고른다. 권유를 거절해도 풀려나지 않으니 다시 골라야 한다. */
@Composable
fun CaptiveSheet(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    val id = g.pendingCaptives.firstOrNull() ?: -1
    Sheet(id >= 0, onClose = {}, title = "사로잡은 장수", closable = false) {
        vm.observe()
        val cur = vm.g.pendingCaptives.firstOrNull() ?: return@Sheet
        val o = vm.g.off(cur)
        val game = vm.g
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Tx(o.name, T.title)
            Tx(statLine(o), T.small, P.sub)
            val homeAlive = o.faction >= 0 && game.fac(o.faction).alive
            val from = if (homeAlive) game.fac(o.faction).name + " 소속" else "돌아갈 세력 없음"
            Tx(from + " · ${game.cities[o.city].name}" + if (game.pendingCaptives.size > 1) " · 남은 포로 ${game.pendingCaptives.size}명" else "", T.small, P.sub)
            Spacer(Modifier.height(14.dp))
            val asked = o.askedTurn == game.turn
            val ch = game.captiveChance(o, game.player, game.off(game.fac(game.player).ruler).cha)
            Btn(if (asked) "등용 권유 · 거절함" else "등용 권유 · $ch%", Modifier.fillMaxWidth(), primary = !asked, enabled = !asked) { vm.captive(cur, 0) }
            Tx(
                when {
                    asked -> "거절했습니다. 가두거나, 풀어 주거나, 처단하십시오."
                    game.boundCaptive(o, game.player) -> "주군과 뜻을 같이하는 사이라 좀처럼 넘어오지 않습니다. 주군이 먼저 우리 편이 되면 달라집니다. 거절해도 풀려나지 않습니다."
                    else -> "거절해도 풀려나지 않습니다."
                },
                T.label, P.sub, Modifier.padding(top = 4.dp, bottom = 10.dp, start = 4.dp),
            )
            Btn("가두기", Modifier.fillMaxWidth(), primary = asked) { vm.captive(cur, 3) }
            Tx("가둬 두면 다달이 다시 권할 수 있고, 몸값을 받거나 잡혀 간 내 장수와 맞바꿀 수 있습니다. 도망치는 일도 있습니다.", T.label, P.sub, Modifier.padding(top = 4.dp, bottom = 10.dp, start = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("석방", Modifier.weight(1f)) { vm.captive(cur, 1) }
                Btn("처단", Modifier.weight(1f)) { vm.captive(cur, 2) }
            }
            Tx("석방하면 그 세력과 사이가 좋아지고, 처단하면 나빠지며 우리 장수들도 술렁입니다.", T.label, P.sub, Modifier.padding(top = 6.dp, start = 4.dp))
        }
    }
}

/** 다른 세력이 보내온 동맹·정전 제안. 이번 달 안에 답하지 않으면 없던 일이 된다. */
@Composable
fun OfferSheet(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    val show = g.offers.isNotEmpty() && g.pendingCaptives.isEmpty() && g.pendingLords.isEmpty() && !vm.showReport
    Sheet(show, onClose = {}, title = "사신이 왔습니다", closable = false) {
        vm.observe()
        val offer = vm.g.offers.firstOrNull() ?: return@Sheet
        val f = vm.g.fac(offer.from)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(factionColor(f.color), 12)
                Spacer(Modifier.width(8.dp))
                Tx(f.name, T.title)
            }
            Tx("도시 ${vm.g.citiesOf(f.id).size} · ${f.persona.label} · 우호 ${vm.g.favor(vm.g.player, f.id)}", T.small, P.sub)
            Spacer(Modifier.height(12.dp))
            Tx(
                if (offer.kind == 0) "2년 동안 서로 공격하지 않는 동맹을 청합니다."
                else "1년 정전을 청합니다. 예물 금 %,d".format(offer.gold),
                T.body,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("거절", Modifier.weight(1f)) { vm.act { answerOffer(0, false) } }
                Btn("수락", Modifier.weight(1f), primary = true) { vm.act { answerOffer(0, true) } }
            }
        }
    }
}

/** 사로잡혔던 옛 군주가 돌아왔을 때 누가 군주를 맡을지 고른다. */
@Composable
fun LordSheet(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    val show = g.pendingLords.isNotEmpty() && g.pendingCaptives.isEmpty() && !vm.showReport
    Sheet(show, onClose = {}, title = "옛 군주가 돌아왔습니다", closable = false) {
        vm.observe()
        val game = vm.g
        val id = game.pendingLords.firstOrNull() ?: return@Sheet
        val old = game.off(id)
        val cur = game.off(game.fac(game.player).ruler)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Tx("${old.name.j("이", "가")} ${ro(game.cities[old.city].name)} 돌아왔습니다. 그동안은 ${cur.name.j("이", "가")} 세력을 이끌었습니다.", T.body)
            Spacer(Modifier.height(12.dp))
            for ((who, label) in listOf(old to "옛 군주", cur to "지금 군주")) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tx(label, T.label, P.sub, Modifier.width(64.dp))
                    Column(Modifier.weight(1f)) {
                        Tx(who.name, T.bodyB)
                        Tx(statLine(who), T.label, P.sub)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Btn("${old.name.j("을", "를")} 다시 군주로", Modifier.fillMaxWidth(), primary = true) { vm.act { settleLord(id, true) } }
            Tx("${cur.name.j("은", "는")} 높은 관직을 받고 물러납니다. ${old.name.j("과", "와")} 가까운 장수들의 충성도가 오릅니다.", T.label, P.sub, Modifier.padding(top = 4.dp, bottom = 10.dp, start = 4.dp))
            Btn("${cur.name.j("이", "가")} 계속 군주로", Modifier.fillMaxWidth()) { vm.act { settleLord(id, false) } }
            Tx("${old.name.j("은", "는")} 높은 관직을 받습니다. ${old.name.j("과", "와")}만 가까운 장수들은 충성도가 조금 떨어집니다.", T.label, P.sub, Modifier.padding(top = 4.dp, start = 4.dp))
        }
    }
}
