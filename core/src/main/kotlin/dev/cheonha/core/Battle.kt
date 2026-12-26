package dev.cheonha.core

import kotlinx.serialization.Serializable
import kotlin.math.exp

enum class BCmd(val label: String, val hint: String) {
    CHARGE("돌격", "사격에 강함 · 수비에 약함"),
    SHOOT("사격", "수비에 강함 · 돌격에 약함"),
    GUARD("수비", "돌격에 강함 · 사기 회복"),
    PLOY("계략", "지력으로 겨루는 한 수"),
    DUEL("일기토", "장수 대결 · 전투당 한 번"),
    SIEGE("공성", "성벽을 깎음"),
    RETREAT("퇴각", "남은 병력으로 물러남"),
    NONE("혼란", ""),
}

/** result: 0 진행 중, 1 공격 측 승리, 2 수비 성공, 3 공격 측 퇴각 */
@Serializable
class Battle(
    val atkFaction: Int,
    val defFaction: Int,
    val from: Int,
    val target: Int,
    val atkOfficers: MutableList<Int>,
    val defOfficers: MutableList<Int>,
    var atkTroops: Int,
    var defTroops: Int,
    var atkMorale: Int,
    var defMorale: Int,
    val atkTraining: Int,
    val defTraining: Int,
    var wall: Int,
    val water: Boolean,
    val startAtk: Int,
    val startDef: Int,
    var round: Int = 1,
    var atkStun: Boolean = false,
    var defStun: Boolean = false,
    var result: Int = 0,
    var defFled: Boolean = false,
    /** 일기토는 한 전투에서 양쪽이 한 번씩만 청할 수 있다. */
    var atkDueled: Boolean = false,
    var defDueled: Boolean = false,
    val lines: MutableList<String> = mutableListOf(),
    val captured: MutableList<Int> = mutableListOf(),
    var lastAtk: BCmd = BCmd.NONE,
    var lastDef: BCmd = BCmd.NONE,
) {
    companion object { const val MAX_ROUNDS = 12 }
}

private class Side(val g: Game, val b: Battle, val atk: Boolean) {
    val ids: MutableList<Int> get() = if (atk) b.atkOfficers else b.defOfficers
    val officers: List<Officer> get() = ids.map { g.off(it) }
    var troops: Int
        get() = if (atk) b.atkTroops else b.defTroops
        set(v) { if (atk) b.atkTroops = maxOf(0, v) else b.defTroops = maxOf(0, v) }
    var morale: Int
        get() = if (atk) b.atkMorale else b.defMorale
        set(v) { if (atk) b.atkMorale = v.clamp(0, 100) else b.defMorale = v.clamp(0, 100) }
    val training: Int get() = if (atk) b.atkTraining else b.defTraining
    val ldr: Int get() = officers.maxOfOrNull { it.ldr } ?: 30
    val war: Int get() = officers.maxOfOrNull { it.war } ?: 30
    val int: Int get() = officers.maxOfOrNull { it.int } ?: 30
    fun has(s: Skill): Boolean = officers.any { it.skill == s }
    val champion: Officer? get() = officers.maxByOrNull { it.war + if (it.skill == Skill.DUELIST) 5 else 0 }
    val name: String get() = if (atk) "공격군" else "수비군"
}

/** 일기토에 나설 만한, 그쪽에서 무력이 가장 높은 장수 */
fun Game.battleChampion(b: Battle, atk: Boolean): Officer? = Side(this, b, atk).champion

fun Game.battleCommander(b: Battle, atk: Boolean): Officer? =
    (if (atk) b.atkOfficers else b.defOfficers).map { off(it) }.maxByOrNull { it.ldr }

/** 상대 총대장이 어떤 명령을 즐겨 쓰는지 알려 주는 한마디 */
fun Game.commanderStyle(b: Battle, atk: Boolean): String {
    val o = battleCommander(b, atk) ?: return "지휘관 없음"
    return when {
        o.int >= 85 && o.int >= o.war -> "지략가 · 계략을 자주 씁니다"
        o.war >= 85 -> "용장 · 돌격을 즐깁니다"
        o.ldr >= 85 -> "명장 · 상황에 맞춰 움직입니다"
        else -> "평범한 지휘관"
    }
}

/** 수비 측이 물러날 수 있는 이웃 아군 도시. 없으면 -1 */
fun Game.retreatCity(b: Battle): Int =
    World.adj[b.target].firstOrNull { it != b.from && cities[it].owner == b.defFaction } ?: -1

fun Game.availableCmds(b: Battle, atk: Boolean): List<BCmd> {
    val list = mutableListOf(BCmd.CHARGE, BCmd.SHOOT, BCmd.GUARD, BCmd.PLOY)
    val mine = if (atk) b.atkOfficers else b.defOfficers
    val theirs = if (atk) b.defOfficers else b.atkOfficers
    val dueled = if (atk) b.atkDueled else b.defDueled
    if (!dueled && mine.isNotEmpty() && theirs.isNotEmpty()) list.add(BCmd.DUEL)
    if (atk && b.wall > 0) list.add(BCmd.SIEGE)
    if (atk || retreatCity(b) >= 0) list.add(BCmd.RETREAT)
    return list
}

private fun Game.aiPick(b: Battle, atk: Boolean): BCmd {
    val me = Side(this, b, atk)
    val foe = Side(this, b, !atk)
    val cmdr = battleCommander(b, atk)
    val w = mutableMapOf(BCmd.CHARGE to 30, BCmd.SHOOT to 30, BCmd.GUARD to 20, BCmd.PLOY to 15)
    if (cmdr != null) {
        if (cmdr.war >= 85) w[BCmd.CHARGE] = w[BCmd.CHARGE]!! + 25
        if (cmdr.int >= 85) w[BCmd.PLOY] = w[BCmd.PLOY]!! + 30
        if (cmdr.ldr >= 85) w[BCmd.SHOOT] = w[BCmd.SHOOT]!! + 10
    }
    if (me.int < foe.int - 15) w[BCmd.PLOY] = 3
    if (me.morale < 35) w[BCmd.GUARD] = w[BCmd.GUARD]!! + 30
    if (!atk && b.wall > 40) w[BCmd.SHOOT] = w[BCmd.SHOOT]!! + 15
    if (atk && b.wall > 45 && b.round <= 6) w[BCmd.SIEGE] = 22
    val mine = me.champion
    val theirs = foe.champion
    val dueled = if (atk) b.atkDueled else b.defDueled
    if (!dueled && mine != null && theirs != null && mine.war >= 80 && mine.war >= theirs.war - 3) w[BCmd.DUEL] = 14
    // 가망이 없으면 물러난다.
    if (atk && b.round >= 3 && (me.troops < foe.troops / 2 || me.morale < 15)) w[BCmd.RETREAT] = 120
    if (!atk && retreatCity(b) >= 0 && me.troops < foe.troops / 4 && me.morale < 30) w[BCmd.RETREAT] = 80
    var roll = rnd(w.values.sum())
    for ((cmd, weight) in w) {
        if (roll < weight) return cmd
        roll -= weight
    }
    return BCmd.SHOOT
}

/** 공격 준비가 맞는지 확인하고 전투를 만든다. 빈 도시면 바로 차지한다. */
fun Game.launchAttack(fromId: Int, targetId: Int, offIds: List<Int>, troops: Int): Outcome {
    val from = cities[fromId]
    val to = cities[targetId]
    if (!World.adjacent(fromId, targetId) || to.owner == from.owner) return Outcome(false, "이웃한 다른 세력의 도시만 공격할 수 있습니다.")
    if (!canAttack(from.owner, to.owner)) return Outcome(false, "동맹이나 정전 중인 세력은 공격할 수 없습니다.")
    if (offIds.isEmpty() || offIds.size > 5) return Outcome(false, "장수를 한 명에서 다섯 명까지 고르십시오.")
    val team = offIds.map { id ->
        val o = officers.getOrNull(id)
        if (o == null || o.status != Status.ACTIVE || o.city != fromId || o.acted) return Outcome(false, "움직일 수 없는 장수가 있습니다.")
        o
    }
    val t = troops.clamp(0, from.troops)
    if (t < 1000) return Outcome(false, "병력이 1,000명은 있어야 출진할 수 있습니다.")
    val foodCost = t / 20
    if (from.food < foodCost) return Outcome(false, "군량이 부족합니다. %,d 필요합니다.".format(foodCost))
    from.food -= foodCost
    from.troops -= t
    team.forEach { it.acted = true }
    val defenders = inCity(targetId)
    val aura = if (team.any { it.skill == Skill.AURA }) 10 else 0
    val defAura = if (defenders.any { it.skill == Skill.AURA }) 10 else 0
    val b = Battle(
        from.owner, to.owner, fromId, targetId,
        team.map { it.id }.toMutableList(), defenders.map { it.id }.toMutableList(),
        t, to.troops, (from.spirit + aura).clamp(20, 100), (to.spirit + defAura).clamp(20, 100),
        from.training, to.training, to.wall, World.isWater(fromId, targetId), t, to.troops,
    )
    if (to.owner >= 0) addFavor(from.owner, to.owner, -30)
    if (to.owner < 0 || (to.troops <= 0)) {
        b.result = 1
        b.lines.add("${to.name}에는 맞설 병력이 없었습니다.")
        finishBattle(b)
        return Outcome(true, "${to.name.j("을", "를")} 차지했습니다.")
    }
    val playerIn = b.atkFaction == player || b.defFaction == player
    if (playerIn && !skipBattles) {
        battle = b
        return Outcome(true, "${to.name} 전투가 시작됩니다.")
    }
    while (b.result == 0) battleRound(b, BCmd.NONE)
    finishBattle(b)
    return Outcome(true, b.lines.lastOrNull() ?: "")
}

private fun mult(mine: BCmd, theirs: BCmd): Double = when (mine) {
    BCmd.CHARGE -> when (theirs) { BCmd.SHOOT -> 1.9; BCmd.GUARD -> 0.4; else -> 1.25 }
    BCmd.SHOOT -> when (theirs) { BCmd.CHARGE -> 0.65; BCmd.GUARD -> 0.9; else -> 0.9 }
    BCmd.GUARD -> when (theirs) { BCmd.CHARGE -> 0.9; else -> 0.2 }
    else -> 0.0
}

/** 받는 피해 배율 */
private fun taken(mine: BCmd, theirs: BCmd, ironwall: Boolean): Double = when (mine) {
    BCmd.CHARGE -> 1.15
    BCmd.GUARD -> (if (theirs == BCmd.SHOOT) 0.85 else 0.45) * (if (ironwall) 0.8 else 1.0)
    else -> 1.0
}

private fun Game.damage(me: Side, foe: Side, mine: BCmd, theirs: BCmd, wall: Int): Int {
    val m = mult(mine, theirs)
    if (m == 0.0 || me.troops <= 0) return 0
    val stat = if (mine == BCmd.SHOOT) me.ldr.toDouble() else (me.war + me.ldr) / 2.0
    var d = me.troops * 0.075 * (0.55 + stat / 110.0) * (0.7 + me.training / 250.0) * (0.6 + me.morale / 250.0) * m
    if (mine == BCmd.CHARGE && me.has(Skill.CAVALRY)) d *= 1.12
    if (mine == BCmd.SHOOT && me.has(Skill.ARCHER)) d *= 1.12
    if (me.b.water && me.has(Skill.NAVAL)) d *= 1.12
    d *= taken(theirs, mine, foe.has(Skill.IRONWALL))
    // 성벽은 수비 측만 지켜 준다.
    if (!foe.atk && wall > 0) d *= (1.0 - wall / 220.0) * (if (mine == BCmd.CHARGE) 0.85 else 1.0)
    d *= rndf(0.85, 1.15)
    return maxOf(30, d.toInt())
}

private fun Game.runPloy(b: Battle, me: Side, foe: Side) {
    var ch = 50 + (me.int - foe.int) * 12 / 10
    if (me.has(Skill.FIRE) || me.has(Skill.SAGE)) ch += 12
    if (foe.has(Skill.SAGE)) ch -= 12
    if (!chance(ch.clamp(10, 90))) {
        me.morale -= 3
        b.lines.add("${me.name}의 계략이 간파당했습니다.")
        return
    }
    when (rnd(3)) {
        0 -> {
            val d = foe.troops * 12 / 100
            foe.troops -= d; foe.morale -= 8
            b.lines.add("${me.name}의 화공. ${foe.name}이 ${troopText(d)}명을 잃었습니다.")
        }
        1 -> {
            if (foe.atk) b.atkStun = true else b.defStun = true
            foe.morale -= 4
            b.lines.add("${me.name}의 계략으로 ${foe.name}이 혼란에 빠졌습니다. 다음 라운드에 움직이지 못합니다.")
        }
        else -> {
            val d = foe.troops * 8 / 100
            foe.troops -= d; foe.morale -= 12
            b.lines.add("${me.name}의 매복. ${foe.name}이 ${troopText(d)}명을 잃고 사기가 꺾였습니다.")
        }
    }
}

/** 일기토가 실제로 벌어졌으면 true. 상대가 응하지 않으면 false 이고 그 라운드의 싸움은 그대로 이어진다. */
private fun Game.runDuel(b: Battle, challenger: Side, other: Side, pick: Int, answerPick: Int): Boolean {
    val a = challenger.officers.firstOrNull { it.id == pick } ?: challenger.champion ?: return false
    val d = other.officers.firstOrNull { it.id == answerPick } ?: other.champion ?: return false
    if (d.war < a.war - 8) {
        other.morale -= 4
        b.lines.add("${a.name.j("이", "가")} 일기토를 청했으나 ${other.name}이 응하지 않았습니다.")
        return false
    }
    val bonus = (if (a.skill == Skill.DUELIST) 4 else 0) - (if (d.skill == Skill.DUELIST) 4 else 0)
    val p = 1.0 / (1.0 + exp(-(a.war - d.war + bonus) / 8.0))
    val aWins = rnd(1000) < (p * 1000).toInt()
    val winner = if (aWins) a else d
    val loser = if (aWins) d else a
    val winSide = if (aWins) challenger else other
    val loseSide = if (aWins) other else challenger
    winSide.morale += 8
    loseSide.morale -= 15
    loseSide.ids.remove(loser.id)
    if (chance(50)) {
        b.captured.add(loser.id)
        b.lines.add("일기토: ${winner.name.j("이", "가")} ${loser.name.j("을", "를")} 사로잡았습니다.")
    } else {
        b.lines.add("일기토: ${winner.name.j("이", "가")} ${loser.name.j("을", "를")} 물리쳤습니다. ${loser.name.j("은", "는")} 다쳐서 물러났습니다.")
    }
    return true
}

/**
 * 한 라운드를 진행한다. playerCmd 는 플레이어 쪽 명령이고, 플레이어가 없는 전투에서는 무시된다.
 * duelPick 은 일기토에 내보낼 장수 번호(-1 이면 가장 강한 장수).
 */
fun Game.battleRound(b: Battle, playerCmd: BCmd, duelPick: Int = -1) {
    if (b.result != 0) return
    val atk = Side(this, b, true)
    val def = Side(this, b, false)
    val interactive = !skipBattles && battle === b
    val aCmd = when {
        b.atkStun -> BCmd.NONE
        interactive && b.atkFaction == player -> playerCmd
        else -> aiPick(b, true)
    }
    val dCmd = when {
        b.defStun -> BCmd.NONE
        interactive && b.defFaction == player -> playerCmd
        else -> aiPick(b, false)
    }
    b.atkStun = false
    b.defStun = false
    b.lastAtk = aCmd
    b.lastDef = dCmd
    val startLines = b.lines.size

    if (aCmd == BCmd.RETREAT) {
        b.atkTroops = b.atkTroops * 95 / 100
        b.result = 3
        b.lines.add("공격군이 물러났습니다.")
        return
    }
    if (dCmd == BCmd.RETREAT && retreatCity(b) >= 0) {
        b.defFled = true
        b.result = 1
        b.lines.add("수비군이 성을 버리고 물러났습니다.")
        return
    }
    // 일기토를 청한 쪽은 그 라운드에 다른 명령을 쓰지 못한다. 상대가 응하면 그 라운드는 일기토로 끝난다.
    val atkPick = if (interactive && b.atkFaction == player) duelPick else -1
    val defPick = if (interactive && b.defFaction == player) duelPick else -1
    var fought = false
    var aAct = aCmd
    var dAct = dCmd
    if (aCmd == BCmd.DUEL) {
        b.atkDueled = true
        aAct = BCmd.NONE
        fought = runDuel(b, atk, def, atkPick, if (dCmd == BCmd.DUEL) defPick else -1)
    }
    if (dCmd == BCmd.DUEL) {
        b.defDueled = true
        dAct = BCmd.NONE
        if (!fought) fought = runDuel(b, def, atk, defPick, -1)
    }
    if (!fought) {
        if (aAct == BCmd.PLOY) runPloy(b, atk, def)
        if (dAct == BCmd.PLOY) runPloy(b, def, atk)
        if (aAct == BCmd.SIEGE) {
            val cut = 14 + atk.ldr / 8 + atk.troops / 4000 + if (atk.has(Skill.SIEGE)) 10 else 0
            b.wall = (b.wall - cut).clamp(0, 100)
            b.lines.add("공격군이 성벽을 깎았습니다. 성벽 ${b.wall}")
        }
        val aBefore = atk.troops
        val dBefore = def.troops
        val toDef = damage(atk, def, aAct, dAct, b.wall)
        val toAtk = damage(def, atk, dAct, aAct, 0)
        def.troops -= toDef
        atk.troops -= toAtk
        if (aAct == BCmd.GUARD) atk.morale += 4
        if (dAct == BCmd.GUARD) def.morale += 4
        val aLoss = if (aBefore > 0) toAtk * 1000 / aBefore else 0
        val dLoss = if (dBefore > 0) toDef * 1000 / dBefore else 0
        if (aLoss > dLoss) { atk.morale -= 5; def.morale += 2 } else if (dLoss > aLoss) { def.morale -= 5; atk.morale += 2 }
        if (aLoss > 150) atk.morale -= 4
        if (dLoss > 150) def.morale -= 4
        if (toDef > 0 || toAtk > 0) {
            b.lines.add("${aCmd.label} 대 ${dCmd.label}. 공격군 -${troopText(toAtk)}, 수비군 -${troopText(toDef)}")
        }
    }
    if (b.lines.size == startLines) b.lines.add("${aCmd.label} 대 ${dCmd.label}. 서로 빈틈을 찾지 못했습니다.")

    when {
        b.defTroops <= 0 || b.defMorale <= 0 -> { b.result = 1; b.lines.add(if (b.defTroops <= 0) "수비군이 무너졌습니다." else "수비군의 사기가 바닥나 흩어졌습니다.") }
        b.atkTroops <= 0 || b.atkMorale <= 0 -> { b.result = 2; b.lines.add(if (b.atkTroops <= 0) "공격군이 무너졌습니다." else "공격군의 사기가 바닥나 흩어졌습니다.") }
        b.round >= Battle.MAX_ROUNDS -> { b.result = 2; b.lines.add("공격군이 성을 넘지 못하고 돌아갔습니다.") }
        else -> b.round++
    }
}

private fun Game.medic(ids: List<Int>, lost: Int): Int =
    if (ids.any { off(it).skill == Skill.MEDIC }) lost * 15 / 100 else 0

/** 세력에 남은 도시가 없으면 멸망 처리한다. */
fun Game.checkFaction(f: Int) {
    if (f < 0 || !fac(f).alive || citiesOf(f).isNotEmpty()) return
    fac(f).alive = false
    for (o in officers) {
        if (o.faction == f && (o.status == Status.ACTIVE || o.status == Status.CAPTIVE)) {
            if (o.status == Status.ACTIVE) { o.status = Status.FREE; o.found = true }
            o.faction = -1
            o.acted = false
        }
    }
    log("${fac(f).name} 세력이 멸망했습니다.", 2)
    if (f == player) over = 2
    checkVictory()
}

fun Game.checkVictory() {
    if (over == 0 && cities.all { it.owner == player }) over = 1
}

/** 군주가 사라졌을 때 뒤를 이을 사람을 세운다. 없으면 세력이 흩어진다. */
fun Game.succeed(f: Int) {
    val fa = fac(f)
    if (!fa.alive) return
    val old = off(fa.ruler)
    val heir = officersOf(f).filter { it.id != old.id }.maxByOrNull {
        (if (it.name[0] == old.name[0]) 60 else 0) + it.cha + it.pol / 2 + it.ldr / 2 + it.loyalty / 2
    }
    if (heir == null) {
        for (c in citiesOf(f)) { c.owner = -1; c.governor = -1; c.troops = c.troops / 2 }
        log("${fa.name} 세력은 뒤를 이을 사람이 없어 흩어졌습니다.", 2)
        checkFaction(f)
        return
    }
    fa.ruler = heir.id
    fa.name = heir.name
    heir.loyalty = 100
    for (c in citiesOf(f)) pickGovernor(c)
    log("${old.name}의 뒤를 ${heir.name.j("이", "가")} 이었습니다.", 2)
}

private fun Game.fleeOrCapture(o: Officer, lost: City, winner: Int) {
    val own = fac(o.faction)
    val isRuler = own.ruler == o.id
    val refuge = World.adj[lost.id].firstOrNull { cities[it].owner == o.faction }
        ?: citiesOf(o.faction).firstOrNull { it.id != lost.id }?.id
    if (refuge != null && !chance(if (isRuler) 15 else 30)) {
        o.city = refuge
        return
    }
    o.status = Status.CAPTIVE
    o.captor = winner
    o.city = lost.id
    o.wasRuler = isRuler
}

/** 전투 결과를 도시와 장수에 반영한다. */
fun Game.finishBattle(b: Battle) {
    val from = cities[b.from]
    val to = cities[b.target]
    val atkLost = b.startAtk - b.atkTroops
    val defLost = b.startDef - b.defTroops
    val atkBack = b.atkTroops + medic(b.atkOfficers, atkLost)
    val defBack = b.defTroops + medic(b.defOfficers, defLost)
    val oldOwner = to.owner
    val involvesPlayer = b.atkFaction == player || b.defFaction == player
    val atkName = fac(b.atkFaction).name
    val defName = if (oldOwner >= 0) fac(oldOwner).name else "주인 없는 땅"

    if (b.result == 1) {
        if (oldOwner >= 0) {
            val refuge = retreatCity(b)
            if (b.defFled && refuge >= 0) {
                val r = cities[refuge]
                r.troops += defBack
                for (id in b.defOfficers) off(id).city = refuge
                pickGovernor(r)
            } else {
                for (id in b.defOfficers.toList()) fleeOrCapture(off(id), to, b.atkFaction)
            }
            // 일기토에서 물러난 수비 장수도 성이 넘어가면 달아나거나 잡힌다.
            for (o in inCity(to.id).filter { it.faction == oldOwner }) fleeOrCapture(o, to, b.atkFaction)
        }
        to.owner = b.atkFaction
        to.troops = atkBack
        to.training = b.atkTraining
        to.spirit = b.atkMorale.clamp(40, 100)
        to.wall = b.wall
        to.morale = (to.morale - 10).clamp(0, 100)
        to.order = (to.order - 15).clamp(0, 100)
        to.gold /= 2
        to.food /= 2
        to.delegate = false
        to.scoutedUntil = 0
        for (id in b.atkOfficers) off(id).city = to.id
        pickGovernor(from)
        pickGovernor(to)
        if (oldOwner >= 0) log("${atkName.j("이", "가")} ${defName}의 ${to.name.j("을", "를")} 빼앗았습니다.", if (involvesPlayer) 2 else 0, to.id)
        else log("${atkName.j("이", "가")} 빈 땅 ${to.name.j("을", "를")} 차지했습니다.", 0, to.id)
        if (oldOwner >= 0) {
            for (c in citiesOf(oldOwner)) pickGovernor(c)
            // 군주가 잡혔으면 뒤를 잇는다.
            val ruler = off(fac(oldOwner).ruler)
            if (ruler.status == Status.CAPTIVE && citiesOf(oldOwner).isNotEmpty()) succeed(oldOwner)
            checkFaction(oldOwner)
        }
    } else {
        from.troops += atkBack
        to.troops = defBack
        to.spirit = b.defMorale.clamp(30, 100)
        to.wall = b.wall
        from.spirit = (from.spirit - 5).clamp(20, 100)
        if (involvesPlayer) log("${atkName}의 ${to.name} 공격을 ${defName.j("이", "가")} 막아냈습니다.", 2, to.id)
    }

    // 일기토 포로
    for (id in b.captured) {
        val o = off(id)
        if (o.status != Status.ACTIVE) continue
        val captorIsAtk = o.faction != b.atkFaction
        val captor = if (captorIsAtk) b.atkFaction else (if (oldOwner >= 0) oldOwner else b.atkFaction)
        val holder = if (captorIsAtk) (if (b.result == 1) to else from) else to
        if (cities[holder.id].owner != captor) continue
        val wasRuler = fac(o.faction).ruler == o.id
        val oldCity = o.city
        o.status = Status.CAPTIVE
        o.captor = captor
        o.city = holder.id
        o.wasRuler = wasRuler
        pickGovernor(cities[oldCity])
        if (wasRuler && fac(o.faction).alive) succeed(o.faction)
    }
    settleCaptives()
    if (battle === b) battle = null
    checkVictory()
}

/** 컴퓨터가 잡은 포로는 바로 처리하고, 플레이어가 잡은 포로는 고를 수 있게 모아 둔다. */
fun Game.settleCaptives() {
    for (o in officers) {
        if (o.status != Status.CAPTIVE || o.id in pendingCaptives) continue
        if (o.captor == player) { pendingCaptives.add(o.id); continue }
        val captorRuler = off(fac(o.captor).ruler)
        val wasPlayers = o.faction == player
        val captorName = fac(o.captor).name
        val rulerPride = if (o.wasRuler) 30 else 0
        if (fac(o.captor).alive && chance((35 + (captorRuler.cha - 60) / 2 + (70 - o.loyalty) / 2 - rulerPride).clamp(3, 85))) {
            joinCaptor(o)
            if (wasPlayers) log("${o.name.j("이", "가")} 사로잡힌 뒤 ${captorName}에게 넘어갔습니다.", 2)
        } else {
            releaseCaptive(o)
            if (wasPlayers) log("사로잡혔던 ${o.name.j("이", "가")} 풀려나 돌아왔습니다.", 1)
        }
    }
}

private fun Game.joinCaptor(o: Officer) {
    o.status = Status.ACTIVE
    o.faction = o.captor
    o.loyalty = 55 + rnd(15)
    o.acted = true
    if (cities[o.city].owner != o.faction) o.city = citiesOf(o.faction).firstOrNull()?.id ?: o.city
    o.captor = -1
    o.wasRuler = false
    pickGovernor(cities[o.city])
}

private fun Game.releaseCaptive(o: Officer) {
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
    }
    o.captor = -1
    o.wasRuler = false
    if (o.status == Status.ACTIVE) pickGovernor(cities[o.city])
}

/** 플레이어의 포로 처리. action: 0 등용, 1 석방, 2 처단 */
fun Game.handleCaptive(id: Int, action: Int): Outcome {
    val o = officers[id]
    if (o.status != Status.CAPTIVE || o.captor != player) { pendingCaptives.remove(id); return Outcome(false, "포로가 아닙니다.") }
    pendingCaptives.remove(id)
    when (action) {
        0 -> {
            val rulerCha = off(fac(player).ruler).cha
            val ch = (40 + (rulerCha - 60) / 2 + (75 - o.loyalty) / 2 - if (o.wasRuler) 40 else 0).clamp(3, 90)
            return if (chance(ch)) { joinCaptor(o); Outcome(true, "${o.name.j("이", "가")} 우리 편이 되었습니다.") }
            else { releaseCaptive(o); Outcome(true, "${o.name.j("이", "가")} 거절해 풀어 주었습니다.") }
        }
        1 -> {
            val f = o.faction
            releaseCaptive(o)
            if (f >= 0 && f != player) addFavor(player, f, 8)
            return Outcome(true, "${o.name.j("을", "를")} 풀어 주었습니다.")
        }
        else -> {
            val f = o.faction
            o.status = Status.DEAD
            o.captor = -1
            for (x in officersOf(player)) if (x.id != fac(player).ruler) x.loyalty = (x.loyalty - 2).clamp(0, 100)
            if (f >= 0 && f != player && fac(f).alive) addFavor(player, f, -20)
            return Outcome(true, "${o.name.j("을", "를")} 처단했습니다. 장수들이 술렁입니다.")
        }
    }
}
