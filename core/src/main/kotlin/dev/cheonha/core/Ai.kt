package dev.cheonha.core

/** 컴퓨터 세력의 한 달, 그리고 플레이어가 위임한 도시의 내정. */

private fun Game.enemyNeighbors(c: City): List<City> =
    World.adj[c.id].map { cities[it] }.filter { it.owner != c.owner }

private fun Game.threat(c: City): Int =
    enemyNeighbors(c).filter { it.owner >= 0 && canAttack(it.owner, c.owner) }.maxOfOrNull { it.troops } ?: 0

/** 도시 하나의 내정을 남는 장수로 처리한다. military 가 false 면 징병은 하지 않는다. */
fun Game.runCity(c: City, military: Boolean) {
    val f = c.owner
    if (f < 0) return
    val front = isFront(c)
    val persona = fac(f).persona
    var rewarded = false
    var promoted = f == player
    var guard = 0
    while (guard++ < 12) {
        val idle = idleIn(c.id)
        if (idle.isEmpty()) break
        if (!rewarded && c.gold >= 200) {
            val shaky = inCity(c.id).filter { it.loyalty < 65 }.minByOrNull { it.loyalty }
            if (shaky != null) { reward(c.id, shaky.id); rewarded = true; continue }
        }
        if (!promoted && c.gold >= 700) {
            promoted = true
            val worthy = inCity(c.id).filter { it.id != fac(f).ruler && it.rank < 3 && it.merit >= RANK_MERIT[it.rank + 1] }.maxByOrNull { it.merit }
            if (worthy != null && promote(c.id, worthy.id).ok) continue
        }
        val free = freeIn(c.id)
        if (free.isNotEmpty()) {
            recruit(c.id, idle.maxByOrNull { it.cha }!!.id, free.maxByOrNull { it.total }!!.id)
            continue
        }
        // 이웃 세력에 마음이 뜬 장수가 있으면 데려오려 한다.
        if (front && c.gold >= POACH_GOLD + 300 && chance(20)) {
            val waverer = World.adj[c.id].flatMap { inCity(it) }
                .filter { it.faction != f && canAttack(f, it.faction) && fac(it.faction).ruler != it.id && it.loyalty < 55 }
                .minByOrNull { it.loyalty }
            if (waverer != null) {
                val from = waverer.faction
                val r = recruit(c.id, idle.maxByOrNull { it.cha }!!.id, waverer.id)
                if (from == player && waverer.faction == f) log("${waverer.name.j("이", "가")} ${fac(f).name}에게 넘어갔습니다.", 2, c.id)
                if (r.ok) continue
            }
        }
        if (hiddenIn(c.id).isNotEmpty() && chance(30)) { search(c.id, idle.maxByOrNull { it.cha }!!.id); continue }
        if (c.morale < 45 && c.food > 4000 + c.troops / 4) { develop(c.id, idle.maxByOrNull { it.cha }!!.id, Dev.RELIEF); continue }
        if (c.order < 60 && c.gold >= Dev.ORDER.gold) { develop(c.id, idle.maxByOrNull { it.war }!!.id, Dev.ORDER); continue }
        if (military && front) {
            val base = when (persona) { Persona.EXPAND -> 14000; Persona.BUILD -> 9000; Persona.CAREFUL -> 11000 }
            val want = threat(c) * 12 / 10 + base
            val canFeed = c.food > (c.troops + 3000) / 2
            if (c.troops < want && c.gold >= 350 && c.pop > c.popCap * 35 / 100 && canFeed && c.morale >= 40) {
                draft(c.id, idle.maxByOrNull { it.cha }!!.id)
                continue
            }
        }
        if (c.troops > 0 && c.training < 75 && (front || c.training < 50)) { train(c.id, idle.maxByOrNull { it.ldr }!!.id); continue }
        if (front && c.wall < 60 && c.gold >= Dev.WALL.gold + 200) { develop(c.id, idle.maxByOrNull { it.ldr }!!.id, Dev.WALL); continue }
        if (c.gold >= Dev.AGRI.gold) {
            val agriRoom = c.agriCap - c.agri
            val commRoom = c.commCap - c.comm
            if (agriRoom > 0 || commRoom > 0) {
                val kind = if (agriRoom * c.commCap >= commRoom * c.agriCap) Dev.AGRI else Dev.COMM
                develop(c.id, idle.maxByOrNull { it.pol }!!.id, kind)
                continue
            }
        }
        if (c.order < 85 && c.gold >= Dev.ORDER.gold) { develop(c.id, idle.maxByOrNull { it.war }!!.id, Dev.ORDER); continue }
        if (c.troops > 0 && c.training < 100) { train(c.id, idle.maxByOrNull { it.ldr }!!.id); continue }
        break
    }
}

/** 전선까지 몇 칸인지. 전선 도시는 0 */
private fun Game.frontDistance(f: Int): Map<Int, Int> {
    val dist = mutableMapOf<Int, Int>()
    val queue = ArrayDeque<Int>()
    for (c in citiesOf(f)) if (isFront(c)) { dist[c.id] = 0; queue.add(c.id) }
    while (queue.isNotEmpty()) {
        val cur = queue.removeFirst()
        for (n in World.adj[cur]) {
            if (cities[n].owner == f && n !in dist) { dist[n] = dist[cur]!! + 1; queue.add(n) }
        }
    }
    return dist
}

/** 후방의 병력·물자를 전선 쪽으로 보내고, 장수가 없는 도시를 채운다. */
private fun Game.logistics(f: Int, corpsOnly: Boolean = false) {
    val dist = frontDistance(f)
    for (c in citiesOf(f)) {
        if (corpsOnly && c.corps == 0) continue
        // 장수 없는 이웃 도시에 한 명 보낸다.
        val emptyNeighbor = World.adj[c.id].map { cities[it] }.firstOrNull { it.owner == f && inCity(it.id).isEmpty() }
        if (emptyNeighbor != null) {
            val spare = idleIn(c.id).filter { it.id != fac(f).ruler }
            if (inCity(c.id).size >= 2 && spare.isNotEmpty()) {
                move(c.id, emptyNeighbor.id, listOf(spare.minByOrNull { it.total }!!.id), 0, 0, 0)
            }
        }
        val d = dist[c.id] ?: continue
        if (d == 0) continue
        val next = World.adj[c.id].map { cities[it] }.filter { it.owner == f && (dist[it.id] ?: 99) < d }.minByOrNull { it.troops } ?: continue
        val idle = idleIn(c.id).filter { it.id != fac(f).ruler }
        if (idle.isEmpty()) continue
        val troops = maxOf(0, c.troops - 2000)
        val gold = maxOf(0, c.gold - 800)
        val food = maxOf(0, c.food - 6000)
        if (troops < 2000 && gold < 600 && food < 5000) continue
        // 군재가 좋은 장수를 한 명 딸려 보내고, 도시에는 최소 한 명을 남긴다.
        val movers = if (inCity(c.id).size >= 2) listOf(idle.maxByOrNull { it.ldr + it.war }!!.id) else continue
        move(c.id, next.id, movers, troops, gold, food)
    }
}

/** 판이 시작되고 얼마 동안은 컴퓨터 세력이 남의 성을 치지 않는다. 플레이어에게는 더 길게 준다. */
fun Game.graceTurns(target: Int): Int =
    if (target == player) when (difficulty) { 0 -> 18; 2 -> 6; else -> 12 } else 6

private fun Game.attackRatio(f: Int): Double {
    val base = when (fac(f).persona) { Persona.EXPAND -> 1.3; Persona.BUILD -> 1.6; Persona.CAREFUL -> 1.9 }
    return base * when (difficulty) { 0 -> 1.2; 2 -> 0.9; else -> 1.0 }
}

private fun terrainNeed(cityId: Int): Double = when (Lore.terrain[cityId]) {
    Terrain.PASS -> 1.3
    Terrain.MOUNTAIN, Terrain.RIVER -> 1.12
    else -> 1.0
}

/**
 * 한 달에 한 번, 가장 만만한 이웃을 친다. 플레이어 도시를 치면 전투가 열릴 수 있다.
 * corpsOnly 면 공격까지 맡긴 군단 도시에서만 나서고, auto 면 전투를 자동으로 치른다.
 */
private fun Game.aiAttack(f: Int, corpsOnly: Boolean = false, auto: Boolean = false) {
    val ratio = attackRatio(f)
    var best: Pair<City, City>? = null
    var bestScore = 0.0
    val aid = if (fac(f).aidUntil > turn) fac(f).aidTarget else -1
    for (c in citiesOf(f)) {
        if (corpsOnly && c.corps != 2) continue
        val idle = idleIn(c.id)
        if (idle.isEmpty()) continue
        val cap = idle.sortedByDescending { it.ldr + it.war }.take(5).sumOf { leadCap(it) }
        for (t in enemyNeighbors(c)) {
            if (!canAttack(f, t.owner)) continue
            if (t.owner >= 0 && turn < graceTurns(t.owner)) continue
            if (t.owner < 0 || t.troops <= 0) {
                if (c.troops >= 2500 && c.food >= 250 && bestScore < 100.0) { best = c to t; bestScore = 100.0 }
                continue
            }
            if (c.training < 55 || c.troops < 5000) continue
            val send = minOf(c.troops * 8 / 10, cap)
            if (c.food < send / 10) continue
            // 우호도가 높은 세력은 덜 노리고, 낮은 세력은 더 쉽게 친다. 동맹이 청한 상대는 먼저 친다.
            val need = t.troops * (1.0 + t.wall / 150.0) * ratio * (0.5 + favor(f, t.owner) / 100.0) *
                terrainNeed(t.id) * (if (t.owner == aid) 0.7 else 1.0)
            val score = send / need
            if (score > 1.0 && score > bestScore && bestScore < 100.0) { best = c to t; bestScore = score }
        }
    }
    val (from, to) = best ?: return
    val idle = idleIn(from.id)
    val keepHome = if (inCity(from.id).size > idle.size) 0 else 1
    val team = idle.sortedByDescending { it.ldr + it.war }.take(minOf(5, maxOf(1, idle.size - keepHome)))
    val send = if (to.owner < 0 || to.troops <= 0) minOf(from.troops / 2, 5000) else from.troops * 8 / 10
    launchAttack(from.id, to.id, team.map { it.id }, send, auto)
}

private fun Game.aiDiplomacy(f: Int) {
    if (!chance(4)) return
    val neighbors = citiesOf(f).flatMap { enemyNeighbors(it) }.map { it.owner }.filter { it >= 0 && it != player && fac(it).alive }.distinct()
    if (neighbors.isEmpty()) return
    val other = neighbors[rnd(neighbors.size)]
    if (allied(f, other)) return
    val strongest = neighbors.maxByOrNull { power(it) } ?: return
    if (other == strongest || power(strongest) < power(f)) return
    fac(f).ally[other] = turn + 24
    fac(other).ally[f] = turn + 24
    log("${fac(f).name.j("과", "와")} ${fac(other).name.j("이", "가")} 동맹을 맺었습니다.", 0)
}

private fun Game.aiPloy(f: Int) {
    if (!chance(10)) return
    for (c in citiesOf(f)) {
        val target = enemyNeighbors(c).firstOrNull { it.owner >= 0 && canAttack(f, it.owner) } ?: continue
        val schemer = idleIn(c.id).filter { it.int >= 75 }.maxByOrNull { it.int } ?: continue
        val victim = inCity(target.id).filter { fac(target.owner).ruler != it.id }.minByOrNull { it.loyalty }
        if (victim != null && chance(50)) {
            val before = victim.loyalty
            discord(c.id, schemer.id, victim.id)
            if (target.owner == player && victim.loyalty < before) log("${victim.name}의 마음을 흔드는 자가 있습니다. 충성도 $before → ${victim.loyalty}", 1, target.id)
        } else rumor(c.id, schemer.id, target.id)
        return
    }
}

fun Game.runFaction(f: Int) {
    if (!fac(f).alive) return
    aiPloy(f)
    aiAttack(f)
    logistics(f)
    for (c in citiesOf(f)) runCity(c, true)
    aiDiplomacy(f)
    aiOffers(f)
}

/** 플레이어가 군단으로 맡긴 도시들을 움직인다. 턴을 넘길 때 컴퓨터 세력보다 먼저 돈다. */
fun Game.runCorps() {
    val mine = citiesOf(player).filter { it.corps > 0 }
    if (mine.isEmpty()) return
    if (mine.any { it.corps == 2 }) aiAttack(player, corpsOnly = true, auto = true)
    logistics(player, corpsOnly = true)
    for (c in citiesOf(player)) if (c.corps > 0) runCity(c, true)
}
