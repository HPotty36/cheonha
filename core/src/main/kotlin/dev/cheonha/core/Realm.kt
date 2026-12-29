package dev.cheonha.core

import kotlinx.serialization.Serializable

/** 인물 관계, 기질, 지형, 작위와 관직, 성장, 연표. */

// 한 줄이 한 무리다. 같은 줄에 있는 사람끼리는 의형제이거나 한집안이다.
internal const val BOND_DATA = """
유비 관우 장비
관우 관평 관흥
장비 장포
조조 하후돈 하후연 조인 조홍 조비 조창 조진 조휴 하후상 하후패 조예
손견 손책 손권
원소 원담 원상 고간
마등 마초 마대
유표 유기
유언 유장
공손도 공손강 공손연
유비 유선 유봉
장로 장위
사마의 사마사 사마소
제갈량 제갈첨
육손 육항
능조 능통
동탁 이유
진군 진태
종요 종회
제갈근 제갈각
"""

/** 자식:아버지. 양자도 넣는다. 자식은 열여섯이 되면 아버지가 있는 세력에서 나온다. */
internal const val PARENT_DATA = "조비:조조 조창:조조 조예:조비 하후패:하후연 사마사:사마의 사마소:사마의 관평:관우 관흥:관우 장포:장비 " +
    "유선:유비 유봉:유비 유기:유표 유장:유언 손책:손견 손권:손견 원담:원소 원상:원소 공손강:공손도 공손연:공손강 " +
    "마초:마등 능통:능조 제갈첨:제갈량 제갈각:제갈근 육항:육손 진태:진군 종회:종요"

// 의리가 굳어 쉽게 돌아서지 않는 사람
internal const val STEADFAST = "관우 장비 조운 제갈량 장료 고순 진궁 전풍 저수 심배 방덕 황충 엄안 장임 주유 노숙 태사자 하후돈 순욱 전위 허저 황개 정보 주태 강유 학소 왕평 나헌 육손 서황 조인"

// 야심이 커서 쉽게 흔들리는 사람
internal const val FICKLE = "여포 맹달 미방 허유 위연 장송 곽도 봉기 이각 곽사 채모 종회 원술 장수 법정"

enum class Terrain(val label: String, val desc: String) {
    PLAIN("평지", ""),
    MOUNTAIN("산지", "지키는 쪽이 피해를 덜 받고, 돌격이 잘 통하지 않습니다"),
    RIVER("강변", "수전 특기가 없는 공격군은 힘을 다 쓰지 못합니다"),
    PASS("관문", "지키는 쪽이 피해를 크게 덜 받습니다"),
}

private val PASSES = "자동 영안 한중 상용 낙양".split(" ")
private val MOUNTAINS = "천수 무위 안정 진양 성도 강주 건녕 계양 영릉 무릉".split(" ")
private val RIVERS = "건업 오 회계 시상 여강 강하 강릉 양양 광릉 장사".split(" ")

object Lore {
    private val bondGroups: List<Set<String>> = BOND_DATA.trim().lines().map { it.trim().split(" ").toSet() }
    private val steadfast = STEADFAST.split(" ").toSet()
    private val fickle = FICKLE.split(" ").toSet()
    private val parents: Map<String, String> = PARENT_DATA.split(" ").associate { it.substringBefore(":") to it.substringAfter(":") }

    fun bonded(a: String, b: String): Boolean = a != b && bondGroups.any { a in it && b in it }
    fun bondsOf(name: String): List<String> = bondGroups.filter { name in it }.flatten().filter { it != name }.distinct()
    fun isSteadfast(name: String): Boolean = name in steadfast
    fun isFickle(name: String): Boolean = name in fickle
    fun parentOf(name: String): String? = parents[name]
    val children: Set<String> get() = parents.keys

    val terrain: List<Terrain> = World.cityDefs.map {
        when (it.name) {
            in PASSES -> Terrain.PASS
            in MOUNTAINS -> Terrain.MOUNTAIN
            in RIVERS -> Terrain.RIVER
            else -> Terrain.PLAIN
        }
    }
}

fun temperText(o: Officer): String = when {
    Lore.isSteadfast(o.name) -> "의리가 굳음"
    Lore.isFickle(o.name) -> "야심이 큼"
    else -> ""
}

/** 지금 섬기는 군주와 의형제이거나 한집안인가. 등용과 이간이 거의 통하지 않는다. */
fun Game.devoted(o: Officer): Boolean {
    if (o.faction < 0 || !fac(o.faction).alive) return false
    val ruler = off(fac(o.faction).ruler)
    return ruler.id != o.id && ruler.status != Status.DEAD && Lore.bonded(o.name, ruler.name)
}

// ---- 작위와 관직

val TITLES = listOf("태수", "자사", "주목", "공", "왕", "황제")
val RANKS = listOf("없음", "교위", "중랑장", "장군", "대장군")

/** 도시 수로 정해지는 군주의 작위 */
fun Game.titleOf(f: Int): Int {
    val n = citiesOf(f).size
    return when {
        n >= 28 -> 5
        n >= 18 -> 4
        n >= 11 -> 3
        n >= 6 -> 2
        n >= 3 -> 1
        else -> 0
    }
}

fun Game.holdsEmperor(f: Int): Boolean = emperorCity >= 0 && f >= 0 && cities[emperorCity].owner == f

/** 관직을 줄 수 있는 자리 수. 작위가 높을수록, 황제를 모시면 더 많다. */
fun Game.rankSlots(f: Int): Int = 2 + titleOf(f) * 2 + if (holdsEmperor(f)) 2 else 0
fun Game.rankedCount(f: Int): Int = officersOf(f).count { it.rank > 0 }

val RANK_MERIT = listOf(0, 20, 60, 120, 200)
fun rankCost(newRank: Int): Int = 150 * newRank

/** 장수 한 명이 전투에 데려갈 수 있는 병력 */
fun leadCap(o: Officer): Int = 4000 + o.ldr * 80 + o.rank * 4000

fun Game.promote(cityId: Int, targetId: Int): Outcome {
    val c = cities[cityId]
    val t = officers[targetId]
    if (t.status != Status.ACTIVE || t.city != cityId || t.faction != c.owner) return Outcome(false, "이 도시에 없는 장수입니다.")
    if (fac(c.owner).ruler == t.id) return Outcome(false, "군주에게는 관직을 줄 수 없습니다.")
    val next = t.rank + 1
    if (next >= RANKS.size) return Outcome(false, "더 높은 관직이 없습니다.")
    if (t.merit < RANK_MERIT[next]) return Outcome(false, "${RANKS[next]}에 오르려면 공적 ${RANK_MERIT[next]} 이상이어야 합니다. 지금 ${t.merit}")
    if (t.rank == 0 && rankedCount(c.owner) >= rankSlots(c.owner)) return Outcome(false, "관직 자리가 부족합니다. 도시를 늘려 작위가 오르면 자리도 늘어납니다.")
    if (next == 4 && officersOf(c.owner).any { it.rank == 4 }) return Outcome(false, "대장군은 한 명만 둘 수 있습니다.")
    if (c.gold < rankCost(next)) return Outcome(false, "금이 부족합니다. ${rankCost(next)} 필요합니다.")
    c.gold -= rankCost(next)
    t.rank = next
    t.loyalty = (t.loyalty + 6).clamp(0, 100)
    return Outcome(true, "${t.name.j("을", "를")} ${RANKS[next]}에 임명했습니다. 충성도 ${t.loyalty}")
}

// ---- 성장

const val STAT_LDR = 0
const val STAT_WAR = 1
const val STAT_INT = 2
const val STAT_POL = 3
const val STAT_CHA = 4
private val STAT_NAMES = listOf("통솔", "무력", "지력", "정치", "매력")
private val LEARNED = listOf(Skill.DRILL, Skill.CAVALRY, Skill.SPY, Skill.FARMER, Skill.RECRUITER)
private const val XP_PER_POINT = 12
const val MAX_GROWTH = 12

/** 일을 하면 그 일에 쓰는 능력이 조금씩 자란다. 한 사람이 평생 [MAX_GROWTH]까지 오른다. */
fun Game.gain(o: Officer, stat: Int, xp: Int, merit: Int = 1) {
    o.merit += merit
    if (o.grown >= MAX_GROWTH) return
    while (o.xp.size < 5) o.xp.add(0)
    o.xp[stat] += xp
    while (o.xp[stat] >= XP_PER_POINT && o.grown < MAX_GROWTH) {
        o.xp[stat] -= XP_PER_POINT
        val now = when (stat) { STAT_LDR -> o.ldr; STAT_WAR -> o.war; STAT_INT -> o.int; STAT_POL -> o.pol; else -> o.cha }
        if (now >= 100) break
        when (stat) { STAT_LDR -> o.ldr++; STAT_WAR -> o.war++; STAT_INT -> o.int++; STAT_POL -> o.pol++; else -> o.cha++ }
        o.grown++
        if (o.faction == player) log("${o.name}의 ${STAT_NAMES[stat].j("이", "가")} 올랐습니다. ${now} → ${now + 1}", 0, o.city)
        if (o.skill == Skill.NONE && o.grown >= 6) {
            o.skill = LEARNED[stat]
            if (o.faction == player) log("${o.name.j("이", "가")} 특기 ${o.skill.label.j("을", "를")} 익혔습니다.", 1, o.city)
        }
    }
}

// ---- 연표

@Serializable
class Chron(val year: Int, val month: Int, val text: String)

fun Game.record(text: String) {
    chronicle.add(Chron(year, month, text))
}

fun Game.bump(key: String, by: Int = 1) {
    stats[key] = (stats[key] ?: 0) + by
}

/** 작위가 오르거나 내리면 알리고 연표에 적는다. 매달 말에 부른다. */
fun Game.updateTitles() {
    for (f in factions) {
        if (!f.alive) continue
        val now = titleOf(f.id)
        if (now > f.title) {
            val name = off(f.ruler).name
            if (f.id == player) {
                log("${name.j("이", "가")} ${TITLES[now]}의 자리에 올랐습니다. 관직 자리가 ${rankSlots(f.id)}개로 늘었습니다.", 2)
                record("${name.j("이", "가")} ${TITLES[now]}에 오르다")
            } else if (now >= 3) {
                log("${name.j("이", "가")} ${TITLES[now].j("을", "를")} 칭했습니다.", 1)
                record("${name.j("이", "가")} ${TITLES[now].j("을", "를")} 칭하다")
            }
        }
        f.title = now
    }
}

// ---- 돌아온 옛 군주

const val SAVE_REV = 2

/** 사로잡혔던 군주가 자기 세력으로 돌아왔다. 내 세력이면 누가 맡을지 묻고, 다른 세력이면 바로 자리를 되찾는다. */
internal fun Game.lordReturns(o: Officer) {
    val f = o.faction
    if (f < 0 || !fac(f).alive || fac(f).ruler == o.id) return
    record("${fac(f).name}의 옛 군주 ${o.name.j("이", "가")} 돌아오다")
    if (f == player) {
        if (o.id !in pendingLords) pendingLords.add(o.id)
        log("옛 군주 ${o.name.j("이", "가")} 돌아왔습니다.", 2, o.city)
    } else {
        settleLord(o.id, restore = true)
    }
}

/**
 * 돌아온 옛 군주와 지금 군주 가운데 누가 세력을 맡을지 정한다.
 * 자리를 내주는 쪽은 대장군(이미 있으면 장군)이 된다. 옛 군주와 가까운 장수들은 복위하면 충성도가 오르고, 밀려나면 조금 떨어진다.
 */
fun Game.settleLord(id: Int, restore: Boolean): Outcome {
    pendingLords.remove(id)
    val o = off(id)
    if (o.status != Status.ACTIVE || o.faction < 0 || !fac(o.faction).alive) return Outcome(false, "지금은 정할 수 없습니다.")
    val fa = fac(o.faction)
    val cur = off(fa.ruler)
    if (cur.id == o.id) return Outcome(false, "이미 군주입니다.")
    // 대장군은 한 명만 둔다. 이미 있으면 물러나는 쪽은 장군이 된다.
    val taken = officersOf(fa.id).any { it.rank == RANKS.size - 1 && it.id != o.id && it.id != cur.id }
    val top = if (taken) RANKS.size - 2 else RANKS.size - 1
    val kin = officersOf(fa.id).filter { it.id != o.id && it.id != cur.id && Lore.bonded(it.name, o.name) }
    o.wasRuler = false
    if (restore) {
        fa.ruler = o.id
        fa.name = o.name
        o.loyalty = 100
        o.rank = 0
        o.formerLord = false
        cur.rank = top
        cur.loyalty = if (Lore.bonded(cur.name, o.name)) 100 else 88
        for (k in kin) k.loyalty = (k.loyalty + 10).clamp(0, 100)
        for (c in citiesOf(fa.id)) pickGovernor(c)
        record("${o.name.j("이", "가")} 다시 군주가 되다")
        val msg = "${o.name.j("이", "가")} 다시 군주가 되었습니다. ${cur.name.j("은", "는")} ${RANKS[top]}으로 물러났습니다."
        if (fa.id == player) log(msg, 2, o.city) else log("${cur.name}의 세력에 옛 군주 ${o.name.j("이", "가")} 돌아와 자리를 되찾았습니다.", 1, o.city)
        return Outcome(true, msg)
    }
    o.formerLord = true
    o.rank = top
    o.loyalty = 90
    for (k in kin) if (!Lore.bonded(k.name, cur.name)) k.loyalty = (k.loyalty - 5).clamp(0, 100)
    record("${cur.name.j("이", "가")} 군주 자리를 지키다")
    val msg = "${cur.name.j("이", "가")} 계속 군주를 맡습니다. ${o.name.j("은", "는")} ${RANKS[top]}이 되었습니다."
    if (fa.id == player) log(msg, 2, o.city)
    return Outcome(true, msg)
}

/**
 * 예전 판으로 저장한 파일을 지금 규칙에 맞춘다.
 * 0.2.1 까지는 구해 낸 옛 군주가 말없이 장수가 됐다. 연표의 승계 기록으로 그런 사람을 찾아 한 번 물어본다.
 */
fun Game.migrate() {
    if (rev >= SAVE_REV) return
    rev = SAVE_REV
    if (over != 0) return
    val me = fac(player)
    val ruler = off(me.ruler)
    val pattern = Regex("^(.+)의 뒤를 (.+?)[이가] 잇다$")
    for (e in chronicle.asReversed()) {
        val m = pattern.find(e.text) ?: continue
        if (m.groupValues[2] != ruler.name) continue
        val old = officers.firstOrNull { it.name == m.groupValues[1] } ?: break
        if (old.status == Status.ACTIVE && old.faction == player && old.id != ruler.id && !old.formerLord) pendingLords.add(old.id)
        break
    }
}
