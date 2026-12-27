package dev.cheonha.core

/** 포로: 사로잡기, 등용 권유, 가두기, 석방, 처단, 몸값, 교환. */

/** 내가 가둬 둔 포로 (처음 결정을 기다리는 포로는 빼고) */
fun Game.jailed(f: Int): List<Officer> =
    officers.filter { it.status == Status.CAPTIVE && it.captor == f && it.id !in pendingCaptives }

/** f 세력 사람으로서 남에게 잡혀 있는 장수 */
fun Game.heldAbroad(f: Int): List<Officer> =
    officers.filter { it.status == Status.CAPTIVE && it.faction == f && it.captor != f }

/** 포로가 등용에 응할 확률. 원래 주군과 의형제이거나 한집안이면 주군이 살아 있는 한 0이다. */
/** 세력이 무너진 뒤에도 살아 있는, 의형제나 한집안인 옛 주군 */
private fun Game.oldLord(o: Officer): Officer? =
    officers.firstOrNull { it.wasRuler && it.id != o.id && Lore.bonded(it.name, o.name) && (it.status == Status.ACTIVE || it.status == Status.CAPTIVE || it.status == Status.FREE) }

/** 주군에게 마음이 묶여 있어 좀처럼 넘어오지 않는 포로인가. 주군이 먼저 captor 편이 되면 풀린다. */
fun Game.boundCaptive(o: Officer, captor: Int): Boolean {
    if (o.faction >= 0 && fac(o.faction).alive && devoted(o)) return true
    val lord = oldLord(o) ?: return false
    return !(lord.status == Status.ACTIVE && lord.faction == captor)
}

fun Game.captiveChance(o: Officer, captor: Int, persuaderCha: Int = 60): Int {
    val homeAlive = o.faction >= 0 && fac(o.faction).alive
    val lord = oldLord(o)
    val lordJoined = lord != null && lord.status == Status.ACTIVE && lord.faction == captor
    val rulerCha = off(fac(captor).ruler).cha
    val months = if (o.jailedTurn >= 0) (turn - o.jailedTurn).clamp(0, 12) else 0
    var ch = 30 + (rulerCha - 60) / 2 + (persuaderCha - 60) / 3 + (75 - o.loyalty) / 2 + months * 2
    if (o.wasRuler) ch -= if (homeAlive) 40 else 20
    if (lordJoined) ch += 20
    if (!homeAlive) ch += 25
    if (Lore.isSteadfast(o.name)) ch -= 20
    if (Lore.isFickle(o.name)) ch += 20
    if (holdsEmperor(captor)) ch += 8
    // 주군에게 묶인 사람은 아주 드물게만 마음을 돌린다.
    if (boundCaptive(o, captor)) return (ch / 5).clamp(1, 10)
    return ch.clamp(2, 90)
}

internal fun Game.joinCaptor(o: Officer) {
    o.status = Status.ACTIVE
    o.faction = o.captor
    o.loyalty = 55 + rnd(15)
    o.acted = true
    if (cities[o.city].owner != o.faction) o.city = citiesOf(o.faction).firstOrNull()?.id ?: o.city
    o.captor = -1
    o.wasRuler = false
    o.jailedTurn = -1
    o.rank = 0
    pickGovernor(cities[o.city])
}

internal fun Game.releaseCaptive(o: Officer) {
    val lord = o.wasRuler
    val home = if (o.faction >= 0 && fac(o.faction).alive) citiesOf(o.faction).minByOrNull {
        val c = cities[o.city]; (it.x - c.x) * (it.x - c.x) + (it.y - c.y) * (it.y - c.y)
    } else null
    if (home != null) {
        o.status = Status.ACTIVE
        o.city = home.id
    } else {
        o.status = Status.FREE
        o.faction = -1
        o.found = true
        o.rank = 0
    }
    o.captor = -1
    o.wasRuler = false
    o.jailedTurn = -1
    if (o.status == Status.ACTIVE) pickGovernor(cities[o.city])
    if (lord && o.status == Status.ACTIVE) lordReturns(o)
}

/** 새로 잡힌 포로를 정리한다. 플레이어가 잡았으면 결정을 기다리고, 컴퓨터는 한 번 권해 보고 안 되면 가둔다. */
fun Game.settleCaptives() {
    for (o in officers) {
        if (o.status != Status.CAPTIVE || o.jailedTurn >= 0) continue
        o.jailedTurn = turn
        if (o.captor == player) { if (o.id !in pendingCaptives) pendingCaptives.add(o.id); continue }
        if (o.captor < 0 || !fac(o.captor).alive) { releaseCaptive(o); continue }
        val wasPlayers = o.faction == player
        val captorName = fac(o.captor).name
        if (chance(captiveChance(o, o.captor))) {
            joinCaptor(o)
            if (wasPlayers) log("${o.name.j("이", "가")} 사로잡힌 뒤 ${captorName}에게 넘어갔습니다.", 2)
        } else if (wasPlayers) {
            log("${o.name.j("이", "가")} ${captorName}에게 사로잡혔습니다. 장수 화면의 포로 탭에서 몸값을 내거나 포로를 맞바꿔 되찾습니다.", 2, o.city)
        }
    }
}

/**
 * 막 잡은 포로를 어떻게 할지 정한다. action: 0 등용 권유, 1 석방, 2 처단, 3 가두기.
 * 권유를 거절해도 풀려나지 않는다. 다시 골라야 한다.
 */
fun Game.handleCaptive(id: Int, action: Int): Outcome {
    val o = officers[id]
    if (o.status != Status.CAPTIVE || o.captor != player) { pendingCaptives.remove(id); return Outcome(false, "포로가 아닙니다.") }
    when (action) {
        0 -> {
            if (o.askedTurn == turn) return Outcome(false, "이번 달에는 이미 권했습니다. 가두거나, 풀어 주거나, 처단하십시오.")
            o.askedTurn = turn
            if (chance(captiveChance(o, player, off(fac(player).ruler).cha))) {
                pendingCaptives.remove(id)
                joinCaptor(o)
                bump("recruited")
                return Outcome(true, "${o.name.j("이", "가")} 우리 편이 되었습니다.")
            }
            return Outcome(false, if (o.faction >= 0 && fac(o.faction).alive && devoted(o)) "${o.name.j("은", "는")} 주군을 버릴 수 없다고 합니다." else "${o.name.j("이", "가")} 거절했습니다.")
        }
        1 -> {
            pendingCaptives.remove(id)
            val f = o.faction
            releaseCaptive(o)
            if (f >= 0 && f != player && fac(f).alive) addFavor(player, f, 8)
            return Outcome(true, "${o.name.j("을", "를")} 풀어 주었습니다.")
        }
        2 -> {
            pendingCaptives.remove(id)
            val f = o.faction
            o.status = Status.DEAD
            o.captor = -1
            for (x in officersOf(player)) if (x.id != fac(player).ruler) x.loyalty = (x.loyalty - 2).clamp(0, 100)
            if (f >= 0 && f != player && fac(f).alive) addFavor(player, f, -20)
            if (o.total >= 380) record("${fac(player).name.j("이", "가")} 사로잡은 ${o.name.j("을", "를")} 처단하다")
            return Outcome(true, "${o.name.j("을", "를")} 처단했습니다. 장수들이 술렁입니다.")
        }
        else -> {
            pendingCaptives.remove(id)
            return Outcome(true, "${o.name.j("을", "를")} ${cities[o.city].name}에 가뒀습니다.")
        }
    }
}

/** 가둬 둔 포로에게 장수를 보내 다시 권한다. 포로 한 명에게 한 달에 한 번. */
fun Game.persuadeCaptive(cityId: Int, offId: Int, captiveId: Int): Outcome {
    val c = cities[cityId]
    val o = officers.getOrNull(offId)
    if (o == null || o.status != Status.ACTIVE || o.city != cityId || o.faction != c.owner || o.acted) return Outcome(false, "이 장수는 지금 움직일 수 없습니다.")
    val t = officers[captiveId]
    if (t.status != Status.CAPTIVE || t.captor != c.owner || t.city != cityId) return Outcome(false, "이 도시에 갇힌 포로가 아닙니다.")
    if (t.askedTurn == turn) return Outcome(false, "이번 달에는 이미 권했습니다.")
    t.askedTurn = turn
    o.acted = true
    gain(o, STAT_CHA, 4)
    if (!chance(captiveChance(t, c.owner, o.cha))) return Outcome(true, "${o.name}: ${t.name.j("이", "가")} 이번에도 거절했습니다.")
    joinCaptor(t)
    if (c.owner == player) bump("recruited")
    return Outcome(true, "${o.name}: ${t.name.j("이", "가")} 마음을 돌려 우리 편이 되었습니다.")
}

fun ransomPrice(o: Officer): Int = 100 + o.total

/** 포로의 원래 세력에 몸값을 받고 돌려보낸다. 장수의 행동을 쓰지 않는다. */
fun Game.demandRansom(captiveId: Int): Outcome {
    val t = officers[captiveId]
    if (t.status != Status.CAPTIVE || t.captor != player) return Outcome(false, "포로가 아닙니다.")
    val f = t.faction
    if (f < 0 || !fac(f).alive) return Outcome(false, "돌려보낼 세력이 남아 있지 않습니다.")
    if (t.askedTurn == turn) return Outcome(false, "이번 달에는 이미 이 포로를 두고 말이 오갔습니다.")
    t.askedTurn = turn
    val price = ransomPrice(t)
    val payer = citiesOf(f).maxByOrNull { it.gold }
    if (payer == null || payer.gold < price) return Outcome(true, "${fac(f).name.j("은", "는")} 몸값을 낼 형편이 못 됩니다. 몸값 %,d".format(price))
    if (!chance(if (t.wasRuler) 95 else 75)) return Outcome(true, "${fac(f).name.j("이", "가")} 몸값을 거절했습니다.")
    payer.gold -= price
    cities[t.city].gold += price
    pendingCaptives.remove(captiveId)
    releaseCaptive(t)
    addFavor(player, f, 5)
    return Outcome(true, "${t.name.j("을", "를")} 돌려보냈습니다. 금 +%,d".format(price))
}

/** 내가 가둔 포로와 그 세력이 가둔 내 장수를 맞바꾼다. */
fun Game.exchangeCaptives(mineId: Int, theirsId: Int): Outcome {
    val held = officers[mineId]      // 내가 가둔 상대 장수
    val wanted = officers[theirsId]  // 상대가 가둔 내 장수
    if (held.status != Status.CAPTIVE || held.captor != player) return Outcome(false, "내가 가둔 포로가 아닙니다.")
    if (wanted.status != Status.CAPTIVE || wanted.faction != player || wanted.captor != held.faction) return Outcome(false, "그 세력이 가둔 내 장수가 아닙니다.")
    if (held.total * 10 < wanted.total * 8 && !held.wasRuler) return Outcome(true, "${fac(held.faction).name.j("이", "가")} 맞바꾸기에 모자란다며 거절했습니다.")
    val f = held.faction
    pendingCaptives.remove(mineId)
    releaseCaptive(held)
    releaseCaptive(wanted)
    addFavor(player, f, 5)
    return Outcome(true, "${held.name.j("을", "를")} 보내고 ${wanted.name.j("을", "를")} 되찾았습니다.")
}

/** 잡혀 간 내 장수를 몸값을 내고 되찾는다. 금은 cityId 도시에서 낸다. */
fun Game.buyBack(cityId: Int, captiveId: Int): Outcome {
    val c = cities[cityId]
    val t = officers[captiveId]
    if (c.owner != player || t.status != Status.CAPTIVE || t.faction != player) return Outcome(false, "되찾을 수 있는 장수가 아닙니다.")
    val price = ransomPrice(t) * 12 / 10
    if (c.gold < price) return Outcome(false, "금이 부족합니다. %,d 필요합니다.".format(price))
    if (t.askedTurn == turn) return Outcome(false, "이번 달에는 이미 거절당했습니다.")
    if (t.captor >= 0 && fac(t.captor).alive && !chance(85)) { t.askedTurn = turn; return Outcome(true, "${fac(t.captor).name.j("이", "가")} 몸값을 거절했습니다.") }
    c.gold -= price
    if (t.captor >= 0 && fac(t.captor).alive) cities[t.city].gold += price
    releaseCaptive(t)
    return Outcome(true, "${t.name.j("을", "를")} 되찾았습니다. 금 -%,d".format(price))
}

/** 도시의 주인이 바뀌면 그곳에 갇힌 포로의 처지도 바뀐다. */
fun Game.captivesOnCapture(city: City) {
    for (o in officers) {
        if (o.status != Status.CAPTIVE || o.city != city.id || o.jailedTurn < 0) continue
        if (city.owner >= 0 && o.faction == city.owner) {
            pendingCaptives.remove(o.id)
            val lord = o.wasRuler
            releaseCaptive(o)
            if (city.owner == player && !lord) log("갇혀 있던 ${o.name.j("을", "를")} 구해 냈습니다.", 1, city.id)
        } else if (city.owner >= 0) {
            pendingCaptives.remove(o.id)
            o.captor = city.owner
        } else {
            pendingCaptives.remove(o.id)
            releaseCaptive(o)
        }
    }
}

/** 매달: 갇힌 사람의 마음이 조금씩 식고, 가끔 달아난다. 컴퓨터는 다시 권하거나 몸값을 주고받는다. */
fun Game.captivesMonth() {
    for (o in officers) {
        if (o.status != Status.CAPTIVE || o.id in pendingCaptives) continue
        val captor = o.captor
        if (captor < 0 || !fac(captor).alive || cities[o.city].owner != captor) { releaseCaptive(o); continue }
        val homeAlive = o.faction >= 0 && fac(o.faction).alive
        if (!(homeAlive && devoted(o))) o.loyalty = (o.loyalty - 2).clamp(0, 100)
        if (chance(3)) {
            val name = o.name
            val where = cities[o.city]
            val wasMine = o.faction == player
            releaseCaptive(o)
            if (captor == player) log("${where.name}에 가둬 둔 ${name.j("이", "가")} 달아났습니다.", 1, where.id)
            if (wasMine) log("사로잡혔던 ${name.j("이", "가")} 탈출해 돌아왔습니다.", 1)
            continue
        }
        if (captor == player) continue
        // 컴퓨터가 가둔 포로
        if (chance(15) && chance(captiveChance(o, captor))) {
            val wasMine = o.faction == player
            val captorName = fac(captor).name
            joinCaptor(o)
            if (wasMine) log("갇혀 있던 ${o.name.j("이", "가")} ${captorName}에게 넘어갔습니다.", 2)
            continue
        }
        // 컴퓨터끼리는 몸값을 주고받아 포로가 쌓이지 않게 한다.
        if (o.faction != player && homeAlive && chance(20)) {
            val payer = citiesOf(o.faction).maxByOrNull { it.gold }
            if (payer != null && payer.gold >= 300) { payer.gold -= 200; cities[o.city].gold += 200 }
            releaseCaptive(o)
        } else if (!homeAlive && chance(20)) releaseCaptive(o)
    }
}
