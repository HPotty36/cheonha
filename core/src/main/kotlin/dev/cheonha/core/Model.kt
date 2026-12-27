package dev.cheonha.core

import kotlinx.serialization.Serializable

enum class Skill(val label: String, val desc: String) {
    NONE("없음", ""),
    CAVALRY("기병", "돌격 피해가 늘어납니다"),
    ARCHER("궁병", "사격 피해가 늘어납니다"),
    NAVAL("수전", "수로를 낀 전투에서 피해가 늘어납니다"),
    FIRE("화공", "계략 성공률이 오릅니다"),
    BUILDER("축성", "축성 효과가 커집니다"),
    FARMER("농정", "개간 효과가 커집니다"),
    MERCHANT("상재", "상업 효과가 커집니다"),
    VIRTUE("인덕", "구휼, 등용, 징병이 잘 됩니다"),
    ORATOR("언변", "외교와 등용이 잘 됩니다"),
    MEDIC("의술", "전투가 끝나면 잃은 병력 일부가 돌아옵니다"),
    DUELIST("맹장", "일기토에 강합니다"),
    SAGE("신산", "계략 성공률이 오르고 적 계략을 잘 막습니다"),
    AURA("위풍", "전투를 높은 사기로 시작합니다"),
    SIEGE("공성", "성벽을 빨리 깎습니다"),
    IRONWALL("철벽", "수비 명령으로 받는 피해가 더 줄어듭니다"),
    DRILL("조련", "훈련 효과가 커집니다"),
    SPY("첩보", "이간과 유언비어가 잘 통합니다"),
    LAWFUL("엄정", "치안 효과가 커집니다"),
    RECRUITER("징모", "징병으로 더 많은 병사를 모읍니다");

    companion object {
        fun of(label: String): Skill = entries.firstOrNull { it.label == label } ?: NONE
    }
}

enum class Status { ACTIVE, FREE, UNBORN, CAPTIVE, DEAD }

enum class Persona(val label: String) { EXPAND("확장형"), BUILD("내정형"), CAREFUL("신중형") }

@Serializable
class Officer(
    val id: Int,
    val name: String,
    val birth: Int,
    val death: Int,
    var ldr: Int,
    var war: Int,
    var int: Int,
    var pol: Int,
    var cha: Int,
    var skill: Skill,
    val home: Int,
    var faction: Int = -1,
    var city: Int = -1,
    var loyalty: Int = 70,
    var status: Status = Status.UNBORN,
    var found: Boolean = false,
    var acted: Boolean = false,
    var captor: Int = -1,
    /** 사로잡힐 때 군주였는지. 풀려나거나 등용되면 지운다. */
    var wasRuler: Boolean = false,
    /** 자리를 되찾지 않고 장수로 남은 옛 군주 */
    var formerLord: Boolean = false,
    /** 관직. 0 없음 ~ 4 대장군 */
    var rank: Int = 0,
    /** 능력치별로 쌓인 경험. 통솔·무력·지력·정치·매력 순 */
    val xp: MutableList<Int> = mutableListOf(0, 0, 0, 0, 0),
    /** 지금까지 오른 능력치 합 */
    var grown: Int = 0,
    /** 공적. 관직을 받을 자격이 되고, 통일하면 공신 순위가 된다. */
    var merit: Int = 0,
    /** 사로잡힌 달, 마지막으로 등용을 권한 달 */
    var jailedTurn: Int = -1,
    var askedTurn: Int = -1,
) {
    val total: Int get() = ldr + war + int + pol + cha
}

@Serializable
class City(
    val id: Int,
    val name: String,
    val x: Int,
    val y: Int,
    val popCap: Int,
    val agriCap: Int,
    val commCap: Int,
    var owner: Int = -1,
    var pop: Int = 0,
    var agri: Int = 0,
    var comm: Int = 0,
    var order: Int = 60,
    var wall: Int = 40,
    var morale: Int = 60,
    var troops: Int = 0,
    var training: Int = 40,
    var spirit: Int = 50,
    var gold: Int = 0,
    var food: Int = 0,
    var governor: Int = -1,
    var delegate: Boolean = false,
    /** 군단 위임. 0 없음, 1 내정과 군사를 맡기고 지키게 함, 2 공격까지 맡김 */
    var corps: Int = 0,
    var scoutedUntil: Int = 0,
)

@Serializable
class Faction(
    val id: Int,
    var name: String,
    var ruler: Int,
    val color: Int,
    val persona: Persona,
    var alive: Boolean = true,
    val ally: MutableMap<Int, Int> = mutableMapOf(),
    val truce: MutableMap<Int, Int> = mutableMapOf(),
    val favor: MutableMap<Int, Int> = mutableMapOf(),
    var title: Int = 0,
    /** 동맹의 부탁으로 치기로 한 세력과 그 기한 */
    var aidTarget: Int = -1,
    var aidUntil: Int = 0,
)

/** 다른 세력이 보내온 제안. kind: 0 동맹, 1 정전(금을 얹어 줌) */
@Serializable
class Offer(val from: Int, val kind: Int, val gold: Int = 0)

/** level: 0 일반, 1 주의, 2 중요 */
@Serializable
class LogEntry(val text: String, val level: Int = 0, val city: Int = -1)

@Serializable
class Game(
    val scenario: Int,
    var year: Int,
    var month: Int,
    val player: Int,
    val difficulty: Int,
    val cities: List<City>,
    val officers: MutableList<Officer>,
    val factions: List<Faction>,
    var rngState: Long,
    var turn: Int = 0,
    val report: MutableList<LogEntry> = mutableListOf(),
    var battle: Battle? = null,
    var aiCursor: Int = -1,
    /** 0 진행 중, 1 통일, 2 멸망 */
    var over: Int = 0,
    var skipBattles: Boolean = false,
    val pendingCaptives: MutableList<Int> = mutableListOf(),
    /** 돌아온 옛 군주 가운데 누가 군주를 맡을지 아직 정하지 않은 사람 */
    val pendingLords: MutableList<Int> = mutableListOf(),
    /** 저장 파일을 마지막으로 손본 규칙 판. 예전 저장을 읽을 때 한 번 고쳐 준다. */
    var rev: Int = 0,
    /** 황제가 머무는 도시. 그 도시의 주인이 황제를 모신다. */
    var emperorCity: Int = -1,
    val chronicle: MutableList<Chron> = mutableListOf(),
    val offers: MutableList<Offer> = mutableListOf(),
    val stats: MutableMap<String, Int> = mutableMapOf(),
    val startYear: Int = 0,
    val version: Int = 1,
) {
    fun next(): Long {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 7)
        x = x xor (x shl 17)
        rngState = x
        return x
    }

    /** 0 이상 n 미만 */
    fun rnd(n: Int): Int = if (n <= 1) 0 else ((next() ushr 1) % n).toInt()
    fun chance(pct: Int): Boolean = rnd(100) < pct
    fun rndf(lo: Double, hi: Double): Double = lo + (hi - lo) * (rnd(10000) / 10000.0)

    fun off(id: Int): Officer = officers[id]
    fun fac(id: Int): Faction = factions[id]

    fun inCity(c: Int): List<Officer> = officers.filter { it.status == Status.ACTIVE && it.city == c }
    fun idleIn(c: Int): List<Officer> = inCity(c).filter { !it.acted }
    fun freeIn(c: Int): List<Officer> = officers.filter { it.status == Status.FREE && it.city == c && it.found }
    fun hiddenIn(c: Int): List<Officer> = officers.filter { it.status == Status.FREE && it.city == c && !it.found }
    fun officersOf(f: Int): List<Officer> = officers.filter { it.status == Status.ACTIVE && it.faction == f }
    fun citiesOf(f: Int): List<City> = cities.filter { it.owner == f }

    fun allied(a: Int, b: Int): Boolean = a >= 0 && b >= 0 && (fac(a).ally[b] ?: 0) > turn
    fun truced(a: Int, b: Int): Boolean = a >= 0 && b >= 0 && (fac(a).truce[b] ?: 0) > turn
    fun canAttack(a: Int, b: Int): Boolean = a != b && (b < 0 || (!allied(a, b) && !truced(a, b)))
    fun favor(a: Int, b: Int): Int = fac(a).favor[b] ?: 50
    fun addFavor(a: Int, b: Int, d: Int) {
        val v = (favor(a, b) + d).coerceIn(0, 100)
        fac(a).favor[b] = v
        fac(b).favor[a] = v
    }

    fun visible(c: City): Boolean = c.owner == player || c.scoutedUntil > turn
    fun isFront(c: City): Boolean = World.adj[c.id].any { cities[it].owner != c.owner }
    fun troopsOf(f: Int): Int = citiesOf(f).sumOf { it.troops }

    fun log(text: String, level: Int = 0, city: Int = -1) {
        report.add(LogEntry(text, level, city))
    }

    val dateText: String get() = "${year}년 ${month}월"
}

fun Int.clamp(lo: Int, hi: Int): Int = coerceIn(lo, hi)

/** 3200 -> "3,200", 32000 -> "3.2만" */
fun troopText(n: Int): String = when {
    n >= 10000 -> {
        val man = n / 1000 / 10.0
        if (man == Math.floor(man)) "${man.toInt()}만" else "${man}만"
    }
    else -> "%,d".format(n)
}

fun approxTroopText(n: Int): String = when {
    n <= 0 -> "없음"
    n < 5000 -> "5천 미만"
    else -> "약 " + troopText((n + 2500) / 5000 * 5000)
}

/** 받침에 따라 조사를 붙인다. "조조".j("이", "가") -> "조조가" */
fun String.j(withFinal: String, without: String): String {
    val ch = lastOrNull() ?: return this
    val hasFinal = ch in '가'..'힣' && (ch - '가') % 28 != 0
    return this + if (hasFinal) withFinal else without
}
