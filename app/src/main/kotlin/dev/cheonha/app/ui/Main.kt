package dev.cheonha.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.cheonha.app.Screen
import dev.cheonha.app.Sfx
import dev.cheonha.app.Vm
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.sp
import dev.cheonha.core.City
import dev.cheonha.core.Lore
import dev.cheonha.core.TITLES
import dev.cheonha.core.Terrain
import dev.cheonha.core.holdsEmperor
import dev.cheonha.core.titleOf
import dev.cheonha.core.Game
import dev.cheonha.core.World
import dev.cheonha.core.approxTroopText
import dev.cheonha.core.foodHarvest
import dev.cheonha.core.foodUpkeep
import dev.cheonha.core.goldIncome
import dev.cheonha.core.graceTurns
import dev.cheonha.core.troopText

@Composable
fun MainScreen(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    var category by remember { mutableIntStateOf(-1) }
    var mode by remember { mutableStateOf(false) }
    if (vm.selected !in g.cities.indices) vm.selected = g.citiesOf(g.player).firstOrNull()?.id ?: 0
    val city = g.cities[vm.selected]
    Column(Modifier.fillMaxSize()) {
        TopBar(vm, g, tick)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            MapView(vm, g, tick, Modifier.fillMaxSize())
            Legend(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 8.dp))
        }
        Divider()
        CityPanel(vm, g, city, tick, onCategory = { vm.sound.play(Sfx.TAP); category = it }, onMode = { vm.sound.play(Sfx.TAP); mode = true })
    }
    CommandSheet(vm, tick, city.id, category, onClose = { category = -1 })
    ModeSheet(vm, tick, city.id, mode, onClose = { mode = false })
    ReportSheet(vm, tick)
}

private val SEASONS = listOf("겨울", "봄", "여름", "가을")

/** 지도에 쓰는 표시를 알려 준다. */
@Composable
private fun Legend(modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (t in listOf("□ 관문", "▲ 산지", "≈ 강변", "◆ 황제")) Tx(t, T.label.copy(fontSize = 11.sp), P.sub)
    }
}

@Composable
private fun TopBar(vm: Vm, g: Game, tick: Int) {
    vm.observe()
    val me = g.fac(g.player)
    val idle = g.citiesOf(g.player).sumOf { g.idleIn(it.id).size }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Tx(g.dateText, T.title)
                Spacer(Modifier.width(8.dp))
                Tx(SEASONS[(g.month % 12) / 3], T.small, P.sub, Modifier.padding(bottom = 3.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(factionColor(me.color), 8)
                Spacer(Modifier.width(6.dp))
                Tx("${TITLES[g.titleOf(g.player)]} ${me.name} · 도시 ${g.citiesOf(g.player).size} · 쉬는 장수 $idle", T.label, P.sub, maxLines = 1)
            }
            val calm = g.graceTurns(g.player) - g.turn
            if (calm > 0) Tx("${calm}개월간 공격받지 않음", T.label, P.sub, maxLines = 1)
        }
        for ((label, screen) in listOf("장수" to Screen.OFFICERS, "세력" to Screen.FACTIONS, "설정" to Screen.SETTINGS)) {
            Tx(label, T.small, P.ink, Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.go(screen) }.padding(horizontal = 10.dp, vertical = 10.dp))
        }
        Tx("보고", T.small, if (g.report.isEmpty()) P.sub else P.ink, Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.sound.play(Sfx.TAP); vm.showReport = true }.padding(horizontal = 10.dp, vertical = 10.dp))
    }
}

@Composable
private fun MapView(vm: Vm, g: Game, tick: Int, modifier: Modifier) {
    vm.observe()
    val p = P
    val measurer = rememberTextMeasurer()
    // 확대와 위치는 화면을 떠났다 돌아와도 남도록 뷰모델에 둔다.
    var size by remember { mutableStateOf(Offset(1f, 1f)) }
    // 지도 좌표(0..96, 0..108)를 화면 좌표로 바꾼다.
    fun base(): Float = minOf(size.x / 100f, size.y / 112f)
    fun toScreen(x: Int, y: Int): Offset {
        val s = base() * vm.mapZoom
        val cx = size.x / 2f
        val cy = size.y / 2f
        return Offset(cx + (x - 47f) * s + vm.mapPanX, cy + (y - 53f) * s + vm.mapPanY)
    }
    val selected = vm.selected
    val player = g.player
    Canvas(
        modifier.clipToBounds().background(p.bg)
            .pointerInput(Unit) {
                detectTransformGestures { _, drag, z, _ ->
                    vm.mapZoom = (vm.mapZoom * z).coerceIn(1f, 3.2f)
                    val limit = base() * vm.mapZoom * 60f
                    vm.mapPanX = (vm.mapPanX + drag.x).coerceIn(-limit, limit)
                    vm.mapPanY = (vm.mapPanY + drag.y).coerceIn(-limit, limit)
                }
            }
            .pointerInput(tick) {
                detectTapGestures { tap ->
                    val hit = g.cities.minByOrNull { (toScreen(it.x, it.y) - tap).getDistance() }
                    if (hit != null && (toScreen(hit.x, hit.y) - tap).getDistance() < 36.dp.toPx()) {
                        vm.sound.play(Sfx.TAP)
                        vm.selected = hit.id
                    }
                }
            },
    ) {
        if (tick < 0) return@Canvas
        size = Offset(this.size.width, this.size.height)
        val r = (5.dp.toPx() * (0.8f + vm.mapZoom * 0.25f))
        // 세력이 차지한 땅을 옅은 색으로 깐다. 이웃한 같은 세력 도시는 색이 이어져 영토처럼 보인다.
        val reach = base() * vm.mapZoom * 7.5f
        for (c in g.cities) if (c.owner >= 0) {
            drawCircle(factionColor(g.fac(c.owner).color).copy(alpha = if (c.owner == player) 0.2f else 0.12f), reach, toScreen(c.x, c.y))
        }
        for ((a, b, water) in World.roads) {
            val ca = g.cities[a]
            val cb = g.cities[b]
            val same = ca.owner >= 0 && ca.owner == cb.owner
            drawLine(
                if (same) factionColor(g.fac(ca.owner).color).copy(alpha = 0.6f) else if (water) p.water else p.line,
                toScreen(ca.x, ca.y), toScreen(cb.x, cb.y),
                strokeWidth = if (same) 2.5.dp.toPx() else if (water) 2.dp.toPx() else 1.5.dp.toPx(),
                pathEffect = if (water) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null,
            )
        }
        // 고른 도시에서 갈 수 있는 길을 짙게 보여 준다.
        if (selected in g.cities.indices) {
            val sc = g.cities[selected]
            for (n in World.adj[selected]) {
                val nc = g.cities[n]
                drawLine(p.ink.copy(alpha = 0.55f), toScreen(sc.x, sc.y), toScreen(nc.x, nc.y), strokeWidth = 2.dp.toPx())
            }
        }
        for (c in g.cities) {
            val o = toScreen(c.x, c.y)
            val color = if (c.owner >= 0) factionColor(g.fac(c.owner).color) else p.sub
            if (c.owner >= 0) drawCircle(color, r, o) else {
                drawCircle(p.bg, r, o)
                drawCircle(color, r, o, style = Stroke(1.5.dp.toPx()))
            }
            when (Lore.terrain[c.id]) {
                Terrain.PASS -> {
                    val h = r + 3.dp.toPx()
                    drawRect(p.sub, Offset(o.x - h, o.y - h), Size(h * 2, h * 2), style = Stroke(1.2.dp.toPx()))
                }
                Terrain.MOUNTAIN -> {
                    val t = 3.5.dp.toPx()
                    val top = Offset(o.x - r - t, o.y - r - t)
                    drawPath(Path().apply { moveTo(top.x, top.y - t); lineTo(top.x + t, top.y + t * 0.7f); lineTo(top.x - t, top.y + t * 0.7f); close() }, p.sub)
                }
                Terrain.RIVER -> {
                    val w = 3.dp.toPx()
                    for (k in 0..1) {
                        val y = o.y - r - 2.dp.toPx() - k * 3.dp.toPx()
                        val x = o.x - r - 2 * w - 1.dp.toPx()
                        drawPath(Path().apply { moveTo(x, y); quadraticTo(x + w / 2, y - w * 0.8f, x + w, y); quadraticTo(x + w * 1.5f, y + w * 0.8f, x + 2 * w, y) }, p.water, style = Stroke(1.2.dp.toPx()))
                    }
                }
                else -> {}
            }
            if (c.id == g.emperorCity) {
                val d = 3.5.dp.toPx()
                val m = Offset(o.x, o.y - r - d - 2.dp.toPx())
                drawPath(Path().apply { moveTo(m.x, m.y - d); lineTo(m.x + d, m.y); lineTo(m.x, m.y + d); lineTo(m.x - d, m.y); close() }, p.warn)
            }
            if (c.id == selected) drawCircle(p.ink, r + 4.dp.toPx(), o, style = Stroke(2.dp.toPx()))
            // 내 도시에 쉬는 장수가 있으면 작은 점으로 알린다.
            if (c.owner == player && g.idleIn(c.id).isNotEmpty()) drawCircle(p.ink, 2.5.dp.toPx(), o + Offset(r + 1.dp.toPx(), -r - 1.dp.toPx()))
            val label = measurer.measure(c.name, if (c.id == selected) T.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) else T.label)
            drawText(label, color = if (c.owner == player || c.id == selected) p.ink else p.sub, topLeft = Offset(o.x - label.size.width / 2f, o.y + r + 2.dp.toPx()))
        }
    }
}

private fun stateColor(v: Int, p: Palette): Color = when { v < 35 -> p.bad; v < 55 -> p.warn; else -> p.ink }

@Composable
private fun CityPanel(vm: Vm, g: Game, c: City, tick: Int, onCategory: (Int) -> Unit, onMode: () -> Unit) {
    vm.observe()
    val p = P
    val mine = c.owner == g.player
    Column(Modifier.fillMaxWidth().background(p.surface).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(if (c.owner >= 0) factionColor(g.fac(c.owner).color) else p.sub, 12)
            Spacer(Modifier.width(8.dp))
            Tx(c.name, T.title)
            Spacer(Modifier.width(8.dp))
            val terrain = Lore.terrain[c.id]
            if (terrain != Terrain.PLAIN) { Tag(terrain.label, p.sub); Spacer(Modifier.width(6.dp)) }
            if (c.id == g.emperorCity) { Tag("황제", p.warn); Spacer(Modifier.width(6.dp)) }
            val owner = if (c.owner >= 0) g.fac(c.owner).name else "주인 없음"
            val gov = if (c.governor >= 0) " · 태수 ${g.off(c.governor).name}" else ""
            Tx(if (mine) "태수 ${if (c.governor >= 0) g.off(c.governor).name else "없음"}" else owner + gov, T.small, p.sub, Modifier.weight(1f), maxLines = 1)
            if (mine) {
                Tx(
                    MODES[modeOf(c)].first + " ›", T.small, if (modeOf(c) == 0) p.sub else p.ink,
                    Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, p.line, RoundedCornerShape(8.dp)).clickable(onClick = onMode).padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (mine || g.visible(c)) {
            Row(Modifier.fillMaxWidth()) {
                Stat("병력", troopText(c.troops), Modifier.weight(1f))
                Stat("훈련", "${c.training}", Modifier.weight(1f), if (c.training < 40) p.warn else p.ink, meter = c.training / 100f)
                Stat("사기", "${c.spirit}", Modifier.weight(1f), stateColor(c.spirit, p), meter = c.spirit / 100f)
                Stat("성벽", "${c.wall}", Modifier.weight(1f), meter = c.wall / 100f)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("인구", troopText(c.pop), Modifier.weight(1f))
                Stat("민심", "${c.morale}", Modifier.weight(1f), stateColor(c.morale, p), meter = c.morale / 100f)
                Stat("치안", "${c.order}", Modifier.weight(1f), stateColor(c.order, p), meter = c.order / 100f)
                Stat("농업·상업", "${c.agri}·${c.comm}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("금", "%,d".format(c.gold), Modifier.weight(1f), note = "+${goldIncome(c)}")
                val eat = foodUpkeep(c)
                val months = if (eat > 0) c.food / eat else 99
                Stat("군량", "%,d".format(c.food), Modifier.weight(1f), if (months < 4) p.bad else p.ink, note = "-$eat · 9월 +${troopText(foodHarvest(c))}")
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                Stat("병력", if (c.owner >= 0) approxTroopText(c.troops) else "없음", Modifier.weight(1f))
                Stat("성벽", "${c.wall}", Modifier.weight(1f))
                Stat("장수", if (c.owner >= 0) "${g.inCity(c.id).size}명" else "-", Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            val note = when {
                Lore.terrain[c.id] != Terrain.PLAIN && c.owner >= 0 && g.canAttack(g.player, c.owner) -> "${Lore.terrain[c.id].label}입니다. ${Lore.terrain[c.id].desc}."
                c.owner < 0 -> "빈 땅입니다. 이웃한 내 도시에서 출진하면 바로 차지합니다."
                g.allied(g.player, c.owner) -> "동맹 세력의 도시입니다."
                g.truced(g.player, c.owner) -> "정전 중인 세력의 도시입니다."
                else -> "정찰하면 여섯 달 동안 정확한 정보가 보입니다."
            }
            Tx(note, T.small, p.sub)
        }
        Spacer(Modifier.height(12.dp))
        if (mine) {
            val idle = g.idleIn(c.id).size
            val all = g.inCity(c.id).size
            val held = g.officers.count { it.status == dev.cheonha.core.Status.CAPTIVE && it.captor == g.player && it.city == c.id }
            Tx("장수 ${all}명 중 ${idle}명이 쉬고 있습니다" + if (held > 0) " · 포로 ${held}명" else "", T.label, if (idle > 0) p.ink else p.sub)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((i, name) in listOf("내정", "군사", "인사", "외교", "계략").withIndex()) {
                    Btn(name, Modifier.weight(1f), compact = true) { onCategory(i) }
                }
            }
        } else {
            val near = World.adj[c.id].map { g.cities[it] }.filter { it.owner == g.player }
            if (near.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tx("이웃한 내 도시", T.label, p.sub)
                    for (n in near) Chip(n.name, false) { vm.sound.play(Sfx.TAP); vm.selected = n.id }
                }
            } else Tx("이웃한 내 도시가 없습니다.", T.label, p.sub)
        }
        Spacer(Modifier.height(10.dp))
        Btn("턴 종료", Modifier.fillMaxWidth(), primary = true) { vm.endTurn() }
    }
}

/** 도시를 누가 움직일지. 직접, 내정 위임, 군단(수비), 군단(공격) 순서다. */
private val MODES = listOf(
    "직접" to "모든 명령을 직접 내립니다.",
    "내정 위임" to "개간, 상업, 치안 같은 내정을 태수가 알아서 합니다. 군사와 인사는 직접 합니다.",
    "군단 · 수비" to "내정에 더해 징병, 훈련, 전선으로 보내는 수송까지 맡깁니다. 먼저 공격하지는 않습니다.",
    "군단 · 공격" to "수비에 더해, 이길 만한 이웃 도시를 스스로 공격합니다. 그 전투는 자동으로 치릅니다.",
)

private fun modeOf(c: City): Int = if (c.corps > 0) c.corps + 1 else if (c.delegate) 1 else 0

private fun setMode(c: City, m: Int) { c.delegate = m == 1; c.corps = (m - 1).coerceAtLeast(0) }

@Composable
private fun Tag(text: String, color: Color) {
    Tx(text, T.label, color, Modifier.clip(RoundedCornerShape(6.dp)).border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp), maxLines = 1)
}

@Composable
private fun ModeSheet(vm: Vm, tick: Int, cityId: Int, visible: Boolean, onClose: () -> Unit) {
    vm.observe()
    val g = vm.g
    Sheet(visible, onClose = onClose, title = "${g.cities[cityId].name} 맡기기") {
        vm.observe()
        val c = vm.g.cities[cityId]
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            for ((i, m) in MODES.withIndex()) {
                PickRow(m.first, m.second, selected = modeOf(c) == i) { setMode(c, i); vm.sound.play(Sfx.TAP); vm.autosave(); vm.bump() }
            }
            Tx("맡긴 도시는 턴을 넘길 때 움직입니다. 그 달에 직접 명령한 장수는 건드리지 않습니다.", T.label, P.sub, Modifier.padding(top = 6.dp, bottom = 12.dp, start = 4.dp))
            val rear = vm.g.citiesOf(vm.g.player).filter { x -> World.adj[x.id].all { vm.g.cities[it].owner == vm.g.player } }
            Btn("적과 닿지 않은 도시 ${rear.size}곳에도 적용", Modifier.fillMaxWidth(), enabled = rear.isNotEmpty()) {
                val m = modeOf(c)
                for (x in rear) setMode(x, m)
                vm.say("적과 닿지 않은 도시 ${rear.size}곳을 '${MODES[m].first}'로 맞췄습니다.")
                vm.autosave(); vm.bump(); onClose()
            }
        }
    }
}

@Composable
fun ReportSheet(vm: Vm, tick: Int) {
    vm.observe()
    val g = vm.g
    Sheet(vm.showReport, onClose = { vm.showReport = false }, title = "지난달 보고") {
        vm.observe()
        val entries = g.report.sortedByDescending { it.level }
        if (entries.isEmpty()) {
            Tx("특별한 일이 없었습니다.", T.body, P.sub, Modifier.padding(20.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                items(entries) { e ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = e.city >= 0) { vm.selected = e.city; vm.showReport = false }
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(Modifier.padding(top = 6.dp)) { Dot(when (e.level) { 2 -> P.bad; 1 -> P.warn; else -> P.line }, 8) }
                        Spacer(Modifier.width(10.dp))
                        Tx(e.text, T.body, if (e.level == 0) P.sub else P.ink)
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
