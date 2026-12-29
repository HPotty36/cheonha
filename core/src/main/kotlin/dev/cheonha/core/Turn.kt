package dev.cheonha.core

/** 턴 종료부터 다음 달 시작까지. 플레이어가 끼는 전투가 열리면 멈췄다가 다시 이어 간다. */

fun Game.endTurn() {
    if (over != 0 || battle != null || aiCursor >= 0) return
    report.clear()
    offers.clear()
    // 화면에서는 정하기 전에 턴을 넘길 수 없다. 그래도 남아 있으면 지금 군주가 그대로 맡는다.
    for (id in pendingLords.toList()) settleLord(id, restore = false)
    runCorps()
    for (c in citiesOf(player)) if (c.delegate && c.corps == 0) runCity(c, false)
    if (over != 0) return
    aiCursor = 0
    advance()
}

/** 턴 처리가 진행 중인지 (전투 때문에 멈춘 상태 포함) */
val Game.resolving: Boolean get() = aiCursor >= 0

fun Game.advance() {
    if (aiCursor < 0 || battle != null) return
    if (over != 0) { aiCursor = -1; return }
    while (aiCursor < factions.size) {
        val f = aiCursor
        aiCursor++
        if (f != player && fac(f).alive) {
            runFaction(f)
            if (over != 0) { aiCursor = -1; return }
            if (battle != null) return
        }
    }
    monthEnd()
    aiCursor = -1
}

private fun Game.incomeFactor(c: City): Double {
    val diff = if (c.owner == player) 1.0 else when (difficulty) { 0 -> 0.8; 2 -> 1.3; else -> 1.0 }
    return (0.4 + c.order / 170.0) * diff
}

fun goldIncome(c: City): Int = (c.comm * 5 * (0.4 + c.order / 170.0)).toInt()
fun foodHarvest(c: City): Int = (c.agri * 120 * (0.4 + c.order / 170.0)).toInt()
fun foodUpkeep(c: City): Int = c.troops * 3 / 100

private fun Game.cityMonth(c: City) {
    val mine = c.owner == player
    c.gold += (c.comm * 5 * incomeFactor(c)).toInt()
    if (month == 9) {
        var harvest = c.agri * 120 * incomeFactor(c)
        val roll = rnd(100)
        if (roll < 8) { harvest *= 1.4; if (mine) log("${c.name}에 풍년이 들었습니다.", 0, c.id) }
        else if (roll < 16) { harvest *= 0.6; if (mine) log("${c.name}의 작황이 나쁩니다.", 1, c.id) }
        c.food += harvest.toInt()
    }
    val eat = foodUpkeep(c)
    if (c.food >= eat) c.food -= eat
    else {
        c.food = 0
        val lost = c.troops / 10
        c.troops -= lost
        c.spirit = (c.spirit - 10).clamp(0, 100)
        if (mine && lost > 0) log("${c.name}의 군량이 떨어져 병사 ${troopText(lost)}명이 흩어졌습니다.", 2, c.id)
    }
    if (c.morale > 50 && c.pop < c.popCap) c.pop = minOf(c.popCap, c.pop + c.pop * 3 / 1000 + 100)
    if (chance(50)) c.order = (c.order - 1).clamp(0, 100)
    if (c.morale > 58) c.morale-- else if (c.morale < 50 && chance(50)) c.morale++
    if (c.spirit < 50) c.spirit += 2

    // 재해와 사건
    if (month in 6..8 && chance(2)) {
        c.agri = c.agri * 90 / 100; c.pop = c.pop * 97 / 100; c.wall = (c.wall - 8).clamp(0, 100)
        if (mine) log("${c.name}에 홍수가 났습니다. 농지와 성벽이 상했습니다.", 2, c.id)
    }
    if (month in 7..8 && chance(2)) {
        c.food = c.food * 70 / 100
        if (mine) log("${c.name}에 메뚜기 떼가 덮쳐 군량이 줄었습니다.", 2, c.id)
    }
    if (chance(1)) {
        c.pop = c.pop * 94 / 100; c.troops = c.troops * 92 / 100
        if (mine) log("${c.name}에 역병이 돌았습니다. 인구와 병력이 줄었습니다.", 2, c.id)
    }
    if (c.order < 40 && chance(8)) {
        c.gold = c.gold * 85 / 100; c.order = (c.order - 5).clamp(0, 100)
        if (mine) log("${c.name}에 도적이 들끓어 금을 털렸습니다.", 1, c.id)
    }
    if (c.morale < 25 && chance(15)) {
        c.troops = c.troops * 90 / 100; c.order = (c.order - 15).clamp(0, 100); c.comm = c.comm * 92 / 100
        if (mine) log("${c.name}에서 민란이 일어났습니다.", 2, c.id)
    }
}

private fun Game.officerMonth(o: Officer) {
    o.acted = false
    if (o.status != Status.ACTIVE) return
    val fa = fac(o.faction)
    if (fa.ruler == o.id) { o.loyalty = 100; return }
    // 주군과 묶인 사람은 흔들려도 다달이 마음을 다잡는다.
    if (devoted(o)) { if (o.loyalty < 95) o.loyalty = minOf(95, o.loyalty + 2); return }
    // 의리가 굳은 사람은 천천히, 야심이 큰 사람은 빨리 마음이 뜬다. 관직은 마음을 붙든다.
    val drift = (if (Lore.isSteadfast(o.name)) 5 else if (Lore.isFickle(o.name)) 30 else 15) - o.rank * 2
    if (chance(drift)) o.loyalty = (o.loyalty - 1 - rnd(2)).clamp(0, 100)
    if (o.loyalty < 35 && chance(10)) {
        val c = cities[o.city]
        o.status = Status.FREE
        o.found = true
        if (o.faction == player) log("${o.name.j("이", "가")} 우리를 떠났습니다.", 2, c.id)
        o.faction = -1
        o.rank = 0
        pickGovernor(c)
    }
}

/**
 * 열여섯이 된 자식이 몸을 둘 세력과 도시. 아버지가 섬기는 세력이 먼저고,
 * 아버지가 죽었거나 잡혀 있으면 아버지가 마지막으로 있던 세력, 그것도 없으면 가까운 집안사람이 있는 세력이다.
 */
private fun Game.familyHome(o: Officer): Pair<Int, Int>? {
    val father = Lore.parentOf(o.name)?.let { n -> officers.firstOrNull { it.name == n } } ?: return null
    if (father.status == Status.ACTIVE) return father.faction to father.city
    if ((father.status == Status.DEAD || father.status == Status.CAPTIVE) && father.faction >= 0 && fac(father.faction).alive) {
        return father.faction to off(fac(father.faction).ruler).city
    }
    val kin = officers.firstOrNull { it.status == Status.ACTIVE && Lore.bonded(it.name, o.name) } ?: return null
    return kin.faction to kin.city
}

internal fun Game.newYear() {
    for (o in officers) {
        // 등장
        if (o.status == Status.UNBORN && year - o.birth >= 16) {
            val family = familyHome(o)
            if (family != null) {
                o.status = Status.ACTIVE; o.faction = family.first; o.city = family.second
                o.loyalty = 88 + rnd(10); o.found = true
                pickGovernor(cities[o.city])
                if (o.faction == player) log("${Lore.parentOf(o.name)}의 아들 ${o.name.j("이", "가")} 열여섯이 되어 ${cities[o.city].name}에서 일을 시작합니다.", 1, o.city)
                continue
            }
            o.status = Status.FREE
            o.city = o.home
            o.found = false
            val c = cities[o.home]
            if (c.owner >= 0 && c.owner != player && chance(40)) {
                o.status = Status.ACTIVE; o.faction = c.owner; o.loyalty = 70 + rnd(15); o.found = true
                pickGovernor(c)
            } else if (c.owner == player) {
                log("${c.name}에 쓸 만한 인물이 있다는 소문이 돕니다.", 0, c.id)
            }
        }
        // 수명
        if (year >= o.death && (o.status == Status.ACTIVE || o.status == Status.FREE) && chance(35)) {
            val f = o.faction
            val wasActive = o.status == Status.ACTIVE
            val wasRuler = wasActive && fac(f).ruler == o.id
            val c = cities[o.city]
            o.status = Status.DEAD
            if (wasActive) {
                if (f == player || wasRuler) log("${o.name.j("이", "가")} 세상을 떠났습니다.", 2, c.id)
                if (wasRuler) succeed(f)
                pickGovernor(c)
            }
        }
    }
}

private val SURNAMES = "장 왕 이 조 유 진 양 황 주 오 서 손 마 호 곽 하 고 임 정 송 당 허 한 풍 등 팽 소 전 동 원 우 여 위 채 반 두 석 부 엄 방".split(" ")
private val GIVEN = "휘 성 달 명 평 충 의 직 상 겸 범 기 통 연 순 형 태 승 광 영 건 탁 목 윤 흠 표 창 숙 익 준 소 해 진 번 단 개".split(" ")

/** 역사 인물이 다 떠난 뒤에도 판이 이어지도록, 장수가 모자란 세력에 이름 없는 새 인물을 한 명씩 보탠다. */
private fun Game.newcomers() {
    for (f in factions) {
        if (!f.alive) continue
        val own = citiesOf(f.id)
        if (officersOf(f.id).size > own.size || !chance(50)) continue
        var name = ""
        for (tries in 0 until 30) {
            name = SURNAMES[rnd(SURNAMES.size)] + GIVEN[rnd(GIVEN.size)]
            if (officers.none { it.name == name }) break
        }
        if (officers.any { it.name == name }) continue
        val c = own[rnd(own.size)]
        val birth = year - 18 - rnd(8)
        fun stat() = 38 + rnd(42)
        val o = Officer(officers.size, name, birth, birth + 55 + rnd(20), stat(), stat(), stat(), stat(), stat(), Skill.NONE, c.id)
        o.city = c.id
        o.found = true
        if (f.id == player) {
            o.status = Status.FREE
            log("${c.name}에 ${name.j("이", "가")} 벼슬을 구하러 왔습니다.", 0, c.id)
        } else {
            o.status = Status.ACTIVE
            o.faction = f.id
            o.loyalty = 70 + rnd(15)
        }
        officers.add(o)
        pickGovernor(c)
    }
}

fun Game.monthEnd() {
    for (c in cities) if (c.owner >= 0) cityMonth(c)
    for (o in officers) officerMonth(o)
    turn++
    month++
    if (month > 12) { month = 1; year++; newYear(); newcomers() }
    for (f in factions) checkFaction(f.id)
    settleCaptives()
    captivesMonth()
    pendingLords.removeAll { off(it).status != Status.ACTIVE || off(it).faction != player || fac(player).ruler == it }
    updateTitles()
    bump("turns")
    checkVictory()
    // 플레이어 군주가 죽고 후계가 없으면 끝난다.
    if (!fac(player).alive) over = 2
}
