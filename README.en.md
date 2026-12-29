<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner-en-dark.png">
  <img alt="Cheonha — a turn-based Three Kingdoms strategy game" src=".github/assets/banner-en-light.png" width="100%">
</picture>

<br>

**A turn-based Three Kingdoms strategy game for Android: pick a warlord, build your cities, gather officers, and unite China through diplomacy and war**<br>
It uses text and color only, with no portraits, and is played one-handed in portrait.

[![Android](https://img.shields.io/badge/Android-8.0%2B-3E8E41?style=flat-square&logo=android&logoColor=white)](#install)
[![Version](https://img.shields.io/badge/version-0.2.4-1B1B1B?style=flat-square)](../../releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](build.gradle.kts)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-2F5DA8?style=flat-square&logo=jetpackcompose&logoColor=white)](app/build.gradle.kts)
[![In-app update](https://img.shields.io/badge/update-in--app-75726B?style=flat-square)](app/src/main/kotlin/dev/cheonha/app/update/Updater.kt)
[![Tests](https://img.shields.io/badge/core%20tests-31-C8372D?style=flat-square)](core/src/test/kotlin/dev/cheonha/core/CoreTest.kt)

[**Download**](../../releases) · [Features](#features) · [Rules](#rules) · [Layout](#layout) · [Build](#build) · [한국어](README.md)

</div>

<br>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/gallery-en-dark.png">
  <img alt="Map and city, orders, battle, and officer screens" src=".github/assets/gallery-en-light.png" width="100%">
</picture>

> The game itself is in Korean only. This page describes it in English.

## Install

Download the APK from [Releases](../../releases/latest). Android 8.0 or later.

- After the first install the app updates itself. A new version shows up on the title screen, and the downloaded file is installed only if it matches the SHA-256 listed on the release.
- The network is used only to check for and download updates. The game runs on the device and sends nothing out.
- Saves live inside the app and are removed when you uninstall it.
- Portrait only. Light and dark themes follow the system setting.

## Features

### Six scenarios

| Scenario | Start | Factions | Situation |
|---|---|---|---|
| **Coalition against Dong Zhuo** | January 190 | 20 | Dong Zhuo holds Luoyang and warlords rise everywhere. Much of the map is unclaimed. |
| **Rival Warlords** | January 195 | 17 | Lü Bu has seized Yan Province, Liu Bei has inherited Xu Province, and Sun Ce is about to cross into Jiangdong. |
| **Guandu** | January 200 | 9 | Yuan Shao has the north and marches south. Cao Cao holds the central plain. |
| **Red Cliffs** | October 208 | 11 | Cao Cao has taken Jing Province and turns to the Yangtze. Liu Bei and Sun Quan remain. |
| **King of Hanzhong** | July 219 | 4 | Liu Bei holds Hanzhong and Guan Yu threatens the north from Jing Province. All three powers are large. |
| **Northern Expedition** | March 227 | 4 | Zhuge Liang has gathered an army at Hanzhong. Shu has the least land, and every road into Wei runs through passes and mountains. |

Each ruler shows one to five stars for difficulty. The difficulty setting changes how much the computer factions earn and how readily they attack.

### Map and cities
42 cities drawn as dots, roads as lines, factions as colors, and Yangtze waterways as dashed lines. Tap a city to see its troops, training, morale, walls, population, public support, order, gold, and food. Other factions' cities show troop counts only roughly until you scout them, which reveals exact numbers for six months.

### Orders
Each officer does one thing per month. Pick a category, an order, then an officer. The officer list is sorted by the relevant stat and shows the expected effect.

| Category | Orders |
|---|---|
| Domestic | Farming, commerce, order, walls, relief |
| Military | Draft, train, move and transport, attack |
| Personnel | Search, recruit, reward, appoint governor, grant rank, persuade captive |
| Diplomacy | Alliance, truce, tribute, request aid, demand surrender, break alliance |
| Schemes | Rumor, sow discord, scout |

Each city can be run by you or handed off, so a larger realm does not mean more taps.

| Mode | What it does |
|---|---|
| Direct | You give every command. |
| Delegate | The governor handles farming, commerce, and order. |
| Corps, defend | Also drafts, trains, and ships troops and supplies toward the front. |
| Corps, attack | Also attacks neighbors it expects to beat. Those battles are auto-resolved. |

### Battle
You choose one command per round, for up to 12 rounds. If the walls still stand after that, the attack fails.

- **Charge, shoot, and guard** work like rock-paper-scissors: charge beats shoot, shoot beats guard, guard beats charge.
- **Scheme** is a contest of intellect. On success one of fire, confusion, or ambush happens.
- **Duel** sends an officer of your choice. A win breaks enemy morale and may capture the loser. Each side may challenge once per battle, and if the enemy declines you lose that round's attack.
- **Siege** wears down the walls, which otherwise reduce the damage defenders take.
- The enemy commander's style is shown so you can guess the next move.

Terrain favors the defender. Passes cut defender losses sharply, charges work poorly in mountains, and attackers without the naval skill fight below strength on rivers. Each officer can lead only so many troops, so a large army needs high leadership or rank. Battles can be auto-resolved from settings.

### Captives
You can ask a captured officer to join, but a refusal does not set them free. Jailing, releasing, and executing are separate choices.

- **Jail** lets you ask again each month. The longer they are held, the more they waver. Some escape.
- **Ransom** returns a captive to their faction for gold. You can also pay to get your own officers back.
- **Exchange** trades a captive you hold for one of yours held by the same faction.
- Captives held in a city go free when that city falls.

### 202 officers
Each has five stats (leadership, war, intellect, politics, charm) and one skill. Stats grow a little with the work an officer does, and merit accumulates. Stats were assigned for this game from the historical record and the novel. Officers appear when they come of age and die when their time comes. When a ruler dies an heir takes over. After the historical cast is gone, factions that run short of officers receive a few unnamed newcomers each year so the game can continue.

### Bonds
Sworn brothers such as Liu Bei, Guan Yu, and Zhang Fei, and members of the same family, are bound to each other. Recruiting and discord barely work on an officer bound to their ruler (1 to 5% to recruit), and a bound captive rarely joins until their lord does (10% at most). Discord lowers their loyalty and raises the odds a little, but they steady themselves month by month. Bound officers fight slightly better together. Steadfast officers such as Zhao Yun lose loyalty slowly, and ambitious ones such as Lü Bu lose it fast.

### Children
Officers whose father is also in the game, such as Cao Pi, Liu Shan, and Guan Xing, start serving at sixteen in the faction their father serves. The same goes for children who are already of age when a scenario starts. If the father is dead or held captive, they go to the faction he last belonged to. Everyone else appears unaffiliated in their home city, and when a computer faction owns that city, four in ten join it at once.

### Ranks and the emperor
As a realm grows its ruler rises from prefect to inspector, provincial governor, duke, king, and emperor. Officers with enough merit can be made colonel, commandant, general, or grand general, which raises the troops they lead and their loyalty. The number of posts depends on the ruler's title. Holding the emperor's city (Luoyang, Chang'an, or Xuchang, depending on the scenario) helps recruitment and diplomacy a little and adds two posts.

### A returning lord
When a ruler is captured, an heir takes over. If you later rescue the old ruler, pay their ransom, or get them back in an exchange, you choose who leads. If the old ruler takes the seat back, the heir steps down to grand general. If not, the old ruler stays on as grand general. Whoever steps aside becomes a general instead when a grand general already exists. Computer factions restore a returning ruler at once.

### Diplomacy
You can ask an ally to attack a faction of your choice, and demand surrender from a neighbor you outweigh four to one. Computer factions send envoys too. They ask for an alliance when a larger power threatens them, and offer gold for a truce when they are losing. Breaking an alliance costs you trust with everyone.

### Chronicle and ending
Cities won and lost, alliances, titles, and fallen factions are recorded in a chronicle. When the game ends, one screen shows the final map, time taken, battle record, the five most meritorious officers, and the chronicle.

### Also
- **Autosave** at the end of every turn and when you leave the app, plus three manual slots.
- **Sound and music**, one track for the map and one for battle. Both can be turned off.
- **Monthly report** with attacks, defections, and disasters at the top.

## Rules

| Item | Rule |
|---|---|
| Time | One turn is one month. Gold arrives monthly, food once a year in September. |
| Resources | Gold and food are held per city and can be moved to neighboring cities. |
| Troops | Troops eat food every month and desert when it runs out. |
| Order | Low order cuts income and brings bandits. |
| Public support | Low support weakens drafts and causes riots. |
| Loyalty | Disloyal officers can be poached by neighbors or leave. Neighbors also sow discord to lower loyalty. Rewards raise it. |
| Diplomacy | Allies and truce partners cannot attack, poach, or scheme against each other. Factions that like you attack you less. |
| Disasters | Flood, locusts, plague, good and bad harvests |
| Opening | Computer factions do not attack anyone for the first 6 months, and do not attack the player for 12 (18 on easy, 6 on hard). The months left are shown at the top of the screen. |
| Ending | Hold every city to win. You lose if you lose every city, or if your ruler dies with no officer left to succeed. |

Reloading a save gives the same result for the same choices, because the random state is stored in the save file.

## Layout

```
core/   Game rules in plain Kotlin, no Android dependency
  World.kt         42 cities, roads, 6 scenarios
  ScenarioPlaces.kt  Officer placement for the 195, 219, and 227 scenarios
  OfficerData.kt   202 officers
  Commands.kt      Domestic, military, personnel, diplomacy, and scheme orders
  Battle.kt        Battles, faction collapse and succession
  Captives.kt      Captives: jail, persuade, ransom, exchange
  Realm.kt         Bonds, terrain, titles and ranks, growth, chronicle
  Diplomacy.kt     Aid, surrender, breaking alliances, offers from computer factions
  Ai.kt            Computer factions, delegated cities, corps
  Turn.kt          End of turn, monthly settlement, events
app/    Screens in Jetpack Compose
  update/          In-app update (release check, hash check, install)
tools/  Audio synthesis and README image generation
```

Because the rules are separate from the screens, they are tested on a PC without a phone. The tests cover every order, battles, and a save and load round trip, and run each scenario for 60 years with only computer factions to check that nothing breaks.

## Build

You need the JDK and Android SDK that ship with Android Studio.

```bash
./gradlew :core:test            # rule tests
./gradlew :app:assembleDebug    # debug APK
```

Release signing reads `keystore.properties`; without it the debug key is used.

## Sound and music

The two music tracks and seven sound effects are not recordings. `tools/synth_audio.py` synthesizes plucked strings (Karplus–Strong), drums, and a gong, and the pentatonic melodies are written out by hand in the script. Edit the script to regenerate them.

## Sources and license

- People, places, and events come from the *Records of the Three Kingdoms* and the novel *Romance of the Three Kingdoms*. All stats and in-game text were written for this project.
- The typeface is [Pretendard](https://github.com/orioncactus/pretendard) (SIL Open Font License).
- This is a personal project. The code is public for reference.
