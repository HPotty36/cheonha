package dev.cheonha.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private fun game(scn: Int = 0, ruler: String = "조조", seed: Long = 7L) = Setup.newGame(scn, ruler, 1, seed)

    @Test fun mapIsConnected() {
        val seen = mutableSetOf(0)
        val queue = ArrayDeque(listOf(0))
        while (queue.isNotEmpty()) for (n in World.adj[queue.removeFirst()]) if (seen.add(n)) queue.add(n)
        assertEquals(World.cityDefs.size, seen.size)
        assertEquals(42, World.cityDefs.size)
    }

    @Test fun scenariosAreConsistent() {
        assertEquals(6, World.scenarios.size)
        assertEquals("저장 파일이 번호로 기억하므로 앞의 셋은 순서가 바뀌면 안 된다", listOf("반동탁 연합", "관도", "적벽"), World.scenarios.take(3).map { it.name })
        for (s in World.scenarios) for (info in Setup.rulers(s.id)) {
            val g = Setup.newGame(s.id, info.name, 1, 1L)
            for (f in g.factions) {
                assertTrue("${s.name} ${f.name} 군주 없음", f.ruler >= 0)
                val r = g.off(f.ruler)
                assertEquals(Status.ACTIVE, r.status)
                assertEquals("${s.name} ${f.name} 군주가 자기 도시에 없음", f.id, g.cities[r.city].owner)
            }
            for (o in g.officers) if (o.status == Status.ACTIVE) assertEquals("${s.name} ${o.name}", o.faction, g.cities[o.city].owner)
            assertTrue(info.officers >= 1)
        }
        assertTrue(Setup.officerDefs.size >= 150)
        assertEquals(Setup.officerDefs.size, Setup.officerDefs.map { it.name }.toSet().size)
    }

    @Test fun developRaisesStatAndSpendsGold() {
        val g = game()
        val c = g.citiesOf(g.player)[0]
        c.gold = 1000
        val o = g.idleIn(c.id)[0]
        val before = c.agri
        val r = g.develop(c.id, o.id, Dev.AGRI)
        assertTrue(r.ok)
        assertTrue(c.agri > before)
        assertEquals(920, c.gold)
        assertTrue(o.acted)
        assertFalse(g.develop(c.id, o.id, Dev.AGRI).ok)
    }

    @Test fun draftNeedsGold() {
        val g = game()
        val c = g.citiesOf(g.player)[0]
        c.gold = 0
        assertFalse(g.draft(c.id, g.idleIn(c.id)[0].id).ok)
        c.gold = 1000
        val before = c.troops
        assertTrue(g.draft(c.id, g.idleIn(c.id)[0].id).ok)
        assertTrue(c.troops > before)
    }

    @Test fun cannotAttackAlly() {
        val g = game(1, "조조")
        val yuan = g.factions.first { it.name == "원소" }.id
        g.fac(g.player).ally[yuan] = 99
        g.fac(yuan).ally[g.player] = 99
        val from = g.cities[World.cityId("복양")]
        val to = g.cities[World.cityId("업")]
        val r = g.launchAttack(from.id, to.id, listOf(g.idleIn(from.id)[0].id), from.troops)
        assertFalse(r.ok)
    }

    @Test fun overwhelmingAttackTakesCity() {
        var wins = 0
        for (seed in 1L..20L) {
            val g = game(1, "조조", seed)
            g.skipBattles = true
            val from = g.cities[World.cityId("허창")]
            val to = g.cities[World.cityId("여남")]
            from.troops = 60000; from.training = 90; from.spirit = 90; from.food = 99999
            val team = g.idleIn(from.id).sortedByDescending { it.ldr }.take(5).map { it.id }
            assertTrue(g.launchAttack(from.id, to.id, team, 55000).ok)
            if (to.owner == g.player) wins++
        }
        assertTrue("20번 중 $wins 번 승리", wins >= 17)
    }

    @Test fun weakAttackFails() {
        var wins = 0
        for (seed in 1L..20L) {
            val g = game(1, "유비", seed)
            g.skipBattles = true
            val from = g.cities[World.cityId("여남")]
            val to = g.cities[World.cityId("허창")]
            from.food = 99999
            val team = g.idleIn(from.id).take(3).map { it.id }
            g.launchAttack(from.id, to.id, team, from.troops)
            if (to.owner == g.player) wins++
        }
        assertTrue("20번 중 $wins 번 승리", wins <= 2)
    }

    @Test fun interactiveBattleStepsAndEnds() {
        val g = game(1, "조조")
        val from = g.cities[World.cityId("허창")]
        val to = g.cities[World.cityId("여남")]
        from.food = 99999
        g.launchAttack(from.id, to.id, g.idleIn(from.id).take(3).map { it.id }, 30000)
        val b = g.battle!!
        var n = 0
        while (b.result == 0 && n++ < 20) g.battleRound(b, BCmd.SHOOT)
        assertTrue(b.result != 0)
        assertTrue(b.round <= Battle.MAX_ROUNDS)
        g.finishBattle(b)
        assertEquals(null, g.battle)
    }

    @Test fun saveRoundTripKeepsFuture() {
        val a = game(1, "손책", 42L)
        a.skipBattles = true
        repeat(6) { a.endTurn() }
        val b = Save.decode(Save.encode(a))
        repeat(12) { a.endTurn(); b.endTurn() }
        assertEquals(Save.encode(a), Save.encode(b))
    }

    @Test fun defendingPausesTurnAndResumes() {
        val g = game(1, "유비", 5L)
        var fought = false
        for (m in 1..120) {
            if (g.over != 0) break
            g.endTurn()
            val b = g.battle
            if (b != null) {
                assertEquals(g.player, b.defFaction)
                assertTrue(g.resolving)
                assertTrue("휴전기 안에 공격받음: ${g.turn}", g.turn >= g.graceTurns(g.player))
                val restored = Save.decode(Save.encode(g))
                assertTrue(restored.battle != null && restored.resolving)
                var n = 0
                while (b.result == 0 && n++ < 20) g.battleRound(b, BCmd.GUARD)
                g.finishBattle(b)
                g.advance()
                fought = true
            }
            assertFalse(g.resolving && g.battle == null)
        }
        assertTrue("120달 동안 한 번도 공격받지 않음", fought || g.over != 0)
    }

    @Test fun everyCommandRuns() {
        val g = game(1, "조조", 9L)
        val me = g.player
        val c = g.cities[World.cityId("허창")]
        c.gold = 50000; c.food = 90000
        fun idle(): Officer {
            if (g.idleIn(c.id).none { it.id != g.fac(me).ruler }) g.inCity(c.id).forEach { it.acted = false }
            return g.idleIn(c.id).first { it.id != g.fac(me).ruler }
        }
        for (kind in Dev.entries) assertTrue(kind.label, g.develop(c.id, idle().id, kind).ok)
        assertTrue(g.train(c.id, idle().id).ok)
        assertTrue(g.search(c.id, idle().id).ok)
        val mover = idle()
        assertTrue(g.move(c.id, World.cityId("진류"), listOf(mover.id), 3000, 500, 500).ok)
        assertEquals(World.cityId("진류"), mover.city)
        assertFalse("이웃하지 않은 도시", g.move(c.id, World.cityId("업"), listOf(idle().id), 0, 0, 0).ok)
        val yuan = g.factions.first { it.name == "유표" }.id
        assertTrue(g.proposeAlliance(c.id, idle().id, yuan).ok)
        assertTrue(g.tribute(c.id, idle().id, yuan).ok)
        val liu = g.factions.first { it.name == "유비" }.id
        assertTrue(g.proposeTruce(c.id, idle().id, liu).ok)
        val target = World.cityId("여남")
        assertTrue(g.scout(c.id, idle().id, target).ok)
        assertTrue(g.visible(g.cities[target]))
        assertTrue(g.rumor(c.id, idle().id, target).ok)
        val foe = g.inCity(target).first { it.id != g.fac(liu).ruler }
        assertTrue(g.discord(c.id, idle().id, foe.id).ok)
        assertTrue(g.recruit(c.id, idle().id, foe.id).ok)
        assertFalse("군주는 등용할 수 없다", g.recruit(c.id, idle().id, g.fac(liu).ruler).ok)
        val someone = g.inCity(c.id).first { it.id != g.fac(me).ruler }
        someone.loyalty = 50
        assertTrue(g.reward(c.id, someone.id).ok)
        assertTrue(someone.loyalty > 50)
        g.toggleDelegate(c.id)
        assertTrue(c.delegate)
        // 재야 장수 등용
        val free = g.officers.first { it.status == Status.FREE }
        free.city = c.id; free.found = true
        var joined = false
        for (o in g.idleIn(c.id)) { g.recruit(c.id, o.id, free.id); if (free.status == Status.ACTIVE) { joined = true; break } }
        assertTrue(joined || g.idleIn(c.id).isEmpty())
        // 포로 처리
        val captive = g.inCity(World.cityId("업")).first { it.id != g.fac(it.faction).ruler }
        captive.status = Status.CAPTIVE; captive.captor = me; captive.city = c.id
        g.settleCaptives()
        assertTrue(captive.id in g.pendingCaptives)
        assertTrue(g.handleCaptive(captive.id, 1).ok)
        assertEquals(Status.ACTIVE, captive.status)
        assertTrue(g.pendingCaptives.isEmpty())
    }

    @Test fun duelIsOncePerSidePerBattle() {
        val g = game(1, "조조")
        val from = g.cities[World.cityId("허창")]
        from.food = 99999
        g.launchAttack(from.id, World.cityId("여남"), g.idleIn(from.id).sortedByDescending { it.war }.take(3).map { it.id }, 30000)
        val b = g.battle!!
        assertTrue(BCmd.DUEL in g.availableCmds(b, true))
        g.battleRound(b, BCmd.DUEL)
        assertTrue(b.atkDueled)
        if (b.result == 0) assertFalse(BCmd.DUEL in g.availableCmds(b, true))
    }

    @Test fun refusedDuelCannotStallTheBattle() {
        val g = game(1, "유비")
        val cao = g.factions.first { it.name == "조조" }.id
        val from = g.cities[World.cityId("허창")]
        from.food = 99999
        val weak = g.inCity(from.id).sortedBy { it.war }.take(2).map { it.id }
        assertTrue(g.launchAttack(from.id, World.cityId("여남"), weak, 30000).ok)
        val b = g.battle!!
        assertEquals(cao, b.atkFaction)
        g.battleRound(b, BCmd.DUEL)
        assertTrue(b.defDueled)
        if (b.result == 0) assertFalse("수비 측이 일기토를 되풀이할 수 있음", BCmd.DUEL in g.availableCmds(b, false))
    }

    @Test fun capturedRulerIsRemembered() {
        val g = game(1, "조조")
        g.skipBattles = true
        val from = g.cities[World.cityId("허창")]
        from.troops = 60000; from.training = 90; from.spirit = 90; from.food = 99999
        val liu = g.officers.first { it.name == "유비" }
        g.launchAttack(from.id, World.cityId("여남"), g.idleIn(from.id).sortedByDescending { it.ldr }.take(5).map { it.id }, 55000)
        if (liu.status == Status.CAPTIVE) {
            assertTrue(liu.wasRuler)
            assertTrue(liu.id in g.pendingCaptives)
            g.handleCaptive(liu.id, 1)
            assertFalse(liu.wasRuler)
        }
        for (c in g.cities) if (c.owner >= 0 && g.inCity(c.id).isNotEmpty()) assertTrue("${c.name} 태수 없음", c.governor >= 0)
    }

    @Test fun alliesCannotBeSabotaged() {
        val g = game(1, "조조")
        val liu = g.factions.first { it.name == "유비" }.id
        g.fac(g.player).ally[liu] = 99
        g.fac(liu).ally[g.player] = 99
        val c = g.cities[World.cityId("허창")]
        val target = World.cityId("여남")
        val foe = g.inCity(target).first { it.id != g.fac(liu).ruler }
        assertFalse(g.rumor(c.id, g.idleIn(c.id)[0].id, target).ok)
        assertFalse(g.discord(c.id, g.idleIn(c.id)[0].id, foe.id).ok)
        assertFalse(g.recruit(c.id, g.idleIn(c.id)[0].id, foe.id).ok)
        assertTrue("실패한 명령이 행동을 써 버림", g.idleIn(c.id).size == g.inCity(c.id).size)
    }

    @Test fun swornBrothersRarelyTurn() {
        val g = game(1, "조조")
        val guan = g.officers.first { it.name == "관우" }
        val cao = g.off(g.fac(g.player).ruler)
        assertTrue(g.devoted(guan))
        guan.loyalty = 100
        assertTrue(g.recruitChance(cao, guan) in 1..5)
        guan.loyalty = 70
        assertTrue("이간으로 흔들면 조금 오른다", g.recruitChance(cao, guan) in 6..15)
        g.endTurn()
        assertTrue("다달이 마음을 다잡는다", guan.loyalty > 70)
        guan.status = Status.CAPTIVE; guan.captor = g.player; guan.city = World.cityId("허창")
        assertTrue(g.boundCaptive(guan, g.player))
        assertTrue(g.captiveChance(guan, g.player, 99) in 1..10)
        assertTrue(Lore.isSteadfast("조운") && Lore.isFickle("여포"))
    }

    private fun capture(g: Game, name: String, captor: Int, city: String): Officer {
        val o = g.officers.first { it.name == name }
        val old = g.cities[o.city]
        o.status = Status.CAPTIVE; o.captor = captor; o.city = World.cityId(city)
        g.pickGovernor(old)
        g.settleCaptives()
        return o
    }

    @Test fun refusedCaptiveIsNotReleased() {
        val g = game(1, "조조")
        val mi = capture(g, "미축", g.player, "허창")
        assertTrue(mi.id in g.pendingCaptives)
        g.handleCaptive(mi.id, 0)
        if (mi.status == Status.CAPTIVE) {
            assertTrue("거절한 포로가 결정 대기에서 빠짐", mi.id in g.pendingCaptives)
            assertFalse("같은 달에 다시 권할 수 있음", g.handleCaptive(mi.id, 0).ok)
            assertTrue(g.handleCaptive(mi.id, 3).ok)
            assertEquals(Status.CAPTIVE, mi.status)
            assertTrue(mi in g.jailed(g.player))
        }
    }

    @Test fun ransomAndExchange() {
        val g = game(1, "조조")
        val liu = g.factions.first { it.name == "유비" }.id
        val mi = capture(g, "미축", g.player, "허창")
        g.handleCaptive(mi.id, 3)
        g.cities[World.cityId("여남")].gold = 9000
        val before = g.cities[World.cityId("허창")].gold
        for (i in 1..30) { if (mi.status != Status.CAPTIVE) break; mi.askedTurn = -1; g.demandRansom(mi.id) }
        assertEquals(Status.ACTIVE, mi.status)
        assertEquals(liu, mi.faction)
        assertEquals(before + ransomPrice(mi), g.cities[World.cityId("허창")].gold)

        val gan = capture(g, "간옹", g.player, "허창")
        g.handleCaptive(gan.id, 3)
        val mine = g.officers.first { it.name == "이통" }
        mine.status = Status.CAPTIVE; mine.captor = liu; mine.city = World.cityId("여남"); mine.jailedTurn = 0
        assertTrue(mine in g.heldAbroad(g.player))
        g.exchangeCaptives(gan.id, mine.id)
        if (mine.status == Status.ACTIVE) { assertEquals(g.player, mine.faction); assertEquals(Status.ACTIVE, gan.status) }
        val back = g.officers.first { it.name == "주령" }
        back.status = Status.CAPTIVE; back.captor = liu; back.city = World.cityId("여남"); back.jailedTurn = 0
        g.cities[World.cityId("허창")].gold = 9000
        for (i in 1..30) { if (back.status != Status.CAPTIVE) break; back.askedTurn = -1; g.buyBack(World.cityId("허창"), back.id) }
        assertEquals(Status.ACTIVE, back.status)
    }

    @Test fun armySizeIsLimitedByOfficers() {
        val g = game(1, "조조")
        val from = g.cities[World.cityId("허창")]
        from.troops = 90000; from.food = 99999
        val one = g.idleIn(from.id).first { it.id != g.fac(g.player).ruler }
        g.launchAttack(from.id, World.cityId("여남"), listOf(one.id), 90000)
        val b = g.battle!!
        assertEquals(leadCap(one), b.startAtk)
        assertEquals(90000 - leadCap(one), from.troops)
    }

    @Test fun officersGrowAndEarnRank() {
        val g = game(1, "조조")
        val c = g.cities[World.cityId("허창")]
        c.gold = 9000
        val o = g.inCity(c.id).first { it.id != g.fac(g.player).ruler && it.pol < 80 }
        val pol = o.pol
        g.gain(o, STAT_POL, 36)
        assertEquals(pol + 3, o.pol)
        assertEquals(3, o.grown)
        g.gain(o, STAT_POL, 12 * 40)
        assertTrue(o.grown <= MAX_GROWTH)
        assertFalse("공적 없이 임명됨", o.merit < RANK_MERIT[1] && g.promote(c.id, o.id).ok)
        o.merit = 100
        val cap = leadCap(o)
        assertTrue(g.promote(c.id, o.id).ok)
        assertEquals(1, o.rank)
        assertTrue(leadCap(o) > cap)
    }

    @Test fun weakNeighborCanSurrender() {
        val g = game(2, "조조")
        val jin = g.factions.first { it.name == "금선" }.id
        val c = g.cities[World.cityId("강릉")]
        var done = false
        for (i in 1..200) {
            g.inCity(c.id).forEach { it.acted = false }
            val envoy = g.idleIn(c.id).maxByOrNull { it.pol }!!
            assertTrue(g.surrenderChance(envoy, jin) > 0)
            g.demandSurrender(c.id, envoy.id, jin)
            if (!g.fac(jin).alive) { done = true; break }
        }
        assertTrue(done)
        assertEquals(g.player, g.cities[World.cityId("무릉")].owner)
        for (o in g.officers) if (o.status == Status.ACTIVE) assertEquals(o.name, o.faction, g.cities[o.city].owner)
        assertTrue(g.chronicle.isNotEmpty())
    }

    @Test fun offersAndTerrain() {
        val g = game(1, "조조")
        val liu = g.factions.first { it.name == "유비" }.id
        g.offers.add(Offer(liu, 0))
        assertTrue(g.answerOffer(0, true).ok)
        assertTrue(g.allied(g.player, liu))
        assertTrue(g.breakAlliance(liu).ok)
        assertFalse(g.allied(g.player, liu))
        assertEquals(Terrain.PASS, Lore.terrain[World.cityId("자동")])
        assertEquals(World.cityId("허창"), g.emperorCity)
        assertTrue(g.holdsEmperor(g.player))
    }

    /** 모든 도시를 공격까지 맡기고 20년을 돌린다. 포로는 전부 가둔다. */
    @Test fun corpsCanRunTheRealm() {
        val g = game(1, "조조", 21L)
        g.skipBattles = true
        for (m in 1..240) {
            if (g.over != 0) break
            for (c in g.citiesOf(g.player)) c.corps = 2
            for (id in g.pendingCaptives.toList()) g.handleCaptive(id, 3)
            while (g.offers.isNotEmpty()) g.answerOffer(0, m % 7 == 0)
            g.endTurn()
            assertEquals(-1, g.aiCursor)
            for (o in g.officers) if (o.status == Status.ACTIVE) assertEquals("${g.dateText} ${o.name}", o.faction, g.cities[o.city].owner)
            for (o in g.officers) if (o.status == Status.CAPTIVE && o.id !in g.pendingCaptives) assertEquals("${g.dateText} 포로 ${o.name}", o.captor, g.cities[o.city].owner)
        }
        println("[corps] ${g.dateText} over=${g.over} 도시 ${g.citiesOf(g.player).size} 작위 ${TITLES[g.titleOf(g.player)]} 연표 ${g.chronicle.size}건 승 ${g.stats["battlesWon"]} 패 ${g.stats["battlesLost"]}")
        assertTrue(g.chronicle.isNotEmpty())
    }

    @Test fun laterScenariosArePlaced() {
        val names = Setup.officerDefs.map { it.name }.toSet()
        for (s in World.scenarios.drop(3)) {
            for (n in Setup.placedNames(s.id)) assertTrue("${s.name}: 없는 장수 $n", n in names)
            val g = Setup.newGame(s.id, s.factions[0].ruler, 1, 5L)
            assertEquals(World.cityId(s.emperor), g.emperorCity)
            for (o in g.officers) if (o.status == Status.ACTIVE) {
                assertEquals("${s.name} ${o.name}", o.faction, g.cities[o.city].owner)
                assertTrue("${s.name} ${o.name} 나이", g.year - o.birth >= 16 && g.year <= o.death)
            }
            for (c in g.cities) if (c.owner >= 0) assertTrue("${s.name} ${c.name} 빈 성", g.inCity(c.id).isNotEmpty())
        }
        val han = Setup.newGame(4, "유비", 1, 5L)
        assertEquals(Status.DEAD, han.officers.first { it.name == "하후연" }.status)
        assertTrue(han.officers.first { it.name == "맹달" }.loyalty < 60)
        val chu = Setup.newGame(5, "유선", 1, 5L)
        val jiang = chu.officers.first { it.name == "강유" }
        assertEquals("조예", chu.fac(jiang.faction).name)
        assertEquals(Terrain.PASS, Lore.terrain[World.cityId("한중")])
    }

    /** 플레이어 군주를 적에게 잡힌 것으로 만들고 후계자를 세운다. (옛 주군, 후계자) */
    private fun loseRuler(g: Game, f: Int = g.player): Pair<Officer, Officer> {
        val old = g.off(g.fac(f).ruler)
        val enemy = g.factions.first { it.alive && it.id != f }
        val home = g.cities[old.city]
        old.status = Status.CAPTIVE; old.captor = enemy.id; old.city = g.citiesOf(enemy.id).first().id
        old.wasRuler = true; old.jailedTurn = g.turn
        g.succeed(f); g.pickGovernor(home)
        return old to g.off(g.fac(f).ruler)
    }

    @Test fun returningLordAsksPlayer() {
        val g = game(1, "조조")
        val (old, heir) = loseRuler(g)
        assertTrue(heir.id != old.id)
        g.releaseCaptive(old)
        assertEquals(listOf(old.id), g.pendingLords.toList())
        assertEquals(heir.id, g.fac(g.player).ruler)
        assertEquals(Status.ACTIVE, old.status)
        assertEquals(g.player, g.cities[old.city].owner)
        assertTrue(g.chronicle.any { "돌아오다" in it.text })

        assertTrue(g.settleLord(old.id, restore = true).ok)
        assertEquals(old.id, g.fac(g.player).ruler)
        assertEquals("조조", g.fac(g.player).name)
        assertEquals(RANKS.size - 1, heir.rank)
        assertFalse(old.formerLord)
        assertTrue(g.pendingLords.isEmpty())
        assertEquals("군주가 있는 도시는 군주가 맡는다", old.id, g.cities[old.city].governor)
    }

    @Test fun heirCanKeepTheSeat() {
        val g = game(1, "조조")
        val (old, heir) = loseRuler(g)
        g.releaseCaptive(old)
        assertTrue(g.settleLord(old.id, restore = false).ok)
        assertEquals(heir.id, g.fac(g.player).ruler)
        assertTrue(old.formerLord)
        assertFalse(old.wasRuler)
        assertEquals(RANKS.size - 1, old.rank)
        assertTrue(g.pendingLords.isEmpty())
        g.endTurn()
        assertEquals(heir.id, g.fac(g.player).ruler)
    }

    @Test fun aiLordTakesTheSeatBack() {
        val g = game(1, "조조")
        val liu = g.factions.first { it.name == "유비" }.id
        val (old, heir) = loseRuler(g, liu)
        assertTrue(heir.id != old.id)
        g.releaseCaptive(old)
        assertEquals(old.id, g.fac(liu).ruler)
        assertEquals("유비", g.fac(liu).name)
        assertTrue(g.pendingLords.isEmpty())
    }

    @Test fun oldSaveGetsAskedOnce() {
        val g = game(1, "조조")
        val (old, _) = loseRuler(g)
        // 0.2.1 방식: 말없이 장수로 돌아와 있다.
        old.status = Status.ACTIVE; old.captor = -1; old.wasRuler = false; old.jailedTurn = -1
        old.city = g.citiesOf(g.player).first().id
        g.rev = 0
        val back = Save.decode(Save.encode(g))
        back.migrate()
        assertEquals(listOf(old.id), back.pendingLords.toList())
        back.pendingLords.clear()
        back.migrate()
        assertTrue("두 번 묻지 않는다", back.pendingLords.isEmpty())
        val fresh = game(1, "조조")
        fresh.migrate()
        assertTrue(fresh.pendingLords.isEmpty())
    }

    @Test fun childrenComeOfAgeWithTheirFather() {
        val names = Setup.officerDefs.map { it.name }.toSet()
        for (c in Lore.children) {
            assertTrue("없는 장수 $c", c in names && Lore.parentOf(c)!! in names)
            assertTrue("$c 와 ${Lore.parentOf(c)} 는 가까운 사이여야 한다", Lore.bonded(c, Lore.parentOf(c)!!))
        }
        // 아버지가 살아서 섬기는 곳으로 간다. 조비의 연고지가 누구 땅이든 상관없다.
        val g = game(0, "조조")
        val cao = g.off(g.fac(g.player).ruler)
        val pi = g.officers.first { it.name == "조비" }
        assertEquals(Status.UNBORN, pi.status)
        g.year = pi.birth + 16
        g.newYear()
        assertEquals(Status.ACTIVE, pi.status)
        assertEquals(g.player, pi.faction)
        assertEquals(cao.city, pi.city)
        assertTrue(g.report.any { "조조의 아들 조비" in it.text })

        // 시작할 때 이미 다 자랐는데 배치가 없는 자식도 아버지 세력에서 시작한다.
        val w = Setup.newGame(3, "조조", 1, 5L)
        val shang = w.officers.first { it.name == "원상" }
        val shao = w.officers.first { it.name == "원소" }
        assertEquals(Status.ACTIVE, shang.status)
        assertEquals(shao.faction, shang.faction)
        assertEquals(w.cities[shang.city].owner, shang.faction)

        // 아버지가 죽었으면 아버지가 마지막으로 있던 세력으로 간다.
        val h = game(1, "조조")
        val liu = h.factions.first { it.name == "유비" }.id
        val bei = h.officers.first { it.name == "유비" }
        val home = h.cities[bei.city]
        bei.status = Status.DEAD
        h.succeed(liu); h.pickGovernor(home)
        val shan = h.officers.first { it.name == "유선" }
        h.year = shan.birth + 16
        h.newYear()
        assertEquals(Status.ACTIVE, shan.status)
        assertEquals(liu, shan.faction)
        assertEquals(liu, h.cities[shan.city].owner)

        // 아버지가 재야에 있고 집안사람도 없으면 예전처럼 연고지에 나타난다.
        val k = game(1, "조조")
        val yi = k.officers.first { it.name == "사마의" }
        k.pickGovernor(k.cities[yi.city].also { yi.status = Status.FREE; yi.faction = -1 })
        val shi = k.officers.first { it.name == "사마사" }
        k.year = shi.birth + 16
        k.newYear()
        assertTrue(shi.status == Status.FREE || shi.status == Status.ACTIVE)
        if (shi.status == Status.FREE) assertEquals(shi.home, shi.city)
    }

    @Test fun josa() {
        assertEquals("조조가", "조조".j("이", "가"))
        assertEquals("원술을", "원술".j("을", "를"))
        assertEquals("허창과", "허창".j("과", "와"))
    }

    /** 컴퓨터끼리 60년을 돌려 본다. 오류 없이 끝나고, 판이 굳지 않고 세력이 줄어야 한다. */
    @Test fun sixtyYearSimulation() {
        for (s in World.scenarios) for (seed in listOf(3L, 11L)) {
            val g = Setup.newGame(s.id, s.factions[0].ruler, 1, seed)
            g.skipBattles = true
            val start = g.factions.count { it.alive }
            val trail = StringBuilder()
            for (m in 1..720) {
                if (g.over != 0) break
                g.runFaction(g.player)
                g.endTurn()
                assertEquals(-1, g.aiCursor)
                for (o in g.officers) if (o.status == Status.ACTIVE) {
                    assertEquals("${g.dateText} ${o.name} 위치", o.faction, g.cities[o.city].owner)
                }
                for (c in g.cities) {
                    assertTrue("${c.name} 병력 ${c.troops}", c.troops >= 0)
                    assertTrue("${c.name} 금 ${c.gold}", c.gold >= 0)
                    assertTrue("${c.name} 군량 ${c.food}", c.food >= 0)
                }
                if (m % 120 == 0) trail.append(" ${g.year}년:${g.factions.count { it.alive }}")
            }
            val top = g.factions.filter { it.alive }.sortedByDescending { g.citiesOf(it.id).size }.take(3)
                .joinToString { "${it.name} ${g.citiesOf(it.id).size}성 ${troopText(g.troopsOf(it.id))}" }
            println("[sim] ${s.name} seed=$seed 세력 $start →$trail | over=${g.over} | $top | 빈 도시 ${g.cities.count { it.owner < 0 }}")
            // 큰 세력 서넛으로 시작하는 판은 60년 안에 아무도 망하지 않을 수 있다.
            assertTrue("${s.name}: 세력이 줄지 않음", g.factions.count { it.alive } < start || start <= 4)
        }
    }
}
