package dev.cheonha.core

/** 항복 권고, 원군 요청, 동맹 파기, 다른 세력이 보내오는 제안. */

fun Game.borders(a: Int, b: Int): Boolean =
    citiesOf(a).any { c -> World.adj[c.id].any { cities[it].owner == b } }

fun Game.surrenderChance(o: Officer, target: Int): Int {
    val me = o.faction
    val mine = power(me)
    val theirs = maxOf(1, power(target))
    if (mine < theirs * 4 || citiesOf(target).size > 3 || !borders(me, target)) return 0
    var ch = 15 + (mine / theirs - 4) * 4 + (o.pol - 50) / 2 + favor(me, target) / 5
    if (o.skill == Skill.ORATOR) ch += 10
    if (holdsEmperor(me)) ch += 10
    if (fac(target).persona == Persona.EXPAND) ch -= 15
    return ch.clamp(3, 80)
}

/** 훨씬 약한 이웃 세력에 항복을 권한다. 받아들이면 그 세력의 도시와 장수가 모두 넘어온다. */
fun Game.demandSurrender(cityId: Int, offId: Int, target: Int): Outcome {
    val c = cities[cityId]
    val o = officers.getOrNull(offId)
    if (o == null || o.status != Status.ACTIVE || o.city != cityId || o.faction != c.owner || o.acted) return Outcome(false, "이 장수는 지금 움직일 수 없습니다.")
    val me = c.owner
    if (target == me || !fac(target).alive) return Outcome(false, "상대를 다시 고르십시오.")
    val ch = surrenderChance(o, target)
    if (ch == 0) return Outcome(false, "항복을 권하려면 국경을 맞대고, 상대 도시가 셋 이하이며, 우리 힘이 네 배는 되어야 합니다.")
    o.acted = true
    gain(o, STAT_POL, 4, 2)
    val name = fac(target).name
    if (!chance(ch)) {
        addFavor(me, target, -15)
        return Outcome(true, "${o.name}: ${name.j("이", "가")} 항복을 거절했습니다. 우호도가 떨어졌습니다.")
    }
    for (x in officers) {
        if (x.faction != target) continue
        if (x.status == Status.ACTIVE) { x.faction = me; x.loyalty = if (x.id == fac(target).ruler) 55 else 60; x.rank = 0; x.acted = true }
        else if (x.status == Status.CAPTIVE) x.faction = -1
    }
    for (x in officers) if (x.status == Status.CAPTIVE && x.captor == target) { x.captor = me; if (me == player) x.jailedTurn = turn }
    for (t in citiesOf(target)) { t.owner = me; t.delegate = false; t.corps = 0; t.scoutedUntil = 0; pickGovernor(t) }
    fac(target).alive = false
    gain(o, STAT_POL, 0, 20)
    log("${name.j("이", "가")} ${fac(me).name}에게 항복했습니다.", 2)
    record("${name.j("이", "가")} ${fac(me).name}에게 항복하다")
    if (me == player) bump("surrenders")
    checkVictory()
    return Outcome(true, "${o.name}: ${name.j("이", "가")} 항복했습니다. 도시와 장수가 모두 넘어왔습니다.")
}

fun Game.aidChance(o: Officer, ally: Int): Int =
    (45 + favor(o.faction, ally) / 4 + (o.pol - 50) / 3 + if (o.skill == Skill.ORATOR) 10 else 0).clamp(10, 90)

/** 동맹에게 함께 칠 상대를 정해 달라고 청한다. 받아들이면 여섯 달 동안 그 세력을 우선해서 친다. 예물 금 300. */
fun Game.requestAid(cityId: Int, offId: Int, ally: Int, target: Int): Outcome {
    val c = cities[cityId]
    val o = officers.getOrNull(offId)
    if (o == null || o.status != Status.ACTIVE || o.city != cityId || o.faction != c.owner || o.acted) return Outcome(false, "이 장수는 지금 움직일 수 없습니다.")
    val me = c.owner
    if (!allied(me, ally)) return Outcome(false, "동맹에게만 원군을 청할 수 있습니다.")
    if (target == me || target == ally || !fac(target).alive || !canAttack(ally, target) || !borders(ally, target)) return Outcome(false, "동맹이 칠 수 있는 이웃 세력을 고르십시오.")
    if (c.gold < 300) return Outcome(false, "예물로 쓸 금 300이 필요합니다.")
    c.gold -= 300
    o.acted = true
    gain(o, STAT_POL, 4)
    if (!chance(aidChance(o, ally))) return Outcome(true, "${o.name}: ${fac(ally).name.j("이", "가")} 출병을 미뤘습니다.")
    fac(ally).aidTarget = target
    fac(ally).aidUntil = turn + 6
    return Outcome(true, "${o.name}: ${fac(ally).name.j("이", "가")} 여섯 달 동안 ${fac(target).name.j("을", "를")} 치기로 했습니다.")
}

/** 동맹을 깬다. 믿음을 잃어 모든 세력의 우호도와 장수들의 충성도가 떨어진다. */
fun Game.breakAlliance(target: Int): Outcome {
    if (!allied(player, target)) return Outcome(false, "동맹이 아닙니다.")
    fac(player).ally.remove(target)
    fac(target).ally.remove(player)
    for (f in factions) if (f.alive && f.id != player) addFavor(player, f.id, if (f.id == target) -40 else -8)
    for (x in officersOf(player)) if (x.id != fac(player).ruler) x.loyalty = (x.loyalty - 2).clamp(0, 100)
    record("${fac(player).name.j("이", "가")} ${fac(target).name.j("과", "와")} 맺은 동맹을 깨다")
    return Outcome(true, "${fac(target).name.j("과", "와")} 맺은 동맹을 깼습니다. 다른 세력들도 우리를 덜 믿게 됩니다.")
}

/** 컴퓨터 세력이 플레이어에게 동맹이나 정전을 청해 온다. 한 달에 한 번, 다음 턴이 끝나기 전까지 답할 수 있다. */
internal fun Game.aiOffers(f: Int) {
    if (f == player || !fac(player).alive || !borders(f, player)) return
    if (offers.any { it.from == f } || allied(f, player) || truced(f, player)) return
    val mine = power(f)
    val yours = power(player)
    // 밀리고 있으면 금을 얹어 정전을 청한다.
    if (yours > mine * 2 && turn >= graceTurns(player) && chance(8)) {
        val gold = (citiesOf(f).maxOfOrNull { it.gold } ?: 0) / 3
        if (gold >= 200) { offers.add(Offer(f, 1, gold)); return }
    }
    // 둘 다를 위협하는 더 큰 세력이 있거나 사이가 좋으면 동맹을 청한다.
    val threat = factions.any { it.alive && it.id != f && it.id != player && power(it.id) > maxOf(mine, yours) * 3 / 2 && borders(it.id, f) }
    if ((threat || favor(f, player) >= 70) && fac(f).persona != Persona.EXPAND && chance(5)) offers.add(Offer(f, 0))
}

fun Game.answerOffer(index: Int, accept: Boolean): Outcome {
    val offer = offers.getOrNull(index) ?: return Outcome(false, "이미 지나간 제안입니다.")
    offers.removeAt(index)
    val f = offer.from
    val name = fac(f).name
    if (!fac(f).alive) return Outcome(false, "${name} 세력은 이미 사라졌습니다.")
    if (!accept) { addFavor(player, f, -3); return Outcome(true, "${name}의 제안을 거절했습니다.") }
    if (offer.kind == 0) {
        fac(player).ally[f] = turn + 24
        fac(f).ally[player] = turn + 24
        addFavor(player, f, 15)
        record("${fac(player).name.j("이", "가")} ${name.j("과", "와")} 동맹을 맺다")
        return Outcome(true, "${name.j("과", "와")} 2년 동맹을 맺었습니다.")
    }
    val payer = citiesOf(f).maxByOrNull { it.gold }
    val gold = minOf(offer.gold, payer?.gold ?: 0)
    payer?.let { it.gold -= gold }
    citiesOf(player).firstOrNull { it.id == off(fac(player).ruler).city }?.let { it.gold += gold }
    fac(player).truce[f] = turn + 12
    fac(f).truce[player] = turn + 12
    return Outcome(true, "${name.j("과", "와")} 1년간 정전하기로 했습니다. 금 +%,d".format(gold))
}
