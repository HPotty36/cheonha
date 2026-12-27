package dev.cheonha.core

class Outcome(val ok: Boolean, val msg: String)

/** 다른 세력의 장수를 등용하려 할 때 드는 예물 */
const val POACH_GOLD = 200

private fun fail(msg: String) = Outcome(false, msg)
private fun done(msg: String) = Outcome(true, msg)

enum class Dev(val label: String, val stat: String, val gold: Int, val food: Int) {
    AGRI("개간", "정치", 80, 0),
    COMM("상업", "정치", 80, 0),
    ORDER("치안", "무력", 30, 0),
    WALL("축성", "통솔", 120, 0),
    RELIEF("구휼", "매력", 0, 1000),
}

/** 난수를 뺀 기본 상승량. 장수 고르는 화면의 예상치로도 쓴다. */
fun devGain(o: Officer, kind: Dev): Int = when (kind) {
    Dev.AGRI -> (o.pol / 8 + 4) * (if (o.skill == Skill.FARMER) 3 else 2) / 2
    Dev.COMM -> (o.pol / 8 + 4) * (if (o.skill == Skill.MERCHANT) 3 else 2) / 2
    Dev.ORDER -> (o.war / 7 + 5) * (if (o.skill == Skill.LAWFUL) 3 else 2) / 2
    Dev.WALL -> (o.ldr / 10 + 3) * (if (o.skill == Skill.BUILDER) 8 else 5) / 5
    Dev.RELIEF -> (o.cha / 8 + 5) * (if (o.skill == Skill.VIRTUE) 3 else 2) / 2
}

/** 민심이 낮으면 덜 모인다. 민심 100이면 그대로, 20이면 60%. */
fun draftAmount(o: Officer, c: City): Int {
    val base = (1500 + o.cha * 25) * (if (o.skill == Skill.RECRUITER || o.skill == Skill.VIRTUE) 13 else 10) / 10
    return minOf(base * (50 + c.morale / 2) / 100, c.gold * 8, c.pop / 10)
}

fun trainGain(o: Officer): Int = (o.ldr / 7 + 5) * (if (o.skill == Skill.DRILL) 3 else 2) / 2

private fun Game.actor(cityId: Int, offId: Int): Officer? {
    val o = officers.getOrNull(offId) ?: return null
    val c = cities[cityId]
    if (o.status != Status.ACTIVE || o.city != cityId || o.faction != c.owner || o.acted) return null
    return o
}

fun Game.develop(cityId: Int, offId: Int, kind: Dev): Outcome {
    val c = cities[cityId]
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    if (c.gold < kind.gold) return fail("금이 부족합니다. ${kind.gold} 필요합니다.")
    if (c.food < kind.food) return fail("군량이 부족합니다. ${kind.food} 필요합니다.")
    val full = when (kind) {
        Dev.AGRI -> c.agri >= c.agriCap
        Dev.COMM -> c.comm >= c.commCap
        Dev.ORDER -> c.order >= 100
        Dev.WALL -> c.wall >= 100
        Dev.RELIEF -> c.morale >= 100
    }
    if (full) return fail("이미 가장 높습니다. 더 올릴 수 없습니다.")
    val gain = devGain(o, kind) + rnd(4)
    val before: Int
    val after: Int
    when (kind) {
        Dev.AGRI -> { before = c.agri; c.agri = (c.agri + gain).clamp(0, c.agriCap); after = c.agri }
        Dev.COMM -> { before = c.comm; c.comm = (c.comm + gain).clamp(0, c.commCap); after = c.comm }
        Dev.ORDER -> { before = c.order; c.order = (c.order + gain).clamp(0, 100); after = c.order }
        Dev.WALL -> { before = c.wall; c.wall = (c.wall + gain).clamp(0, 100); after = c.wall }
        Dev.RELIEF -> { before = c.morale; c.morale = (c.morale + gain).clamp(0, 100); after = c.morale }
    }
    c.gold -= kind.gold
    c.food -= kind.food
    o.acted = true
    gain(o, when (kind) { Dev.AGRI, Dev.COMM -> STAT_POL; Dev.ORDER -> STAT_WAR; Dev.WALL -> STAT_LDR; Dev.RELIEF -> STAT_CHA }, 4)
    val what = when (kind) { Dev.AGRI -> "농업"; Dev.COMM -> "상업"; Dev.ORDER -> "치안"; Dev.WALL -> "성벽"; Dev.RELIEF -> "민심" }
    return done("${o.name}: ${c.name} $what $before → $after")
}

fun Game.draft(cityId: Int, offId: Int): Outcome {
    val c = cities[cityId]
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    if (c.pop < 30000) return fail("인구가 너무 적어 징병할 수 없습니다.")
    val n = draftAmount(o, c)
    if (n < 500) return fail("금이 부족합니다. 병사 8명에 금 1이 듭니다.")
    c.gold -= n / 8
    c.pop -= n
    c.training = (c.training * c.troops + 25 * n) / (c.troops + n)
    c.spirit = (c.spirit * c.troops + 45 * n) / (c.troops + n)
    c.troops += n
    c.morale = (c.morale - 3 - n / 1500).clamp(0, 100)
    o.acted = true
    gain(o, STAT_CHA, 4)
    return done("${o.name}: ${c.name}에서 ${troopText(n)}명을 모았습니다. 병력 ${troopText(c.troops)}")
}

fun Game.train(cityId: Int, offId: Int): Outcome {
    val c = cities[cityId]
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    if (c.troops <= 0) return fail("훈련할 병력이 없습니다.")
    val before = c.training
    c.training = (c.training + trainGain(o) + rnd(3)).clamp(0, 100)
    c.spirit = (c.spirit + 4).clamp(0, 100)
    o.acted = true
    gain(o, STAT_LDR, 4)
    return done("${o.name}: ${c.name} 훈련도 $before → ${c.training}")
}

/** 장수·병력·금·군량을 이웃한 아군 도시로 옮긴다. 옮기는 장수는 이번 달 행동을 쓴다. */
fun Game.move(fromId: Int, toId: Int, offIds: List<Int>, troops: Int, gold: Int, food: Int): Outcome {
    val from = cities[fromId]
    val to = cities[toId]
    if (!World.adjacent(fromId, toId) || to.owner != from.owner) return fail("이웃한 아군 도시로만 옮길 수 있습니다.")
    if (offIds.isEmpty()) return fail("인솔할 장수를 한 명 이상 고르십시오.")
    val movers = offIds.map { actor(fromId, it) ?: return fail("움직일 수 없는 장수가 있습니다.") }
    val t = troops.clamp(0, from.troops)
    val g = gold.clamp(0, from.gold)
    val f = food.clamp(0, from.food)
    if (t > 0) {
        to.training = (to.training * to.troops + from.training * t) / (to.troops + t)
        to.spirit = (to.spirit * to.troops + from.spirit * t) / (to.troops + t)
        to.troops += t
        from.troops -= t
    }
    from.gold -= g; to.gold += g
    from.food -= f; to.food += f
    for (o in movers) { o.city = toId; o.acted = true }
    pickGovernor(from)
    pickGovernor(to)
    val parts = mutableListOf("${movers[0].name}" + if (movers.size > 1) " 외 ${movers.size - 1}명" else "")
    if (t > 0) parts.add("병력 ${troopText(t)}")
    if (g > 0) parts.add("금 %,d".format(g))
    if (f > 0) parts.add("군량 %,d".format(f))
    return done("${from.name} → ${to.name}: " + parts.joinToString(", "))
}

fun Game.search(cityId: Int, offId: Int): Outcome {
    val c = cities[cityId]
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    o.acted = true
    gain(o, STAT_CHA, 3)
    val hidden = hiddenIn(cityId)
    if (hidden.isNotEmpty() && chance(35 + o.cha / 3 + o.int / 5)) {
        val t = hidden[rnd(hidden.size)]
        t.found = true
        return done("${o.name}: ${c.name}에서 재야 장수 ${t.name.j("을", "를")} 찾았습니다.")
    }
    if (chance(35)) {
        val g = 60 + rnd(240)
        c.gold += g
        return done("${o.name}: 묻혀 있던 금을 찾았습니다. 금 +$g")
    }
    return done("${o.name}: 찾은 것이 없습니다.")
}

fun Game.recruitChance(o: Officer, t: Officer): Int {
    val bonus = if (o.skill == Skill.VIRTUE || o.skill == Skill.ORATOR) 15 else 0
    val rulerCha = off(fac(o.faction).ruler).cha
    val court = if (holdsEmperor(o.faction)) 8 else 0
    if (t.status == Status.FREE || t.status == Status.CAPTIVE) {
        return (45 + (o.cha - 60) * 8 / 10 + (rulerCha - 70) * 3 / 10 + bonus + court).clamp(10, 95)
    }
    // 주군과 의형제이거나 한집안인 사람은 아주 드물게만 넘어온다. 이간으로 충성도를 깎아 두면 조금 오른다.
    if (devoted(t)) return (1 + (o.cha - 60) / 10 + (95 - t.loyalty) / 3).clamp(1, 15)
    var ch = (75 - t.loyalty) * 12 / 10 + (o.cha - 60) * 4 / 10 + bonus + court - t.rank * 5
    if (Lore.isSteadfast(t.name)) ch /= 2
    if (Lore.isFickle(t.name)) ch = ch * 3 / 2 + 5
    return ch.clamp(0, 80)
}

/** 같은 도시의 재야 장수, 또는 이웃 도시의 다른 세력 장수를 데려온다. */
fun Game.recruit(cityId: Int, offId: Int, targetId: Int): Outcome {
    val c = cities[cityId]
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    val t = officers[targetId]
    val isFree = t.status == Status.FREE && t.city == cityId && t.found
    val isEnemy = t.status == Status.ACTIVE && t.faction != c.owner && World.adjacent(cityId, t.city) && fac(t.faction).ruler != t.id
    if (!isFree && !isEnemy) return fail("등용할 수 없는 장수입니다.")
    if (isEnemy && !canAttack(c.owner, t.faction)) return fail("동맹이나 정전 중인 세력의 장수는 건드릴 수 없습니다.")
    if (isEnemy && c.gold < POACH_GOLD) return fail("다른 세력의 장수를 부르려면 예물로 금 $POACH_GOLD 이 필요합니다.")
    if (isEnemy) c.gold -= POACH_GOLD
    o.acted = true
    gain(o, STAT_CHA, 4)
    val ch = recruitChance(o, t)
    if (!chance(ch)) {
        if (isEnemy) addFavor(c.owner, t.faction, -3)
        return done("${o.name}: ${t.name.j("이", "가")} 거절했습니다.")
    }
    if (isEnemy) {
        val old = cities[t.city]
        addFavor(c.owner, t.faction, -10)
        t.city = cityId
        pickGovernor(old)
    }
    t.status = Status.ACTIVE
    t.faction = c.owner
    t.loyalty = 60 + rnd(20)
    t.acted = true
    t.found = true
    t.rank = 0
    gain(o, STAT_CHA, 0, 6)
    if (c.owner == player) { bump("recruited"); if (t.total >= 400) record("${t.name.j("이", "가")} ${fac(player).name}의 사람이 되다") }
    return done("${o.name}: ${t.name.j("이", "가")} 우리 편이 되었습니다.")
}

/** 금 100으로 충성도를 올린다. 장수의 행동을 쓰지 않는다. */
fun Game.reward(cityId: Int, targetId: Int): Outcome {
    val c = cities[cityId]
    val t = officers[targetId]
    if (t.status != Status.ACTIVE || t.city != cityId) return fail("이 도시에 없는 장수입니다.")
    if (t.loyalty >= 100) return fail("충성도가 이미 가장 높습니다.")
    if (c.gold < 100) return fail("금이 부족합니다. 100 필요합니다.")
    c.gold -= 100
    val before = t.loyalty
    t.loyalty = (t.loyalty + 6 + rnd(5)).clamp(0, 100)
    return done("${t.name} 충성도 $before → ${t.loyalty}")
}

fun Game.appoint(cityId: Int, targetId: Int): Outcome {
    val c = cities[cityId]
    val t = officers[targetId]
    if (t.status != Status.ACTIVE || t.city != cityId) return fail("이 도시에 없는 장수입니다.")
    if (inCity(cityId).any { it.id == fac(c.owner).ruler } && t.id != fac(c.owner).ruler) return fail("군주가 있는 도시는 군주가 직접 다스립니다.")
    c.governor = targetId
    return done("${c.name} 태수: ${t.name}")
}

fun Game.power(f: Int): Int = troopsOf(f) + citiesOf(f).size * 8000

fun Game.allyChance(o: Officer, target: Int): Int {
    val me = o.faction
    var ch = 25 + favor(me, target) / 2 + (o.pol - 50) / 2
    if (o.skill == Skill.ORATOR) ch += 15
    if (fac(target).persona == Persona.EXPAND) ch -= 15
    if (holdsEmperor(me)) ch += 10
    if (power(target) > power(me) * 2) ch -= 20
    if (power(me) > power(target) * 2) ch += 10
    return ch.clamp(5, 90)
}

/** 금 300을 들여 2년 동맹을 청한다. */
fun Game.proposeAlliance(cityId: Int, offId: Int, target: Int): Outcome {
    val c = cities[cityId]
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    if (!fac(target).alive || target == c.owner) return fail("상대를 다시 고르십시오.")
    if (allied(c.owner, target)) return fail("이미 동맹입니다.")
    if (c.gold < 300) return fail("예물로 쓸 금 300이 필요합니다.")
    c.gold -= 300
    o.acted = true
    gain(o, STAT_POL, 4)
    if (!chance(allyChance(o, target))) {
        addFavor(c.owner, target, 3)
        return done("${o.name}: ${fac(target).name.j("이", "가")} 동맹을 거절했습니다.")
    }
    fac(c.owner).ally[target] = turn + 24
    fac(target).ally[c.owner] = turn + 24
    addFavor(c.owner, target, 15)
    gain(o, STAT_POL, 0, 8)
    if (c.owner == player) record("${fac(player).name.j("이", "가")} ${fac(target).name.j("과", "와")} 동맹을 맺다")
    return done("${o.name}: ${fac(target).name.j("과", "와")} 2년 동맹을 맺었습니다.")
}

fun Game.truceChance(o: Officer, target: Int): Int {
    val me = o.faction
    var ch = 35 + (o.pol - 50) / 2 + favor(me, target) / 4
    if (o.skill == Skill.ORATOR) ch += 15
    if (power(target) > power(me) * 2) ch -= 25
    if (power(me) > power(target)) ch += 20
    return ch.clamp(5, 90)
}

/** 금 500을 주고 1년 동안 서로 공격하지 않기로 한다. */
fun Game.proposeTruce(cityId: Int, offId: Int, target: Int): Outcome {
    val c = cities[cityId]
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    if (!fac(target).alive || target == c.owner) return fail("상대를 다시 고르십시오.")
    if (allied(c.owner, target) || truced(c.owner, target)) return fail("이미 서로 공격하지 않는 사이입니다.")
    if (c.gold < 500) return fail("금 500이 필요합니다.")
    o.acted = true
    gain(o, STAT_POL, 4)
    if (!chance(truceChance(o, target))) return done("${o.name}: ${fac(target).name.j("이", "가")} 정전을 거절했습니다.")
    c.gold -= 500
    fac(c.owner).truce[target] = turn + 12
    fac(target).truce[c.owner] = turn + 12
    return done("${o.name}: ${fac(target).name.j("과", "와")} 1년간 정전하기로 했습니다.")
}

/** 금 300을 보내 우호도를 올린다. */
fun Game.tribute(cityId: Int, offId: Int, target: Int): Outcome {
    val c = cities[cityId]
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    if (!fac(target).alive || target == c.owner) return fail("상대를 다시 고르십시오.")
    if (c.gold < 300) return fail("금 300이 필요합니다.")
    c.gold -= 300
    o.acted = true
    gain(o, STAT_POL, 3)
    val before = favor(c.owner, target)
    addFavor(c.owner, target, 12 + o.pol / 20)
    return done("${o.name}: ${fac(target).name} 우호도 $before → ${favor(c.owner, target)}")
}

fun Game.ployChance(o: Officer, targetCity: Int): Int {
    val best = inCity(targetCity).maxOfOrNull { it.int + if (it.skill == Skill.SAGE) 10 else 0 } ?: 30
    return (45 + (o.int - best) * 8 / 10 + if (o.skill == Skill.SPY) 15 else 0).clamp(5, 95)
}

private fun Game.ployTarget(cityId: Int, targetCity: Int): Boolean {
    val t = cities[targetCity]
    return World.adjacent(cityId, targetCity) && t.owner >= 0 && t.owner != cities[cityId].owner
}

/** 이웃한 적 도시의 민심과 치안을 떨어뜨린다. */
fun Game.rumor(cityId: Int, offId: Int, targetCity: Int): Outcome {
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    if (!ployTarget(cityId, targetCity)) return fail("이웃한 다른 세력의 도시를 고르십시오.")
    val t = cities[targetCity]
    if (!canAttack(cities[cityId].owner, t.owner)) return fail("동맹이나 정전 중인 세력에는 계략을 쓸 수 없습니다.")
    o.acted = true
    gain(o, STAT_INT, 4)
    if (!chance(ployChance(o, targetCity))) return done("${o.name}: ${t.name}에 퍼뜨린 소문이 통하지 않았습니다.")
    t.morale = (t.morale - 8 - rnd(8)).clamp(0, 100)
    t.order = (t.order - 6 - rnd(6)).clamp(0, 100)
    if (t.owner == player) log("${t.name}에 흉흉한 소문이 돌아 민심과 치안이 떨어졌습니다.", 1, t.id)
    return done("${o.name}: ${t.name}의 민심과 치안이 떨어졌습니다.")
}

/** 이웃한 적 도시에 있는 장수의 충성도를 떨어뜨린다. */
fun Game.discord(cityId: Int, offId: Int, targetId: Int): Outcome {
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    val t = officers[targetId]
    if (t.status != Status.ACTIVE || !ployTarget(cityId, t.city) || fac(t.faction).ruler == t.id) return fail("이웃한 다른 세력의 장수를 고르십시오. 군주는 안 됩니다.")
    if (!canAttack(cities[cityId].owner, t.faction)) return fail("동맹이나 정전 중인 세력에는 계략을 쓸 수 없습니다.")
    o.acted = true
    gain(o, STAT_INT, 4)
    val firm = devoted(t)
    if (!chance(ployChance(o, t.city) / (if (firm) 3 else if (Lore.isSteadfast(t.name)) 2 else 1))) {
        return done(if (firm) "${o.name}: ${t.name.j("은", "는")} 주군과 가까운 사이라 좀처럼 흔들리지 않습니다." else "${o.name}: ${t.name.j("을", "를")} 흔들지 못했습니다.")
    }
    val before = t.loyalty
    t.loyalty = (t.loyalty - (if (firm) 4 + rnd(5) else 8 + rnd(10))).clamp(0, 100)
    return done("${o.name}: ${t.name} 충성도 $before → ${t.loyalty}")
}

/** 여섯 달 동안 그 도시의 정확한 정보를 본다. */
fun Game.scout(cityId: Int, offId: Int, targetCity: Int): Outcome {
    val o = actor(cityId, offId) ?: return fail("이 장수는 지금 움직일 수 없습니다.")
    if (!World.adjacent(cityId, targetCity)) return fail("이웃한 도시만 정찰할 수 있습니다.")
    o.acted = true
    gain(o, STAT_INT, 3)
    cities[targetCity].scoutedUntil = turn + 6
    return done("${o.name}: ${cities[targetCity].name.j("을", "를")} 살피고 돌아왔습니다. 여섯 달 동안 정보가 보입니다.")
}

fun Game.toggleDelegate(cityId: Int) {
    val c = cities[cityId]
    c.delegate = !c.delegate
}
