package dev.cheonha.core

class OfficerDef(
    val name: String, val birth: Int, val death: Int,
    val ldr: Int, val war: Int, val int: Int, val pol: Int, val cha: Int,
    val skill: Skill, val home: String, val place: List<String>,
)

class RulerInfo(val name: String, val color: Int, val cities: Int, val officers: Int, val troops: Int, val stars: Int)

object Setup {
    val officerDefs: List<OfficerDef> = OFFICER_DATA.trim().lines().map { line ->
        val p = line.trim().split("|")
        OfficerDef(
            p[0], p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6].toInt(), p[7].toInt(),
            Skill.of(p[8]), p[9], listOf(p[10], p[11], p[12]),
        )
    }

    /** 나중에 더한 시나리오의 배치: 시나리오 이름 → 장수 이름 → "군주/도시", "-/도시", "x". 끝의 ! 는 낮은 충성도. */
    private val laterPlaces: Map<String, Map<String, String>> = PLACE_DATA.trim().split("\n\n").associate { block ->
        val lines = block.trim().lines()
        val map = HashMap<String, String>()
        for (line in lines.drop(1)) {
            val (where, names) = if (line.trim() .startsWith("x:")) "x" to line.substringAfter(":") else line.substringBefore(":").trim() to line.substringAfter(":")
            for (n in names.trim().split(" ")) {
                check(map.put(n.removeSuffix("!"), if (n.endsWith("!")) "$where!" else where) == null) { "${lines[0]}: $n 중복" }
            }
        }
        lines[0].trim() to map
    }

    /** 이 시나리오에서 장수가 시작하는 자리. "." 은 따로 정해 두지 않았다는 뜻이다. */
    fun placeOf(d: OfficerDef, scn: Int): String =
        if (scn < d.place.size) d.place[scn] else laterPlaces[World.scenarios[scn].name]?.get(d.name) ?: "."

    /** 배치 자료에 적힌 이름 (자료 검사용) */
    fun placedNames(scn: Int): Set<String> = laterPlaces[World.scenarios[scn].name]?.keys ?: emptySet()

    /** 군주 선택 화면에 보여 줄 요약. 별이 많을수록 어렵다. */
    fun rulers(scn: Int): List<RulerInfo> {
        val s = World.scenarios[scn]
        val maxTroops = s.factions.maxOf { f -> f.cities.sumOf { it.second } }
        return s.factions.map { f ->
            val troops = f.cities.sumOf { it.second }
            val officers = officerDefs.count { placeOf(it, scn).startsWith(f.ruler + "/") }
            val ratio = troops.toDouble() / maxTroops
            val stars = when {
                ratio >= 0.6 -> 1
                ratio >= 0.3 -> 2
                ratio >= 0.15 -> 3
                ratio >= 0.07 -> 4
                else -> 5
            }
            RulerInfo(f.ruler, f.color, f.cities.size, officers, troops, stars)
        }
    }

    fun newGame(scn: Int, rulerName: String, difficulty: Int, seed: Long): Game {
        val s = World.scenarios[scn]
        val cities = World.cityDefs.map { d ->
            City(
                d.id, d.name, d.x, d.y, d.pop, d.agri, d.comm,
                pop = d.pop * 55 / 100, agri = d.agri * 45 / 100, comm = d.comm * 45 / 100,
                order = 45, wall = d.wall, morale = 55,
            )
        }
        val factions = s.factions.mapIndexed { i, f -> Faction(i, f.ruler, -1, f.color, f.persona) }
        val facByRuler = s.factions.mapIndexed { i, f -> f.ruler to i }.toMap()
        s.factions.forEachIndexed { i, f ->
            for ((cname, troops) in f.cities) {
                val c = cities[World.cityId(cname)]
                c.owner = i
                c.troops = troops
                c.training = 50
                c.spirit = 60
                c.order = 60
                c.morale = 60
                c.agri = c.agriCap * 55 / 100
                c.comm = c.commCap * 55 / 100
                c.gold = 600 + troops / 25
                c.food = 5000 + troops * 6 / 10
            }
        }
        val officers = officerDefs.mapIndexed { i, d ->
            val o = Officer(i, d.name, d.birth, d.death, d.ldr, d.war, d.int, d.pol, d.cha, d.skill, World.cityId(d.home))
            val raw = placeOf(d, scn)
            val place = raw.removeSuffix("!")
            if (place == "x") {
                o.status = Status.DEAD
            } else if (place == ".") {
                when {
                    s.year > d.death -> o.status = Status.DEAD
                    s.year - d.birth < 16 -> o.status = Status.UNBORN
                    else -> { o.status = Status.FREE; o.city = o.home; o.found = false }
                }
            } else {
                val (who, at) = place.split("/")
                val cityId = World.cityId(at)
                val f = facByRuler[who]
                if (f == null) {
                    o.status = Status.FREE; o.city = cityId; o.found = true
                } else {
                    o.status = Status.ACTIVE
                    o.faction = f
                    o.city = if (cities[cityId].owner == f) cityId else World.cityId(s.factions[f].cities[0].first)
                    o.loyalty = if (d.name == who) 100 else if (raw.endsWith("!")) 52 + (i * 37 % 8) else 70 + (i * 37 % 25)
                    o.found = true
                    if (d.name == who) factions[f].ruler = i
                }
            }
            o
        }
        // 배치에 없지만 이미 다 자란 자식은 아버지가 섬기는 세력에서 시작한다. 아버지가 없으면 가까운 집안사람을 따른다.
        for ((i, o) in officers.withIndex()) {
            if (o.status != Status.FREE || o.found) continue
            val father = Lore.parentOf(o.name)?.let { n -> officers.firstOrNull { it.name == n } } ?: continue
            val host = father.takeIf { it.status == Status.ACTIVE }
                ?: officers.firstOrNull { it.status == Status.ACTIVE && Lore.bonded(it.name, o.name) } ?: continue
            o.status = Status.ACTIVE; o.faction = host.faction; o.city = host.city
            o.loyalty = 88 + (i * 37 % 10); o.found = true
        }
        val game = Game(
            scn, s.year, s.month, facByRuler[rulerName] ?: error("없는 군주: $rulerName"), difficulty,
            cities, officers.toMutableList(), factions, if (seed == 0L) 88172645463325252L else seed,
            emperorCity = World.cityId(s.emperor), startYear = s.year, rev = SAVE_REV,
        )
        // 장수가 없는 도시에는 장수가 가장 많은 도시에서 한 명을 보낸다.
        for (f in factions) {
            for (c in game.citiesOf(f.id)) {
                if (game.inCity(c.id).isNotEmpty()) continue
                val donor = game.citiesOf(f.id).maxByOrNull { game.inCity(it.id).size } ?: continue
                val pool = game.inCity(donor.id).filter { it.id != f.ruler }
                if (pool.size < 2) continue
                pool.minByOrNull { it.total }?.city = c.id
            }
            for (c in game.citiesOf(f.id)) game.pickGovernor(c)
            f.title = game.titleOf(f.id)
        }
        return game
    }
}

/** 태수가 없거나 자리를 비웠으면 다시 정한다. 군주가 있으면 군주가 맡는다. */
fun Game.pickGovernor(c: City) {
    val here = inCity(c.id)
    if (c.owner < 0 || here.isEmpty()) { c.governor = -1; return }
    val ruler = here.firstOrNull { it.id == fac(c.owner).ruler }
    if (ruler != null) { c.governor = ruler.id; return }
    if (here.any { it.id == c.governor }) return
    c.governor = here.maxByOrNull { it.ldr + it.pol }!!.id
}
