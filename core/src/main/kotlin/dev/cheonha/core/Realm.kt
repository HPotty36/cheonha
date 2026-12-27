package dev.cheonha.core

import kotlinx.serialization.Serializable

/** 인물 관계, 기질, 지형, 작위와 관직, 성장, 연표. */

// 한 줄이 한 무리다. 같은 줄에 있는 사람끼리는 의형제이거나 한집안이다.
internal const val BOND_DATA = """
유비 관우 장비
관우 관평 관흥
장비 장포
조조 하후돈 하후연 조인 조홍 조비 조창 조진 조휴 하후상 하후패
손견 손책 손권
원소 원담 원상 고간
마등 마초 마대
유표 유기
유언 유장
공손도 공손강
장로 장위
사마의 사마사 사마소
제갈량 제갈첨
육손 육항
능조 능통
동탁 이유
"""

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

    fun bonded(a: String, b: String): Boolean = a != b && bondGroups.any { a in it && b in it }
    fun bondsOf(name: String): List<String> = bondGroups.filter { name in it }.flatten().filter { it != name }.distinct()
    fun isSteadfast(name: String): Boolean = name in steadfast
    fun isFickle(name: String): Boolean = name in fickle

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
    if (t.rank == 0 && rankedCount(c.owner) >= rankSlots(c.owner)) return Outcome(false, "관직 자리가 모자랍니다. 도시를 늘려 작위가 오르면 자리도 늘어납니다.")
    if (next == 4 && officersOf(c.owner).any { it.rank == 4 }) return Outcome(false, "대장군은 한 명만 둘 수 있습니다.")
    if (c.gold < rankCost(next)) return Outcome(false, "금이 모자랍니다. ${rankCost(next)} 필요합니다.")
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
